package uz.devprof.vibeforgepro.bridge

import uz.devprof.vibeforgepro.model.EffectConfig

object NativeAudioBridge {

    init {
        System.loadLibrary("vibeforge_engine")
    }

    external fun nativeInit()
    external fun nativeUpdateHardwareState(availableRamMb: Long, thermalStatus: Int)
    external fun nativeGetOptimalThreads(): Int

    external fun nativeSetLiveParams(
        autoMasterOn: Boolean,
        vocalInstOn: Boolean, vocalFocusAmt: Float, deEsserAmt: Float, midPresenceAmt: Float,
        instClarityAmt: Float, stereoWidthAmt: Float, tubeWarmthAmt: Float,
        graphicEqOn: Boolean, eqBandsArr: FloatArray,
        transOn: Boolean, transAmt: Float,
        bassOn: Boolean, bassAmt: Float, punchBassAmt: Float,
        superBassXOn: Boolean, superBassXAmt: Float,
        carizerOn: Boolean, carizerAmt: Float,
        stageOn: Boolean, stageAmt: Float,
        concertOn: Boolean, concertAmt: Float,
        echoOn: Boolean, echoAmt: Float,
        audio8dOn: Boolean, audio8dSpeed: Float, audio8dDepth: Float,
        lufsOn: Boolean, bypass: Boolean
    )

    external fun nativeCreateSession(
        sampleRate: Int, outputFd: Int, bitrateKbps: Int,
        autoMasterOn: Boolean,
        vocalInstOn: Boolean, vocalFocusAmt: Double, deEsserAmt: Double, midPresenceAmt: Double,
        instClarityAmt: Double, stereoWidthAmt: Double, tubeWarmthAmt: Double,
        graphicEqOn: Boolean, eqBandsArr: FloatArray,
        transOn: Boolean, transAmt: Double,
        bassOn: Boolean, bassAmt: Double, punchBassAmt: Double,
        superBassXOn: Boolean, superBassXAmt: Double,
        carizerOn: Boolean, carizerAmt: Double,
        stageOn: Boolean, stageAmt: Double,
        concertOn: Boolean, concertAmt: Double,
        echoOn: Boolean, echoAmt: Double,
        audio8dOn: Boolean, audio8dSpeed: Double, audio8dDepth: Double,
        lufsOn: Boolean
    ): Long

    external fun nativeCreateLivePlayerSession(sampleRate: Int): Long
    external fun nativeProcessPcm(sessionPtr: Long, pcmArray: ShortArray, frameCount: Int)
    external fun nativeFinishAndDestroySession(sessionPtr: Long)

    fun syncLiveConfig(cfg: EffectConfig) {
        val eqArr = FloatArray(10) { idx -> cfg.eqBandsDb.getOrElse(idx) { 0f } }
        nativeSetLiveParams(
            cfg.autoMasteringEnabled,
            cfg.vocalInstEnabled, cfg.vocalFocusAmount, cfg.deEsserAmount, cfg.midPresenceAmount,
            cfg.instClarityAmount, cfg.stereoWidthAmount, cfg.tubeWarmthAmount,
            cfg.graphicEqEnabled, eqArr,
            cfg.transientAnalogEnabled, cfg.transientAnalogAmount,
            cfg.bassEnabled, cfg.bassAmount, cfg.punchBassAmount,
            cfg.superBassXEnabled, cfg.superBassXAmount,
            cfg.carizerEnabled, cfg.carizerAmount,
            cfg.stage3dEnabled, cfg.stage3dAmount,
            cfg.concertEnabled, cfg.concertAmount,
            cfg.echoEnabled, cfg.echoAmount,
            cfg.audio8dEnabled, cfg.audio8dSpeed, cfg.audio8dDepth,
            cfg.lufsNormEnabled, cfg.bypassOriginal
        )
    }

    fun createSession(sampleRate: Int, outputFd: Int, cfg: EffectConfig): Long {
        val eqArr = FloatArray(10) { idx -> cfg.eqBandsDb.getOrElse(idx) { 0f } }
        return nativeCreateSession(
            sampleRate = sampleRate,
            outputFd = outputFd,
            bitrateKbps = cfg.bitrateKbps,
            autoMasterOn = cfg.autoMasteringEnabled,
            vocalInstOn = cfg.vocalInstEnabled,
            vocalFocusAmt = cfg.vocalFocusAmount.toDouble(),
            deEsserAmt = cfg.deEsserAmount.toDouble(),
            midPresenceAmt = cfg.midPresenceAmount.toDouble(),
            instClarityAmt = cfg.instClarityAmount.toDouble(),
            stereoWidthAmt = cfg.stereoWidthAmount.toDouble(),
            tubeWarmthAmt = cfg.tubeWarmthAmount.toDouble(),
            graphicEqOn = cfg.graphicEqEnabled,
            eqBandsArr = eqArr,
            transOn = cfg.transientAnalogEnabled, transAmt = cfg.transientAnalogAmount.toDouble(),
            bassOn = cfg.bassEnabled,
            bassAmt = cfg.bassAmount.toDouble(),
            punchBassAmt = cfg.punchBassAmount.toDouble(),
            superBassXOn = cfg.superBassXEnabled, superBassXAmt = cfg.superBassXAmount.toDouble(),
            carizerOn = cfg.carizerEnabled, carizerAmt = cfg.carizerAmount.toDouble(),
            stageOn = cfg.stage3dEnabled, stageAmt = cfg.stage3dAmount.toDouble(),
            concertOn = cfg.concertEnabled, concertAmt = cfg.concertAmount.toDouble(),
            echoOn = cfg.echoEnabled, echoAmt = cfg.echoAmount.toDouble(),
            audio8dOn = cfg.audio8dEnabled,
            audio8dSpeed = cfg.audio8dSpeed.toDouble(),
            audio8dDepth = cfg.audio8dDepth.toDouble(),
            lufsOn = cfg.lufsNormEnabled
        )
    }
}
