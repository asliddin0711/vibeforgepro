#pragma once
#include <cstdint>
#include <memory>
#include <vector>
#include "../core/AudioParams.h"
#include "../core/ResourceMonitor.h"
#include "../dsp/AdaptiveMasteringBrain.h"
#include "../dsp/BassCarizer.h"
#include "../dsp/ChannelBalancer.h"
#include "../dsp/GraphicEq10.h"
#include "../dsp/LiveEnhancer.h"
#include "../dsp/MasterLimiter.h"
#include "../dsp/SmartSubBass.h"
#include "../dsp/Spatial3D.h"
#include "../dsp/VocalInstrumentEngine.h"

#ifdef HAS_LAME_MP3
#include <lame.h>
#endif

namespace vibeforge {

    class PcmSessionProcessor {
    public:
        PcmSessionProcessor(
                int sampleRate, int outputFd, const RenderConfig& config, LiveAudioParams* liveRef
        );
        ~PcmSessionProcessor();

        void processInterleavedBlock(int16_t* pcmSamples, size_t frameCount);
        void finishAndFlush();

    private:
        int baseRate_;
        int factor_;
        int outputFd_;
        RenderConfig config_;
        LiveAudioParams* liveRef_;

        double prevL_ = 0.0;
        double prevR_ = 0.0;
        size_t rampCursor_ = 0;

        std::vector<double> buf1x_;
        std::vector<double> buf8x_;
        std::vector<uint8_t> mp3Buffer_;

        std::unique_ptr<ChannelBalancer> channelBalancer_;
        std::unique_ptr<AdaptiveMasteringBrain> masteringBrain_;
        std::unique_ptr<VocalInstrumentEngine> vocalInstEngine_;
        std::unique_ptr<GraphicEq10Processor> graphicEq_;
        std::unique_ptr<Spatial3DProcessor> spatial3d_;
        std::unique_ptr<LiveEnhancer> enhancer_;
        std::unique_ptr<SmartSubBassX> smartSubBass_;
        std::unique_ptr<BassCarizerProcessor> bassCarizer_;
        std::unique_ptr<MasterLimiterDither> limiter_;

#ifdef HAS_LAME_MP3
        lame_global_flags* lame_ = nullptr;
#endif
    };

    class StudioBatchEngine {
    public:
        StudioBatchEngine();
        ~StudioBatchEngine();
        ResourceMonitor& resourceController() { return resourceMonitor_; }

    private:
        ResourceMonitor resourceMonitor_;
    };

} // namespace vibeforge
