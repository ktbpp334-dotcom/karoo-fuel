package io.hammerhead.karooexttemplate.extension

import android.content.Intent
import io.hammerhead.karooexttemplate.FuelSettings
import io.hammerhead.karooexttemplate.MainActivity
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.extension.KarooExtension
import io.hammerhead.karooext.models.DataType
import io.hammerhead.karooext.models.InRideAlert
import io.hammerhead.karooext.models.OnStreamState
import io.hammerhead.karooext.models.RideState
import io.hammerhead.karooext.models.StreamState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 補水: 気温に応じて量と間隔を変える（時間ベース）。
 * 補給: パワーを積算した仕事量(kJ)ベースで通知する（パワーなしなら時間ベース）。
 * 記録: 「飲んだ」「食べた」ボタン（BonusAction）で記録し、タイマーをリセットする。
 * 設定: 間隔や量は MainActivity（設定画面）で変更でき、毎回読み直すのですぐ反映される。
 *
 * テンプレートのマニフェストが ".extension.TemplateExtension" を参照しているので、
 * クラス名は TemplateExtension のままにする。
 * KarooExtension の第1引数は extension_info.xml の id と一致させること。
 */
class TemplateExtension : KarooExtension("karoo-fuel", "0.4") {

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

    // 記録の累計（このライド中）
    private var drinkLogs = 0
    private var eatLogs = 0
    private var totalDrinkMl = 0
    private var totalCarbG = 0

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

    /** ボタン（BonusAction）が押されたときにKarooから呼ばれる */
    override fun onBonusAction(actionId: String) {
        when (actionId) {
            ACTION_DRANK -> recordDrink()
            ACTION_ATE -> recordEat()
            ACTION_SETTINGS -> startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            else -> Unit // 未知のIDは無視
        }
    }

    @Synchronized
    private fun recordDrink() {
        val s = FuelSettings.load(applicationContext)
        lastDrinkSec = rideSec
        drinkLogs += 1
        totalDrinkMl += s.drinkPerLogMl
        alert(
            "drink-log", "飲んだ（${drinkLogs}回目）",
            "累計 約${totalDrinkMl}ml", android.R.color.holo_blue_dark, 3000L
        )
    }

    @Synchronized
    private fun recordEat() {
        val s = FuelSettings.load(applicationContext)
        lastEatSec = rideSec
        lastEatKj = workKj
        eatLogs += 1
        totalCarbG += s.carbPerAlertG
        alert(
            "eat-log", "食べた（${eatLogs}回目）",
            "累計 炭水化物 約${totalCarbG}g", android.R.color.holo_orange_dark, 3000L
        )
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
                drinkLogs = 0
                eatLogs = 0
                totalDrinkMl = 0
                totalCarbG = 0
            }
        }
    }

    /** パワー(W)を時間で積分して仕事量(kJ)を積算する。W × ms / 1,000,000 = kJ */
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
        val t = tempC ?: 20.0

        // 補水: 気温が高いほど量を増やし、間隔を短くする
        val (mlPerHour, drinkIntervalMin) = s.drinkFor(t)
        if (rideSec - lastDrinkSec >= drinkIntervalMin * 60) {
            lastDrinkSec = rideSec
            val ml = mlPerHour * drinkIntervalMin / 60
            alert("drink", "水を飲む", "約${ml}ml（${t.toInt()}℃）", android.R.color.holo_blue_dark)
        }

        // 補給: kJベース（パワーなしなら時間ベース）。高出力でも最短間隔で頭打ちにする
        val gapSec = rideSec - lastEatSec
        val eatDue = if (powerSeen) {
            workKj - lastEatKj >= s.eatIntervalKj && gapSec >= s.minEatGapMin * 60
        } else {
            gapSec >= FALLBACK_EAT_INTERVAL_MIN * 60
        }
        if (eatDue) {
            // 通知を出した時点でタイマーを進める（無視しても連打しない）。
            // 「食べた」を記録すると、実際に食べたタイミングで改めてリセットされる。
            lastEatSec = rideSec
            lastEatKj = workKj
            val detail = if (powerSeen) {
                "炭水化物 約${s.carbPerAlertG}g（累計${workKj.roundToInt()}kJ）"
            } else {
                "炭水化物 約${s.carbPerAlertG}g"
            }
            alert("eat", "補給する", detail, android.R.color.holo_orange_dark)
        }
    }

    private fun alert(
        id: String,
        title: String,
        detail: String,
        bgColor: Int,
        dismissMs: Long = 8000L,
    ) {
        karoo.dispatch(
            InRideAlert(
                id = id,
                icon = android.R.drawable.ic_dialog_info,
                title = title,
                detail = detail,
                autoDismissMs = dismissMs,
                backgroundColor = bgColor,
                textColor = android.R.color.white,
            )
        )
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        consumerIds.forEach { karoo.removeConsumer(it) }
        karoo.disconnect()
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val ACTION_DRANK = "drank"
        const val ACTION_ATE = "ate"
        const val ACTION_SETTINGS = "settings"

        const val TICK_SEC = 5L
        const val MAX_GAP_MS = 5000L

        // 最初の補給通知は「設定した間隔 + 100kJ」で出す（序盤は少し遅らせる）
        const val FIRST_EAT_OFFSET_KJ = 100.0
        const val FIRST_EAT_OFFSET_SEC = 5L * 60

        // パワーが取れない場合のフォールバック
        const val FALLBACK_EAT_INTERVAL_MIN = 25L
    }
}
