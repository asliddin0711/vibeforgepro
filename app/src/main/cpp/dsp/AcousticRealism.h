#pragma once
#include <array>
#include <vector>
#include <cmath>
#include <algorithm>

namespace vibeforge {

    class AcousticRealismProcessor {
    public:
        explicit AcousticRealismProcessor(double sampleRate) : sr_(sampleRate) {
            // 1. 6-Nuqtali Tabiiy Xona/Sahna Birinchi Aks-Sadolari (8ms .. 23ms)
            const std::array<double, 6> tapTimesL{0.0083, 0.0127, 0.0161, 0.0193, 0.0217, 0.0241};
            const std::array<double, 6> tapTimesR{0.0091, 0.0134, 0.0172, 0.0199, 0.0224, 0.0249};

            maxRefSamples_ = static_cast<size_t>(0.028 * sr_) + 8;
            refBufL_.assign(maxRefSamples_, 0.0);
            refBufR_.assign(maxRefSamples_, 0.0);

            for (int k = 0; k < 6; ++k) {
                tapsL_[k] = static_cast<size_t>(tapTimesL[k] * sr_);
                tapsR_[k] = static_cast<size_t>(tapTimesR[k] * sr_);
            }

            // 2. Binaural Crossfeed (0.32 ms quloqlararo tabiiy o'tish)
            cfDelaySamples_ = std::max<size_t>(2, static_cast<size_t>(0.00032 * sr_));
            cfBufL_.assign(cfDelaySamples_ + 4, 0.0);
            cfBufR_.assign(cfDelaySamples_ + 4, 0.0);

            double wCf = 2.0 * M_PI * 1600.0 / sr_;
            cfLpAlpha_ = wCf / (1.0 + wCf);

            // 3. Carrozzeria Time-Alignment (Mashinada chap dinamik kechikishi: max 5 ms)
            taMaxSamples_ = static_cast<size_t>(0.006 * sr_) + 8;
            taBufL_.assign(taMaxSamples_, 0.0);
        }

        void process(double* interleaved, size_t frames,
                double liveRealismAmt, double carTimeAlignMs) {
            if (frames == 0) return;

            // Carrozzeria Time Alignment (0.0 .. 4.5 ms -> sempl soni)
            size_t taDelaySamples = static_cast<size_t>(std::clamp(carTimeAlignMs, 0.0, 4.5) * 0.001 * sr_);

            const std::array<double, 6> tapGains{0.24, -0.20, 0.17, -0.14, 0.11, -0.09};

            for (size_t i = 0; i < frames; ++i) {
                double L = interleaved[i * 2];
                double R = interleaved[i * 2 + 1];

                // A. Hayotiy Akustika (Early Reflections + Binaural Crossfeed)
                if (liveRealismAmt > 0.001) {
                    refBufL_[refWriteIdx_] = L;
                    refBufR_[refWriteIdx_] = R;

                    double earlyL = 0.0, earlyR = 0.0;
                    for (int k = 0; k < 6; ++k) {
                        size_t rIdxL = (refWriteIdx_ + maxRefSamples_ - tapsL_[k]) % maxRefSamples_;
                        size_t rIdxR = (refWriteIdx_ + maxRefSamples_ - tapsR_[k]) % maxRefSamples_;
                        earlyL += refBufL_[rIdxL] * tapGains[k];
                        earlyR += refBufR_[rIdxR] * tapGains[k];
                    }
                    refWriteIdx_ = (refWriteIdx_ + 1) % maxRefSamples_;

                    // Binaural Crossfeed (kalonka bosimini yo'qotish)
                    cfBufL_[cfIdx_] = L;
                    cfBufR_[cfIdx_] = R;
                    size_t cfRead = (cfIdx_ + 1) % cfBufL_.size();
                    double delL = cfBufL_[cfRead];
                    double delR = cfBufR_[cfRead];
                    cfIdx_ = cfRead;

                    cfLpL_ += cfLpAlpha_ * (delL - cfLpL_);
                    cfLpR_ += cfLpAlpha_ * (delR - cfLpR_);

                    double cfAmt = liveRealismAmt * 0.16;
                    double refMix = liveRealismAmt * 0.22;

                    L = L * (1.0 - cfAmt * 0.5) + cfLpR_ * cfAmt + earlyL * refMix;
                    R = R * (1.0 - cfAmt * 0.5) + cfLpL_ * cfAmt + earlyR * refMix;
                }

                // B. Carrozzeria Time Alignment (Haydovchi uchun sahna markazlashuvi)
                if (taDelaySamples > 0) {
                    taBufL_[taWriteIdx_] = L;
                    size_t taRead = (taWriteIdx_ + taMaxSamples_ - taDelaySamples) % taMaxSamples_;
                    L = taBufL_[taRead];
                    taWriteIdx_ = (taWriteIdx_ + 1) % taMaxSamples_;
                }

                interleaved[i * 2]     = L;
                interleaved[i * 2 + 1] = R;
            }
        }

    private:
        double sr_;
        size_t maxRefSamples_ = 0, refWriteIdx_ = 0;
        std::vector<double> refBufL_, refBufR_;
        std::array<size_t, 6> tapsL_{0}, tapsR_{0};

        size_t cfDelaySamples_ = 0, cfIdx_ = 0;
        std::vector<double> cfBufL_, cfBufR_;
        double cfLpAlpha_ = 0.2, cfLpL_ = 0.0, cfLpR_ = 0.0;

        size_t taMaxSamples_ = 0, taWriteIdx_ = 0;
        std::vector<double> taBufL_;
    };

} // namespace vibeforge
