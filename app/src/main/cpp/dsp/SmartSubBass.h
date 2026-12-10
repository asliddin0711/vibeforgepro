#pragma once
#include <cmath>
#include <algorithm>
#include "BassCarizer.h"

namespace vibeforge {

    class SmartSubBassX {
    public:
        explicit SmartSubBassX(double sampleRate) : sr_(sampleRate) {
            // 1. 34 Hz Subsonic High-Pass (karnayni g'irillatuvchi zararli chastotani kesish)
            double wSubsonic = 2.0 * M_PI * 34.0 / sr_;
            hpAlpha_ = 1.0 / (1.0 + wSubsonic);

            // 2. 85 Hz Sub-Bass ajratuvchi Low-Pass
            double wLp = 2.0 * M_PI * 85.0 / sr_;
            lpAlpha_ = wLp / (1.0 + wLp);

            // 3. Dinamik bass nazorati oynasi (150 ms)
            envAlpha_ = std::exp(-1.0 / (0.150 * sr_));
        }

        void process(double* interleaved, size_t frames, bool enabled, double amount) {
            if (!enabled || amount <= 0.001 || frames == 0) return;

            // 54 Hz "ko'krakka uradigan" zich avto-bass + 95 Hz zarba
            punchLow_.setPeaking(sr_, 54.0, amount * 6.5, 1.35);
            upperPunch_.setPeaking(sr_, 95.0, amount * 3.2, 1.40);

            for (size_t i = 0; i < frames; ++i) {
                double L = interleaved[i * 2];
                double R = interleaved[i * 2 + 1];

                // 1. Subsonic himoya (<34 Hz kesish - 0% karnay g'irillashi)
                double cleanL = hpAlpha_ * (hpPrevOutL_ + L - hpPrevInL_);
                hpPrevInL_ = L; hpPrevOutL_ = cleanL;

                double cleanR = hpAlpha_ * (hpPrevOutR_ + R - hpPrevInR_);
                hpPrevInR_ = R; hpPrevOutR_ = cleanR;

                double mono = 0.5 * (cleanL + cleanR);

                // 2. 85 Hz pastki to'lqinni ajratish va qo'shiqdagi bass kuchini o'lchash
                lpState_ += lpAlpha_ * (mono - lpState_);
                bassEnv_ = envAlpha_ * bassEnv_ + (1.0 - envAlpha_) * (lpState_ * lpState_);
                double currentBassRms = std::sqrt(bassEnv_ + 1e-12);

                // Qo'shiqqa moslashish: agar bass allaqachon juda kuchli bo'lsa, qo'shimcha yukni yumshatish
                double adaptiveScale = std::clamp(0.32 / (currentBassRms + 0.12), 0.35, 1.35);

                // 3. MaxxBass Psychoacoustic Harmonics (kichik dinamikda ham sabvufer effekti)
                // Asosiy bass to'lqiniga 2- va 3-musiqiy garmonikalar qo'shish
                double harmonic2 = (lpState_ * lpState_) * (lpState_ >= 0.0 ? 1.0 : -1.0);
                double harmonic3 = std::tanh(lpState_ * 3.0) - lpState_;
                double psychoBass = (harmonic2 * 0.45 + harmonic3 * 0.55) * (amount * 0.55 * adaptiveScale);

                double outL = punchLow_.tick(cleanL, 0) + psychoBass;
                double outR = punchLow_.tick(cleanR, 1) + psychoBass;

                outL = upperPunch_.tick(outL, 0);
                outR = upperPunch_.tick(outR, 1);

                interleaved[i * 2] = outL;
                interleaved[i * 2 + 1] = outR;
            }
        }

    private:
        double sr_;
        double hpAlpha_, lpAlpha_, envAlpha_;
        double hpPrevInL_ = 0.0, hpPrevOutL_ = 0.0;
        double hpPrevInR_ = 0.0, hpPrevOutR_ = 0.0;
        double lpState_ = 0.0, bassEnv_ = 0.01;

        Biquad64 punchLow_, upperPunch_;
    };

} // namespace vibeforge
