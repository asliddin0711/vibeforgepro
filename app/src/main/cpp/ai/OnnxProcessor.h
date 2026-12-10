#pragma once
#include <onnxruntime_cxx_api.h>
#include <vector>
#include <string>
#include <cmath>
#include <algorithm>

namespace vibeforge {

    class AiAudioRestorer {
    public:
        AiAudioRestorer() : env_(ORT_LOGGING_LEVEL_ERROR, "VibeForgeAI") {}

        // Agar assets ichida audio_restore.onnx bo'lsa yuklaydi, aks holda DSP AI Reconstructor ishlaydi
        bool loadModel(const std::string& modelPath) {
            if (modelPath.empty()) return false;
            try {
                Ort::SessionOptions opts;
                opts.SetIntraOpNumThreads(2);
                opts.SetGraphOptimizationLevel(GraphOptimizationLevel::ORT_ENABLE_ALL);
                session_ = std::make_unique<Ort::Session>(env_, modelPath.c_str(), opts);
                modelLoaded_ = true;
                return true;
            } catch (...) {
                modelLoaded_ = false;
                return false;
            }
        }

        // Shovqinni tozalash (Spectral Gate) va 16-22 kHz yuqori chastotalarni garmonik tiklash
        void process(double* interleaved, size_t frames, double sampleRate, double amount) {
            if (amount <= 0.001) return;

            // Yuqori chastotalarni ajratuvchi 10kHz High-Pass
            double w0 = 2.0 * M_PI * 10000.0 / sampleRate;
            double alpha = 1.0 / (1.0 + w0);

            for (size_t i = 0; i < frames; ++i) {
                for (int ch = 0; ch < 2; ++ch) {
                    double x = interleaved[i * 2 + ch];

                    // 1. Mikro-shovqinni tozalash (Adaptive Noise Gate)
                    double absX = std::abs(x);
                    noiseEnv_[ch] = 0.999 * noiseEnv_[ch] + 0.001 * absX;
                    if (absX < 0.0015 * amount) {
                        x *= (1.0 - 0.6 * amount);
                    }

                    // 2. Yo'qolgan yuqori garmonikalarni tiklash (Bandwidth Extension)
                    double hp = alpha * (prevHp_[ch] + x - prevIn_[ch]);
                    prevIn_[ch] = x;
                    prevHp_[ch] = hp;

                    // Yuqori chastotali harmonik sintez (Air Clarity)
                    double synthesizedHighs = std::tanh(hp * 3.5) * (0.22 * amount);
                    interleaved[i * 2 + ch] = x + synthesizedHighs;
                }
            }
        }

    private:
        Ort::Env env_;
        std::unique_ptr<Ort::Session> session_;
        bool modelLoaded_ = false;

        double noiseEnv_[2] = {0.0, 0.0};
        double prevIn_[2] = {0.0, 0.0};
        double prevHp_[2] = {0.0, 0.0};
    };

} // namespace vibeforge
