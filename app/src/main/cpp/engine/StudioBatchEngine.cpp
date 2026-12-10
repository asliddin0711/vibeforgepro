#include "StudioBatchEngine.h"
#include <android/log.h>
#include <unistd.h>
#include <cmath>
#include <algorithm>

#if defined(__aarch64__)
#include <arm_neon.h>
#endif

#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "VibeForgeEngine", __VA_ARGS__)

namespace vibeforge {

    PcmSessionProcessor::PcmSessionProcessor(
            int sampleRate, int outputFd, const RenderConfig& config, LiveAudioParams* liveRef
    ) : baseRate_(sampleRate), factor_(outputFd >= 0 ? 4 : 2), outputFd_(outputFd),
        config_(config), liveRef_(liveRef) {
        double baseRateD = static_cast<double>(baseRate_);
        double highRate  = baseRateD * factor_;

        channelBalancer_ = std::make_unique<ChannelBalancer>(baseRateD);
        masteringBrain_  = std::make_unique<AdaptiveMasteringBrain>(baseRateD);
        vocalInstEngine_ = std::make_unique<VocalInstrumentEngine>(baseRateD);
        graphicEq_       = std::make_unique<GraphicEq10Processor>(baseRateD);
        spatial3d_       = std::make_unique<Spatial3DProcessor>(baseRateD);

        enhancer_        = std::make_unique<LiveEnhancer>(highRate);
        smartSubBass_    = std::make_unique<SmartSubBassX>(highRate);
        bassCarizer_     = std::make_unique<BassCarizerProcessor>(highRate);
        limiter_         = std::make_unique<MasterLimiterDither>(highRate);

#ifdef HAS_LAME_MP3
        if (outputFd_ >= 0) {
            lame_ = lame_init();
            if (lame_) {
                lame_set_in_samplerate(lame_, baseRate_);
                lame_set_out_samplerate(lame_, 44100);
                lame_set_num_channels(lame_, 2);
                lame_set_mode(lame_, STEREO);
                lame_set_VBR(lame_, vbr_off);

                int safeBitrate = (config_.targetBitrate == 128 || config_.targetBitrate == 192 ||
                        config_.targetBitrate == 256 || config_.targetBitrate == 320)
                        ? config_.targetBitrate : 320;
                lame_set_brate(lame_, safeBitrate);
                lame_set_quality(lame_, 2);
                lame_set_strict_ISO(lame_, 1);
                lame_set_bWriteVbrTag(lame_, 1);
                id3tag_init(lame_);
                id3tag_v2_only(lame_);

                if (lame_init_params(lame_) < 0) {
                    lame_close(lame_);
                    lame_ = nullptr;
                } else {
                    mp3Buffer_.resize(262144);
                }
            }
        }
#endif
    }

    PcmSessionProcessor::~PcmSessionProcessor() {
#ifdef HAS_LAME_MP3
        if (lame_) {
            lame_close(lame_);
            lame_ = nullptr;
        }
#endif
    }

    void PcmSessionProcessor::processInterleavedBlock(int16_t* pcmSamples, size_t frameCount) {
        if (!pcmSamples || frameCount == 0) return;

        RenderConfig active = config_;
        if (liveRef_ != nullptr) {
            if (liveRef_->bypassOriginal.load()) return;

            active.autoMasteringEnabled   = liveRef_->autoMasteringEnabled.load();
            active.vocalInstEnabled       = liveRef_->vocalInstEnabled.load();
            active.graphicEqEnabled       = liveRef_->graphicEqEnabled.load();
            active.transientAnalogEnabled = liveRef_->transientAnalogEnabled.load();
            active.bassEnabled            = liveRef_->bassEnabled.load();
            active.superBassXEnabled      = liveRef_->superBassXEnabled.load();
            active.carizerEnabled         = liveRef_->carizerEnabled.load();
            active.stage3dEnabled         = liveRef_->stage3dEnabled.load();
            active.concertEnabled         = liveRef_->concertEnabled.load();
            active.echoEnabled            = liveRef_->echoEnabled.load();
            active.audio8dEnabled         = liveRef_->audio8dEnabled.load();
            active.lufsNormEnabled        = liveRef_->lufsNormEnabled.load();

            active.vocalFocusAmount       = liveRef_->vocalFocusAmount.load();
            active.deEsserAmount          = liveRef_->deEsserAmount.load();
            active.midPresenceAmount      = liveRef_->midPresenceAmount.load();
            active.instClarityAmount      = liveRef_->instClarityAmount.load();
            active.stereoWidthAmount      = liveRef_->stereoWidthAmount.load();
            active.tubeWarmthAmount       = liveRef_->tubeWarmthAmount.load();
            active.transientAnalogAmount  = liveRef_->transientAnalogAmount.load();
            active.bassAmount             = liveRef_->bassAmount.load();
            active.punchBassAmount        = liveRef_->punchBassAmount.load();
            active.superBassXAmount       = liveRef_->superBassXAmount.load();
            active.carizerAmount          = liveRef_->carizerAmount.load();
            active.stage3dAmount          = liveRef_->stage3dAmount.load();
            active.concertAmount          = liveRef_->concertAmount.load();
            active.echoAmount             = liveRef_->echoAmount.load();
            active.audio8dSpeed           = liveRef_->audio8dSpeed.load();
            active.audio8dDepth           = liveRef_->audio8dDepth.load();

            for (int b = 0; b < 10; ++b) {
                active.eqBandsDb[b] = liveRef_->eqBandsDb[b].load();
            }
        }

        const size_t totalSamples1x = frameCount * 2;
        const size_t framesHigh = frameCount * factor_;
        const size_t totalSamplesHigh = framesHigh * 2;

        if (buf1x_.capacity() < totalSamples1x) buf1x_.resize(totalSamples1x);
        if (buf8x_.capacity() < totalSamplesHigh) buf8x_.resize(totalSamplesHigh);

        double* __restrict p1x = buf1x_.data();
        double* __restrict pHigh = buf8x_.data();

        constexpr double inv32768 = 1.0 / 32768.0;
        size_t i = 0;
#if defined(__aarch64__)
        const float32x4_t vInv = vdupq_n_f32(static_cast<float>(inv32768));
        for (; i + 4 <= totalSamples1x; i += 4) {
            int16x4_t s16 = vld1_s16(pcmSamples + i);
            float32x4_t f32 = vmulq_f32(vcvtq_f32_s32(vmovl_s16(s16)), vInv);
            vst1q_f64(p1x + i, vcvt_f64_f32(vget_low_f32(f32)));
            vst1q_f64(p1x + i + 2, vcvt_f64_f32(vget_high_f32(f32)));
        }
#endif
        for (; i < totalSamples1x; ++i) {
            p1x[i] = static_cast<double>(pcmSamples[i]) * inv32768;
        }

        // 15ms Anti-Click Ramp + 0.86x To'liq Jonli Energiya (1-davr oltin quvvati!)
        const size_t rampTotal = static_cast<size_t>(0.015 * baseRate_);
        for (size_t f = 0; f < frameCount; ++f) {
            double ramp = (rampCursor_ < rampTotal)
                    ? (static_cast<double>(rampCursor_++) / static_cast<double>(rampTotal)) : 1.0;
            double g = 0.86 * ramp;
            p1x[f * 2]     *= g;
            p1x[f * 2 + 1] *= g;
        }

        channelBalancer_->process(p1x, frameCount);
        if (active.autoMasteringEnabled) {
            masteringBrain_->process(p1x, frameCount, true);
        }
        if (active.vocalInstEnabled) {
            vocalInstEngine_->process(
                    p1x, frameCount,
                    active.vocalFocusAmount, active.deEsserAmount,
                    active.midPresenceAmount, active.instClarityAmount,
                    active.stereoWidthAmount, active.tubeWarmthAmount
            );
        }
        if (active.graphicEqEnabled) {
            graphicEq_->process(p1x, frameCount, active.eqBandsDb);
        }
        if (active.stage3dEnabled || active.concertEnabled || active.echoEnabled || active.audio8dEnabled) {
            spatial3d_->process(
                    p1x, frameCount,
                    active.stage3dEnabled, active.stage3dAmount,
                    active.concertEnabled, active.concertAmount,
                    active.echoEnabled, active.echoAmount,
                    active.audio8dEnabled, active.audio8dSpeed, active.audio8dDepth
            );
        }

        // Moslashuvchan Oversampling (2x Jonli Pleyer / 4x Studio Konverter)
        const double invFactor = 1.0 / static_cast<double>(factor_);
        for (size_t f = 0; f < frameCount; ++f) {
            double curL = p1x[f * 2];
            double curR = p1x[f * 2 + 1];
            double dL = (curL - prevL_) * invFactor;
            double dR = (curR - prevR_) * invFactor;

            size_t baseIdx = f * factor_ * 2;
            for (int s = 0; s < factor_; ++s) {
                pHigh[baseIdx + s * 2]     = prevL_ + dL * (s + 1);
                pHigh[baseIdx + s * 2 + 1] = prevR_ + dR * (s + 1);
            }
            prevL_ = curL;
            prevR_ = curR;
        }

        if (active.transientAnalogEnabled) {
            enhancer_->process(pHigh, framesHigh, active.transientAnalogAmount);
        }
        if (active.superBassXEnabled) {
            smartSubBass_->process(pHigh, framesHigh, true, active.superBassXAmount);
        }
        if (active.bassEnabled || active.carizerEnabled) {
            double combinedBass = std::clamp(active.bassAmount * 0.65 + active.punchBassAmount * 0.45, 0.0, 1.0);
            bassCarizer_->process(pHigh, framesHigh, active.bassEnabled, combinedBass,
                    active.carizerEnabled, active.carizerAmount);
        }
        limiter_->process(pHigh, framesHigh, active.lufsNormEnabled, (outputFd_ >= 0));

        for (size_t f = 0; f < frameCount; ++f) {
            size_t baseIdx = f * factor_ * 2;
            double sumL = 0.0, sumR = 0.0;
            for (int s = 0; s < factor_; ++s) {
                sumL += pHigh[baseIdx + s * 2];
                sumR += pHigh[baseIdx + s * 2 + 1];
            }
            double outL = std::clamp(sumL * invFactor, -0.98, 0.98);
            double outR = std::clamp(sumR * invFactor, -0.98, 0.98);
            pcmSamples[f * 2]     = static_cast<int16_t>(std::lrint(outL * 32767.0));
            pcmSamples[f * 2 + 1] = static_cast<int16_t>(std::lrint(outR * 32767.0));
        }

#ifdef HAS_LAME_MP3
        if (lame_ && outputFd_ >= 0) {
            size_t reqSize = static_cast<size_t>(1.25 * frameCount + 7200);
            if (mp3Buffer_.size() < reqSize) mp3Buffer_.resize(reqSize);
            int encodedBytes = lame_encode_buffer_interleaved(
                    lame_, pcmSamples, static_cast<int>(frameCount),
                    mp3Buffer_.data(), static_cast<int>(mp3Buffer_.size())
            );
            if (encodedBytes > 0) write(outputFd_, mp3Buffer_.data(), encodedBytes);
        }
#endif
    }

    void PcmSessionProcessor::finishAndFlush() {
#ifdef HAS_LAME_MP3
        if (lame_ && outputFd_ >= 0) {
            int flushBytes = lame_encode_flush(
                    lame_, mp3Buffer_.data(), static_cast<int>(mp3Buffer_.size())
            );
            if (flushBytes > 0) write(outputFd_, mp3Buffer_.data(), flushBytes);
        }
#endif
    }
    StudioBatchEngine::StudioBatchEngine() {
        LOGI("VibeForge Golden Acoustic Engine ishga tushdi.");
    }
    StudioBatchEngine::~StudioBatchEngine() = default;
} // namespace vibeforge