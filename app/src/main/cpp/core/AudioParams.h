#pragma once
#include <array>
#include <atomic>
#include <cstdint>

namespace vibeforge {

    struct LiveAudioParams {
        std::atomic<bool> autoMasteringEnabled{true};
        std::atomic<bool> vocalInstEnabled{true};
        std::atomic<bool> liveRealismEnabled{true};
        std::atomic<bool> multibandCompEnabled{true};
        std::atomic<bool> graphicEqEnabled{true};

        std::atomic<bool> aiRestoreEnabled{true};
        std::atomic<bool> stage3dEnabled{true};
        std::atomic<bool> transientAnalogEnabled{true};
        std::atomic<bool> bassEnabled{true};
        std::atomic<bool> superBassXEnabled{false};
        std::atomic<bool> carizerEnabled{true};
        std::atomic<bool> concertEnabled{false};
        std::atomic<bool> echoEnabled{false};
        std::atomic<bool> audio8dEnabled{false};
        std::atomic<bool> lufsNormEnabled{true};

        std::atomic<float> vocalFocusAmount{0.72f};
        std::atomic<float> deEsserAmount{0.60f};
        std::atomic<float> midPresenceAmount{0.58f};
        std::atomic<float> instClarityAmount{0.70f};
        std::atomic<float> stereoWidthAmount{0.65f};
        std::atomic<float> tubeWarmthAmount{0.52f};
        std::atomic<float> liveRealismAmount{0.62f};
        std::atomic<float> carTimeAlignMs{1.40f};

        std::atomic<float> aiRestoreAmount{0.78f};
        std::atomic<float> stage3dAmount{0.68f};
        std::atomic<float> transientAnalogAmount{0.58f};
        std::atomic<float> bassAmount{0.48f};
        std::atomic<float> punchBassAmount{0.50f};
        std::atomic<float> superBassXAmount{0.62f};
        std::atomic<float> carizerAmount{0.62f};
        std::atomic<float> concertAmount{0.22f};
        std::atomic<float> echoAmount{0.25f};
        std::atomic<float> audio8dSpeed{0.32f};
        std::atomic<float> audio8dDepth{0.85f};

        std::array<std::atomic<float>, 10> eqBandsDb{};
        std::atomic<bool> bypassOriginal{false};
    };

    struct RenderConfig {
        bool autoMasteringEnabled = true;
        bool vocalInstEnabled = true;
        bool liveRealismEnabled = true;
        bool multibandCompEnabled = true;
        bool graphicEqEnabled = true;

        bool aiRestoreEnabled = true;
        bool stage3dEnabled = true;
        bool transientAnalogEnabled = true;
        bool bassEnabled = true;
        bool superBassXEnabled = false;
        bool carizerEnabled = true;
        bool concertEnabled = false;
        bool echoEnabled = false;
        bool audio8dEnabled = false;
        bool lufsNormEnabled = true;

        double vocalFocusAmount = 0.72;
        double deEsserAmount = 0.60;
        double midPresenceAmount = 0.58;
        double instClarityAmount = 0.70;
        double stereoWidthAmount = 0.65;
        double tubeWarmthAmount = 0.52;
        double liveRealismAmount = 0.62;
        double carTimeAlignMs = 1.40;

        double aiRestoreAmount = 0.78;
        double stage3dAmount = 0.68;
        double transientAnalogAmount = 0.58;
        double bassAmount = 0.48;
        double punchBassAmount = 0.50;
        double superBassXAmount = 0.62;
        double carizerAmount = 0.62;
        double concertAmount = 0.22;
        double echoAmount = 0.25;
        double audio8dSpeed = 0.32;
        double audio8dDepth = 0.85;

        std::array<double, 10> eqBandsDb{0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0};
        int targetBitrate = 320;
    };

} // namespace vibeforge
