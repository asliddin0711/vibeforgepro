#pragma once
#include <array>
#include <cmath>
#include <algorithm>

namespace vibeforge {

    class LiveEnhancer {
    public:
        explicit LiveEnhancer(double sampleRate) : sr_(sampleRate) {
            fastAttack_ = std::exp(-1.0 / (0.0015 * sr_));
            slowAttack_ = std::exp(-1.0 / (0.025 * sr_));
            release_    = std::exp(-1.0 / (0.120 * sr_));

            double w0 = 2.0 * M_PI * 6500.0 / sr_;
            deEssAlpha_ = 1.0 / (1.0 + w0);
        }

        void process(double* interleaved, size_t frames, double amount) {
            if (amount <= 0.001) return;

            for (size_t i = 0; i < frames; ++i) {
                for (int ch = 0; ch < 2; ++ch) {
                    double x = interleaved[i * 2 + ch];
                    double absX = std::abs(x);

                    envFast_[ch] = (absX > envFast_[ch])
                            ? fastAttack_ * envFast_[ch] + (1.0 - fastAttack_) * absX
                            : release_ * envFast_[ch] + (1.0 - release_) * absX;

                    envSlow_[ch] = (absX > envSlow_[ch])
                            ? slowAttack_ * envSlow_[ch] + (1.0 - slowAttack_) * absX
                            : release_ * envSlow_[ch] + (1.0 - release_) * absX;

                    double transientDiff = std::max(0.0, envFast_[ch] - envSlow_[ch]);
                    double transientGain = 1.0 + (transientDiff * amount * 2.8);
                    x *= std::min(transientGain, 1.85);

                    double hp = deEssAlpha_ * (prevHp_[ch] + x - prevIn_[ch]);
                    prevIn_[ch] = x;
                    prevHp_[ch] = hp;
                    if (std::abs(hp) > 0.18) {
                        x -= hp * (0.35 * amount);
                    }

                    double drive = 1.0 + (amount * 0.65);
                    double saturated = std::tanh(x * drive) / std::tanh(drive);
                    double evenHarmonic = 0.03 * amount * (x * x);
                    x = saturated + evenHarmonic;

                    interleaved[i * 2 + ch] = x;
                }
            }
        }

    private:
        double sr_;
        double fastAttack_, slowAttack_, release_;
        std::array<double, 2> envFast_{0.0, 0.0};
        std::array<double, 2> envSlow_{0.0, 0.0};
        double deEssAlpha_ = 0.5;
        std::array<double, 2> prevIn_{0.0, 0.0};
        std::array<double, 2> prevHp_{0.0, 0.0};
    };

} // namespace vibeforge
