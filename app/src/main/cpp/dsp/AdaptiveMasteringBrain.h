#pragma once
#include <cmath>
#include <algorithm>
#include "BassCarizer.h"

namespace vibeforge {

    class AdaptiveMasteringBrain {
    public:
        explicit AdaptiveMasteringBrain(double sampleRate) : sr_(sampleRate) {
            double wLow  = 2.0 * M_PI * 130.0 / sr_;
            double wHigh = 2.0 * M_PI * 4800.0 / sr_;
            alphaLow_  = wLow / (1.0 + wLow);
            alphaHigh_ = 1.0 / (1.0 + wHigh);

            envAlpha_ = std::exp(-1.0 / (0.250 * sr_));
        }

        void process(double* interleaved, size_t frames, bool enabled) {
            if (!enabled || frames == 0) return;

            // Dinamik Fletcher-Munson + Janr/Sifat egri chizig'i
            eqLow_.setLowShelf(sr_, 75.0, lowGainDb_, 0.75);
            eqMud_.setPeaking(sr_, 250.0, mudCutDb_, 1.25);
            eqVocal_.setPeaking(sr_, 2100.0, vocalGainDb_, 0.95);
            eqAir_.setHighShelf(sr_, 8500.0, airGainDb_, 0.75);

            for (size_t i = 0; i < frames; ++i) {
                double L = interleaved[i * 2];
                double R = interleaved[i * 2 + 1];
                double mono = 0.5 * (L + R);

                // Spektr energiyasini o'lchash
                lpState_ += alphaLow_ * (mono - lpState_);
                double lowBand = lpState_;

                double hp = alphaHigh_ * (hpState_ + mono - prevMono_);
                prevMono_ = mono;
                hpState_ = hp;
                double highBand = hp;

                double midBand = mono - lowBand - highBand;

                eLow_  = envAlpha_ * eLow_  + (1.0 - envAlpha_) * (lowBand * lowBand);
                eMid_  = envAlpha_ * eMid_  + (1.0 - envAlpha_) * (midBand * midBand);
                eHigh_ = envAlpha_ * eHigh_ + (1.0 - envAlpha_) * (highBand * highBand);

                // 4 bosqichli studiya EQ qo'llash
                L = eqAir_.tick(eqVocal_.tick(eqMud_.tick(eqLow_.tick(L, 0), 0), 0), 0);
                R = eqAir_.tick(eqVocal_.tick(eqMud_.tick(eqLow_.tick(R, 1), 1), 1), 1);

                // Eski/xira MP3 bo'lsa: Harmonic Air Exciter (quloqni kesmaydigan yuqori tiniqlik)
                if (exciterMix_ > 0.001) {
                    double airL = hp * 0.5 + (L - mono) * 0.3;
                    double airR = hp * 0.5 + (R - mono) * 0.3;
                    L += std::tanh(airL * 2.5) * exciterMix_;
                    R += std::tanh(airR * 2.5) * exciterMix_;
                }

                interleaved[i * 2] = L;
                interleaved[i * 2 + 1] = R;
            }

            double rmsLow  = std::sqrt(eLow_ + 1e-12);
            double rmsMid  = std::sqrt(eMid_ + 1e-12);
            double rmsHigh = std::sqrt(eHigh_ + 1e-12);

            if (rmsMid > 0.004) {
                double rLow  = rmsLow / rmsMid;
                double rHigh = rmsHigh / rmsMid;

                double tLow = 0.0, tMud = -1.2, tVocal = 1.2, tAir = 1.0, tExciter = 0.0;

                if (rLow > 1.65) {
                    // Holat 1: Zamonaviy og'ir klub bassi -> Bassni pasaytirib vokalni ochish
                    tLow = std::clamp((1.65 - rLow) * 3.8, -5.0, 0.0);
                    tMud = -2.8;
                    tVocal = 2.6;
                } else if (rLow < 0.85) {
                    // Holat 2: Eski/quruq yozuv -> Yumshoq iliq bass qo'shish
                    tLow = std::clamp((0.85 - rLow) * 4.5, 0.0, 4.2);
                }

                if (rHigh < 0.25) {
                    // Holat 3: Xira / Past bitreytli MP3 -> Yo'qolgan 12-20kHz ni tiklash
                    tAir = std::clamp((0.25 - rHigh) * 16.0, 1.5, 5.2);
                    tExciter = 0.09;
                    tMud = -2.5;
                } else if (rHigh > 0.68) {
                    // Holat 4: Haddan tashqari chiyillovchi qo'shiq -> Baxmaldek yumshatish
                    tAir = std::clamp((0.68 - rHigh) * 5.5, -3.5, 0.0);
                }

                lowGainDb_   = 0.88 * lowGainDb_   + 0.12 * tLow;
                mudCutDb_    = 0.88 * mudCutDb_    + 0.12 * tMud;
                vocalGainDb_ = 0.88 * vocalGainDb_ + 0.12 * tVocal;
                airGainDb_   = 0.88 * airGainDb_   + 0.12 * tAir;
                exciterMix_  = 0.88 * exciterMix_  + 0.12 * tExciter;
            }
        }

    private:
        double sr_;
        double alphaLow_, alphaHigh_, envAlpha_;
        double lpState_ = 0.0, hpState_ = 0.0, prevMono_ = 0.0;
        double eLow_ = 0.01, eMid_ = 0.01, eHigh_ = 0.002;

        double lowGainDb_ = 0.0, mudCutDb_ = -1.0, vocalGainDb_ = 1.0, airGainDb_ = 1.0;
        double exciterMix_ = 0.0;

        Biquad64 eqLow_, eqMud_, eqVocal_, eqAir_;
    };

} // namespace vibeforge
