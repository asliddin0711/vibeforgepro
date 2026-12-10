#pragma once
#include "../core/AudioParams.h"
#include "../core/MemoryPool.h"
#include "../core/ResourceMonitor.h"
#include "../dsp/ChannelBalancer.h"
#include "../dsp/AdaptiveMasteringBrain.h"
#include "../dsp/VocalInstrumentEngine.h"
#include "../dsp/AcousticRealism.h"
#include "../dsp/MultibandCompressor4.h"
#include "../dsp/SmartSubBass.h"
#include "../dsp/LiveEnhancer.h"
#include "../dsp/BassCarizer.h"
#include "../dsp/Spatial3D.h"
#include "../dsp/MasterLimiter.h"
#include <memory>
#include <vector>
#include <cstdint>

#ifdef HAS_LAME_MP3
#include <lame.h>
#endif

namespace vibeforge {

    class PcmSessionProcessor {
    public:
        // outputFd >= 0 bo'lsa MP3 faylga yozadi; outputFd < 0 bo'lsa Jonli Pleyer uchun PCM qaytaradi
        PcmSessionProcessor(int sampleRate, int outputFd, const RenderConfig& config, LiveAudioParams* liveRef = nullptr);
        ~PcmSessionProcessor();

        void processInterleavedBlock(int16_t* pcmSamples, size_t frameCount);
        void finishAndFlush();

    private:
        int baseRate_;
        int factor_;
        int outputFd_;
        RenderConfig config_;
        LiveAudioParams* liveRef_;

        std::unique_ptr<ChannelBalancer> channelBalancer_;
        std::unique_ptr<AdaptiveMasteringBrain> masteringBrain_;
        std::unique_ptr<VocalInstrumentEngine> vocalInstEngine_;
        std::unique_ptr<AcousticRealismProcessor> acousticRealism_;
        std::unique_ptr<MultibandCompressor4> multibandComp_;
        std::unique_ptr<Spatial3DProcessor> spatial3d_;

        std::unique_ptr<LiveEnhancer> enhancer_;
        std::unique_ptr<SmartSubBassX> smartSubBass_;
        std::unique_ptr<BassCarizerProcessor> bassCarizer_;
        std::unique_ptr<MasterLimiterDither> limiter_;

        AlignedDoubleBuffer buf1x_;
        AlignedDoubleBuffer buf8x_;
        double prevL_ = 0.0;
        double prevR_ = 0.0;

#ifdef HAS_LAME_MP3
        lame_t lame_ = nullptr;
        std::vector<unsigned char> mp3Buffer_;
#endif
    };

    class StudioBatchEngine {
    public:
        StudioBatchEngine();
        ~StudioBatchEngine();

        AdaptiveResourceController& resourceController() { return resourceCtrl_; }

    private:
        AdaptiveResourceController resourceCtrl_;
    };

} // namespace vibeforge
