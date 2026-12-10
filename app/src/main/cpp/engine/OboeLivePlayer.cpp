#include "../core/AudioParams.h"
#include "StudioBatchEngine.h"
#include <android/log.h>
#include <memory>

#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "VibeForgeLive", __VA_ARGS__)

namespace vibeforge {

    class LiveStreamController {
    public:
        LiveStreamController(int sampleRate, LiveAudioParams* params) {
            RenderConfig defaultCfg;
            processor_ = std::make_unique<PcmSessionProcessor>(sampleRate, -1, defaultCfg, params);
            LOGI("Real-Time Live DSP Stream ochildi: %d Hz", sampleRate);
        }

        void processBlock(int16_t* samples, size_t frames) {
            if (processor_) {
                processor_->processInterleavedBlock(samples, frames);
            }
        }

    private:
        std::unique_ptr<PcmSessionProcessor> processor_;
    };

} // namespace vibeforge