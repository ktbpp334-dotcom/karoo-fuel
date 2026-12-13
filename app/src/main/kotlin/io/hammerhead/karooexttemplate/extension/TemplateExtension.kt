package io.hammerhead.karooexttemplate.extension

import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.extension.DataTypeImpl
import io.hammerhead.karooext.extension.KarooExtension
import io.hammerhead.karooext.models.DataType
import io.hammerhead.karooext.models.InRideAlert
import io.hammerhead.karooext.models.OnStreamState
import io.hammerhead.karooext.models.PlayBeepPattern
import io.hammerhead.karooext.models.RideState
import io.hammerhead.karooext.models.SystemNotification
import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooext.models.UserProfile
import io.hammerhead.karooexttemplate.FuelSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Drink:   the water you should have by now is added up continuously (temperature x effort).
 *          Alerts come at a temperature-based interval and show the amount for that interval.
 * Fuel:    alerts based on accumulated work (kJ); time based without a power meter.
 *          Carbs that come through a sports drink (e.g. Maurten) are counted, and fuel alerts only ask for the rest.
 * Stamina: two numbers, similar in spirit to Garmin's real-time stamina (but NOT the same formula):
 *          - short stamina  = W' balance (energy left above threshold power; drains above it, refills below it)
 *          - fuel tank      = estimated carbs left in the body (burn depends on effort; fuel alerts count as eaten)
 *          plus an estimate of the minutes until the tank is empty at the current effort.
 * All numbers are available as ride-screen data fields. Settings live in MainActivity.
 * Post-ride: when a ride ends, a notification in the Control Center shows a short summary and a protein target.
 *
 * The template manifest refers to ".extension.TemplateExtension", so the class name stays TemplateExtension.
 * The first constructor argument must match the id in extension_info.xml.
 */
class TemplateExtension : KarooExtension("karoo-fuel", "0.9") {

    /** Data fields offered by this extension (declared in extension_info.xml). */
    override val types: List<DataTypeImpl> by lazy {
        listOf(
            FuelValueDataType(extension, FuelValueDataType.DRINK_TARGET) { FuelState.targetMl },
            FuelValueDataType(extension, FuelValueDataType.WBAL) { FuelState.wbalPct },
            FuelValueDataType(extension, FuelValueDataType.FUEL_TANK) { FuelState.tankPct },
            FuelValueDataType(extension, FuelValueDataType.TANK_TIME) { FuelState.minutesToEmpty },
        )
    }

    private lateinit var karoo: KarooSystemService
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val consumerIds = mutableListOf<String>()
    private var tickerJob: Job? = null

    @Volatile private var tempC: Double? = null
    @Volatile private var recording = false
    @Volatile private var powerSeen = false
    @Volatile private var latestPowerW = 0.0
    @Volatile private var ftpW = 0
    @Volatile private var workKj = 0.0
    private var lastPowerMs = 0L

    private var rideSec = 0L
    private var lastDrinkSec = 0L
    private var targetAtLastDrinkMl = 0.0
    private var emaPowerW = 0.0
    private var emaSeeded = false
    private var lastEatSec = 0L
    private var lastEatKj = 0.0
    private var drinkCarbsPendingG = 0.0   // carbs from the drink since the last fuel alert
    private var carbsEatenTotalG = 0.0     // totals for the post-ride summary
    private var carbsDrinkTotalG = 0.0
    @Volatile private var weightKgProfile = 0.0

    // Stamina model state (negative = not started yet)
    private var wBalJ = -1.0
    private var tankG = -1.0
    private var burnEmaGs = 0.0

    override fun onCreate() {
        super.onCreate()
        karoo = KarooSystemService(applicationContext)
        karoo.connect { connected ->
            if (!connected) return@connect
            consumerIds += karoo.addConsumer { state: RideState -> onRideState(state) }
            consumerIds += karoo.addConsumer { profile: UserProfile ->
                ftpW = profile.ftp
                weightKgProfile = profile.weight.toDouble()
            }
            consumerIds += karoo.addConsumer(
                OnStreamState.StartStreaming(DataType.Type.TEMPERATURE)
            ) { event: OnStreamState ->
                val st = event.state
                if (st is StreamState.Streaming) {
                    tempC = st.dataPoint.singleValue
                }
            }
            consumerIds += karoo.addConsumer(
                OnStreamState.StartStreaming(DataType.Type.POWER)
            ) { event: OnStreamState ->
                val st = event.state
                if (st is StreamState.Streaming) {
                    onPower(st.dataPoint.singleValue)
                }
            }
        }
        tickerJob = scope.launch {
            while (true) {
                delay(TICK_SEC * 1000)
                tick()
            }
        }
    }

    @Synchronized
    private fun onRideState(state: RideState) {
        when (state) {
            is RideState.Recording -> recording = true
            is RideState.Paused -> recording = false
            is RideState.Idle -> {
                postRideSummary()
                recording = false
                rideSec = 0
                lastDrinkSec = 0
                targetAtLastDrinkMl = 0.0
                FuelState.targetMl = 0.0
                emaPowerW = 0.0
                emaSeeded = false
                lastEatSec = 0
                workKj = 0.0
                lastEatKj = 0.0
                drinkCarbsPendingG = 0.0
                carbsEatenTotalG = 0.0
                carbsDrinkTotalG = 0.0
                wBalJ = -1.0
                tankG = -1.0
                burnEmaGs = 0.0
                FuelState.wbalPct = 100.0
                FuelState.tankPct = 100.0
                FuelState.minutesToEmpty = 0.0
            }
        }
    }

    /** Integrates power (W) over time into work (kJ): W x ms / 1,000,000 = kJ. Also drives the stamina model. */
    @Synchronized
    private fun onPower(watts: Double?) {
        val now = System.currentTimeMillis()
        val dtMs = (now - lastPowerMs).coerceIn(0L, MAX_GAP_MS)
        lastPowerMs = now
        if (watts == null) return
        powerSeen = true
        latestPowerW = watts
        if (recording) {
            workKj += watts * dtMs / 1_000_000.0
            updateStamina(watts, dtMs / 1000.0)
        }
    }

    @Synchronized
    private fun tick() {
        if (!recording) return
        rideSec += TICK_SEC
        updateSmoothedPower()
        check()
    }

    /** Smooths power over about 5 minutes so short surges and coasting do not swing the water amount. */
    private fun updateSmoothedPower() {
        if (!powerSeen) return
        if (!emaSeeded) {
            emaPowerW = latestPowerW
            emaSeeded = true
        } else {
            emaPowerW += (latestPowerW - emaPowerW) * TICK_SEC / EMA_TAU_SEC
        }
    }

    /** Threshold power: the setting, else the FTP in the Karoo profile, else a default. */
    private fun referencePower(s: FuelSettings): Double = when {
        s.refPowerW > 0 -> s.refPowerW.toDouble()
        ftpW > 0 -> ftpW.toDouble()
        else -> DEFAULT_REF_POWER_W
    }

    /** Water multiplier from effort: 1.0 at about 65% of reference power, limited to 0.6–1.5. */
    private fun intensityFactor(s: FuelSettings): Double =
        (emaPowerW / (REF_INTENSITY * referencePower(s))).coerceIn(FACTOR_MIN, FACTOR_MAX)

    /**
     * Stamina model, updated about once per second while recording.
     * - W' balance: Skiba differential model. Above threshold power it drains by (P - CP) per second;
     *   below it, it refills in proportion to (CP - P) and how empty it is.
     * - Fuel tank: kJ of work is about the same as kcal burned. The share of that energy coming from
     *   carbohydrate rises with effort (about 40% at 55% of threshold, 100% above threshold). 4 kcal per g.
     */
    private fun updateStamina(watts: Double, dtSec: Double) {
        if (dtSec <= 0.0) return
        val s = FuelSettings.load(applicationContext)
        val cp = referencePower(s)
        val wPrimeJ = s.wPrimeKj * 1000.0
        val capacityG = s.glycogenG.toDouble()

        if (wBalJ < 0) wBalJ = wPrimeJ
        if (tankG < 0) tankG = capacityG * s.startPct / 100.0

        // Short-term: W' balance
        if (watts > cp) {
            wBalJ -= (watts - cp) * dtSec
        } else {
            wBalJ += (cp - watts) * (wPrimeJ - wBalJ) / wPrimeJ * dtSec
        }
        wBalJ = wBalJ.coerceIn(0.0, wPrimeJ)

        // Long-term: fuel tank
        val carbShare = (CARB_SHARE_AT_REF + CARB_SHARE_SLOPE * (watts / cp - CARB_REF_INTENSITY))
            .coerceIn(CARB_SHARE_MIN, CARB_SHARE_MAX)
        val burnG = watts / 1000.0 * carbShare / KCAL_PER_G_CARB * dtSec
        tankG = (tankG - burnG).coerceIn(0.0, capacityG)
        burnEmaGs += (burnG / dtSec - burnEmaGs) * min(1.0, dtSec / BURN_TAU_SEC)

        publishStamina(s)
    }

    private fun publishStamina(s: FuelSettings) {
        if (wBalJ >= 0) FuelState.wbalPct = wBalJ / (s.wPrimeKj * 1000.0) * 100.0
        if (tankG >= 0) {
            FuelState.tankPct = tankG / s.glycogenG * 100.0
            FuelState.minutesToEmpty =
                if (burnEmaGs > MIN_BURN_GS) min(MAX_MINUTES, tankG / burnEmaGs / 60.0) else MAX_MINUTES
        }
    }

    private fun check() {
        val s = FuelSettings.load(applicationContext)
        val known = tempC
        val t = known ?: 20.0

        // Drink: add up the water you should have by now (temperature x effort)
        val (mlPerHour, drinkIntervalMin) = s.drinkFor(t)
        val factor = if (s.intensityCorrection && powerSeen) intensityFactor(s) else 1.0
        FuelState.targetMl += mlPerHour * factor * TICK_SEC / 3600.0

        // Alert at the temperature-based interval, showing the amount for that interval
        if (rideSec - lastDrinkSec >= drinkIntervalMin * 60) {
            lastDrinkSec = rideSec
            val ml = max(10, ((FuelState.targetMl - targetAtLastDrinkMl) / 10.0).roundToInt() * 10)
            targetAtLastDrinkMl = FuelState.targetMl
            // Carbs that come with the drink (g per 500 ml in the settings; 0 = plain water)
            val drinkCarbs = ml * s.drinkCarbsG / 500.0
            val detail = buildString {
                append("About $ml ml")
                if (drinkCarbs >= 1.0) append(", ${drinkCarbs.roundToInt()} g carbs")
                if (known != null) append(" (${known.roundToInt()}°C)")
            }
            alert("drink", "Drink", detail, android.R.color.holo_blue_dark)
            beep(s, DRINK_BEEP)

            if (drinkCarbs > 0.0) {
                drinkCarbsPendingG += drinkCarbs
                carbsDrinkTotalG += drinkCarbs
                if (s.countEatenOn && tankG >= 0) {
                    tankG = min(s.glycogenG.toDouble(), tankG + drinkCarbs)
                    publishStamina(s)
                }
            }
        }

        // Fuel: based on kJ (time based when no power meter), capped by a minimum gap
        val gapSec = rideSec - lastEatSec
        val eatDue = if (powerSeen) {
            workKj - lastEatKj >= s.eatIntervalKj && gapSec >= s.minEatGapMin * 60
        } else {
            gapSec >= FALLBACK_EAT_INTERVAL_MIN * 60
        }
        if (eatDue) {
            lastEatSec = rideSec
            lastEatKj = workKj

            // Carbs already taken in through the drink count towards this fuel alert; a surplus carries over
            val perAlertG = s.carbPerAlertG.toDouble()
            val needG = perAlertG - drinkCarbsPendingG
            val fromDrinkG = perAlertG - max(0.0, needG)
            drinkCarbsPendingG = max(0.0, drinkCarbsPendingG - perAlertG)

            // If the drink covered it (nearly), skip the alert
            if (needG >= EAT_SKIP_G) {
                carbsEatenTotalG += needG
                val detail = buildString {
                    append("About ${needG.roundToInt()} g carbs")
                    if (fromDrinkG >= 1.0) {
                        append(" (drink gave ${fromDrinkG.roundToInt()} g)")
                    } else if (powerSeen) {
                        append(" (${workKj.roundToInt()} kJ so far)")
                    }
                }
                alert("eat", "Eat", detail, android.R.color.holo_orange_dark)
                beep(s, EAT_BEEP)

                // Count the alert as carbs eaten (can be turned off in the settings)
                if (s.countEatenOn && tankG >= 0) {
                    tankG = min(s.glycogenG.toDouble(), tankG + needG)
                    publishStamina(s)
                }
            }
        }
    }

    /**
     * When a ride ends, puts a summary in the Control Center: a protein target and the main numbers.
     * Called from the Idle ride state, before the counters are reset. Short rides are skipped.
     */
    private fun postRideSummary() {
        if (rideSec < MIN_SUMMARY_SEC) return
        val s = FuelSettings.load(applicationContext)
        if (s.postRide != 1) return

        val hours = rideSec / 3600
        val minutes = (rideSec % 3600) / 60
        val time = if (hours > 0) "$hours h $minutes min" else "$minutes min"
        val carbs = (carbsEatenTotalG + carbsDrinkTotalG).roundToInt()
        val water = String.format(Locale.US, "%.1f", FuelState.targetMl / 1000.0)

        // Protein target (g per kg of body weight): from 0.25 after a short ride to 0.35 after 1,500 kJ of work,
        // plus up to 0.05 more for a hard ride (average power relative to threshold power). At most 0.40.
        val weight = if (s.weightKg > 0) s.weightKg.toDouble() else weightKgProfile
        val message = if (weight > 0) {
            val byWork = PROTEIN_MIN_G_PER_KG +
                (PROTEIN_MAX_G_PER_KG - PROTEIN_MIN_G_PER_KG) * min(1.0, workKj / PROTEIN_FULL_KJ)
            val avgPowerW = if (powerSeen && rideSec > 0) workKj * 1000.0 / rideSec else 0.0
            val hardness = ((avgPowerW / referencePower(s) - PROTEIN_HARD_LOW) /
                (PROTEIN_HARD_HIGH - PROTEIN_HARD_LOW)).coerceIn(0.0, 1.0)
            val perKg = byWork + PROTEIN_HARD_BONUS_G_PER_KG * hardness
            val grams = (weight * perKg).roundToInt().coerceIn(PROTEIN_MIN_G, PROTEIN_MAX_G)
            "Protein after this ride: about $grams g"
        } else {
            "Set your weight to get a protein target"
        }

        val work = if (powerSeen) "$time, ${workKj.roundToInt()} kJ" else time
        val detail = "$work. Carbs $carbs g, water target $water L"

        karoo.dispatch(
            SystemNotification(
                id = "post-ride",
                message = message,
                subText = detail,
                header = "Karoo Fuel",
            )
        )
    }

    private fun alert(id: String, title: String, detail: String, bgColor: Int) {
        karoo.dispatch(
            InRideAlert(
                id = id,
                icon = android.R.drawable.ic_dialog_info,
                title = title,
                detail = detail,
                autoDismissMs = 8000L,
                backgroundColor = bgColor,
                textColor = android.R.color.white,
            )
        )
    }

    private fun beep(s: FuelSettings, tones: List<PlayBeepPattern.Tone>) {
        if (s.soundOn) karoo.dispatch(PlayBeepPattern(tones))
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        consumerIds.forEach { karoo.removeConsumer(it) }
        karoo.disconnect()
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TICK_SEC = 5L
        const val MAX_GAP_MS = 5000L

        // Effort correction for water
        const val REF_INTENSITY = 0.65          // fraction of reference power that counts as "normal" (factor 1.0)
        const val DEFAULT_REF_POWER_W = 200.0   // used when neither a setting nor a Karoo FTP is available
        const val FACTOR_MIN = 0.6
        const val FACTOR_MAX = 1.5
        const val EMA_TAU_SEC = 300.0           // smoothing time constant for power

        // Fuel tank model
        const val CARB_REF_INTENSITY = 0.55     // intensity (power / threshold) where the carb share is CARB_SHARE_AT_REF
        const val CARB_SHARE_AT_REF = 0.40
        const val CARB_SHARE_SLOPE = 1.2        // carb share gained per 1.0 of intensity
        const val CARB_SHARE_MIN = 0.2
        const val CARB_SHARE_MAX = 1.0
        const val KCAL_PER_G_CARB = 4.0
        const val BURN_TAU_SEC = 300.0          // smoothing of the carb burn rate for "time left"
        const val MIN_BURN_GS = 0.001           // below this burn rate, "time left" is shown as the maximum
        const val MAX_MINUTES = 999.0

        // Skip a fuel alert when the drink already covered all but this many grams of it
        const val EAT_SKIP_G = 5.0

        // Post-ride summary
        const val MIN_SUMMARY_SEC = 300L        // no summary for rides shorter than 5 minutes
        const val PROTEIN_MIN_G_PER_KG = 0.25
        const val PROTEIN_MAX_G_PER_KG = 0.35   // reached at PROTEIN_FULL_KJ (before the hard-ride bonus)
        const val PROTEIN_HARD_BONUS_G_PER_KG = 0.05
        const val PROTEIN_HARD_LOW = 0.50       // average power / threshold power: no bonus at or below this
        const val PROTEIN_HARD_HIGH = 0.80      // full bonus at or above this
        const val PROTEIN_FULL_KJ = 1500.0      // work at which the maximum is reached
        const val PROTEIN_MIN_G = 15
        const val PROTEIN_MAX_G = 40

        // Used when no power meter is connected (first alert after this many minutes)
        const val FALLBACK_EAT_INTERVAL_MIN = 25L

        // Drink: two short beeps. Fuel: three rising beeps. (frequency in Hz, null = silence)
        val DRINK_BEEP = listOf(
            PlayBeepPattern.Tone(2700, 200),
            PlayBeepPattern.Tone(null, 120),
            PlayBeepPattern.Tone(2700, 200),
        )
        val EAT_BEEP = listOf(
            PlayBeepPattern.Tone(2200, 150),
            PlayBeepPattern.Tone(null, 100),
            PlayBeepPattern.Tone(2700, 150),
            PlayBeepPattern.Tone(null, 100),
            PlayBeepPattern.Tone(3200, 250),
        )
    }
}
