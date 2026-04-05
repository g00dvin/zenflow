package com.zenflow.app

import android.view.Surface

/**
 * JNI bridge to the C++ Vulkan rendering and audio engines.
 */
object NativeBridge {

    init {
        System.loadLibrary("zenflow_native")
    }

    external fun nativeInit(surface: Surface)
    external fun nativeShutdown()
    external fun nativeDrawFrame(deltaTime: Float, touchVelX: Float, touchVelY: Float)
    external fun nativeSurfaceChanged(surface: Surface)
    external fun nativeSetThermalThrottle(factor: Float)
    external fun nativeSetBinauralEnabled(enabled: Boolean)
    external fun nativeSetBinauralFrequency(hz: Float)
}
