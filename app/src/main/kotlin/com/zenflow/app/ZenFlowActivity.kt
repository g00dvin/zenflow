package com.zenflow.app

import android.os.Bundle
import android.os.PowerManager
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * Main activity for ZenFlow.
 *
 * Manages the full-screen Vulkan surface, input dispatching via damped harmonic
 * motion, Choreographer-based frame pacing, and thermal management.
 */
class ZenFlowActivity : AppCompatActivity(), Choreographer.FrameCallback {

    private lateinit var surfaceView: SurfaceView
    private lateinit var inputDispatcher: InputDispatcher
    private lateinit var thermalManager: ThermalManager

    private var lastFrameTimeNanos: Long = 0L
    private var isRendering = false
    private var surfaceReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Immersive full-screen
        setupFullscreen()

        // Keep screen on during the meditative experience
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        surfaceView = SurfaceView(this)
        setContentView(surfaceView)

        inputDispatcher = InputDispatcher(ZenFlowConfig)
        thermalManager = ThermalManager(this)

        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                NativeBridge.nativeInit(holder.surface)
                surfaceReady = true
                startRendering()
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                NativeBridge.nativeSurfaceChanged(holder.surface)
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                stopRendering()
                surfaceReady = false
                NativeBridge.nativeShutdown()
            }
        })

        // Touch handling — all input goes through the damped harmonic dispatcher
        surfaceView.setOnTouchListener { _, event ->
            inputDispatcher.onTouchEvent(event)
            true
        }

        // Start thermal monitoring
        lifecycleScope.launch {
            thermalManager.startMonitoring { throttleFactor ->
                NativeBridge.nativeSetThermalThrottle(throttleFactor)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (surfaceReady) {
            startRendering()
        }
    }

    override fun onPause() {
        super.onPause()
        stopRendering()
    }

    override fun onDestroy() {
        thermalManager.stopMonitoring()
        super.onDestroy()
    }

    // ---- Choreographer Frame Callback (Spec §6.1: 0% frame drops) ----

    override fun doFrame(frameTimeNanos: Long) {
        if (!isRendering || !surfaceReady) return

        val deltaTime = if (lastFrameTimeNanos == 0L) {
            1.0f / 60.0f
        } else {
            ((frameTimeNanos - lastFrameTimeNanos) / 1_000_000_000.0f)
                .coerceIn(0.001f, 0.1f) // Clamp to avoid spikes
        }
        lastFrameTimeNanos = frameTimeNanos

        // Step the damped harmonic oscillator
        inputDispatcher.update(deltaTime)

        // Draw with current velocities from the physics simulation
        val (velX, velY) = inputDispatcher.currentVelocity()
        NativeBridge.nativeDrawFrame(deltaTime, velX, velY)

        // Schedule next frame
        Choreographer.getInstance().postFrameCallback(this)
    }

    private fun startRendering() {
        if (!isRendering) {
            isRendering = true
            lastFrameTimeNanos = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun stopRendering() {
        isRendering = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    private fun setupFullscreen() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.insetsController?.let {
                it.hide(android.view.WindowInsets.Type.systemBars())
                it.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }
}
