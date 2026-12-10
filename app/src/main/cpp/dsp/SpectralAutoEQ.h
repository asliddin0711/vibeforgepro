#pragma once
#include <array>
#include <cmath>
#include <algorithm>
#include "BassCarizer.h"

namespace vibeforge {

    class SpectralAutoEQ {
    public:
        explicit SpectralAutoEQ(double sampleRate) : sr_(sampleRate) {
            // Chastota diapazonlarini ajratuvchi tezkor filtr koeffitsientlari
            // Low: < 140 Hz | High: > 4500 Hz | Mid: 140 Hz .. 4500 Hz
            double wLow  = 2.0 * M_PI * 140.0 / sr_;
            double wHigh = 2.0 * M_PI * 4500.0 / sr_;
            alphaLow_  = wLow / (1.0 + wLow);
            alphaHigh_ = 1.0 / (1.0 + wHigh);

            // Energiya o'lchash oynasi (~250 ms)
            envAlpha_ = std::exp(-1.0 / (0.250 * sr_));
        }

        void process(double* interleaved, size_t frames, bool enabled) {
            if (!enabled || frames == 0) return;

            // Har bir blok uchun dinamik EQ egri chizig'ini yangilash
            eqLow_.setLowShelf(sr_, 85.0, currentLowGainDb_, 0.75);
            eqMid_.setPeaking(sr_, 1850.0, currentMidGainDb_, 0.90);
            eqHigh_.setHighShelf(sr_, 7200.0, currentHighGainDb_, 0.75);

            for (size_t i = 0; i < frames; ++i) {
                double L = interleaved[i * 2];
                double R = interleaved[i * 2 + 1];
                double mono = 0.5 * (L + R);

                // 1. Qo'shiqning real-vaqt chastota grafigini (Low / Mid / High) o'qish
                lpState_ += alphaLow_ * (mono - lpState_);
                double lowBand = lpState_;

                double hp = alphaHigh_ * (hpState_ + mono - prevMono_);
                prevMono_ = mono;
                hpState_ = hp;
                double highBand = hp;

                double midBand = mono - lowBand - highBand;

                energyLow_  = envAlpha_ * energyLow_  + (1.0 - envAlpha_) * (lowBand * lowBand);
                energyMid_  = envAlpha_ * energyMid_  + (1.0 - envAlpha_) * (midBand * midBand);
                energyHigh_ = envAlpha_ * energyHigh_ + (1.0 - envAlpha_) * (highBand * highBand);

                // 2. Hisoblangan dinamik EQ ni qo'llash
                L = eqHigh_.tick(eqMid_.tick(eqLow_.tick(L, 0), 0), 0);
                R = eqHigh_.tick(eqMid_.tick(eqLow_.tick(R, 1), 1), 1);

                interleaved[i * 2] = L;
                interleaved[i * 2 + 1] = R;
            }

            // 3. Keyingi blok uchun chastota muvozanatini tahlil qilish (Target Studio Curve)
            double rmsLow  = std::sqrt(energyLow_ + 1e-12);
            double rmsMid  = std::sqrt(energyMid_ + 1e-12);
            double rmsHigh = std::sqrt(energyHigh_ + 1e-12);

            if (rmsMid > 0.004) {
                double ratioLowToMid  = rmsLow / rmsMid;
                double ratioHighToMid = rmsHigh / rmsMid;

                // Agar qo'shiqda bass haddan tashqari ko'p bo'lsa (>1.65) -> biroz pasaytirish (bo'g'ilmaslik uchun)
                // Agar qo'shiq "quruq" va bassi kam bo'lsa (<0.85) -> yumshoq ko'tarish
                double targetLowDb = 0.0;
                if (ratioLowToMid > 1.65) {
                    targetLowDb = std::clamp((1.65 - ratioLowToMid) * 3.5, -4.5, 0.0);
                } else if (ratioLowToMid < 0.85) {
                    targetLowDb = std::clamp((0.85 - ratioLowToMid) * 4.5, 0.0, 3.8);
                }

                // Agar vokal/mid orqaga tushib qolgan bo'lsa -> oldinga chiqarish
                double targetMidDb = (ratioLowToMid > 1.5 || ratioHighToMid > 0.75) ? 2.2 : 0.8;

                // Agar eski/xira MP3 bo'lib yuqori chastota kam bo'lsa (<0.28) -> tiniqlashtirish
                double targetHighDb = 0.0;
                if (ratioHighToMid < 0.28) {
                    targetHighDb = std::clamp((0.28 - ratioHighToMid) * 14.0, 0.0, 4.5);
                } else if (ratioHighToMid > 0.65) {
                    targetHighDb = std::clamp((0.65 - ratioHighToMid) * 5.0, -3.0, 0.0);
                }

                // Silliq o'tish (sakrashlarsiz)
                currentLowGainDb_  = 0.85 * currentLowGainDb_  + 0.15 * targetLowDb;
                currentMidGainDb_  = 0.85 * currentMidGainDb_  + 0.15 * targetMidDb;
                currentHighGainDb_ = 0.85 * currentHighGainDb_ + 0.15 * targetHighDb;
            }
        }

    private:
        double sr_;
        double alphaLow_, alphaHigh_, envAlpha_;
        double lpState_ = 0.0, hpState_ = 0.0, prevMono_ = 0.0;
        double energyLow_ = 0.01, energyMid_ = 0.01, energyHigh_ = 0.002;

        double currentLowGainDb_ = 0.0;
        double currentMidGainDb_ = 0.0;
        double currentHighGainDb_ = 0.0;

        Biquad64 eqLow_, eqMid_, eqHigh_;
    };

} // namespace vibeforge
