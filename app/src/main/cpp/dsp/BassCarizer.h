#pragma once
#include <array>
#include <cmath>
#include <algorithm>

namespace vibeforge {

    struct Biquad64 {
        double b0 = 1, b1 = 0, b2 = 0, a1 = 0, a2 = 0;
        std::array<double, 2> z1{0.0, 0.0};
        std::array<double, 2> z2{0.0, 0.0};

        void setLowShelf(double sr, double freq, double gainDb, double q = 0.707) {
            double A = std::pow(10.0, gainDb / 40.0);
            double w0 = 2.0 * M_PI * freq / sr;
            double cosW = std::cos(w0), sinW = std::sin(w0);
            double alpha = sinW / (2.0 * q);
            double sqA = 2.0 * std::sqrt(A) * alpha;

            double a0 = (A + 1.0) + (A - 1.0) * cosW + sqA;
            b0 = (A * ((A + 1.0) - (A - 1.0) * cosW + sqA)) / a0;
            b1 = (2.0 * A * ((A - 1.0) - (A + 1.0) * cosW)) / a0;
            b2 = (A * ((A + 1.0) - (A - 1.0) * cosW - sqA)) / a0;
            a1 = (-2.0 * ((A - 1.0) + (A + 1.0) * cosW)) / a0;
            a2 = ((A + 1.0) + (A - 1.0) * cosW - sqA) / a0;
        }

        void setHighShelf(double sr, double freq, double gainDb, double q = 0.707) {
            double A = std::pow(10.0, gainDb / 40.0);
            double w0 = 2.0 * M_PI * freq / sr;
            double cosW = std::cos(w0), sinW = std::sin(w0);
            double alpha = sinW / (2.0 * q);
            double sqA = 2.0 * std::sqrt(A) * alpha;

            double a0 = (A + 1.0) - (A - 1.0) * cosW + sqA;
            b0 = (A * ((A + 1.0) + (A - 1.0) * cosW + sqA)) / a0;
            b1 = (-2.0 * A * ((A - 1.0) + (A + 1.0) * cosW)) / a0;
            b2 = (A * ((A + 1.0) + (A - 1.0) * cosW - sqA)) / a0;
            a1 = (2.0 * ((A - 1.0) - (A + 1.0) * cosW)) / a0;
            a2 = ((A + 1.0) - (A - 1.0) * cosW - sqA) / a0;
        }

        void setPeaking(double sr, double freq, double gainDb, double q) {
            double A = std::pow(10.0, gainDb / 40.0);
            double w0 = 2.0 * M_PI * freq / sr;
            double cosW = std::cos(w0), sinW = std::sin(w0);
            double alpha = sinW / (2.0 * q);

            double a0 = 1.0 + alpha / A;
            b0 = (1.0 + alpha * A) / a0;
            b1 = (-2.0 * cosW) / a0;
            b2 = (1.0 - alpha * A) / a0;
            a1 = (-2.0 * cosW) / a0;
            a2 = (1.0 - alpha / A) / a0;
        }

        inline double tick(double in, int ch) {
            double out = b0 * in + z1[ch];
            z1[ch] = b1 * in - a1 * out + z2[ch];
            z2[ch] = b2 * in - a2 * out;
            return out;
        }
    };

    class BassCarizerProcessor {
    public:
        explicit BassCarizerProcessor(double sampleRate) : sr_(sampleRate) {
            double w0 = 2.0 * M_PI * 90.0 / sr_;
            lpAlpha_ = w0 / (1.0 + w0);
        }

        void process(double* interleaved, size_t frames,
                bool bassOn, double bassAmt,
                bool carizerOn, double carizerAmt) {
            if (!bassOn && !carizerOn) return;

            if (bassOn) {
                subBassFilter_.setLowShelf(sr_, 65.0, bassAmt * 9.5, 0.75);
                punchFilter_.setPeaking(sr_, 110.0, bassAmt * 3.5, 1.2);
            }
            if (carizerOn) {
                carLow_.setLowShelf(sr_, 85.0, carizerAmt * 6.0, 0.7);
                carMidCut_.setPeaking(sr_, 420.0, -carizerAmt * 4.5, 1.0);
                carHigh_.setHighShelf(sr_, 7500.0, carizerAmt * 6.5, 0.75);
            }

            for (size_t i = 0; i < frames; ++i) {
                double L = interleaved[i * 2];
                double R = interleaved[i * 2 + 1];

                if (bassOn && bassAmt > 0.001) {
                    double mono = 0.5 * (L + R);
                    lpState_ += lpAlpha_ * (mono - lpState_);
                    if (prevLp_ <= 0.0 && lpState_ > 0.0) {
                        subFlip_ = -subFlip_;
                    }
                    prevLp_ = lpState_;
                    double subSynth = lpState_ * subFlip_ * (bassAmt * 0.28);

                    L = punchFilter_.tick(subBassFilter_.tick(L + subSynth, 0), 0);
                    R = punchFilter_.tick(subBassFilter_.tick(R + subSynth, 1), 1);
                }

                if (carizerOn && carizerAmt > 0.001) {
                    L = carHigh_.tick(carMidCut_.tick(carLow_.tick(L, 0), 0), 0);
                    R = carHigh_.tick(carMidCut_.tick(carLow_.tick(R, 1), 1), 1);

                    double mid = 0.5 * (L + R);
                    double side = 0.5 * (L - R) * (1.0 + carizerAmt * 0.45);
                    L = mid + side;
                    R = mid - side;
                }

                interleaved[i * 2] = L;
                interleaved[i * 2 + 1] = R;
            }
        }

    private:
        double sr_;
        Biquad64 subBassFilter_, punchFilter_;
        Biquad64 carLow_, carMidCut_, carHigh_;
        double lpAlpha_ = 0.01, lpState_ = 0.0, prevLp_ = 0.0, subFlip_ = 1.0;
    };

} // namespace vibeforge
