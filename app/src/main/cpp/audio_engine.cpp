#include "audio_engine.h"
#include <android/log.h>
#include <string.h>
#include <algorithm>

#define LOG_TAG "ZenFlowAudio"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace zenflow {

static constexpr float PI = 3.14159265358979323846f;
static constexpr float TWO_PI = 2.0f * PI;

AudioEngine::AudioEngine() = default;

AudioEngine::~AudioEngine() {
    shutdown();
}

bool AudioEngine::initialize() {
    AAudioStreamBuilder* builder;
    aaudio_result_t result = AAudio_createStreamBuilder(&builder);
    if (result != AAUDIO_OK) {
        LOGE("Failed to create stream builder: %d", result);
        return false;
    }

    AAudioStreamBuilder_setDirection(builder, AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setSharingMode(builder, AAUDIO_SHARING_MODE_EXCLUSIVE);
    AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_FLOAT);
    AAudioStreamBuilder_setChannelCount(builder, 2); // Stereo for binaural
    AAudioStreamBuilder_setSampleRate(builder, sampleRate_);
    AAudioStreamBuilder_setDataCallback(builder, audioCallback, this);

    result = AAudioStreamBuilder_openStream(builder, &stream_);
    AAudioStreamBuilder_delete(builder);

    if (result != AAUDIO_OK) {
        LOGE("Failed to open audio stream: %d", result);
        return false;
    }

    sampleRate_ = AAudioStream_getSampleRate(stream_);
    updateLPFCoefficients();

    LOGI("Audio engine initialized: %d Hz", sampleRate_);
    return true;
}

void AudioEngine::shutdown() {
    stop();
    if (stream_) {
        AAudioStream_close(stream_);
        stream_ = nullptr;
    }
}

void AudioEngine::start() {
    if (stream_ && !running_) {
        AAudioStream_requestStart(stream_);
        running_ = true;
    }
}

void AudioEngine::stop() {
    if (stream_ && running_) {
        AAudioStream_requestStop(stream_);
        running_ = false;
    }
}

void AudioEngine::setFractalScale(float scale) {
    fractalScale_.store(scale);

    // Map scale to LPF cutoff: deeper = lower frequency ("submerged" sensation)
    // Range: 200 Hz (deep) to 4000 Hz (surface)
    float t = 1.0f / (1.0f + std::log(std::max(1.0f, scale)));
    lpfCutoff_ = 200.0f + t * 3800.0f;
    updateLPFCoefficients();
}

void AudioEngine::setBinauralEnabled(bool enabled) {
    binauralEnabled_.store(enabled);
}

void AudioEngine::setBinauralFrequency(float hz) {
    binauralFreq_.store(std::clamp(hz, 4.0f, 16.0f));
}

aaudio_data_callback_result_t AudioEngine::audioCallback(
    AAudioStream* stream, void* userData, void* audioData, int32_t numFrames) {
    auto* engine = static_cast<AudioEngine*>(userData);
    engine->renderAudio(static_cast<float*>(audioData), numFrames);
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

void AudioEngine::renderAudio(float* output, int32_t numFrames) {
    float binauralFreq = binauralFreq_.load();
    bool binauralOn = binauralEnabled_.load();

    float invSampleRate = 1.0f / static_cast<float>(sampleRate_);

    for (int32_t i = 0; i < numFrames; i++) {
        // Generate pink noise sample
        float noise = generatePinkNoiseSample() * 0.15f;

        // Apply resonant LPF (same noise, different filter states for stereo)
        float left = applyLPF(noise, lpfLeft_);
        float right = applyLPF(noise, lpfRight_);

        // Binaural beats: subtle sine wave with phase offset between channels
        if (binauralOn) {
            float freqL = carrierFreq_ - binauralFreq * 0.5f;
            float freqR = carrierFreq_ + binauralFreq * 0.5f;

            left += 0.08f * std::sin(TWO_PI * binauralPhaseL_);
            right += 0.08f * std::sin(TWO_PI * binauralPhaseR_);

            binauralPhaseL_ += freqL * invSampleRate;
            binauralPhaseR_ += freqR * invSampleRate;

            if (binauralPhaseL_ > 1.0f) binauralPhaseL_ -= 1.0f;
            if (binauralPhaseR_ > 1.0f) binauralPhaseR_ -= 1.0f;
        }

        // Soft clamp
        left = std::tanh(left);
        right = std::tanh(right);

        output[i * 2] = left;
        output[i * 2 + 1] = right;
    }
}

float AudioEngine::whiteNoise() {
    // Fast LCG PRNG → [-1, 1]
    rngState_ = rngState_ * 1664525u + 1013904223u;
    return static_cast<float>(static_cast<int32_t>(rngState_)) / 2147483648.0f;
}

float AudioEngine::generatePinkNoiseSample() {
    // Voss-McCartney algorithm: sum multiple octave-band random values
    float sum = 0.0f;
    pinkNoiseCounter_++;

    for (int octave = 0; octave < 16; octave++) {
        if ((pinkNoiseCounter_ & ((1 << octave) - 1)) == 0) {
            pinkNoiseState_[octave] = whiteNoise();
        }
        sum += pinkNoiseState_[octave];
    }

    return sum / 16.0f;
}

void AudioEngine::updateLPFCoefficients() {
    // Biquad resonant LPF
    float w0 = TWO_PI * lpfCutoff_ / static_cast<float>(sampleRate_);
    float sinW0 = std::sin(w0);
    float cosW0 = std::cos(w0);
    float alpha = sinW0 / (2.0f * lpfResonance_);

    float a0 = 1.0f + alpha;
    b0_ = ((1.0f - cosW0) * 0.5f) / a0;
    b1_ = (1.0f - cosW0) / a0;
    b2_ = b0_;
    a1_ = (-2.0f * cosW0) / a0;
    a2_ = (1.0f - alpha) / a0;
}

float AudioEngine::applyLPF(float input, BiquadState& s) {
    float output = b0_ * input + b1_ * s.x1 + b2_ * s.x2 - a1_ * s.y1 - a2_ * s.y2;
    s.x2 = s.x1;
    s.x1 = input;
    s.y2 = s.y1;
    s.y1 = output;
    return output;
}

} // namespace zenflow
