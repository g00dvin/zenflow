package com.zenflow.app

/**
 * Central configuration for all tunable constants (Spec §7 checklist item 5).
 *
 * All mathematical constants, visual parameters, audio settings, and physics
 * tuning values are stored here for easy adjustment.
 */
object ZenFlowConfig {

    // ---- Fractal Parameters (Spec §2.1) ----
    /** Mandelbulb power parameter N */
    const val fractalPower: Float = 8.0f
    /** Target fractal dimension D range: [1.3, 1.5] */
    const val fractalDimensionMin: Float = 1.3f
    const val fractalDimensionMax: Float = 1.5f
    /** Base max iteration count for escape-time algorithm */
    const val maxIterations: Int = 64
    /** Frame budget target in milliseconds */
    const val frameBudgetMs: Float = 16.0f

    // ---- Vection & Optical Flow (Spec §2.2) ----
    /** Velocity constant λ for exponential scaling: S(t) = e^(λt) */
    const val velocityConstant: Float = 0.3f
    /** Scale wrap threshold S_max for Droste effect */
    const val scaleWrapThreshold: Float = 100.0f

    // ---- Damped Harmonic Oscillator / Input (Spec §4) ----
    /** Virtual mass m — inertia of the input system */
    const val mass: Float = 2.0f
    /** Damping coefficient c — high for "viscous" feel */
    const val damping: Float = 8.0f
    /** Stiffness k — low for long, graceful drifts after swipe */
    const val stiffness: Float = 0.5f
    /** Touch sensitivity multiplier */
    const val touchSensitivity: Float = 0.001f
    /** Minimum transition duration for sigmoid interpolation (seconds) */
    const val minTransitionDuration: Float = 0.3f

    // ---- Color & Visual (Spec §3.1, §3.2) ----
    /** Luminance pulsation frequency in Hz (~deep breathing) */
    const val luminancePulseHz: Float = 0.15f
    /** Luminance pulsation amplitude */
    const val luminancePulseAmplitude: Float = 0.05f
    /** Base vignette strength */
    const val vignetteBase: Float = 0.3f
    /** Vignette dynamic range */
    const val vignetteRange: Float = 0.2f

    // ---- Audio Synthesis (Spec §5) ----
    /** Pink noise volume (0.0–1.0) */
    const val pinkNoiseVolume: Float = 0.15f
    /** Binaural beat carrier frequency in Hz */
    const val binauralCarrierHz: Float = 200.0f
    /** Binaural beat frequency in Hz (Alpha range: 8–12 Hz) */
    const val binauralBeatHz: Float = 10.0f
    /** Binaural beat volume */
    const val binauralVolume: Float = 0.08f
    /** Enable binaural beats by default */
    const val binauralEnabled: Boolean = true
    /** LPF cutoff range: surface (Hz) */
    const val lpfCutoffMax: Float = 4000.0f
    /** LPF cutoff range: deep dive (Hz) */
    const val lpfCutoffMin: Float = 200.0f
    /** LPF resonance Q */
    const val lpfResonance: Float = 4.0f

    // ---- Thermal Management (Spec §6.2) ----
    /** Step size increase factor on THERMAL_STATUS_MODERATE */
    const val thermalThrottleModerate: Float = 1.5f
    /** Step size increase factor on THERMAL_STATUS_SEVERE */
    const val thermalThrottleSevere: Float = 2.5f
    /** Target memory footprint (bytes) */
    const val maxMemoryBytes: Long = 50L * 1024 * 1024 // 50 MB
}
