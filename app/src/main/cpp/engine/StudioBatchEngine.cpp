#include "StudioBatchEngine.h"
#include <android/log.h>
#include <unistd.h>
#include <cmath>
#include <algorithm>

#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "VibeForgeEngine", __VA_ARGS__)

namespace vibeforge {

    PcmSessionProcessor::PcmSessionProcessor(
            int sampleRate, int outputFd, const RenderConfig& config, LiveAudioParams* liveRef
    ) : baseRate_(sampleRate), factor_(4), outputFd_(outputFd), config_(config), liveRef_(liveRef) {
        double baseRateD = static_cast<double>(baseRate_);
        double highRate  = baseRateD * factor_;

        channelBalancer_ = std::make_unique<ChannelBalancer>(baseRateD);
        masteringBrain_  = std::make_unique<AdaptiveMasteringBrain>(baseRateD);
        vocalInstEngine_ = std::make_unique<VocalInstrumentEngine>(baseRateD);
        acousticRealism_ = std::make_unique<AcousticRealismProcessor>(baseRateD);
        multibandComp_   = std::make_unique<MultibandCompressor4>(baseRateD);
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
            active.liveRealismEnabled     = liveRef_->liveRealismEnabled.load();
            active.multibandCompEnabled   = liveRef_->multibandCompEnabled.load();
            active.aiRestoreEnabled       = liveRef_->aiRestoreEnabled.load();
            active.stage3dEnabled         = liveRef_->stage3dEnabled.load();
            active.transientAnalogEnabled = liveRef_->transientAnalogEnabled.load();
            active.bassEnabled            = liveRef_->bassEnabled.load();
            active.superBassXEnabled      = liveRef_->superBassXEnabled.load();
            active.carizerEnabled         = liveRef_->carizerEnabled.load();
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
            active.liveRealismAmount      = liveRef_->liveRealismAmount.load();
            active.carTimeAlignMs         = liveRef_->carTimeAlignMs.load();

            active.aiRestoreAmount        = liveRef_->aiRestoreAmount.load();
            active.stage3dAmount          = liveRef_->stage3dAmount.load();
            active.transientAnalogAmount  = liveRef_->transientAnalogAmount.load();
            active.bassAmount             = liveRef_->bassAmount.load();
            active.punchBassAmount        = liveRef_->punchBassAmount.load();
            active.superBassXAmount       = liveRef_->superBassXAmount.load();
            active.carizerAmount          = liveRef_->carizerAmount.load();
            active.concertAmount          = liveRef_->concertAmount.load();
            active.echoAmount             = liveRef_->echoAmount.load();
            active.audio8dSpeed           = liveRef_->audio8dSpeed.load();
            active.audio8dDepth           = liveRef_->audio8dDepth.load();
        }

        const size_t totalSamples1x = frameCount * 2;
        const size_t framesHigh = frameCount * factor_;
        const size_t totalSamplesHigh = framesHigh * 2;

        if (buf1x_.capacity() < totalSamples1x) buf1x_.resize(totalSamples1x);
        if (buf8x_.capacity() < totalSamplesHigh) buf8x_.resize(totalSamplesHigh);

        double* __restrict p1x = buf1x_.data();
        double* __restrict pHigh = buf8x_.data();

        // 1. 16-bit PCM -> 64-bit Double + Kirish RMS o'lchash
        constexpr double inv32768 = 1.0 / 32768.0;
        double sumSq = 0.0;
        for (size_t i = 0; i < totalSamples1x; ++i) {
            double s = static_cast<double>(pcmSamples[i]) * inv32768;
            p1x[i] = s;
            sumSq += s * s;
        }

        // 2. ANTI-MUDDY HEADROOM (-5.35 dB toza zaxira — baland bassli qo'shiq bo'g'ilmaydi!)
        double inputRms = std::sqrt(sumSq / static_cast<double>(totalSamples1x) + 1e-12);
        double loudnessScale = std::clamp(0.24 / (inputRms + 0.06), 0.45, 1.0);
        constexpr double headroomGain = 0.54;

        for (size_t i = 0; i < totalSamples1x; ++i) {
            p1x[i] *= headroomGain;
        }

        // 3. Mono -> Stereo aylantirish va 2 kanal balansini 100% tenglashtirish
        channelBalancer_->process(p1x, frameCount);

        // 4. Qo'shiq grafigini oldindan/real-vaqtda tahlil qilib muvozanatlash
        if (active.autoMasteringEnabled) {
            masteringBrain_->process(p1x, frameCount, true);
        }

        // 5. Vokal, De-Esser, Mid, Cholg'ular va Stereo Kenglik (Yutilish va pichirlash 0%!)
        if (active.vocalInstEnabled) {
            vocalInstEngine_->process(
                    p1x, frameCount,
                    active.vocalFocusAmount * loudnessScale,
                    active.deEsserAmount,
                    active.midPresenceAmount * loudnessScale,
                    active.instClarityAmount * loudnessScale,
                    active.stereoWidthAmount,
                    active.tubeWarmthAmount * loudnessScale
            );
        }

        // 6. Hayotiy Akustika + Carrozzeria Time-Alignment
        if (active.liveRealismEnabled || active.carTimeAlignMs > 0.01) {
            acousticRealism_->process(
                    p1x, frameCount,
                    active.liveRealismEnabled ? active.liveRealismAmount : 0.0,
                    active.carTimeAlignMs
            );
        }

        // 7. 3D Sahna, Ping-Pong Exo, Konsert Zali va Alohida Yuqori Aniqlikdagi 8D Audio
        if (active.stage3dEnabled || active.concertEnabled || active.echoEnabled || active.audio8dEnabled) {
            spatial3d_->process(
                    p1x, frameCount,
                    active.stage3dEnabled, active.stage3dAmount,
                    active.concertEnabled, active.concertAmount,
                    active.echoEnabled, active.echoAmount,
                    active.audio8dEnabled, active.audio8dSpeed, active.audio8dDepth
            );
        }

        // 8. 4-Band Multiband Kompressor
        if (active.multibandCompEnabled) {
            multibandComp_->process(p1x, frameCount, true);
        }

        // 9. 4x Upsampling (192 kHz)
        constexpr double invFactor = 0.25;
        for (size_t f = 0; f < frameCount; ++f) {
            double curL = p1x[f * 2];
            double curR = p1x[f * 2 + 1];
            double dL = (curL - prevL_) * invFactor;
            double dR = (curR - prevR_) * invFactor;

            size_t baseIdx = f * 8;
            pHigh[baseIdx]     = prevL_ + dL;
            pHigh[baseIdx + 1] = prevR_ + dR;
            pHigh[baseIdx + 2] = prevL_ + dL * 2.0;
            pHigh[baseIdx + 3] = prevR_ + dR * 2.0;
            pHigh[baseIdx + 4] = prevL_ + dL * 3.0;
            pHigh[baseIdx + 5] = prevR_ + dR * 3.0;
            pHigh[baseIdx + 6] = curL;
            pHigh[baseIdx + 7] = curR;

            prevL_ = curL;
            prevR_ = curR;
        }

        // 10. Zarba, Smart Sub-Bass X, Sub-Bass + Punch Bass va Carizer
        if (active.transientAnalogEnabled) {
            enhancer_->process(pHigh, framesHigh, active.transientAnalogAmount * loudnessScale);
        }
        if (active.superBassXEnabled) {
            smartSubBass_->process(pHigh, framesHigh, true, active.superBassXAmount * loudnessScale);
        }
        if (active.bassEnabled || active.carizerEnabled) {
            double combinedBass = std::clamp((active.bassAmount * 0.65 + active.punchBassAmount * 0.45), 0.0, 1.0);
            bassCarizer_->process(
                    pHigh, framesHigh,
                    active.bassEnabled, combinedBass * loudnessScale,
                    active.carizerEnabled, active.carizerAmount * loudnessScale
            );
        }

        // Chiqish balandligini tabiiy tiklash (+4.2 dB) va Soft Limiter
        constexpr double makeupOut = 1.62;
        for (size_t i = 0; i < totalSamplesHigh; ++i) {
            pHigh[i] *= makeupOut;
        }
        limiter_->process(pHigh, framesHigh, active.lufsNormEnabled, (outputFd_ >= 0));

        // 11. 4x Downsampling -> 16-bit PCM
        for (size_t f = 0; f < frameCount; ++f) {
            size_t baseIdx = f * 8;
            double outL = (pHigh[baseIdx] + pHigh[baseIdx + 2] + pHigh[baseIdx + 4] + pHigh[baseIdx + 6]) * invFactor;
            double outR = (pHigh[baseIdx + 1] + pHigh[baseIdx + 3] + pHigh[baseIdx + 5] + pHigh[baseIdx + 7]) * invFactor;
            outL = std::clamp(outL, -0.98, 0.98);
            outR = std::clamp(outR, -0.98, 0.98);
            pcmSamples[f * 2]     = static_cast<int16_t>(std::lrint(outL * 32767.0));
            pcmSamples[f * 2 + 1] = static_cast<int16_t>(std::lrint(outR * 32767.0));
        }
#ifdef HAS_LAME_MP3
        if (lame_ && outputFd_ >= 0) {
            size_t reqSize = static_cast<size_t>(1.25 * frameCount + 7200);
            if (mp3Buffer_.size() < reqSize) mp3Buffer_.resize(reqSize);
            int encodedBytes = lame_encode_buffer_interleaved(
                    lame_,
                    pcmSamples,
                    static_cast<int>(frameCount),
                    mp3Buffer_.data(),
                    static_cast<int>(mp3Buffer_.size())
            );
            if (encodedBytes > 0) {
                write(outputFd_, mp3Buffer_.data(), encodedBytes);
            }
        }
#endif
    }
    void PcmSessionProcessor::finishAndFlush() {
#ifdef HAS_LAME_MP3
        if (lame_ && outputFd_ >= 0) {
            int flushBytes = lame_encode_flush(
                    lame_,
                    mp3Buffer_.data(),
                    static_cast<int>(mp3Buffer_.size())
            );
            if (flushBytes > 0) {
                write(outputFd_, mp3Buffer_.data(), flushBytes);
            }
        }
#endif
    }
    StudioBatchEngine::StudioBatchEngine() {
        LOGI("VibeForge Master Precision Engine ishga tushdi.");
    }
    StudioBatchEngine::~StudioBatchEngine() = default;
} // namespace vibeforge