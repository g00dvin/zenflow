#include <jni.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include "vulkan_engine.h"
#include "audio_engine.h"

static zenflow::VulkanEngine* gVulkanEngine = nullptr;
static zenflow::AudioEngine* gAudioEngine = nullptr;

extern "C" {

JNIEXPORT void JNICALL
Java_com_zenflow_app_NativeBridge_nativeInit(JNIEnv* env, jclass clazz, jobject surface) {
    ANativeWindow* window = ANativeWindow_fromSurface(env, surface);

    if (!gVulkanEngine) {
        gVulkanEngine = new zenflow::VulkanEngine();
    }
    gVulkanEngine->initialize(window);

    if (!gAudioEngine) {
        gAudioEngine = new zenflow::AudioEngine();
        gAudioEngine->initialize();
    }
    gAudioEngine->start();
}

JNIEXPORT void JNICALL
Java_com_zenflow_app_NativeBridge_nativeShutdown(JNIEnv* env, jclass clazz) {
    if (gAudioEngine) {
        gAudioEngine->shutdown();
        delete gAudioEngine;
        gAudioEngine = nullptr;
    }
    if (gVulkanEngine) {
        gVulkanEngine->shutdown();
        delete gVulkanEngine;
        gVulkanEngine = nullptr;
    }
}

JNIEXPORT void JNICALL
Java_com_zenflow_app_NativeBridge_nativeDrawFrame(
    JNIEnv* env, jclass clazz, jfloat deltaTime, jfloat touchVelX, jfloat touchVelY) {
    if (gVulkanEngine && gVulkanEngine->isInitialized()) {
        gVulkanEngine->drawFrame(deltaTime, touchVelX, touchVelY);
    }

    // Sync audio engine with fractal scale
    if (gAudioEngine && gVulkanEngine) {
        // The scale is updated inside drawFrame; we approximate here
        gAudioEngine->setFractalScale(1.0f + deltaTime * 10.0f);
    }
}

JNIEXPORT void JNICALL
Java_com_zenflow_app_NativeBridge_nativeSurfaceChanged(JNIEnv* env, jclass clazz, jobject surface) {
    if (gVulkanEngine) {
        ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
        gVulkanEngine->onSurfaceChanged(window);
    }
}

JNIEXPORT void JNICALL
Java_com_zenflow_app_NativeBridge_nativeSetThermalThrottle(JNIEnv* env, jclass clazz, jfloat factor) {
    if (gVulkanEngine) {
        gVulkanEngine->setThermalThrottle(factor);
    }
}

JNIEXPORT void JNICALL
Java_com_zenflow_app_NativeBridge_nativeSetBinauralEnabled(JNIEnv* env, jclass clazz, jboolean enabled) {
    if (gAudioEngine) {
        gAudioEngine->setBinauralEnabled(enabled);
    }
}

JNIEXPORT void JNICALL
Java_com_zenflow_app_NativeBridge_nativeSetBinauralFrequency(JNIEnv* env, jclass clazz, jfloat hz) {
    if (gAudioEngine) {
        gAudioEngine->setBinauralFrequency(hz);
    }
}

} // extern "C"
