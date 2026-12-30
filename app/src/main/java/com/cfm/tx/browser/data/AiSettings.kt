package com.cfm.tx.browser.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.mutableStateOf
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import com.cfm.tx.browser.logW

/** 用 Android Keystore 里的 AES-GCM 密钥加密 API Key：明文不落盘、不进日志 */
object SecretBox {
    private const val ALIAS = "himi_browser_ai"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    private fun key(): SecretKey? = try {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry
        existing?.secretKey ?: run {
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            gen.init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            gen.generateKey()
        }
    } catch (e: Exception) {
        logW("AI 密钥生成", e)
        null
    }

    fun encrypt(plain: String): String {
        if (plain.isBlank()) return ""
        return try {
            val k = key() ?: return ""
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, k)
            val enc = cipher.doFinal(plain.toByteArray())
            Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + "|" + Base64.encodeToString(enc, Base64.NO_WRAP)
        } catch (e: Exception) {
            logW("AI 密钥加密", e)
            ""
        }
    }

    fun decrypt(data: String): String {
        if (data.isBlank() || !data.contains('|')) return ""
        return try {
            val k = key() ?: return ""
            val (ivB64, bodyB64) = data.split('|', limit = 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                k,
                GCMParameterSpec(128, Base64.decode(ivB64, Base64.NO_WRAP)),
            )
            String(cipher.doFinal(Base64.decode(bodyB64, Base64.NO_WRAP)))
        } catch (e: Exception) {
            logW("AI 密钥解密", e)
            ""
        }
    }
}

/** 大模型接入配置：OpenAI 兼容接口，预设几个常见服务，也能填自己的 */
data class AiPreset(val label: String, val baseUrl: String, val model: String, val note: String)

class AiSettings(ctx: Context) {

    private val sp = ctx.getSharedPreferences("ai_prefs", Context.MODE_PRIVATE)

    val baseUrl = mutableStateOf(sp.getString("base_url", PRESETS[0].baseUrl).orEmpty())
    val model = mutableStateOf(sp.getString("model", PRESETS[0].model).orEmpty())

    private val _key = mutableStateOf(SecretBox.decrypt(sp.getString("api_key", "").orEmpty()))
    val keyState = _key
    val key: String get() = _key.value

    val configured: Boolean
        get() = baseUrl.value.isNotBlank() && model.value.isNotBlank() && key.isNotBlank()

    fun save(base: String, model: String, apiKey: String) {
        baseUrl.value = base.trim().trimEnd('/')
        this.model.value = model.trim()
        _key.value = apiKey.trim()
        sp.edit()
            .putString("base_url", baseUrl.value)
            .putString("model", this.model.value)
            .putString("api_key", SecretBox.encrypt(apiKey.trim()))
            .apply()
    }

    fun clearKey() {
        _key.value = ""
        sp.edit().putString("api_key", "").apply()
    }

    companion object {
        /** 只是预设，用户随时可改成自己的地址与模型 */
        val PRESETS = listOf(
            AiPreset(
                label = "SCNet 超算互联网",
                baseUrl = "https://api.scnet.cn/api/llm/v1",
                model = "DeepSeek-R1-Distill-Qwen-32B",
                note = "账号自带免费额度，OpenAI 兼容",
            ),
            AiPreset(
                label = "本地 Ollama",
                baseUrl = "http://127.0.0.1:11434/v1",
                model = "qwen2.5:7b",
                note = "跑在自家电脑/NAS 上，注意手机要能访问到",
            ),
            AiPreset(
                label = "任意 OpenAI 兼容",
                baseUrl = "https://",
                model = "gpt-4o-mini",
                note = "填自己的中转或官方地址，路径到 /v1 为止",
            ),
        )
    }
}
