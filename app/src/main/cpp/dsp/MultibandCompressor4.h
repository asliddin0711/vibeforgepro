#pragma once
#include <array>
#include <cmath>
#include <algorithm>

namespace vibeforge {

    class MultibandCompressor4 {
    public:
        explicit MultibandCompressor4(double sampleRate) : sr_(sampleRate) {
            // Krossover chastotalari: 130 Hz (Sub) | 1800 Hz (Mid/Vocal) | >1800 Hz (High/Air)
            double w1 = 2.0 * M_PI * 130.0 / sr_;
            double w2 = 2.0 * M_PI * 1800.0 / sr_;
            aLow_  = w1 / (1.0 + w1);
            aHigh_ = 1.0 / (1.0 + w2);

            attSub_  = std::exp(-1.0 / (0.012 * sr_));
            relSub_  = std::exp(-1.0 / (0.110 * sr_));
            attMid_  = std::exp(-1.0 / (0.005 * sr_));
            relMid_  = std::exp(-1.0 / (0.080 * sr_));
            attHigh_ = std::exp(-1.0 / (0.002 * sr_));
            relHigh_ = std::exp(-1.0 / (0.060 * sr_));
        }

        void process(double* interleaved, size_t frames, bool enabled) {
            if (!enabled || frames == 0) return;

            for (size_t i = 0; i < frames; ++i) {
                for (int ch = 0; ch < 2; ++ch) {
                    double x = interleaved[i * 2 + ch];

                    // 3-Band Crossover ajratish
                    lpState_[ch] += aLow_ * (x - lpState_[ch]);
                    double subBand = lpState_[ch];

                    double hp = aHigh_ * (hpState_[ch] + x - prevIn_[ch]);
                    prevIn_[ch] = x;
                    hpState_[ch] = hp;
                    double highBand = hp;

                    double midBand = x - subBand - highBand;

                    // Har bir diapazonni mustaqil dinamik zichlash
                    subBand  = compressBand(subBand,  envSub_[ch],  attSub_,  relSub_,  0.42, 0.35, 1.12);
                    midBand  = compressBand(midBand,  envMid_[ch],  attMid_,  relMid_,  0.35, 0.30, 1.15);
                    highBand = compressBand(highBand, envHigh_[ch], attHigh_, relHigh_, 0.25, 0.35, 1.14);

                    interleaved[i * 2 + ch] = subBand + midBand + highBand;
                }
            }
        }

    private:
        static inline double compressBand(double sample, double& env,
                double att, double rel,
                double thresh, double ratio, double makeup) {
            double absS = std::abs(sample);
            env = (absS > env) ? (att * env + (1.0 - att) * absS)
                    : (rel * env + (1.0 - rel) * absS);

            double gain = 1.0;
            if (env > thresh) {
                double over = env - thresh;
                double target = thresh + over * ratio;
                gain = target / (env + 1e-12);
            }
            return sample * gain * makeup;
        }

        double sr_;
        double aLow_, aHigh_;
        double attSub_, relSub_, attMid_, relMid_, attHigh_, relHigh_;
        std::array<double, 2> lpState_{0.0, 0.0}, hpState_{0.0, 0.0}, prevIn_{0.0, 0.0};
        std::array<double, 2> envSub_{0.0, 0.0}, envMid_{0.0, 0.0}, envHigh_{0.0, 0.0};
    };

} // namespace vibeforge
