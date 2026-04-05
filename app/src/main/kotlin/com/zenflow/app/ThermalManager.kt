package com.zenflow.app

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/**
 * Thermal management system (Spec §6.2).
 *
 * Monitors device thermal status and adjusts rendering parameters to prevent
 * overheating. On THERMAL_STATUS_MODERATE, increases raymarching step size
 * rather than dropping frame rate.
 */
class ThermalManager(private val context: Context) {

    companion object {
        private const val TAG = "ZenFlowThermal"
        private const val POLL_INTERVAL_MS = 2000L
    }

    @Volatile
    private var monitoring = false

    /**
     * Start periodic thermal status polling.
     *
     * @param onThrottleChanged Callback with the new thermal throttle factor.
     *                          1.0 = normal, >1.0 = reduced quality (bigger step sizes).
     */
    suspend fun startMonitoring(onThrottleChanged: (Float) -> Unit) {
        monitoring = true

        withContext(Dispatchers.Default) {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

            while (isActive && monitoring) {
                val throttleFactor = getThermalThrottleFactor(powerManager)
                onThrottleChanged(throttleFactor)
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    fun stopMonitoring() {
        monitoring = false
    }

    private fun getThermalThrottleFactor(powerManager: PowerManager?): Float {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || powerManager == null) {
            return 1.0f
        }

        return when (powerManager.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE,
            PowerManager.THERMAL_STATUS_LIGHT -> {
                1.0f
            }

            PowerManager.THERMAL_STATUS_MODERATE -> {
                Log.d(TAG, "Thermal: MODERATE — increasing step size by ${ZenFlowConfig.thermalThrottleModerate}x")
                ZenFlowConfig.thermalThrottleModerate
            }

            PowerManager.THERMAL_STATUS_SEVERE,
            PowerManager.THERMAL_STATUS_CRITICAL -> {
                Log.w(TAG, "Thermal: SEVERE/CRITICAL — increasing step size by ${ZenFlowConfig.thermalThrottleSevere}x")
                ZenFlowConfig.thermalThrottleSevere
            }

            PowerManager.THERMAL_STATUS_EMERGENCY,
            PowerManager.THERMAL_STATUS_SHUTDOWN -> {
                Log.e(TAG, "Thermal: EMERGENCY — maximum throttle")
                4.0f
            }

            else -> 1.0f
        }
    }
}
