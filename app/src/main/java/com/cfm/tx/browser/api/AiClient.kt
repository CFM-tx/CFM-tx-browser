package com.cfm.tx.browser.api

import com.cfm.tx.browser.data.AiSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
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
        .readTimeout(120, TimeUnit.SECONDS)
        .callTimeout(180, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun ask(system: String, user: String): String {
        val builder = StringBuilder()
        stream(system, user).collect { builder.append(it) }
        return builder.toString()
    }

    /** 流式输出：SSE 逐段返回；服务端不支持 stream 时自动回退一次性响应。 */
    fun stream(system: String, user: String): Flow<String> = flow {
        if (!settings.configured) throw AiError("还没配置大模型。到设置里填 Base URL、模型名和密钥。")

        val payload = JSONObject()
            .put("model", settings.model.value)
            .put("temperature", 0.3)
            .put("max_tokens", 1800)
            .put("stream", true)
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
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val text = resp.body?.string().orEmpty()
                    throw AiError(mapError(resp.code, text), resp.code)
                }
                val body = resp.body ?: throw AiError("模型没有返回内容")
                val contentType = resp.header("Content-Type").orEmpty()
                if (contentType.contains("text/event-stream", ignoreCase = true)) {
                    var buffer = StringBuilder()
                    body.source().use { source ->
                        while (!source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            if (line.isBlank()) {
                                val chunk = parseSse(buffer)
                                buffer.setLength(0)
                                if (chunk.isNotBlank()) emit(chunk)
                                continue
                            }
                            if (line.startsWith("data:", ignoreCase = true)) {
                                buffer.append(line.substringAfter(':').trim())
                            }
                        }
                        val chunk = parseSse(buffer)
                        if (chunk.isNotBlank()) emit(chunk)
                    }
                } else {
                    val text = body.string()
                    val content = parseMessage(text)
                    if (content.isBlank()) throw AiError("模型返回为空，检查一下模型名是否正确")
                    emit(content.trim())
                }
            }
        } catch (e: AiError) {
            throw e
        } catch (e: Exception) {
            logW("AI 请求", e)
            throw AiError("请求失败：${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun parseSse(buffer: StringBuilder): String {
        val data = buffer.toString().trim()
        if (data.isBlank() || data == "[DONE]") return ""
        return runCatching {
            val obj = JSONObject(data)
            obj.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("delta")
                ?.optString("content")
                .orEmpty()
        }.getOrDefault("")
    }

    private fun parseMessage(text: String): String =
        JSONObject(text).optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            .orEmpty()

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
