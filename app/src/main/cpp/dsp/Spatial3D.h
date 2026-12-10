#pragma once
#include <array>
#include <vector>
#include <cmath>
#include <algorithm>

namespace vibeforge {

    class Spatial3DProcessor {
    public:
        explicit Spatial3DProcessor(double sampleRate) : sr_(sampleRate) {
            haasDelaySamples_ = static_cast<size_t>(0.014 * sr_);
            haasBuffer_.assign(haasDelaySamples_ + 4, 0.0);

            const std::array<double, 4> combTimes{0.0297, 0.0371, 0.0411, 0.0437};
            for (int c = 0; c < 4; ++c) {
                size_t len = static_cast<size_t>(combTimes[c] * sr_);
                combL_[c].assign(len, 0.0);
                combR_[c].assign(len + 23, 0.0);
            }

            // Studiya Ping-Pong Exo buferi (285 ms chap, 420 ms o'ng)
            echoDelayL_ = static_cast<size_t>(0.285 * sr_);
            echoDelayR_ = static_cast<size_t>(0.420 * sr_);
            echoBufL_.assign(echoDelayL_ + 8, 0.0);
            echoBufR_.assign(echoDelayR_ + 8, 0.0);

            double wDamp = 2.0 * M_PI * 3200.0 / sr_;
            echoDampAlpha_ = wDamp / (1.0 + wDamp);

            // 8D Binaural ITD (Quloqlararo 0.72 ms aniq vaqt kechikishi buferi)
            itdMaxSamples_ = static_cast<size_t>(0.0012 * sr_) + 8;
            itdBufL_.assign(itdMaxSamples_, 0.0);
            itdBufR_.assign(itdMaxSamples_, 0.0);

            // 8D Bass Anchor (105 Hz dan pastki sub-bass markazda qoladi, ustki ovozlar atrofingizda aylanadi)
            double wBassAnchor = 2.0 * M_PI * 105.0 / sr_;
            bassAnchorAlpha_ = wBassAnchor / (1.0 + wBassAnchor);

            // 8D Head-Shadow filtri (orqa fazada aniq 3D chuqurlik hissi)
            double wShadow = 2.0 * M_PI * 4200.0 / sr_;
            shadowAlpha_ = wShadow / (1.0 + wShadow);
        }

        void process(double* interleaved, size_t frames,
                bool stageOn, double stageAmt,
                bool concertOn, double concertAmt,
                bool echoOn, double echoAmt,
                bool audio8dOn, double speed8d, double depth8d) {
            if (!stageOn && !concertOn && !echoOn && !audio8dOn) return;

            double baseFreq = 0.08 + (speed8d * 0.28);
            double inc1 = (2.0 * M_PI * baseFreq) / sr_;
            double inc2 = (2.0 * M_PI * (baseFreq * 0.31)) / sr_;

            // Chuqurlik (depth8d) qancha baland bo'lsa, ITD va aylanish radiusi shuncha aniq seziladi!
            const double activeDepth = std::clamp(depth8d, 0.25, 1.0);
            const double maxItdSamples = (0.00045 + activeDepth * 0.00030) * sr_; // 0.45 .. 0.75 ms

            for (size_t i = 0; i < frames; ++i) {
                double L = interleaved[i * 2];
                double R = interleaved[i * 2 + 1];

                // 1. 3D Sahna (Mid/Side + Haas)
                if (stageOn && stageAmt > 0.001) {
                    haasBuffer_[haasIdx_] = R;
                    size_t readIdx = (haasIdx_ + 1) % haasBuffer_.size();
                    double delayedR = haasBuffer_[readIdx];
                    haasIdx_ = readIdx;

                    double R_haas = R * (1.0 - 0.32 * stageAmt) + delayedR * (0.32 * stageAmt);
                    double mid = 0.5 * (L + R_haas);
                    double side = 0.5 * (L - R_haas) * (1.0 + stageAmt * 0.55);
                    L = mid + side;
                    R = mid - side;
                }

                // 2. Studiya Ping-Pong Exo
                if (echoOn && echoAmt > 0.001) {
                    double delayedL = echoBufL_[echoIdxL_];
                    double delayedR = echoBufR_[echoIdxR_];

                    echoLpL_ += echoDampAlpha_ * (delayedL - echoLpL_);
                    echoLpR_ += echoDampAlpha_ * (delayedR - echoLpR_);

                    double feedback = 0.24 + (echoAmt * 0.22);
                    double inMono = 0.5 * (L + R);

                    echoBufL_[echoIdxL_] = inMono + echoLpR_ * feedback;
                    echoBufR_[echoIdxR_] = inMono * 0.72 + echoLpL_ * feedback;

                    echoIdxL_ = (echoIdxL_ + 1) % echoBufL_.size();
                    echoIdxR_ = (echoIdxR_ + 1) % echoBufR_.size();

                    double wetMix = echoAmt * 0.30;
                    L += echoLpL_ * wetMix;
                    R += echoLpR_ * wetMix;
                }

                // 3. Konsert Zali (Concert Hall Reverb)
                if (concertOn && concertAmt > 0.001) {
                    double inMono = 0.5 * (L + R);
                    double revL = 0.0, revR = 0.0;
                    double feedback = 0.76 + (concertAmt * 0.12);

                    for (int c = 0; c < 4; ++c) {
                        double outL = combL_[c][combIdxL_[c]];
                        combL_[c][combIdxL_[c]] = inMono + outL * feedback;
                        combIdxL_[c] = (combIdxL_[c] + 1) % combL_[c].size();
                        revL += outL;

                        double outR = combR_[c][combIdxR_[c]];
                        combR_[c][combIdxR_[c]] = inMono + outR * feedback;
                        combIdxR_[c] = (combIdxR_[c] + 1) % combR_[c].size();
                        revR += outR;
                    }
                    double wet = concertAmt * 0.16;
                    L = L * (1.0 - wet * 0.4) + revL * wet;
                    R = R * (1.0 - wet * 0.4) + revR * wet;
                }

                // 4. Alohida Yuqori Aniqlikdagi Binaural 360° 8D Audio
                if (audio8dOn) {
                    bassAnchorL_ += bassAnchorAlpha_ * (L - bassAnchorL_);
                    bassAnchorR_ += bassAnchorAlpha_ * (R - bassAnchorR_);
                    double subL = bassAnchorL_;
                    double subR = bassAnchorR_;

                    double airL = L - subL;
                    double airR = R - subR;

                    double rawWave = std::sin(lfoPhase1_) + 0.12 * std::sin(lfoPhase2_);
                    double pan = std::clamp(rawWave / 1.12, -1.0, 1.0);
                    double frontBack = std::cos(lfoPhase1_);

                    lfoPhase1_ += inc1;
                    lfoPhase2_ += inc2;
                    if (lfoPhase1_ > 2.0 * M_PI) lfoPhase1_ -= 2.0 * M_PI;
                    if (lfoPhase2_ > 2.0 * M_PI) lfoPhase2_ -= 2.0 * M_PI;

                    itdBufL_[itdWriteIdx_] = airL;
                    itdBufR_[itdWriteIdx_] = airR;

                    double delaySamplesL = (pan > 0.0) ? (pan * maxItdSamples) : 0.0;
                    double delaySamplesR = (pan < 0.0) ? (-pan * maxItdSamples) : 0.0;

                    double delAirL = readFractionalDelay(itdBufL_, itdWriteIdx_, delaySamplesL);
                    double delAirR = readFractionalDelay(itdBufR_, itdWriteIdx_, delaySamplesR);
                    itdWriteIdx_ = (itdWriteIdx_ + 1) % itdMaxSamples_;

                    // Bosh soyasi (Head-Shadow) — orqadan o'tayotganini juda aniq his qilish uchun
                    shadowLpL_ += shadowAlpha_ * (delAirL - shadowLpL_);
                    shadowLpR_ += shadowAlpha_ * (delAirR - shadowLpR_);
                    double rearBlend = (1.0 - frontBack) * (0.28 * activeDepth);
                    double shapedL = delAirL * (1.0 - rearBlend) + shadowLpL_ * rearBlend;
                    double shapedR = delAirR * (1.0 - rearBlend) + shadowLpR_ * rearBlend;

                    // To'liq radiusli Constant-Power 360° aylanish (o'rtada pasayish va uzilish yo'q!)
                    double swing = 0.30 + (0.18 * activeDepth); // activeDepth=1.0 da [0.02 .. 0.98] to'liq aylanish!
                    double normPos = 0.5 + swing * pan;
                    double angle = normPos * (M_PI * 0.5);
                    double gainL = std::cos(angle);
                    double gainR = std::sin(angle);

                    double airMono = 0.5 * (shapedL + shapedR);
                    double orbitedL = (shapedL * 0.25 + airMono * 0.75) * gainL * 1.4142;
                    double orbitedR = (shapedR * 0.25 + airMono * 0.75) * gainR * 1.4142;

                    L = subL + orbitedL;
                    R = subR + orbitedR;
                }

                interleaved[i * 2] = L;
                interleaved[i * 2 + 1] = R;
            }
        }

    private:
        inline double readFractionalDelay(const std::vector<double>& buf, size_t writeIdx, double delaySamples) const {
            size_t len = buf.size();
            size_t dInt = static_cast<size_t>(delaySamples);
            double frac = delaySamples - static_cast<double>(dInt);

            size_t idx0 = (writeIdx + len - dInt) % len;
            size_t idx1 = (writeIdx + len - dInt - 1) % len;
            return buf[idx0] * (1.0 - frac) + buf[idx1] * frac;
        }

        double sr_;
        size_t haasDelaySamples_ = 0, haasIdx_ = 0;
        std::vector<double> haasBuffer_;

        std::array<std::vector<double>, 4> combL_, combR_;
        std::array<size_t, 4> combIdxL_{0, 0, 0, 0};
        std::array<size_t, 4> combIdxR_{0, 0, 0, 0};

        size_t echoDelayL_ = 0, echoDelayR_ = 0, echoIdxL_ = 0, echoIdxR_ = 0;
        std::vector<double> echoBufL_, echoBufR_;
        double echoDampAlpha_ = 0.2, echoLpL_ = 0.0, echoLpR_ = 0.0;

        size_t itdMaxSamples_ = 0, itdWriteIdx_ = 0;
        std::vector<double> itdBufL_, itdBufR_;
        double bassAnchorAlpha_ = 0.02, bassAnchorL_ = 0.0, bassAnchorR_ = 0.0;
        double shadowAlpha_ = 0.3, shadowLpL_ = 0.0, shadowLpR_ = 0.0;

        double lfoPhase1_ = 0.0, lfoPhase2_ = 0.0;
    };

} // namespace vibeforge
