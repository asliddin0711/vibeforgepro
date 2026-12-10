#pragma once
#include <vector>
#include <cmath>
#include <algorithm>

namespace vibeforge {

    class ChannelBalancer {
    public:
        explicit ChannelBalancer(double sampleRate) : sr_(sampleRate) {
            envAlpha_ = std::exp(-1.0 / (0.300 * sr_));
            // Mono -> Stereo uchun 11ms mikro-fazaviy bufer
            delaySamples_ = static_cast<size_t>(0.011 * sr_);
            stereoDelayBuf_.assign(delaySamples_ + 4, 0.0);
        }

        void process(double* interleaved, size_t frames) {
            if (!interleaved || frames == 0) return;

            for (size_t i = 0; i < frames; ++i) {
                double L = interleaved[i * 2];
                double R = interleaved[i * 2 + 1];

                // 1. Kanallar energiyasini o'lchash
                energyL_ = envAlpha_ * energyL_ + (1.0 - envAlpha_) * (L * L);
                energyR_ = envAlpha_ * energyR_ + (1.0 - envAlpha_) * (R * R);

                double rmsL = std::sqrt(energyL_ + 1e-12);
                double rmsR = std::sqrt(energyR_ + 1e-12);

                // 2. Bir kanali o'lik yoki juda past bo'lsa tiklash
                if (rmsL > 0.002 && rmsR < rmsL * 0.15) {
                    R = L; // Faqat chap kanal ishlasa o'ngga nusxalash
                } else if (rmsR > 0.002 && rmsL < rmsR * 0.15) {
                    L = R; // Faqat o'ng kanal ishlasa chapga nusxalash
                } else if (rmsL > 0.003 && rmsR > 0.003) {
                    // Ikkala kanal bor, lekin biri pastroq -> silliq balanslash
                    double targetGainR = std::clamp(rmsL / rmsR, 0.65, 1.55);
                    smoothGainR_ = 0.999 * smoothGainR_ + 0.001 * targetGainR;
                    R *= smoothGainR_;
                }

                // 3. Sof Mono (L == R) ekanligini tekshirish
                double diff = std::abs(L - R);
                diffEnv_ = envAlpha_ * diffEnv_ + (1.0 - envAlpha_) * diff;
                double avgRms = 0.5 * (rmsL + rmsR);

                if (avgRms > 0.003 && diffEnv_ < avgRms * 0.04) {
                    // Sof Mono aniqlandi -> Keng va tabiiy 3D Stereo ga aylantirish
                    double mono = 0.5 * (L + R);
                    stereoDelayBuf_[delayIdx_] = mono;
                    size_t readIdx = (delayIdx_ + 1) % stereoDelayBuf_.size();
                    double delayed = stereoDelayBuf_[readIdx];
                    delayIdx_ = readIdx;

                    double side = (mono - delayed) * 0.45;
                    L = mono + side;
                    R = mono - side;
                }

                interleaved[i * 2] = L;
                interleaved[i * 2 + 1] = R;
            }
        }

    private:
        double sr_;
        double envAlpha_;
        double energyL_ = 0.01, energyR_ = 0.01;
        double smoothGainR_ = 1.0;
        double diffEnv_ = 0.01;

        size_t delaySamples_ = 0;
        size_t delayIdx_ = 0;
        std::vector<double> stereoDelayBuf_;
    };

} // namespace vibeforge
