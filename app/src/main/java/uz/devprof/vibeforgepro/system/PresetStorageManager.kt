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
                autoMasteringEnabled = true, vocalInstEnabled = true, graphicEqEnabled = true,
                transientAnalogEnabled = true, bassEnabled = true, superBassXEnabled = false,
                carizerEnabled = false, stage3dEnabled = true, concertEnabled = false,
                echoEnabled = false, audio8dEnabled = false, lufsNormEnabled = true,
                vocalFocusAmount = 0.72f, deEsserAmount = 0.60f, midPresenceAmount = 0.60f,
                instClarityAmount = 0.72f, stereoWidthAmount = 0.68f, tubeWarmthAmount = 0.55f,
                eqBandsDb = listOf(2.0f, 1.5f, 0.5f, -1.0f, 0.0f, 1.0f, 2.0f, 2.5f, 2.0f, 1.5f),
                transientAnalogAmount = 0.65f, bassAmount = 0.48f, punchBassAmount = 0.50f,
                stage3dAmount = 0.72f, bypassOriginal = false, bitrateKbps = 320
            )
        ),
        AudioPreset(
            "carrozzeria_stage", "🎛 Carrozzeria DSP Avto Sahna", false,
            EffectConfig(
                autoMasteringEnabled = true, vocalInstEnabled = true, graphicEqEnabled = true,
                transientAnalogEnabled = true, bassEnabled = true, superBassXEnabled = true,
                carizerEnabled = true, stage3dEnabled = true, concertEnabled = false,
                echoEnabled = false, audio8dEnabled = false, lufsNormEnabled = true,
                vocalFocusAmount = 0.76f, deEsserAmount = 0.62f, midPresenceAmount = 0.65f,
                instClarityAmount = 0.75f, stereoWidthAmount = 0.74f, tubeWarmthAmount = 0.50f,
                eqBandsDb = listOf(3.5f, 3.0f, 1.5f, -2.0f, 0.5f, 1.5f, 2.5f, 2.5f, 2.0f, 1.5f),
                transientAnalogAmount = 0.68f, bassAmount = 0.52f, punchBassAmount = 0.60f,
                superBassXAmount = 0.65f, carizerAmount = 0.70f, stage3dAmount = 0.75f,
                bypassOriginal = false, bitrateKbps = 320
            )
        ),
        AudioPreset(
            "8d_ultra_clear", "🎧 8D Ultra Aniq 360° Aylanish", false,
            EffectConfig(
                autoMasteringEnabled = true, vocalInstEnabled = true, graphicEqEnabled = true,
                transientAnalogEnabled = true, bassEnabled = true, superBassXEnabled = false,
                carizerEnabled = false, stage3dEnabled = true, concertEnabled = true,
                echoEnabled = false, audio8dEnabled = true, lufsNormEnabled = true,
                vocalFocusAmount = 0.74f, deEsserAmount = 0.60f, midPresenceAmount = 0.60f,
                instClarityAmount = 0.76f, stereoWidthAmount = 0.75f, tubeWarmthAmount = 0.52f,
                eqBandsDb = listOf(2.5f, 2.0f, 0.5f, -1.0f, 0.0f, 1.2f, 2.2f, 2.8f, 2.5f, 2.0f),
                transientAnalogAmount = 0.60f, bassAmount = 0.50f, punchBassAmount = 0.50f,
                stage3dAmount = 0.75f, concertAmount = 0.22f, audio8dSpeed = 0.34f,
                audio8dDepth = 0.92f, bypassOriginal = false, bitrateKbps = 320
            )
        ),
        AudioPreset(
            "vocal_crystal", "🎤 Kristall Vokal + Toza Mid", false,
            EffectConfig(
                autoMasteringEnabled = true, vocalInstEnabled = true, graphicEqEnabled = true,
                transientAnalogEnabled = true, bassEnabled = true, superBassXEnabled = false,
                carizerEnabled = false, stage3dEnabled = true, concertEnabled = false,
                echoEnabled = true, audio8dEnabled = false, lufsNormEnabled = true,
                vocalFocusAmount = 0.85f, deEsserAmount = 0.70f, midPresenceAmount = 0.68f,
                instClarityAmount = 0.72f, stereoWidthAmount = 0.65f, tubeWarmthAmount = 0.60f,
                eqBandsDb = listOf(1.0f, 0.5f, 0.0f, -1.5f, 1.0f, 2.5f, 3.5f, 2.5f, 2.0f, 1.5f),
                transientAnalogAmount = 0.58f, bassAmount = 0.40f, punchBassAmount = 0.42f,
                stage3dAmount = 0.68f, echoAmount = 0.25f, bypassOriginal = false, bitrateKbps = 320
            )
        ),
        AudioPreset(
            "smart_sub_punch", "🔊 Smart Sub-Bass + Punch Zarba", false,
            EffectConfig(
                autoMasteringEnabled = true, vocalInstEnabled = true, graphicEqEnabled = true,
                transientAnalogEnabled = true, bassEnabled = true, superBassXEnabled = true,
                carizerEnabled = true, stage3dEnabled = true, concertEnabled = false,
                echoEnabled = false, audio8dEnabled = false, lufsNormEnabled = true,
                vocalFocusAmount = 0.70f, deEsserAmount = 0.60f, midPresenceAmount = 0.58f,
                instClarityAmount = 0.70f, stereoWidthAmount = 0.68f, tubeWarmthAmount = 0.50f,
                eqBandsDb = listOf(4.5f, 4.0f, 2.5f, -2.0f, 0.0f, 1.0f, 1.8f, 2.0f, 1.5f, 1.0f),
                transientAnalogAmount = 0.66f, bassAmount = 0.56f, punchBassAmount = 0.66f,
                superBassXAmount = 0.72f, carizerAmount = 0.60f, stage3dAmount = 0.68f,
                bypassOriginal = false, bitrateKbps = 320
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
            put("eqOn", c.graphicEqEnabled)
            put("eqArr", JSONArray(c.eqBandsDb))
            put("trOn", c.transientAnalogEnabled); put("trAmt", c.transientAnalogAmount)
            put("bsOn", c.bassEnabled); put("bsAmt", c.bassAmount); put("pbAmt", c.punchBassAmount)
            put("sbxOn", c.superBassXEnabled); put("sbxAmt", c.superBassXAmount)
            put("crOn", c.carizerEnabled); put("crAmt", c.carizerAmount)
            put("stOn", c.stage3dEnabled); put("stAmt", c.stage3dAmount)
            put("cnOn", c.concertEnabled); put("cnAmt", c.concertAmount)
            put("ecOn", c.echoEnabled); put("ecAmt", c.echoAmount)
            put("8dOn", c.audio8dEnabled); put("8dSpd", c.audio8dSpeed); put("8dDep", c.audio8dDepth)
            put("lufs", c.lufsNormEnabled); put("brate", c.bitrateKbps)
        }.toString()
    }

    private fun deserializeConfig(jsonStr: String): EffectConfig {
        return try {
            val j = JSONObject(jsonStr)
            val eqList = mutableListOf<Float>()
            val arr = j.optJSONArray("eqArr")
            for (i in 0 until 10) {
                eqList.add(arr?.optDouble(i, 0.0)?.toFloat() ?: 0f)
            }
            EffectConfig(
                autoMasteringEnabled = j.optBoolean("autoM", true),
                vocalInstEnabled = j.optBoolean("viOn", true),
                vocalFocusAmount = j.optDouble("vfAmt", 0.72).toFloat(),
                deEsserAmount = j.optDouble("deAmt", 0.60).toFloat(),
                midPresenceAmount = j.optDouble("mpAmt", 0.58).toFloat(),
                instClarityAmount = j.optDouble("icAmt", 0.70).toFloat(),
                stereoWidthAmount = j.optDouble("swAmt", 0.65).toFloat(),
                tubeWarmthAmount = j.optDouble("twAmt", 0.52).toFloat(),
                graphicEqEnabled = j.optBoolean("eqOn", true),
                eqBandsDb = eqList,
                transientAnalogEnabled = j.optBoolean("trOn", true),
                transientAnalogAmount = j.optDouble("trAmt", 0.65).toFloat(),
                bassEnabled = j.optBoolean("bsOn", true),
                bassAmount = j.optDouble("bsAmt", 0.50).toFloat(),
                punchBassAmount = j.optDouble("pbAmt", 0.52).toFloat(),
                superBassXEnabled = j.optBoolean("sbxOn", false),
                superBassXAmount = j.optDouble("sbxAmt", 0.65).toFloat(),
                carizerEnabled = j.optBoolean("crOn", true),
                carizerAmount = j.optDouble("crAmt", 0.65).toFloat(),
                stage3dEnabled = j.optBoolean("stOn", true),
                stage3dAmount = j.optDouble("stAmt", 0.72).toFloat(),
                concertEnabled = j.optBoolean("cnOn", false),
                concertAmount = j.optDouble("cnAmt", 0.24).toFloat(),
                echoEnabled = j.optBoolean("ecOn", false),
                echoAmount = j.optDouble("ecAmt", 0.25).toFloat(),
                audio8dEnabled = j.optBoolean("8dOn", false),
                audio8dSpeed = j.optDouble("8dSpd", 0.32).toFloat(),
                audio8dDepth = j.optDouble("8dDep", 0.88).toFloat(),
                lufsNormEnabled = j.optBoolean("lufs", true),
                bitrateKbps = j.optInt("brate", 320)
            )
        } catch (_: Exception) {
            EffectConfig()
        }
    }
}