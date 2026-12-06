package io.hammerhead.karooexttemplate.extension

import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.extension.KarooExtension
import io.hammerhead.karooext.models.DataType
import io.hammerhead.karooext.models.InRideAlert
import io.hammerhead.karooext.models.OnStreamState
import io.hammerhead.karooext.models.PlayBeepPattern
import io.hammerhead.karooext.models.RideState
import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooexttemplate.FuelSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Drink: amount and interval depend on the temperature (time based).
 * Fuel:  based on accumulated work (kJ) from the power meter; falls back to time based without power.
 * Each alert shows a message on the ride screen and plays a beep (different patterns for drink / fuel).
 * Settings live in MainActivity and are re-read on every check.
 *
 * The template manifest refers to ".extension.TemplateExtension", so the class name stays TemplateExtension.
 * The first constructor argument must match the id in extension_info.xml.
 */
class TemplateExtension : KarooExtension("karoo-fuel", "0.5") {

    private lateinit var karoo: KarooSystemService
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val consumerIds = mutableListOf<String>()
    private var tickerJob: Job? = null

    @Volatile private var tempC: Double? = null
    @Volatile private var recording = false
    @Volatile private var powerSeen = false
    @Volatile private var workKj = 0.0
    private var lastPowerMs = 0L

    private var rideSec = 0L
    private var lastDrinkSec = 0L
    private var lastEatSec = FIRST_EAT_OFFSET_SEC
    private var lastEatKj = FIRST_EAT_OFFSET_KJ

    override fun onCreate() {
        super.onCreate()
        karoo = KarooSystemService(applicationContext)
        karoo.connect { connected ->
            if (!connected) return@connect
            consumerIds += karoo.addConsumer { state: RideState -> onRideState(state) }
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
                recording = false
                rideSec = 0
                lastDrinkSec = 0
                lastEatSec = FIRST_EAT_OFFSET_SEC
                workKj = 0.0
                lastEatKj = FIRST_EAT_OFFSET_KJ
            }
        }
    }

    /** Integrates power (W) over time into work (kJ): W x ms / 1,000,000 = kJ */
    @Synchronized
    private fun onPower(watts: Double?) {
        val now = System.currentTimeMillis()
        val dtMs = (now - lastPowerMs).coerceIn(0L, MAX_GAP_MS)
        lastPowerMs = now
        if (watts == null) return
        powerSeen = true
        if (recording) workKj += watts * dtMs / 1_000_000.0
    }

    @Synchronized
    private fun tick() {
        if (!recording) return
        rideSec += TICK_SEC
        check()
    }

    private fun check() {
        val s = FuelSettings.load(applicationContext)
        val known = tempC
        val t = known ?: 20.0

        // Drink: more water and shorter intervals when it is hot
        val (mlPerHour, drinkIntervalMin) = s.drinkFor(t)
        if (rideSec - lastDrinkSec >= drinkIntervalMin * 60) {
            lastDrinkSec = rideSec
            val ml = mlPerHour * drinkIntervalMin / 60
            val detail = if (known != null) "About $ml ml (${known.roundToInt()}°C)" else "About $ml ml"
            alert("drink", "Drink", detail, android.R.color.holo_blue_dark)
            beep(s, DRINK_BEEP)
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
            val detail = if (powerSeen) {
                "About ${s.carbPerAlertG} g carbs (${workKj.roundToInt()} kJ so far)"
            } else {
                "About ${s.carbPerAlertG} g carbs"
            }
            alert("eat", "Eat", detail, android.R.color.holo_orange_dark)
            beep(s, EAT_BEEP)
        }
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

        // The first fuel alert comes at (configured interval + 100 kJ), so the start of the ride is a bit calmer
        const val FIRST_EAT_OFFSET_KJ = 100.0
        const val FIRST_EAT_OFFSET_SEC = 5L * 60

        // Used when no power meter is connected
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
