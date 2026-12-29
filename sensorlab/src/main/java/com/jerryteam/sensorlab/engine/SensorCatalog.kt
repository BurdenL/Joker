package com.jerryteam.sensorlab.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.annotation.StringRes
import com.jerryteam.sensorlab.R

data class SensorMetadata(
    val id: Int,
    val name: String,
    val vendor: String,
    val type: Int,
    val powerMa: Float,
    val maxRange: Float,
    val resolution: Float,
    val sensor: Sensor
)

object SensorCatalog {

    fun listSensors(context: Context): List<SensorMetadata> {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return emptyList()
        val rawSensors = manager.getSensorList(Sensor.TYPE_ALL)
        return rawSensors.mapIndexed { index, sensor ->
            SensorMetadata(
                id = index,
                name = sensor.name.orEmpty().ifBlank { context.getString(R.string.sensorlab_value_unknown) },
                vendor = sensor.vendor.orEmpty().ifBlank { context.getString(R.string.sensorlab_value_unknown) },
                type = sensor.type,
                powerMa = sensor.power,
                maxRange = sensor.maximumRange,
                resolution = sensor.resolution,
                sensor = sensor
            )
        }
    }

    fun typeDisplayName(context: Context, type: Int): String {
        val knownRes = knownTypeNameRes(type)
        return if (knownRes != null) {
            context.getString(knownRes)
        } else {
            context.getString(R.string.sensor_type_unknown, type)
        }
    }

    @StringRes
    private fun knownTypeNameRes(type: Int): Int? = when (type) {
        Sensor.TYPE_ACCELEROMETER -> R.string.sensor_type_accelerometer
        Sensor.TYPE_MAGNETIC_FIELD -> R.string.sensor_type_magnetic_field
        Sensor.TYPE_GYROSCOPE -> R.string.sensor_type_gyroscope
        Sensor.TYPE_LIGHT -> R.string.sensor_type_light
        Sensor.TYPE_PRESSURE -> R.string.sensor_type_pressure
        Sensor.TYPE_PROXIMITY -> R.string.sensor_type_proximity
        Sensor.TYPE_GRAVITY -> R.string.sensor_type_gravity
        Sensor.TYPE_LINEAR_ACCELERATION -> R.string.sensor_type_linear_acceleration
        Sensor.TYPE_ROTATION_VECTOR -> R.string.sensor_type_rotation_vector
        Sensor.TYPE_RELATIVE_HUMIDITY -> R.string.sensor_type_relative_humidity
        Sensor.TYPE_AMBIENT_TEMPERATURE -> R.string.sensor_type_ambient_temperature
        Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED -> R.string.sensor_type_magnetic_uncalibrated
        Sensor.TYPE_GAME_ROTATION_VECTOR -> R.string.sensor_type_game_rotation_vector
        Sensor.TYPE_GYROSCOPE_UNCALIBRATED -> R.string.sensor_type_gyroscope_uncalibrated
        Sensor.TYPE_SIGNIFICANT_MOTION -> R.string.sensor_type_significant_motion
        Sensor.TYPE_STEP_DETECTOR -> R.string.sensor_type_step_detector
        Sensor.TYPE_STEP_COUNTER -> R.string.sensor_type_step_counter
        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> R.string.sensor_type_geomagnetic_rotation
        Sensor.TYPE_HEART_RATE -> R.string.sensor_type_heart_rate
        Sensor.TYPE_POSE_6DOF -> R.string.sensor_type_pose_6dof
        Sensor.TYPE_STATIONARY_DETECT -> R.string.sensor_type_stationary_detect
        Sensor.TYPE_MOTION_DETECT -> R.string.sensor_type_motion_detect
        Sensor.TYPE_HEART_BEAT -> R.string.sensor_type_heart_beat
        else -> null
    }

    @StringRes
    fun cardinalNameRes(direction: CardinalDirection): Int = when (direction) {
        CardinalDirection.N -> R.string.cardinal_n
        CardinalDirection.NE -> R.string.cardinal_ne
        CardinalDirection.E -> R.string.cardinal_e
        CardinalDirection.SE -> R.string.cardinal_se
        CardinalDirection.S -> R.string.cardinal_s
        CardinalDirection.SW -> R.string.cardinal_sw
        CardinalDirection.W -> R.string.cardinal_w
        CardinalDirection.NW -> R.string.cardinal_nw
    }
}
