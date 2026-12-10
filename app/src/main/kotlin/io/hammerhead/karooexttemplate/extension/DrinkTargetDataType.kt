package io.hammerhead.karooexttemplate.extension

import io.hammerhead.karooext.extension.DataTypeImpl
import io.hammerhead.karooext.internal.Emitter
import io.hammerhead.karooext.models.DataPoint
import io.hammerhead.karooext.models.DataType
import io.hammerhead.karooext.models.StreamState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Values shared between the extension (which computes them) and the data fields (which show them). */
object FuelState {
    /** Water (ml) you should have had so far this ride. */
    @Volatile var targetMl: Double = 0.0

    /** Short-term stamina: W' balance (0-100%). */
    @Volatile var wbalPct: Double = 100.0

    /** Long-term stamina: estimated carbs left in the body (0-100%). */
    @Volatile var tankPct: Double = 100.0

    /** Minutes until the fuel tank is empty at the current effort (0 when unknown, 999 = more than that). */
    @Volatile var minutesToEmpty: Double = 0.0
}

/**
 * A ride-screen data field that shows one number from [FuelState].
 * Each field must be declared in extension_info.xml with the same typeId.
 */
class FuelValueDataType(
    extension: String,
    typeId: String,
    private val value: () -> Double,
) : DataTypeImpl(extension, typeId) {

    override fun startStream(emitter: Emitter<StreamState>) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val job = scope.launch {
            while (isActive) {
                val v = value().roundToInt().toDouble()
                emitter.onNext(
                    StreamState.Streaming(
                        DataPoint(dataTypeId, mapOf(DataType.Field.SINGLE to v))
                    )
                )
                delay(2000)
            }
        }
        emitter.setCancellable { job.cancel() }
    }

    companion object {
        const val DRINK_TARGET = "drink-target"
        const val WBAL = "wbal"
        const val FUEL_TANK = "fuel-tank"
        const val TANK_TIME = "tank-time"
    }
}
