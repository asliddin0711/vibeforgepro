package uz.devprof.vibeforgepro.system

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import uz.devprof.vibeforgepro.model.EffectConfig
import java.util.UUID

data class AudioPreset(
    val id: String,
    val title: String,
    val isUserCustom: Boolean = false,
    val config: EffectConfig
)

class PresetStorageManager(context: Context) {

    private val prefs = context.getSharedPreferences("vibeforge_studio_prefs", Context.MODE_PRIVATE)

    fun saveLastConfig(cfg: EffectConfig) {
        prefs.edit().putString("last_active_config", serializeConfig(cfg)).apply()
    }

    fun loadLastConfig(): EffectConfig {
        val raw = prefs.getString("last_active_config", null) ?: return getBuiltInPresets().first().config
        return deserializeConfig(raw)
    }

    fun getUserCustomPresets(): List<AudioPreset> {
        val rawArray = prefs.getString("user_custom_presets_list", null) ?: return emptyList()
        val result = mutableListOf<AudioPreset>()
        try {
            val arr = JSONArray(rawArray)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                result.add(
                    AudioPreset(
                        id = obj.getString("id"),
                        title = "⭐ " + obj.getString("title"),
                        isUserCustom = true,
                        config = deserializeConfig(obj.getString("config"))
                    )
                )
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun addUserCustomPreset(customName: String, cfg: EffectConfig) {
        val cleanName = customName.trim().ifEmpty { "Mening Sozlamam" }
        val existing = getUserCustomPresets().toMutableList()
        existing.add(
            0,
            AudioPreset(
                id = UUID.randomUUID().toString(),
                title = cleanName,
                isUserCustom = true,
                config = cfg
            )
        )
        saveUserList(existing)
    }

    fun deleteUserCustomPreset(id: String) {
        val filtered = getUserCustomPresets().filterNot { it.id == id }
        saveUserList(filtered)
    }

    private fun saveUserList(list: List<AudioPreset>) {
        val arr = JSONArray()
        for (item in list) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("title", item.title.removePrefix("⭐ "))
                put("config", serializeConfig(item.config))
            }
            arr.put(obj)
        }
        prefs.edit().putString("user_custom_presets_list", arr.toString()).apply()
    }

    fun getBuiltInPresets(): List<AudioPreset> = listOf(
        AudioPreset(
            "hayotiy_akustika", "🌟 Hayotiy Jonli Akustika", false,
            EffectConfig(
                autoMasteringEnabled = true, vocalInstEnabled = true, liveRealismEnabled = true,
                multibandCompEnabled = true, aiRestoreEnabled = true, stage3dEnabled = true,
                transientAnalogEnabled = true, bassEnabled = true, superBassXEnabled = false,
                carizerEnabled = false, concertEnabled = false, echoEnabled = false,
                audio8dEnabled = false, lufsNormEnabled = true,
                vocalFocusAmount = 0.72f, deEsserAmount = 0.60f, midPresenceAmount = 0.60f,
                instClarityAmount = 0.72f, stereoWidthAmount = 0.65f, tubeWarmthAmount = 0.52f,
                liveRealismAmount = 0.62f, carTimeAlignMs = 0.0f,
                aiRestoreAmount = 0.76f, stage3dAmount = 0.68f, transientAnalogAmount = 0.55f,
                bassAmount = 0.44f, punchBassAmount = 0.46f, superBassXAmount = 0.45f,
                carizerAmount = 0.45f, concertAmount = 0.18f, echoAmount = 0.22f,
                audio8dSpeed = 0.32f, audio8dDepth = 0.85f, bypassOriginal = false, bitrateKbps = 320
            )
        ),
        AudioPreset(
            "carrozzeria_stage", "🎛 Carrozzeria DSP Avto Sahna", false,
            EffectConfig(
                autoMasteringEnabled = true, vocalInstEnabled = true, liveRealismEnabled = true,
                multibandCompEnabled = true, aiRestoreEnabled = true, stage3dEnabled = true,
                transientAnalogEnabled = true, bassEnabled = true, superBassXEnabled = true,
                carizerEnabled = true, concertEnabled = false, echoEnabled = false,
                audio8dEnabled = false, lufsNormEnabled = true,
                vocalFocusAmount = 0.75f, deEsserAmount = 0.62f, midPresenceAmount = 0.64f,
                instClarityAmount = 0.74f, stereoWidthAmount = 0.72f, tubeWarmthAmount = 0.48f,
                liveRealismAmount = 0.55f, carTimeAlignMs = 1.60f,
                aiRestoreAmount = 0.78f, stage3dAmount = 0.72f, transientAnalogAmount = 0.58f,
                bassAmount = 0.46f, punchBassAmount = 0.54f, superBassXAmount = 0.55f,
                carizerAmount = 0.68f, concertAmount = 0.15f, echoAmount = 0.20f,
                audio8dSpeed = 0.32f, audio8dDepth = 0.85f, bypassOriginal = false, bitrateKbps = 320
            )
        ),
        AudioPreset(
            "8d_ultra_clear", "🎧 8D Ultra Aniq 360° Aylanish", false,
            EffectConfig(
                autoMasteringEnabled = true, vocalInstEnabled = true, liveRealismEnabled = true,
                multibandCompEnabled = true, aiRestoreEnabled = true, stage3dEnabled = true,
                transientAnalogEnabled = true, bassEnabled = true, superBassXEnabled = false,
                carizerEnabled = false, concertEnabled = true, echoEnabled = false,
                audio8dEnabled = true, lufsNormEnabled = true,
                vocalFocusAmount = 0.74f, deEsserAmount = 0.60f, midPresenceAmount = 0.60f,
                instClarityAmount = 0.76f, stereoWidthAmount = 0.75f, tubeWarmthAmount = 0.50f,
                liveRealismAmount = 0.60f, carTimeAlignMs = 0.0f,
                aiRestoreAmount = 0.76f, stage3dAmount = 0.74f, transientAnalogAmount = 0.52f,
                bassAmount = 0.46f, punchBassAmount = 0.48f, superBassXAmount = 0.45f,
                carizerAmount = 0.30f, concertAmount = 0.22f, echoAmount = 0.20f,
                audio8dSpeed = 0.34f, audio8dDepth = 0.92f, bypassOriginal = false, bitrateKbps = 320
            )
        ),
        AudioPreset(
            "vocal_crystal", "🎤 Kristall Vokal + Toza Mid", false,
            EffectConfig(
                autoMasteringEnabled = true, vocalInstEnabled = true, liveRealismEnabled = true,
                multibandCompEnabled = true, aiRestoreEnabled = true, stage3dEnabled = true,
                transientAnalogEnabled = true, bassEnabled = true, superBassXEnabled = false,
                carizerEnabled = false, concertEnabled = false, echoEnabled = true,
                audio8dEnabled = false, lufsNormEnabled = true,
                vocalFocusAmount = 0.84f, deEsserAmount = 0.70f, midPresenceAmount = 0.68f,
                instClarityAmount = 0.72f, stereoWidthAmount = 0.62f, tubeWarmthAmount = 0.58f,
                liveRealismAmount = 0.58f, carTimeAlignMs = 0.0f,
                aiRestoreAmount = 0.78f, stage3dAmount = 0.64f, transientAnalogAmount = 0.52f,
                bassAmount = 0.36f, punchBassAmount = 0.38f, superBassXAmount = 0.35f,
                carizerAmount = 0.40f, concertAmount = 0.18f, echoAmount = 0.26f,
                audio8dSpeed = 0.32f, audio8dDepth = 0.85f, bypassOriginal = false, bitrateKbps = 320
            )
        ),
        AudioPreset(
            "smart_sub_punch", "🔊 Smart Sub-Bass + Punch Zarba", false,
            EffectConfig(
                autoMasteringEnabled = true, vocalInstEnabled = true, liveRealismEnabled = true,
                multibandCompEnabled = true, aiRestoreEnabled = true, stage3dEnabled = true,
                transientAnalogEnabled = true, bassEnabled = true, superBassXEnabled = true,
                carizerEnabled = true, concertEnabled = false, echoEnabled = false,
                audio8dEnabled = false, lufsNormEnabled = true,
                vocalFocusAmount = 0.70f, deEsserAmount = 0.60f, midPresenceAmount = 0.58f,
                instClarityAmount = 0.70f, stereoWidthAmount = 0.68f, tubeWarmthAmount = 0.48f,
                liveRealismAmount = 0.52f, carTimeAlignMs = 1.40f,
                aiRestoreAmount = 0.76f, stage3dAmount = 0.65f, transientAnalogAmount = 0.62f,
                bassAmount = 0.52f, punchBassAmount = 0.64f, superBassXAmount = 0.68f,
                carizerAmount = 0.58f, concertAmount = 0.15f, echoAmount = 0.20f,
                audio8dSpeed = 0.32f, audio8dDepth = 0.85f, bypassOriginal = false, bitrateKbps = 320
            )
        ),
        AudioPreset(
            "milliy_jonli", "🎶 Milliy Cholg'u & Jonli Ijro", false,
            EffectConfig(
                autoMasteringEnabled = true, vocalInstEnabled = true, liveRealismEnabled = true,
                multibandCompEnabled = true, aiRestoreEnabled = true, stage3dEnabled = true,
                transientAnalogEnabled = true, bassEnabled = true, superBassXEnabled = false,
                carizerEnabled = true, concertEnabled = true, echoEnabled = true,
                audio8dEnabled = false, lufsNormEnabled = true,
                vocalFocusAmount = 0.76f, deEsserAmount = 0.62f, midPresenceAmount = 0.66f,
                instClarityAmount = 0.82f, stereoWidthAmount = 0.72f, tubeWarmthAmount = 0.58f,
                liveRealismAmount = 0.68f, carTimeAlignMs = 1.00f,
                aiRestoreAmount = 0.78f, stage3dAmount = 0.74f, transientAnalogAmount = 0.65f,
                bassAmount = 0.42f, punchBassAmount = 0.48f, superBassXAmount = 0.35f,
                carizerAmount = 0.45f, concertAmount = 0.26f, echoAmount = 0.18f,
                audio8dSpeed = 0.32f, audio8dDepth = 0.85f, bypassOriginal = false, bitrateKbps = 320
            )
        )
    )
    private fun serializeConfig(c: EffectConfig): String {
        return JSONObject().apply {
            put("autoM", c.autoMasteringEnabled)
            put("viOn", c.vocalInstEnabled); put("vfAmt", c.vocalFocusAmount)
            put("deAmt", c.deEsserAmount); put("mpAmt", c.midPresenceAmount)
            put("icAmt", c.instClarityAmount); put("swAmt", c.stereoWidthAmount)
            put("twAmt", c.tubeWarmthAmount)
            put("lrOn", c.liveRealismEnabled); put("lrAmt", c.liveRealismAmount)
            put("taMs", c.carTimeAlignMs); put("mbOn", c.multibandCompEnabled)
            put("aiOn", c.aiRestoreEnabled); put("aiAmt", c.aiRestoreAmount)
            put("stOn", c.stage3dEnabled); put("stAmt", c.stage3dAmount)
            put("trOn", c.transientAnalogEnabled); put("trAmt", c.transientAnalogAmount)
            put("bsOn", c.bassEnabled); put("bsAmt", c.bassAmount); put("pbAmt", c.punchBassAmount)
            put("sbxOn", c.superBassXEnabled); put("sbxAmt", c.superBassXAmount)
            put("crOn", c.carizerEnabled); put("crAmt", c.carizerAmount)
            put("cnOn", c.concertEnabled); put("cnAmt", c.concertAmount)
            put("ecOn", c.echoEnabled); put("ecAmt", c.echoAmount)
            put("8dOn", c.audio8dEnabled); put("8dSpd", c.audio8dSpeed); put("8dDep", c.audio8dDepth)
            put("lufs", c.lufsNormEnabled)
            put("brate", c.bitrateKbps)
        }.toString()
    }
    private fun deserializeConfig(jsonStr: String): EffectConfig {
        return try {
            val j = JSONObject(jsonStr)
            EffectConfig(
                autoMasteringEnabled = j.optBoolean("autoM", true),
                vocalInstEnabled = j.optBoolean("viOn", true),
                vocalFocusAmount = j.optDouble("vfAmt", 0.72).toFloat(),
                deEsserAmount = j.optDouble("deAmt", 0.60).toFloat(),
                midPresenceAmount = j.optDouble("mpAmt", 0.58).toFloat(),
                instClarityAmount = j.optDouble("icAmt", 0.70).toFloat(),
                stereoWidthAmount = j.optDouble("swAmt", 0.65).toFloat(),
                tubeWarmthAmount = j.optDouble("twAmt", 0.52).toFloat(),
                liveRealismEnabled = j.optBoolean("lrOn", true),
                liveRealismAmount = j.optDouble("lrAmt", 0.62).toFloat(),
                carTimeAlignMs = j.optDouble("taMs", 1.40).toFloat(),
                multibandCompEnabled = j.optBoolean("mbOn", true),
                aiRestoreEnabled = j.optBoolean("aiOn", true),
                aiRestoreAmount = j.optDouble("aiAmt", 0.78).toFloat(),
                stage3dEnabled = j.optBoolean("stOn", true),
                stage3dAmount = j.optDouble("stAmt", 0.68).toFloat(),
                transientAnalogEnabled = j.optBoolean("trOn", true),
                transientAnalogAmount = j.optDouble("trAmt", 0.58).toFloat(),
                bassEnabled = j.optBoolean("bsOn", true),
                bassAmount = j.optDouble("bsAmt", 0.48).toFloat(),
                punchBassAmount = j.optDouble("pbAmt", 0.50).toFloat(),
                superBassXEnabled = j.optBoolean("sbxOn", false),
                superBassXAmount = j.optDouble("sbxAmt", 0.62).toFloat(),
                carizerEnabled = j.optBoolean("crOn", true),
                carizerAmount = j.optDouble("crAmt", 0.62).toFloat(),
                concertEnabled = j.optBoolean("cnOn", false),
                concertAmount = j.optDouble("cnAmt", 0.22).toFloat(),
                echoEnabled = j.optBoolean("ecOn", false),
                echoAmount = j.optDouble("ecAmt", 0.25).toFloat(),
                audio8dEnabled = j.optBoolean("8dOn", false),
                audio8dSpeed = j.optDouble("8dSpd", 0.32).toFloat(),
                audio8dDepth = j.optDouble("8dDep", 0.85).toFloat(),
                lufsNormEnabled = j.optBoolean("lufs", true),
                bitrateKbps = j.optInt("brate", 320)
            )
        } catch (_: Exception) {
            EffectConfig()
        }
    }
}