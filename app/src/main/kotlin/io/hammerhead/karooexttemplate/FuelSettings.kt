package io.hammerhead.karooexttemplate

import android.content.Context
import android.content.SharedPreferences
import kotlin.math.roundToInt

/** Fuel / hydration / stamina settings. Stored in SharedPreferences and re-read on every check, so changes apply immediately. */
data class FuelSettings(
    val coolMlPerHour: Int,   // below 20°C
    val coolIntervalMin: Int,
    val warmMlPerHour: Int,   // 20–30°C
    val warmIntervalMin: Int,
    val hotMlPerHour: Int,    // 30°C and above
    val hotIntervalMin: Int,
    val intensity: Int,       // 1 = scale water by effort (power), 0 = temperature only
    val refPowerW: Int,       // reference power / critical power in W (0 = use the FTP from the Karoo profile)
    val eatIntervalKj: Int,   // work (kJ) between fuel alerts
    val carbRatioPct: Int,    // share of energy burned to replace with carbs (%)
    val minEatGapMin: Int,    // minimum time between fuel alerts
    val wPrimeKj: Int,        // W' = work you can do above threshold power (kJ)
    val glycogenG: Int,       // carbs stored in the body (g)
    val startPct: Int,        // fuel tank level at the start of a ride (%)
    val countEaten: Int,      // 1 = count each fuel alert as carbs eaten
    val drinkCarbsG: Int,     // carbs in your drink, g per 500 ml (0 = plain water)
    val weightKg: Int,        // body weight in kg for the protein target (0 = use the Karoo profile)
    val postRide: Int,        // 1 = show a summary notification when a ride ends
    val sound: Int,           // 1 = beep on alerts, 0 = silent
) {
    /** Carbs per fuel alert (g). kJ of work is about the same as kcal burned; carbs are 4 kcal/g. */
    val carbPerAlertG: Int
        get() = (eatIntervalKj * carbRatioPct / 100.0 / 4.0).roundToInt()

    val soundOn: Boolean get() = sound == 1
    val intensityCorrection: Boolean get() = intensity == 1
    val countEatenOn: Boolean get() = countEaten == 1

    /** Returns (ml per hour, alert interval in minutes) for the given temperature. */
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
        val step: Int = 1,
    )

    companion object {
        private const val PREFS = "fuel_settings"

        val FIELDS = listOf(
            Field("cool_ml", "Water below 20°C (ml/h)", 400, 100, 1500, step = 50),
            Field("cool_int", "Drink interval below 20°C (min)", 20, 5, 60, step = 5),
            Field("warm_ml", "Water at 20–30°C (ml/h)", 600, 100, 1500, step = 50),
            Field("warm_int", "Drink interval at 20–30°C (min)", 15, 5, 60, step = 5),
            Field("hot_ml", "Water at 30°C and above (ml/h)", 800, 100, 1500, step = 50),
            Field("hot_int", "Drink interval at 30°C and above (min)", 10, 5, 60, step = 5),
            Field("intensity", "Adjust water for effort (1 = on, 0 = off)", 1, 0, 1),
            Field("ref_power", "Threshold power in W (0 = Karoo FTP)", 0, 0, 500, step = 5),
            Field("eat_kj", "Fuel interval (kJ)", 250, 10, 1000, step = 25),
            Field("carb_pct", "Carbs share of energy burned (%)", 35, 10, 80, step = 5),
            Field("min_eat_gap", "Minimum time between fuel alerts (min)", 15, 1, 60, step = 1),
            Field("w_prime", "W' - work above threshold (kJ)", 20, 5, 40, step = 1),
            Field("glycogen", "Carbs stored in the body (g)", 500, 200, 800, step = 25),
            Field("start_pct", "Fuel tank at the start of a ride (%)", 100, 20, 100, step = 5),
            Field("count_eaten", "Count fuel alerts as eaten (1 = on, 0 = off)", 1, 0, 1),
            Field("drink_carbs", "Carbs in your drink (g per 500 ml, 0 = water)", 0, 0, 120, step = 5),
            Field("weight_kg", "Body weight in kg (0 = Karoo profile)", 0, 0, 200, step = 1),
            Field("post_ride", "Post-ride summary (1 = on, 0 = off)", 1, 0, 1),
            Field("sound", "Alert sound (1 = on, 0 = off)", 1, 0, 1),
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
                intensity = m.getValue("intensity"),
                refPowerW = m.getValue("ref_power"),
                eatIntervalKj = m.getValue("eat_kj"),
                carbRatioPct = m.getValue("carb_pct"),
                minEatGapMin = m.getValue("min_eat_gap"),
                wPrimeKj = m.getValue("w_prime"),
                glycogenG = m.getValue("glycogen"),
                startPct = m.getValue("start_pct"),
                countEaten = m.getValue("count_eaten"),
                drinkCarbsG = m.getValue("drink_carbs"),
                weightKg = m.getValue("weight_kg"),
                postRide = m.getValue("post_ride"),
                sound = m.getValue("sound"),
            )
        }
    }
}
