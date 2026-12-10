#pragma once
#include <cmath>
#include <algorithm>
#include "BassCarizer.h"

namespace vibeforge {

    class VocalInstrumentEngine {
    public:
        explicit VocalInstrumentEngine(double sampleRate) : sr_(sampleRate) {
            vocalPresence_.setPeaking(sr_, 2400.0, 2.0, 1.05);
            vocalBody_.setPeaking(sr_, 300.0, 0.8, 0.90);
            midDetail_.setPeaking(sr_, 1250.0, 1.8, 1.15);
            instSparkle_.setHighShelf(sr_, 6800.0, 2.2, 0.75);
            instPluck_.setPeaking(sr_, 3600.0, 1.8, 1.25);

            // Vokal "S/Sh" chiyillashini yumshatuvchi Soft De-Esser (5.8 kHz)
            double wDeEss = 2.0 * M_PI * 5800.0 / sr_;
            deEssAlpha_ = 1.0 / (1.0 + wDeEss);

            // Cholg'ular mikro-tranzient aniqligi
            fastEnvAlpha_ = std::exp(-1.0 / (0.0012 * sr_));
            slowEnvAlpha_ = std::exp(-1.0 / (0.0220 * sr_));
        }

        void process(double* interleaved, size_t frames,
                double vocalFocusAmt, double deEsserAmt,
                double midPresenceAmt, double instClarityAmt,
                double stereoWidthAmt, double tubeWarmthAmt) {
            if (frames == 0) return;

            vocalPresence_.setPeaking(sr_, 2400.0, vocalFocusAmt * 3.8, 1.05);
            midDetail_.setPeaking(sr_, 1250.0, midPresenceAmt * 3.4, 1.15);
            instSparkle_.setHighShelf(sr_, 6800.0, instClarityAmt * 3.6, 0.75);
            instPluck_.setPeaking(sr_, 3600.0, instClarityAmt * 2.8, 1.25);

            // Stereo kenglik koeffitsienti: 0.50 -> 1.0x (tabiiy), 1.0 -> 1.65x (juda keng stereo)
            double widthMultiplier = 0.65 + (stereoWidthAmt * 1.0);

            for (size_t i = 0; i < frames; ++i) {
                double L = interleaved[i * 2];
                double R = interleaved[i * 2 + 1];

                // 1. Mid (Vokal + Asos) va Side (Stereo Cholg'ular) ga ajratish
                double mid  = 0.5 * (L + R);
                double side = 0.5 * (L - R);

                // 2. Mid (O'rta chastota aniqligi - cholg'u va vokal tanasi)
                if (midPresenceAmt > 0.001) {
                    mid = midDetail_.tick(mid, 0);
                }

                // 3. Vokalni (Mid) yutilishsiz va pichirlashsiz jonlantirish
                if (vocalFocusAmt > 0.001) {
                    double v = vocalBody_.tick(mid, 0);
                    v = vocalPresence_.tick(v, 0);

                    // Soft De-Esser: faqat keskin "S/Sh" tovushlarini yumshatish (sokin joylarga tegmaydi!)
                    double sibilance = deEssAlpha_ * (prevSibOut_ + v - prevSibIn_);
                    prevSibIn_ = v;
                    prevSibOut_ = sibilance;

                    double sibAbs = std::abs(sibilance);
                    if (sibAbs > 0.075 && deEsserAmt > 0.001) {
                        double excess = sibAbs - 0.075;
                        double reduction = std::min(excess * (0.72 * deEsserAmt), sibAbs * 0.65);
                        v -= (sibilance >= 0.0 ? reduction : -reduction);
                    }

                    // Class-A Lampa iliqligi (mayin va tabiiy tembr)
                    if (tubeWarmthAmt > 0.001) {
                        double drive = 1.0 + tubeWarmthAmt * 0.45;
                        v = std::tanh(v * drive) / std::tanh(drive);
                    }

                    mid = mid * (1.0 - vocalFocusAmt * 0.65) + v * (vocalFocusAmt * 0.65);
                }

                // 4. Cholg'u asboblarini (Side) ajratish va Stereo Kenglikni boshqarish
                if (instClarityAmt > 0.001) {
                    double s = instPluck_.tick(side, 1);
                    s = instSparkle_.tick(s, 1);

                    double absS = std::abs(s);
                    fastEnv_ = fastEnvAlpha_ * fastEnv_ + (1.0 - fastEnvAlpha_) * absS;
                    slowEnv_ = slowEnvAlpha_ * slowEnv_ + (1.0 - slowEnvAlpha_) * absS;
                    double microAttack = std::max(0.0, fastEnv_ - slowEnv_);
                    s *= (1.0 + std::min(microAttack * instClarityAmt * 2.5, 0.55));
                    side = s;
                }

                side *= widthMultiplier;

                interleaved[i * 2]     = mid + side;
                interleaved[i * 2 + 1] = mid - side;
            }
        }

    private:
        double sr_;
        Biquad64 vocalPresence_, vocalBody_, midDetail_, instSparkle_, instPluck_;
        double deEssAlpha_ = 0.5, prevSibIn_ = 0.0, prevSibOut_ = 0.0;
        double fastEnvAlpha_ = 0.9, slowEnvAlpha_ = 0.99;
        double fastEnv_ = 0.0, slowEnv_ = 0.0;
    };

} // namespace vibeforge
