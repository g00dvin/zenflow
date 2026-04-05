package com.zenflow.app

import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Mathematical utilities for ZenFlow.
 *
 * Core: Damped Harmonic Oscillator for input smoothing (Spec §4).
 * Transfer function: m·x'' + c·x' + k·x = F(t)
 *
 * Also provides sigmoid interpolation for smooth state transitions (Spec §4).
 */
object MathUtils {

    /**
     * State of a 1D damped harmonic oscillator.
     */
    data class OscillatorState(
        var position: Float = 0f,
        var velocity: Float = 0f
    )

    /**
     * Step a damped harmonic oscillator forward by [dt] seconds.
     *
     * Uses semi-implicit Euler integration for stability.
     *
     * @param state    Current oscillator state (modified in-place).
     * @param target   Target (equilibrium) position.
     * @param force    External force applied this frame (from user touch).
     * @param mass     Virtual mass (Spec §4: acts as inertia).
     * @param damping  Damping coefficient c — high = viscous feel.
     * @param stiffness Stiffness k — low = long graceful drifts.
     * @param dt       Time step in seconds.
     */
    fun stepDampedOscillator(
        state: OscillatorState,
        target: Float,
        force: Float,
        mass: Float,
        damping: Float,
        stiffness: Float,
        dt: Float
    ) {
        // F_net = F_external - c*v - k*(x - target)
        val displacement = state.position - target
        val acceleration = (force - damping * state.velocity - stiffness * displacement) / mass

        // Semi-implicit Euler: update velocity first, then position
        state.velocity += acceleration * dt
        state.position += state.velocity * dt
    }

    /**
     * Sigmoid interpolation for smooth state transitions.
     * Spec §4: All state changes must follow a sigmoid curve over at least 300ms.
     *
     * Maps t ∈ [0, 1] through a smooth S-curve.
     *
     * @param t Progress value, typically in [0, 1].
     * @param sharpness Controls the steepness of the S-curve (default 6.0).
     * @return Smoothed value in [0, 1].
     */
    fun sigmoidInterpolation(t: Float, sharpness: Float = 6.0f): Float {
        val clamped = t.coerceIn(0f, 1f)
        // Logistic sigmoid mapped to [0,1]: 1 / (1 + e^(-k*(t-0.5)))
        val exponent = -sharpness * (clamped - 0.5f)
        return 1.0f / (1.0f + exp(exponent))
    }

    /**
     * Smooth interpolation between two values over a duration using sigmoid.
     *
     * @param from     Start value.
     * @param to       End value.
     * @param elapsed  Time elapsed since transition start (seconds).
     * @param duration Total transition duration (seconds), minimum 0.3s per spec.
     * @return Interpolated value.
     */
    fun sigmoidLerp(from: Float, to: Float, elapsed: Float, duration: Float = 0.3f): Float {
        val safeDuration = duration.coerceAtLeast(0.3f) // Spec: minimum 300ms
        val t = (elapsed / safeDuration).coerceIn(0f, 1f)
        val s = sigmoidInterpolation(t)
        return from + (to - from) * s
    }

    /**
     * Compute the natural frequency and damping ratio of a spring-damper system.
     * Useful for tuning: underdamped (ζ < 1) gives oscillation, overdamped (ζ > 1) is sluggish.
     */
    fun dampingRatio(mass: Float, damping: Float, stiffness: Float): Float {
        val criticalDamping = 2.0f * sqrt(mass * stiffness)
        return damping / criticalDamping
    }
}
