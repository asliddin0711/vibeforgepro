#pragma once
#include <array>
#include <cmath>
#include <algorithm>
#include "BassCarizer.h"

namespace vibeforge {

    class GraphicEq10Processor {
    public:
        explicit GraphicEq10Processor(double sampleRate) : sr_(sampleRate) {
            for (int b = 0; b < 10; ++b) {
                lastGains_[b] = 0.0;
                filters_[b].setPeaking(sr_, kBandFreqs[b], 0.0, 1.41);
            }
        }

        void process(double* interleaved, size_t frames, const std::array<double, 10>& gainsDb) {
            if (frames == 0) return;

            bool anyActive = false;
            for (int b = 0; b < 10; ++b) {
                double g = std::clamp(gainsDb[b], -9.0, 9.0);
                if (std::abs(g) > 0.05) anyActive = true;
                if (std::abs(g - lastGains_[b]) > 0.01) {
                    filters_[b].setPeaking(sr_, kBandFreqs[b], g, 1.41);
                    lastGains_[b] = g;
                }
            }
            if (!anyActive) return;

            for (size_t i = 0; i < frames; ++i) {
                double L = interleaved[i * 2];
                double R = interleaved[i * 2 + 1];

                for (int b = 0; b < 10; ++b) {
                    if (std::abs(lastGains_[b]) > 0.05) {
                        L = filters_[b].tick(L, 0);
                        R = filters_[b].tick(R, 1);
                    }
                }

                interleaved[i * 2]     = L;
                interleaved[i * 2 + 1] = R;
            }
        }

    private:
        static constexpr std::array<double, 10> kBandFreqs{
                32.0, 64.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0
        };

        double sr_;
        std::array<Biquad64, 10> filters_;
        std::array<double, 10> lastGains_{};
    };

} // namespace vibeforge
