#include <jni.h>
#include <memory>
#include "core/AudioParams.h"
#include "engine/StudioBatchEngine.h"

using namespace vibeforge;

static LiveAudioParams gLiveParams;
static std::unique_ptr<StudioBatchEngine> gBatchEngine;

extern "C" {

JNIEXPORT void JNICALL
Java_uz_devprof_vibeforgepro_bridge_NativeAudioBridge_nativeInit(JNIEnv* env, jobject thiz) {
    if (!gBatchEngine) {
        gBatchEngine = std::make_unique<StudioBatchEngine>();
    }
}

JNIEXPORT void JNICALL
Java_uz_devprof_vibeforgepro_bridge_NativeAudioBridge_nativeUpdateHardwareState(
        JNIEnv* env, jobject thiz, jlong availableRamMb, jint thermalStatus
) {
    if (gBatchEngine) {
        gBatchEngine->resourceController().updateSystemState(availableRamMb, thermalStatus);
    }
}

JNIEXPORT jint JNICALL
Java_uz_devprof_vibeforgepro_bridge_NativeAudioBridge_nativeGetOptimalThreads(JNIEnv* env, jobject thiz) {
    return gBatchEngine ? gBatchEngine->resourceController().getOptimalThreadCount() : 4;
}

JNIEXPORT void JNICALL
Java_uz_devprof_vibeforgepro_bridge_NativeAudioBridge_nativeSetLiveParams(
        JNIEnv* env, jobject thiz,
        jboolean autoMasterOn,
        jboolean vocalInstOn, jfloat vocalFocusAmt, jfloat deEsserAmt, jfloat midPresenceAmt,
        jfloat instClarityAmt, jfloat stereoWidthAmt, jfloat tubeWarmthAmt,
        jboolean graphicEqOn, jfloatArray eqBandsArr,
        jboolean transOn, jfloat transAmt,
        jboolean bassOn, jfloat bassAmt, jfloat punchBassAmt,
        jboolean superBassXOn, jfloat superBassXAmt,
        jboolean carizerOn, jfloat carizerAmt,
        jboolean stageOn, jfloat stageAmt,
        jboolean concertOn, jfloat concertAmt,
        jboolean echoOn, jfloat echoAmt,
        jboolean audio8dOn, jfloat audio8dSpeed, jfloat audio8dDepth,
        jboolean lufsOn, jboolean bypass
) {
    gLiveParams.autoMasteringEnabled.store(autoMasterOn);
    gLiveParams.vocalInstEnabled.store(vocalInstOn);
    gLiveParams.vocalFocusAmount.store(vocalFocusAmt);
    gLiveParams.deEsserAmount.store(deEsserAmt);
    gLiveParams.midPresenceAmount.store(midPresenceAmt);
    gLiveParams.instClarityAmount.store(instClarityAmt);
    gLiveParams.stereoWidthAmount.store(stereoWidthAmt);
    gLiveParams.tubeWarmthAmount.store(tubeWarmthAmt);
    gLiveParams.graphicEqEnabled.store(graphicEqOn);

    if (eqBandsArr != nullptr) {
        jsize len = env->GetArrayLength(eqBandsArr);
        jfloat* elems = env->GetFloatArrayElements(eqBandsArr, nullptr);
        if (elems != nullptr) {
            for (int b = 0; b < 10 && b < len; ++b) {
                gLiveParams.eqBandsDb[b].store(elems[b]);
            }
            env->ReleaseFloatArrayElements(eqBandsArr, elems, JNI_ABORT);
        }
    }

    gLiveParams.transientAnalogEnabled.store(transOn);
    gLiveParams.transientAnalogAmount.store(transAmt);
    gLiveParams.bassEnabled.store(bassOn);
    gLiveParams.bassAmount.store(bassAmt);
    gLiveParams.punchBassAmount.store(punchBassAmt);
    gLiveParams.superBassXEnabled.store(superBassXOn);
    gLiveParams.superBassXAmount.store(superBassXAmt);
    gLiveParams.carizerEnabled.store(carizerOn);
    gLiveParams.carizerAmount.store(carizerAmt);
    gLiveParams.stage3dEnabled.store(stageOn);
    gLiveParams.stage3dAmount.store(stageAmt);
    gLiveParams.concertEnabled.store(concertOn);
    gLiveParams.concertAmount.store(concertAmt);
    gLiveParams.echoEnabled.store(echoOn);
    gLiveParams.echoAmount.store(echoAmt);
    gLiveParams.audio8dEnabled.store(audio8dOn);
    gLiveParams.audio8dSpeed.store(audio8dSpeed);
    gLiveParams.audio8dDepth.store(audio8dDepth);
    gLiveParams.lufsNormEnabled.store(lufsOn);
    gLiveParams.bypassOriginal.store(bypass);
}

JNIEXPORT jlong JNICALL
Java_uz_devprof_vibeforgepro_bridge_NativeAudioBridge_nativeCreateSession(
        JNIEnv* env, jobject thiz,
        jint sampleRate, jint outputFd, jint bitrateKbps,
        jboolean autoMasterOn,
        jboolean vocalInstOn, jdouble vocalFocusAmt, jdouble deEsserAmt, jdouble midPresenceAmt,
        jdouble instClarityAmt, jdouble stereoWidthAmt, jdouble tubeWarmthAmt,
        jboolean graphicEqOn, jfloatArray eqBandsArr,
        jboolean transOn, jdouble transAmt,
        jboolean bassOn, jdouble bassAmt, jdouble punchBassAmt,
        jboolean superBassXOn, jdouble superBassXAmt,
        jboolean carizerOn, jdouble carizerAmt,
        jboolean stageOn, jdouble stageAmt,
        jboolean concertOn, jdouble concertAmt,
        jboolean echoOn, jdouble echoAmt,
        jboolean audio8dOn, jdouble audio8dSpeed, jdouble audio8dDepth,
        jboolean lufsOn
) {
    RenderConfig cfg;
    cfg.targetBitrate = bitrateKbps;
    cfg.autoMasteringEnabled = autoMasterOn;
    cfg.vocalInstEnabled = vocalInstOn;
    cfg.vocalFocusAmount = vocalFocusAmt;
    cfg.deEsserAmount = deEsserAmt;
    cfg.midPresenceAmount = midPresenceAmt;
    cfg.instClarityAmount = instClarityAmt;
    cfg.stereoWidthAmount = stereoWidthAmt;
    cfg.tubeWarmthAmount = tubeWarmthAmt;
    cfg.graphicEqEnabled = graphicEqOn;

    if (eqBandsArr != nullptr) {
        jsize len = env->GetArrayLength(eqBandsArr);
        jfloat* elems = env->GetFloatArrayElements(eqBandsArr, nullptr);
        if (elems != nullptr) {
            for (int b = 0; b < 10 && b < len; ++b) {
                cfg.eqBandsDb[b] = static_cast<double>(elems[b]);
            }
            env->ReleaseFloatArrayElements(eqBandsArr, elems, JNI_ABORT);
        }
    }

    cfg.transientAnalogEnabled = transOn;
    cfg.transientAnalogAmount = transAmt;
    cfg.bassEnabled = bassOn;
    cfg.bassAmount = bassAmt;
    cfg.punchBassAmount = punchBassAmt;
    cfg.superBassXEnabled = superBassXOn;
    cfg.superBassXAmount = superBassXAmt;
    cfg.carizerEnabled = carizerOn;
    cfg.carizerAmount = carizerAmt;
    cfg.stage3dEnabled = stageOn;
    cfg.stage3dAmount = stageAmt;
    cfg.concertEnabled = concertOn;
    cfg.concertAmount = concertAmt;
    cfg.echoEnabled = echoOn;
    cfg.echoAmount = echoAmt;
    cfg.audio8dEnabled = audio8dOn;
    cfg.audio8dSpeed = audio8dSpeed;
    cfg.audio8dDepth = audio8dDepth;
    cfg.lufsNormEnabled = lufsOn;

    auto* session = new PcmSessionProcessor(sampleRate, outputFd, cfg, nullptr);
    return reinterpret_cast<jlong>(session);
}

JNIEXPORT jlong JNICALL
Java_uz_devprof_vibeforgepro_bridge_NativeAudioBridge_nativeCreateLivePlayerSession(
        JNIEnv* env, jobject thiz, jint sampleRate
) {
    RenderConfig defaultCfg;
    auto* session = new PcmSessionProcessor(sampleRate, -1, defaultCfg, &gLiveParams);
    return reinterpret_cast<jlong>(session);
}

JNIEXPORT void JNICALL
Java_uz_devprof_vibeforgepro_bridge_NativeAudioBridge_nativeProcessPcm(
        JNIEnv* env, jobject thiz, jlong sessionPtr, jshortArray pcmArray, jint frameCount
) {
    if (sessionPtr == 0 || frameCount <= 0) return;
    auto* session = reinterpret_cast<PcmSessionProcessor*>(sessionPtr);
    jshort* elements = env->GetShortArrayElements(pcmArray, nullptr);
    if (elements) {
        session->processInterleavedBlock(elements, static_cast<size_t>(frameCount));
        env->ReleaseShortArrayElements(pcmArray, elements, 0);
    }
}

JNIEXPORT void JNICALL
Java_uz_devprof_vibeforgepro_bridge_NativeAudioBridge_nativeFinishAndDestroySession(
        JNIEnv* env, jobject thiz, jlong sessionPtr
) {
    if (sessionPtr != 0) {
        auto* session = reinterpret_cast<PcmSessionProcessor*>(sessionPtr);
        session->finishAndFlush();
        delete session;
    }
}

} // extern "C"