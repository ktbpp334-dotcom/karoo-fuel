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

/** State shared between the extension (which computes it) and the data field (which shows it). */
object FuelState {
    /** Water (ml) you should have had so far this ride. */
    @Volatile var targetMl: Double = 0.0
}

/**
 * Ride-screen data field "Drink target": the recommended water intake so far this ride, in ml.
 * It must be declared in extension_info.xml with the same typeId.
 */
class DrinkTargetDataType(extension: String) : DataTypeImpl(extension, TYPE_ID) {

    override fun startStream(emitter: Emitter<StreamState>) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val job = scope.launch {
            while (isActive) {
                val ml = FuelState.targetMl.roundToInt().toDouble()
                emitter.onNext(
                    StreamState.Streaming(
                        DataPoint(dataTypeId, mapOf(DataType.Field.SINGLE to ml))
                    )
                )
                delay(2000)
            }
        }
        emitter.setCancellable { job.cancel() }
    }

    companion object {
        const val TYPE_ID = "drink-target"
    }
}
