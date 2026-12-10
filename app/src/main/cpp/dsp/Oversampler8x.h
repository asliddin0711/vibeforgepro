#pragma once
#include <soxr.h>
#include <vector>
#include <stdexcept>
#include <cstring>

namespace vibeforge {

    class Oversampler8x {
    public:
        Oversampler8x(double baseSampleRate, int factor = 8, int channels = 2)
                : baseRate_(baseSampleRate), factor_(factor), channels_(channels) {
            if (factor_ <= 1) return;

            double highRate = baseRate_ * factor_;
            soxr_error_t err;

            // 64-bit Double I/O konfiguratsiyasi
            soxr_io_spec_t ioSpec = soxr_io_spec(SOXR_FLOAT64_I, SOXR_FLOAT64_I);
            // 28-bit VHQ (Very High Quality) chiziqli fazali filtr
            soxr_quality_spec_t qSpec = soxr_quality_spec(SOXR_28_BITQ | SOXR_LINEAR_PHASE, 0);
            soxr_runtime_spec_t rSpec = soxr_runtime_spec(1);

            upsampler_ = soxr_create(baseRate_, highRate, channels_, &err, &ioSpec, &qSpec, &rSpec);
            if (err || !upsampler_) {
                throw std::runtime_error("Soxr upsampler yaratishda xatolik");
            }

            downsampler_ = soxr_create(highRate, baseRate_, channels_, &err, &ioSpec, &qSpec, &rSpec);
            if (err || !downsampler_) {
                soxr_delete(upsampler_);
                throw std::runtime_error("Soxr downsampler yaratishda xatolik");
            }
        }

        ~Oversampler8x() {
            if (upsampler_) soxr_delete(upsampler_);
            if (downsampler_) soxr_delete(downsampler_);
        }

        Oversampler8x(const Oversampler8x&) = delete;
        Oversampler8x& operator=(const Oversampler8x&) = delete;

        // 1x -> 8x ga ko'tarish
        size_t upsample(const double* input, size_t inFrames, double* output, size_t maxOutFrames) {
            if (factor_ <= 1) {
                std::memcpy(output, input, inFrames * channels_ * sizeof(double));
                return inFrames;
            }
            size_t odone = 0;
            soxr_process(upsampler_, input, inFrames, nullptr, output, maxOutFrames, &odone);
            return odone;
        }

        // 8x -> 1x ga tushirish
        size_t downsample(const double* input, size_t inFrames, double* output, size_t maxOutFrames) {
            if (factor_ <= 1) {
                std::memcpy(output, input, inFrames * channels_ * sizeof(double));
                return inFrames;
            }
            size_t odone = 0;
            soxr_process(downsampler_, input, inFrames, nullptr, output, maxOutFrames, &odone);
            return odone;
        }

        int getFactor() const noexcept { return factor_; }

    private:
        double baseRate_;
        int factor_;
        int channels_;
        soxr_t upsampler_ = nullptr;
        soxr_t downsampler_ = nullptr;
    };

} // namespace vibeforge
