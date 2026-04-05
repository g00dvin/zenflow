package com.zenflow.app

import android.view.MotionEvent

/**
 * Input dispatcher based on Damped Harmonic Motion (Spec §4).
 *
 * User touch velocity acts as a force applied to a virtual mass.
 * High damping ensures "viscous" feel; low stiffness allows long graceful drifts.
 * No instantaneous teleports or snapping allowed.
 */
class InputDispatcher(private val config: ZenFlowConfig) {

    private val oscillatorX = MathUtils.OscillatorState()
    private val oscillatorY = MathUtils.OscillatorState()

    // Touch tracking
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var touchVelocityX = 0f
    private var touchVelocityY = 0f
    private var isTouching = false
    private var lastTouchTimeNanos = 0L

    /**
     * Process a touch event and compute touch velocity as force.
     */
    fun onTouchEvent(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                lastTouchTimeNanos = event.eventTime * 1_000_000L
                touchVelocityX = 0f
                touchVelocityY = 0f
                isTouching = true
            }

            MotionEvent.ACTION_MOVE -> {
                val currentTimeNanos = event.eventTime * 1_000_000L
                val dt = ((currentTimeNanos - lastTouchTimeNanos) / 1_000_000_000.0f)
                    .coerceAtLeast(0.001f)

                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY

                // Compute instantaneous velocity, normalize by screen density
                touchVelocityX = (dx / dt) * config.touchSensitivity
                touchVelocityY = (dy / dt) * config.touchSensitivity

                lastTouchX = event.x
                lastTouchY = event.y
                lastTouchTimeNanos = currentTimeNanos
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isTouching = false
                // Don't zero velocity — let the oscillator drift (Spec §4: graceful drifts)
            }
        }
    }

    /**
     * Step the physics simulation forward.
     * Called each frame from the Choreographer callback.
     */
    fun update(dt: Float) {
        // Force is applied only while touching; otherwise zero force → graceful drift
        val forceX = if (isTouching) touchVelocityX else 0f
        val forceY = if (isTouching) touchVelocityY else 0f

        MathUtils.stepDampedOscillator(
            state = oscillatorX,
            target = 0f,
            force = forceX,
            mass = config.mass,
            damping = config.damping,
            stiffness = config.stiffness,
            dt = dt
        )

        MathUtils.stepDampedOscillator(
            state = oscillatorY,
            target = 0f,
            force = forceY,
            mass = config.mass,
            damping = config.damping,
            stiffness = config.stiffness,
            dt = dt
        )
    }

    /**
     * Returns the current smoothed velocity (output of the damped oscillator).
     */
    fun currentVelocity(): Pair<Float, Float> {
        return Pair(oscillatorX.velocity, oscillatorY.velocity)
    }

    /**
     * Returns the current smoothed position offset.
     */
    fun currentPosition(): Pair<Float, Float> {
        return Pair(oscillatorX.position, oscillatorY.position)
    }
}
