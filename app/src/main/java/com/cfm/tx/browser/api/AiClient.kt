package com.cfm.tx.browser.api

import com.cfm.tx.browser.data.AiSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import com.cfm.tx.browser.logW

class AiError(message: String, val code: Int = 0) : Exception(message)

/**
 * OpenAI 兼容的对话客户端：只做「一问一答」，不落盘会话、不记密钥。
 * 请求链路完全在设备上，App 本身不经过任何中转服务器。
 */
class AiClient(private val settings: AiSettings) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun ask(system: String, user: String): String = withContext(Dispatchers.IO) {
        if (!settings.configured) throw AiError("还没配置大模型。到设置里填 Base URL、模型名和密钥。")

        val payload = JSONObject()
            .put("model", settings.model.value)
            .put("temperature", 0.3)
            .put("max_tokens", 1400)
            .put("stream", false)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", user)),
            )

        val request = Request.Builder()
            .url(endpoint())
            .header("Authorization", "Bearer ${settings.key}")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            client.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw AiError(mapError(resp.code, text), resp.code)
                val obj = JSONObject(text)
                val content = obj.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                if (content.isBlank()) throw AiError("模型返回为空，检查一下模型名是否正确")
                content.trim()
            }
        } catch (e: AiError) {
            throw e
        } catch (e: Exception) {
            logW("AI 请求", e)
            throw AiError("请求失败：${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun endpoint(): String {
        val base = settings.baseUrl.value.trimEnd('/')
        return if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
    }

    private fun mapError(code: Int, body: String): String = when (code) {
        401, 403 -> "密钥无效或没有权限（$code）"
        404 -> "接口地址不对：Base URL 应该形如 https://服务地址/v1"
        402 -> "账户余额或额度不足"
        429 -> "请求太频繁，稍等再试"
        in 500..599 -> "模型服务端出错（$code）"
        else -> "请求被拒绝（$code）：${body.take(160)}"
    }
}
