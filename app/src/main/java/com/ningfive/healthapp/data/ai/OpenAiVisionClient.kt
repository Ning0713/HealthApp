package com.ningfive.healthapp.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

class OpenAiVisionClient {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun buildChatCompletionsUrl(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            "接口地址必须以 https:// 或 http:// 开头"
        }
        return if (trimmed.endsWith("/chat/completions", ignoreCase = true)) {
            trimmed
        } else {
            "$trimmed/chat/completions"
        }
    }

    suspend fun analyzeImage(
        config: AiVisionConfig,
        mode: AiScanMode,
        imageDataUrl: String,
        userHint: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("尚未配置 AI 视觉 API Key，请先前往「我的 → AI 视觉识图配置」填入密钥。")
            )
        }
        val payload = buildJsonObject {
            put("model", config.modelName.trim())
            put("temperature", 0.2)
            put("max_tokens", 1600)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "system")
                    put("content", AiVisionPrompts.systemPromptFor(mode))
                }
                addJsonObject {
                    put("role", "user")
                    putJsonArray("content") {
                        addJsonObject {
                            put("type", "text")
                            put("text", AiVisionPrompts.userPromptFor(mode, userHint))
                        }
                        addJsonObject {
                            put("type", "image_url")
                            putJsonObject("image_url") {
                                put("url", imageDataUrl)
                            }
                        }
                    }
                }
            }
        }
        executeChatRequest(config, payload.toString(), readTimeoutMs = 50_000)
    }

    suspend fun analyzeText(
        config: AiVisionConfig,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("尚未配置 AI API Key，请先前往「我的 → AI 视觉识图接口」填入密钥。")
            )
        }
        val payload = buildJsonObject {
            put("model", config.modelName.trim())
            put("temperature", 0.2)
            put("max_tokens", 1000)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                }
                addJsonObject {
                    put("role", "user")
                    put("content", userPrompt)
                }
            }
        }
        executeChatRequest(config, payload.toString(), readTimeoutMs = 35_000)
    }

    suspend fun analyzeFoodByText(
        config: AiVisionConfig,
        description: String
    ): Result<AiGeneratedFoodResult> {
        if (description.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("请输入要分析的食物描述"))
        }
        return analyzeText(
            config = config,
            systemPrompt = AiVisionPrompts.textFoodSystemPrompt(),
            userPrompt = AiVisionPrompts.textFoodUserPrompt(description)
        ).mapCatching { raw ->
            AiVisionResponseParser.parseGeneratedFoodResult(raw)
        }
    }

    suspend fun analyzeExerciseByText(
        config: AiVisionConfig,
        description: String
    ): Result<AiGeneratedExerciseResult> {
        if (description.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("请输入要分析的运动描述"))
        }
        return analyzeText(
            config = config,
            systemPrompt = AiVisionPrompts.textExerciseSystemPrompt(),
            userPrompt = AiVisionPrompts.textExerciseUserPrompt(description)
        ).mapCatching { raw ->
            AiVisionResponseParser.parseGeneratedExerciseResult(raw)
        }
    }

    suspend fun testConnection(config: AiVisionConfig): Result<String> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("请先填写 Base URL、模型名称与 API Key")
            )
        }
        val started = System.currentTimeMillis()
        val payload = buildJsonObject {
            put("model", config.modelName.trim())
            put("temperature", 0.0)
            put("max_tokens", 16)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    put("content", "请仅回复 OK")
                }
            }
        }
        executeChatRequest(config, payload.toString(), readTimeoutMs = 20_000).map {
            val elapsed = System.currentTimeMillis() - started
            "连接成功！模型 ${config.modelName.trim()} 响应正常（${elapsed} ms）"
        }
    }

    private fun executeChatRequest(
        config: AiVisionConfig,
        requestBody: String,
        readTimeoutMs: Int
    ): Result<String> = runCatching {
        val endpoint = buildChatCompletionsUrl(config.baseUrl)
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = readTimeoutMs
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer ${config.apiKey.trim()}")
        }
        try {
            conn.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(requestBody)
            }
            val statusCode = conn.responseCode
            val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (statusCode !in 200..299) {
                throw IllegalStateException(formatHttpError(statusCode, responseText, config.modelName))
            }
            extractAssistantContent(responseText)
        } finally {
            conn.disconnect()
        }
    }.recoverCatching { err ->
        when (err) {
            is SocketTimeoutException -> throw IllegalStateException("AI 响应超时，请稍后重试或检查网络状态。")
            is UnknownHostException -> throw IllegalStateException("无法解析服务器地址，请检查网络连接或 Base URL。")
            else -> throw err
        }
    }

    internal fun extractAssistantContent(responseBody: String): String {
        val root = json.parseToJsonElement(responseBody).jsonObject
        val choices = root["choices"]?.jsonArray
            ?: throw IllegalStateException("AI 接口返回中缺少 choices 字段")
        val first = choices.firstOrNull()?.jsonObject
            ?: throw IllegalStateException("AI 接口未返回候选结果")
        val message = first["message"]?.jsonObject
            ?: throw IllegalStateException("AI 接口未返回 message 内容")
        val contentEl = message["content"]
            ?: throw IllegalStateException("AI 接口返回内容为空")

        return when (contentEl) {
            is JsonArray -> contentEl.mapNotNull { part ->
                (part as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull
            }.joinToString("\n")
            else -> contentEl.jsonPrimitive.contentOrNull.orEmpty()
        }.ifBlank {
            throw IllegalStateException("AI 返回文本为空，请重试")
        }
    }

    private fun formatHttpError(statusCode: Int, responseBody: String, modelName: String): String {
        val providerMsg = runCatching {
            val root = json.parseToJsonElement(responseBody).jsonObject
            val errObj = root["error"] as? JsonObject
            errObj?.get("message")?.jsonPrimitive?.contentOrNull
                ?: root["message"]?.jsonPrimitive?.contentOrNull
        }.getOrNull().orEmpty().trim()

        val shortProvider = providerMsg.take(140)
        return when (statusCode) {
            401 -> "API Key 无效或已过期（HTTP 401），请检查密钥是否正确。"
            402 -> "账户余额不足或额度已用尽（HTTP 402），请前往服务商控制台确认余额。"
            403 -> "无权调用该模型或接口（HTTP 403）。${if (shortProvider.isNotBlank()) "详情：$shortProvider" else ""}"
            404 -> "接口地址或模型「$modelName」不存在（HTTP 404），请检查 Base URL 与模型名称。"
            429 -> "请求过于频繁或触发限流（HTTP 429），请稍后再试。"
            400 -> {
                val lower = shortProvider.lowercase()
                val visionHint = if ("image" in lower || "vision" in lower || "multimodal" in lower || "unknown variant" in lower) {
                    "提示：当前模型「$modelName」可能不支持图片输入，请改用支持视觉的模型（如 deepseek-flash / qwen2.5-vl / glm-4v-flash）。"
                } else ""
                "请求参数被拒绝（HTTP 400）：$shortProvider $visionHint".trim()
            }
            in 500..599 -> "AI 服务端暂时异常（HTTP $statusCode），请稍后重试。"
            else -> "AI 请求失败（HTTP $statusCode）${if (shortProvider.isNotBlank()) "：$shortProvider" else ""}"
        }
    }
}
