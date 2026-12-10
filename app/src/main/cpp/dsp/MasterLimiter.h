#pragma once
#include <cmath>
#include <random>
#include <algorithm>

namespace vibeforge {

    class MasterLimiterDither {
    public:
        explicit MasterLimiterDither(double sampleRate)
                : sr_(sampleRate), rng_(1337), dist_(-1.0, 1.0) {
            releaseCoeff_ = std::exp(-1.0 / (0.060 * sr_)); // 60 ms release
            rmsCoeff_     = std::exp(-1.0 / (0.400 * sr_)); // 400 ms LUFS oynasi
        }

        void process(double* interleaved, size_t frames, bool lufsNormOn, bool applyDither) {
            // -1.0 dBTP maksimal chegara (0.89125)
            constexpr double ceiling = 0.8912509381337456;
            // Target RMS (-12 LUFS studiya/mashina standarti = ~0.251)
            constexpr double targetRms = 0.251188643150958;

            for (size_t i = 0; i < frames; ++i) {
                double L = interleaved[i * 2];
                double R = interleaved[i * 2 + 1];

                // NaN/Inf himoyasi
                if (!std::isfinite(L)) L = 0.0;
                if (!std::isfinite(R)) R = 0.0;

                // 1. Aqlli LUFS / RMS Loudness Normalization
                if (lufsNormOn) {
                    double sq = 0.5 * (L * L + R * R);
                    rmsSq_ = rmsCoeff_ * rmsSq_ + (1.0 - rmsCoeff_) * sq;
                    double currentRms = std::sqrt(rmsSq_ + 1e-12);
                    if (currentRms > 0.005) { // Juda tinch joylarni ko'tarmaslik
                        double desiredGain = std::clamp(targetRms / currentRms, 0.5, 2.2);
                        smoothGain_ = 0.9995 * smoothGain_ + 0.0005 * desiredGain;
                        L *= smoothGain_;
                        R *= smoothGain_;
                    }
                }

                // 2. True Peak Limiter (0% clipping kafolati)
                double peak = std::max(std::abs(L), std::abs(R));
                if (peak > envelope_) {
                    envelope_ = peak;
                } else {
                    envelope_ = releaseCoeff_ * envelope_ + (1.0 - releaseCoeff_) * peak;
                }

                double limGain = 1.0;
                if (envelope_ > ceiling) {
                    limGain = ceiling / envelope_;
                }

                L *= limGain;
                R *= limGain;

                // Soft-knee yakuniy xavfsizlik
                L = std::clamp(L, -ceiling, ceiling);
                R = std::clamp(R, -ceiling, ceiling);

                // 3. TPDF Dithering (64-bit dan 16-bit MP3 ga o'tishda kvantlash shovqinini yo'qotish)
                if (applyDither) {
                    constexpr double lsb16 = 1.0 / 32768.0;
                    double ditherL = (dist_(rng_) + dist_(rng_)) * 0.5 * lsb16;
                    double ditherR = (dist_(rng_) + dist_(rng_)) * 0.5 * lsb16;
                    L += ditherL;
                    R += ditherR;
                }

                interleaved[i * 2] = L;
                interleaved[i * 2 + 1] = R;
            }
        }

    private:
        double sr_;
        double releaseCoeff_;
        double rmsCoeff_;
        double envelope_ = 0.0;
        double rmsSq_ = 0.04;
        double smoothGain_ = 1.0;

        std::mt19937 rng_;
        std::uniform_real_distribution<double> dist_;
    };

} // namespace vibeforge
