package io.hammerhead.karooexttemplate

import android.content.Context
import android.content.SharedPreferences
import kotlin.math.roundToInt

/** 補給・補水の設定値。SharedPreferencesに保存し、拡張側は毎回読み直すので変更はすぐ反映される。 */
data class FuelSettings(
    val coolMlPerHour: Int,   // 20℃未満
    val coolIntervalMin: Int,
    val warmMlPerHour: Int,   // 20〜30℃
    val warmIntervalMin: Int,
    val hotMlPerHour: Int,    // 30℃以上
    val hotIntervalMin: Int,
    val drinkPerLogMl: Int,   // 「飲んだ」1回あたり
    val eatIntervalKj: Int,   // 補給通知のkJ間隔
    val carbRatioPct: Int,    // 消費カロリーのうち炭水化物で補う割合(%)
    val minEatGapMin: Int,    // 補給通知の最短間隔
) {
    /** 補給1回あたりの炭水化物(g)。kJ≒kcal、炭水化物は4kcal/g */
    val carbPerAlertG: Int
        get() = (eatIntervalKj * carbRatioPct / 100.0 / 4.0).roundToInt()

    /** 気温から (ml/時, 通知間隔[分]) を返す */
    fun drinkFor(tempC: Double): Pair<Int, Int> = when {
        tempC >= 30 -> hotMlPerHour to hotIntervalMin
        tempC >= 20 -> warmMlPerHour to warmIntervalMin
        else -> coolMlPerHour to coolIntervalMin
    }

    data class Field(
        val key: String,
        val label: String,
        val default: Int,
        val min: Int,
        val max: Int,
    )

    companion object {
        private const val PREFS = "fuel_settings"

        val FIELDS = listOf(
            Field("cool_ml", "補水量 20℃未満（ml/時）", 400, 100, 1500),
            Field("cool_int", "補水の間隔 20℃未満（分）", 20, 5, 60),
            Field("warm_ml", "補水量 20〜30℃（ml/時）", 600, 100, 1500),
            Field("warm_int", "補水の間隔 20〜30℃（分）", 15, 5, 60),
            Field("hot_ml", "補水量 30℃以上（ml/時）", 800, 100, 1500),
            Field("hot_int", "補水の間隔 30℃以上（分）", 10, 5, 60),
            Field("drink_log_ml", "「飲んだ」1回あたり（ml）", 150, 20, 1000),
            Field("eat_kj", "補給の間隔（kJ）", 250, 50, 1000),
            Field("carb_pct", "炭水化物で補う割合（%）", 35, 10, 80),
            Field("min_eat_gap", "補給の最短間隔（分）", 15, 5, 60),
        )

        fun prefs(context: Context): SharedPreferences =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        fun load(context: Context): FuelSettings {
            val p = prefs(context)
            val m = FIELDS.associate { f ->
                f.key to p.getInt(f.key, f.default).coerceIn(f.min, f.max)
            }
            return FuelSettings(
                coolMlPerHour = m.getValue("cool_ml"),
                coolIntervalMin = m.getValue("cool_int"),
                warmMlPerHour = m.getValue("warm_ml"),
                warmIntervalMin = m.getValue("warm_int"),
                hotMlPerHour = m.getValue("hot_ml"),
                hotIntervalMin = m.getValue("hot_int"),
                drinkPerLogMl = m.getValue("drink_log_ml"),
                eatIntervalKj = m.getValue("eat_kj"),
                carbRatioPct = m.getValue("carb_pct"),
                minEatGapMin = m.getValue("min_eat_gap"),
            )
        }
    }
}

