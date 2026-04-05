#pragma once

#include <aaudio/AAudio.h>
#include <cstdint>
#include <cmath>
#include <atomic>

namespace zenflow {

/**
 * Real-time deterministic audio synthesizer.
 *
 * Generates:
 * - Pink noise (white noise through -3dB/octave filter)
 * - Resonant low-pass filter mapped to fractal scale
 * - Optional binaural beats at 8-12 Hz (Alpha range)
 */
class AudioEngine {
public:
    AudioEngine();
    ~AudioEngine();

    bool initialize();
    void shutdown();
    void start();
    void stop();

    void setFractalScale(float scale);
    void setBinauralEnabled(bool enabled);
    void setBinauralFrequency(float hz);

private:
    static aaudio_data_callback_result_t audioCallback(
        AAudioStream* stream, void* userData, void* audioData, int32_t numFrames);

    void renderAudio(float* output, int32_t numFrames);

    // Pink noise state (Voss-McCartney algorithm)
    float pinkNoiseState_[16] = {};
    uint32_t pinkNoiseCounter_ = 0;
    float generatePinkNoiseSample();

    // Simple LCG random for white noise
    uint32_t rngState_ = 12345;
    float whiteNoise();

    // Resonant low-pass filter (biquad)
    struct BiquadState {
        float x1 = 0, x2 = 0;
        float y1 = 0, y2 = 0;
    };
    BiquadState lpfLeft_, lpfRight_;
    float lpfCutoff_ = 2000.0f;
    float lpfResonance_ = 4.0f;

    float applyLPF(float input, BiquadState& state);
    void updateLPFCoefficients();

    // Biquad coefficients
    float b0_ = 1, b1_ = 0, b2_ = 0;
    float a1_ = 0, a2_ = 0;

    // Binaural beat
    std::atomic<bool> binauralEnabled_{true};
    std::atomic<float> binauralFreq_{10.0f}; // Hz, Alpha range
    float binauralPhaseL_ = 0.0f;
    float binauralPhaseR_ = 0.0f;
    float carrierFreq_ = 200.0f; // Base tone

    // Scale mapping
    std::atomic<float> fractalScale_{1.0f};

    // AAudio
    AAudioStream* stream_ = nullptr;
    int32_t sampleRate_ = 48000;
    bool running_ = false;
};

} // namespace zenflow
