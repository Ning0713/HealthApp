package com.ningfive.healthapp.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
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

internal data class HttpCallResult(
    val statusCode: Int,
    val body: String
)

internal data class ExtractedChatResponse(
    val content: String,
    val reasoningContent: String = "",
    val finishReason: String? = null,
    val refusal: String? = null
)

internal enum class ThinkingControl {
    NONE,
    REASONING_EFFORT_LOW,
    REASONING_EFFORT_NONE,
    THINKING_DISABLED_OBJECT,
    ENABLE_THINKING_FALSE
}

internal data class ChatRequestOptions(
    val maxTokens: Int?,
    val useMaxCompletionTokens: Boolean = false,
    val temperature: Double?,
    val thinkingControl: ThinkingControl = ThinkingControl.NONE,
    val extraUserNudge: String? = null
)

class OpenAiVisionClient internal constructor(
    private val httpTransport: (endpoint: String, apiKey: String, requestBody: String, readTimeoutMs: Int) -> HttpCallResult,
    private val retryDelayMs: Long = 350L
) {

    constructor() : this(httpTransport = ::defaultHttpTransport, retryDelayMs = 350L)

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
        val sysPrompt = AiVisionPrompts.systemPromptFor(mode)
        val usrPrompt = AiVisionPrompts.userPromptFor(mode, userHint)
        executeWithEmptyRecovery(
            config = config,
            readTimeoutMs = 90_000,
            expectJson = true,
            allowTopLevelArray = (mode == AiScanMode.MEAL_CALORIE || mode == AiScanMode.WORKOUT_CAPTURE),
            payloadBuilder = { options ->
                buildMultimodalPayload(
                    modelName = config.modelName.trim(),
                    systemPrompt = sysPrompt,
                    userPrompt = appendNudge(usrPrompt, options.extraUserNudge),
                    imageDataUrl = imageDataUrl,
                    options = options
                )
            }
        )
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
        executeWithEmptyRecovery(
            config = config,
            readTimeoutMs = 60_000,
            expectJson = true,
            allowTopLevelArray = false,
            payloadBuilder = { options ->
                buildTextPayload(
                    modelName = config.modelName.trim(),
                    systemPrompt = systemPrompt,
                    userPrompt = appendNudge(userPrompt, options.extraUserNudge),
                    options = options
                )
            }
        )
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
        executeWithEmptyRecovery(
            config = config,
            readTimeoutMs = 25_000,
            expectJson = false,
            allowTopLevelArray = false,
            payloadBuilder = { options ->
                buildTextPayload(
                    modelName = config.modelName.trim(),
                    systemPrompt = null,
                    userPrompt = appendNudge("请仅回复 OK", options.extraUserNudge),
                    options = options
                )
            }
        ).map {
            val elapsed = System.currentTimeMillis() - started
            "连接成功！模型 ${config.modelName.trim()} 响应正常（${elapsed} ms）"
        }
    }

    private suspend fun executeWithEmptyRecovery(
        config: AiVisionConfig,
        readTimeoutMs: Int,
        expectJson: Boolean,
        allowTopLevelArray: Boolean,
        payloadBuilder: (ChatRequestOptions) -> String
    ): Result<String> = runCatching {
        val initialOptions = ChatRequestOptions(
            maxTokens = resolveInitialMaxTokens(config.modelName, forConnectionTest = !expectJson),
            temperature = if (expectJson) 0.2 else 0.0,
            thinkingControl = initialThinkingControl(config)
        )

        val firstRes = executeWithParamCompat(config, initialOptions, readTimeoutMs, payloadBuilder)
        val firstExtracted = extractChatResponse(firstRes.body)

        if (!firstExtracted.refusal.isNullOrBlank()) {
            throw IllegalStateException("模型拒绝了本次请求：${firstExtracted.refusal.take(160)}")
        }
        if (isUsableResponse(firstExtracted.content, expectJson, allowTopLevelArray)) {
            return@runCatching firstExtracted.content
        }
        if (firstExtracted.content.isBlank() && isSafetyBlocked(firstExtracted.finishReason)) {
            throw IllegalStateException(
                "内容触发了模型安全过滤（${firstExtracted.finishReason}），请调整描述或重新清晰拍摄后重试。"
            )
        }

        // Attempt 2: automatic recovery for reasoning token exhaustion (finish_reason=length),
        // transient empty replies, thinking-only outputs, or truncated JSON.
        if (retryDelayMs > 0L) {
            delay(retryDelayMs)
        }
        val hitLength = firstExtracted.finishReason.equals("length", ignoreCase = true) ||
            firstExtracted.finishReason.equals("max_tokens", ignoreCase = true)
        val retryOptions = ChatRequestOptions(
            maxTokens = resolveRetryMaxTokens(
                modelName = config.modelName,
                previousMaxTokens = initialOptions.maxTokens,
                forConnectionTest = !expectJson
            ),
            temperature = if (hitLength) 0.1 else 0.3,
            thinkingControl = retryThinkingControl(config, initialOptions.thinkingControl),
            extraUserNudge = if (expectJson) {
                "重要提醒：请跳过冗长思考过程，切勿返回空内容，请立即直接输出完整、紧凑且合法的 JSON 对象。"
            } else {
                "请不要输出思考过程，直接回复 OK。"
            }
        )

        val secondResResult = runCatching {
            executeWithParamCompat(config, retryOptions, readTimeoutMs, payloadBuilder)
        }
        val secondRes = secondResResult.getOrElse { retryErr ->
            if (expectJson) {
                AiVisionResponseParser.tryExtractLastValidJsonObject(firstExtracted.reasoningContent)?.let {
                    return@runCatching it
                }
            }
            throw retryErr
        }
        val secondExtracted = extractChatResponse(secondRes.body)

        if (!secondExtracted.refusal.isNullOrBlank()) {
            throw IllegalStateException("模型拒绝了本次请求：${secondExtracted.refusal.take(160)}")
        }
        if (isUsableResponse(secondExtracted.content, expectJson, allowTopLevelArray)) {
            return@runCatching secondExtracted.content
        }

        // Last-resort salvage: some reasoning models/proxies emit the complete JSON inside reasoning_content
        if (expectJson) {
            AiVisionResponseParser.tryExtractLastValidJsonObject(secondExtracted.reasoningContent)?.let {
                return@runCatching it
            }
            AiVisionResponseParser.tryExtractLastValidJsonObject(firstExtracted.reasoningContent)?.let {
                return@runCatching it
            }
        } else {
            if (secondExtracted.reasoningContent.isNotBlank() || firstExtracted.reasoningContent.isNotBlank()) {
                return@runCatching "OK"
            }
        }

        throw IllegalStateException(formatUnusableResponseError(config, secondExtracted, firstExtracted, expectJson))
    }.recoverCatching { err ->
        when (err) {
            is SocketTimeoutException -> throw IllegalStateException("AI 响应超时，请稍后重试或检查网络状态。")
            is UnknownHostException -> throw IllegalStateException("无法解析服务器地址，请检查网络连接或 Base URL。")
            else -> throw err
        }
    }

    private fun executeWithParamCompat(
        config: AiVisionConfig,
        initialOptions: ChatRequestOptions,
        readTimeoutMs: Int,
        payloadBuilder: (ChatRequestOptions) -> String
    ): HttpCallResult {
        val endpoint = buildChatCompletionsUrl(config.baseUrl)
        val apiKey = config.apiKey.trim()
        var currentOptions = initialOptions

        repeat(4) { attemptIdx ->
            val payload = payloadBuilder(currentOptions)
            val result = httpTransport(endpoint, apiKey, payload, readTimeoutMs)
            if (result.statusCode in 200..299) {
                return result
            }
            if (result.statusCode == 400 && attemptIdx < 3) {
                val downgraded = downgradeOptionsOnHttp400(currentOptions, result.body)
                if (downgraded != null) {
                    currentOptions = downgraded
                    return@repeat
                }
            }
            throw IllegalStateException(formatHttpError(result.statusCode, result.body, config.modelName))
        }
        throw IllegalStateException("AI 请求参数协商失败，请检查模型名称与接口配置。")
    }

    internal fun downgradeOptionsOnHttp400(
        current: ChatRequestOptions,
        errorBody: String
    ): ChatRequestOptions? {
        val lower = errorBody.lowercase()
        // 1. Strip optional thinking-control hint first if provider rejected unknown/unsupported fields
        if (current.thinkingControl != ThinkingControl.NONE &&
            (
                "thinking" in lower ||
                    "reasoning" in lower ||
                    "unknown" in lower ||
                    "unrecognized" in lower ||
                    "extra" in lower ||
                    "not supported" in lower ||
                    "unsupported" in lower ||
                    "invalid" in lower
                )
        ) {
            return current.copy(thinkingControl = ThinkingControl.NONE)
        }
        // 2. OpenAI o-series / gpt-5 requiring max_completion_tokens instead of max_tokens
        if (!current.useMaxCompletionTokens && current.maxTokens != null && "max_completion_tokens" in lower) {
            return current.copy(useMaxCompletionTokens = true)
        }
        // 3. Model enforces a lower max_tokens ceiling (e.g., 1024 or 2048) -> parse cap or omit max_tokens
        if (current.maxTokens != null && ("max_tokens" in lower || "max_completion_tokens" in lower)) {
            val parsedCap = extractMaxTokensCapFromError(errorBody)
            val nextCap = if (parsedCap != null && parsedCap < current.maxTokens) parsedCap else null
            return current.copy(maxTokens = nextCap)
        }
        // 4. Models disallowing non-default temperature
        if (current.temperature != null && "temperature" in lower) {
            return current.copy(temperature = null)
        }
        return null
    }

    private fun extractMaxTokensCapFromError(errorBody: String): Int? {
        val patterns = listOf(
            Regex("\\[\\s*\\d+\\s*,\\s*(\\d{3,5})\\s*]"),
            Regex("(?:<=|less than or equal to|at most|maximum(?:\\s+is)?|max(?:\\s+is)?)\\s*(\\d{3,5})", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val found = regex.find(errorBody)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (found != null && found in 256..4096) return found
        }
        return null
    }

    private fun isUsableResponse(
        content: String,
        expectJson: Boolean,
        allowTopLevelArray: Boolean
    ): Boolean {
        if (content.isBlank()) return false
        if (!expectJson) return true
        return AiVisionResponseParser.hasValidJsonPayload(content, allowTopLevelArray)
    }

    private fun isSafetyBlocked(finishReason: String?): Boolean {
        val lower = finishReason?.trim()?.lowercase().orEmpty()
        return lower in setOf("content_filter", "safety", "recitation", "prohibited_content", "blocklist")
    }

    private fun formatUnusableResponseError(
        config: AiVisionConfig,
        latest: ExtractedChatResponse,
        previous: ExtractedChatResponse,
        expectJson: Boolean
    ): String {
        val model = config.modelName.trim()
        val reason = latest.finishReason ?: previous.finishReason
        if (reason.equals("length", ignoreCase = true) || reason.equals("max_tokens", ignoreCase = true)) {
            return "AI 在思考阶段耗尽了输出长度（finish_reason=$reason），未能生成最终结果。请重试，或在「我的 → AI 视觉识图接口」中改用非推理模型。"
        }
        if (isSafetyBlocked(reason)) {
            return "内容触发了模型安全过滤（$reason），请调整描述文字或重新清晰拍摄后重试。"
        }
        if (expectJson && latest.content.isNotBlank()) {
            return "AI 返回内容未包含有效 JSON 格式（模型：$model），请稍后重试。"
        }
        val stateLabel = reason?.takeIf { it.isNotBlank() } ?: "empty"
        return "AI 多次返回空文本（模型：$model，状态：$stateLabel），可能是服务端暂时波动或模型不兼容，请稍后重试或检查模型配置。"
    }

    internal fun isLowTokenCapModel(modelName: String): Boolean {
        val lower = modelName.trim().lowercase()
        return lower == "glm-4v-flash" || lower == "glm-4v" || lower.startsWith("glm-4v-flash")
    }

    internal fun resolveInitialMaxTokens(modelName: String, forConnectionTest: Boolean = false): Int {
        if (forConnectionTest) {
            return if (isLowTokenCapModel(modelName)) 128 else 256
        }
        return if (isLowTokenCapModel(modelName)) 1024 else 4096
    }

    internal fun resolveRetryMaxTokens(
        modelName: String,
        previousMaxTokens: Int?,
        forConnectionTest: Boolean = false
    ): Int {
        if (isLowTokenCapModel(modelName)) {
            return if (forConnectionTest) 256 else 1024
        }
        if (forConnectionTest) return 512
        val prev = previousMaxTokens ?: 4096
        return maxOf(prev * 2, 8192).coerceAtMost(8192)
    }

    internal fun initialThinkingControl(config: AiVisionConfig): ThinkingControl {
        val url = config.baseUrl.lowercase()
        val model = config.modelName.trim().lowercase()
        if ("generativelanguage.googleapis.com" in url && ("gemini-2.5" in model || "gemini-3" in model)) {
            return ThinkingControl.REASONING_EFFORT_LOW
        }
        return ThinkingControl.NONE
    }

    internal fun retryThinkingControl(
        config: AiVisionConfig,
        previous: ThinkingControl
    ): ThinkingControl {
        val url = config.baseUrl.lowercase()
        val model = config.modelName.trim().lowercase()
        return when {
            "generativelanguage.googleapis.com" in url || "gemini-2.5" in model || "gemini-3" in model -> {
                if ("flash" in model && previous == ThinkingControl.REASONING_EFFORT_LOW) {
                    ThinkingControl.REASONING_EFFORT_NONE
                } else {
                    ThinkingControl.REASONING_EFFORT_LOW
                }
            }
            "dashscope.aliyuncs.com" in url ||
                ("siliconflow.cn" in url && ("qwen" in model || "thinking" in model || "qwq" in model)) -> {
                ThinkingControl.ENABLE_THINKING_FALSE
            }
            "volces.com" in url ||
                "api.deepseek.com" in url ||
                ("open.bigmodel.cn" in url && !isLowTokenCapModel(model)) -> {
                ThinkingControl.THINKING_DISABLED_OBJECT
            }
            model.startsWith("o1") || model.startsWith("o3") || model.startsWith("o4") || model.startsWith("gpt-5") -> {
                ThinkingControl.REASONING_EFFORT_LOW
            }
            else -> ThinkingControl.NONE
        }
    }

    private fun appendNudge(prompt: String, nudge: String?): String =
        if (nudge.isNullOrBlank()) prompt else "$prompt\n\n$nudge"

    private fun buildTextPayload(
        modelName: String,
        systemPrompt: String?,
        userPrompt: String,
        options: ChatRequestOptions
    ): String = buildJsonObject {
        put("model", modelName)
        put("stream", false)
        options.temperature?.let { put("temperature", it) }
        options.maxTokens?.let { cap ->
            put(if (options.useMaxCompletionTokens) "max_completion_tokens" else "max_tokens", cap)
        }
        applyThinkingControl(options.thinkingControl)
        putJsonArray("messages") {
            if (!systemPrompt.isNullOrBlank()) {
                addJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                }
            }
            addJsonObject {
                put("role", "user")
                put("content", userPrompt)
            }
        }
    }.toString()

    private fun buildMultimodalPayload(
        modelName: String,
        systemPrompt: String,
        userPrompt: String,
        imageDataUrl: String,
        options: ChatRequestOptions
    ): String = buildJsonObject {
        put("model", modelName)
        put("stream", false)
        options.temperature?.let { put("temperature", it) }
        options.maxTokens?.let { cap ->
            put(if (options.useMaxCompletionTokens) "max_completion_tokens" else "max_tokens", cap)
        }
        applyThinkingControl(options.thinkingControl)
        putJsonArray("messages") {
            addJsonObject {
                put("role", "system")
                put("content", systemPrompt)
            }
            addJsonObject {
                put("role", "user")
                putJsonArray("content") {
                    addJsonObject {
                        put("type", "text")
                        put("text", userPrompt)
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
    }.toString()

    private fun kotlinx.serialization.json.JsonObjectBuilder.applyThinkingControl(control: ThinkingControl) {
        when (control) {
            ThinkingControl.NONE -> Unit
            ThinkingControl.REASONING_EFFORT_LOW -> put("reasoning_effort", "low")
            ThinkingControl.REASONING_EFFORT_NONE -> put("reasoning_effort", "none")
            ThinkingControl.THINKING_DISABLED_OBJECT -> putJsonObject("thinking") { put("type", "disabled") }
            ThinkingControl.ENABLE_THINKING_FALSE -> put("enable_thinking", false)
        }
    }

    internal fun extractChatResponse(responseBody: String): ExtractedChatResponse {
        val trimmed = responseBody.trim()
        if (trimmed.isBlank()) {
            return ExtractedChatResponse(content = "", finishReason = "empty_body")
        }

        // Defensive fallback if an OpenAI-compatible relay forces SSE streaming even when stream=false
        if (!trimmed.startsWith("{") && trimmed.lineSequence().any { it.trimStart().startsWith("data:") }) {
            return extractSseResponse(trimmed)
        }

        val root = runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrElse {
            throw IllegalStateException("AI 接口返回了非 JSON 响应，请检查接口地址或稍后重试。")
        }

        // Some relays return HTTP 200 with an embedded error object
        val embeddedError = root["error"]
        if (embeddedError != null && embeddedError !is JsonNull) {
            val errMsg = when (embeddedError) {
                is JsonObject -> embeddedError["message"]?.asPlainText()
                    ?: embeddedError["msg"]?.asPlainText()
                    ?: embeddedError.toString()
                else -> embeddedError.asPlainText()
            }.trim().take(160)
            throw IllegalStateException("AI 服务端返回错误：${errMsg.ifBlank { "未知错误" }}")
        }

        val choices = root["choices"] as? JsonArray
        if (choices != null) {
            val first = choices.firstOrNull() as? JsonObject
                ?: return ExtractedChatResponse(content = "", finishReason = "empty_choices")

            val finishReason = first["finish_reason"]?.asPlainText()?.takeIf { it.isNotBlank() }
            val message = (first["message"] as? JsonObject) ?: (first["delta"] as? JsonObject)

            val contentParts = mutableListOf<String>()
            val reasoningParts = mutableListOf<String>()

            if (message != null) {
                collectContentElement(message["content"], contentParts, reasoningParts)
                if (contentParts.isEmpty()) {
                    message["text"]?.asPlainText()?.takeIf { it.isNotBlank() }?.let { contentParts += it }
                }
                if (contentParts.isEmpty()) {
                    extractToolCallArguments(message["tool_calls"])?.let { contentParts += it }
                }
                for (key in listOf("reasoning_content", "reasoning", "thinking", "thought")) {
                    collectReasoningElement(message[key], reasoningParts)
                }
            }
            if (contentParts.isEmpty()) {
                first["text"]?.asPlainText()?.takeIf { it.isNotBlank() }?.let { contentParts += it }
            }

            val refusal = message?.get("refusal")?.asPlainText()?.takeIf { it.isNotBlank() }
            return ExtractedChatResponse(
                content = contentParts.joinToString("\n").trim(),
                reasoningContent = reasoningParts.joinToString("\n").trim(),
                finishReason = finishReason,
                refusal = refusal
            )
        }

        // Fallback for OpenAI Responses API / Anthropic-like proxy shapes
        val outputText = root["output_text"]?.asPlainText()?.trim().orEmpty()
        if (outputText.isNotBlank()) {
            return ExtractedChatResponse(content = outputText, finishReason = root["status"]?.asPlainText())
        }
        val outputArray = root["output"] as? JsonArray
        if (outputArray != null) {
            val parts = mutableListOf<String>()
            val reasoning = mutableListOf<String>()
            outputArray.forEach { el ->
                val obj = el as? JsonObject ?: return@forEach
                collectContentElement(obj["content"], parts, reasoning)
            }
            return ExtractedChatResponse(
                content = parts.joinToString("\n").trim(),
                reasoningContent = reasoning.joinToString("\n").trim(),
                finishReason = root["status"]?.asPlainText()
            )
        }
        val directContent = root["content"]
        if (directContent != null && directContent !is JsonNull) {
            val parts = mutableListOf<String>()
            val reasoning = mutableListOf<String>()
            collectContentElement(directContent, parts, reasoning)
            return ExtractedChatResponse(
                content = parts.joinToString("\n").trim(),
                reasoningContent = reasoning.joinToString("\n").trim(),
                finishReason = root["stop_reason"]?.asPlainText()
            )
        }

        val fallbackMsg = root["message"]?.asPlainText()?.trim()
            ?: root["msg"]?.asPlainText()?.trim()
        if (!fallbackMsg.isNullOrBlank()) {
            throw IllegalStateException("AI 接口返回异常：${fallbackMsg.take(160)}")
        }
        throw IllegalStateException("AI 接口返回中缺少 choices 字段")
    }

    internal fun extractAssistantContent(responseBody: String): String {
        val extracted = extractChatResponse(responseBody)
        if (!extracted.refusal.isNullOrBlank()) {
            throw IllegalStateException("模型拒绝了本次请求：${extracted.refusal.take(160)}")
        }
        if (extracted.content.isNotBlank()) {
            return extracted.content
        }
        AiVisionResponseParser.tryExtractLastValidJsonObject(extracted.reasoningContent)?.let {
            return it
        }
        throw IllegalStateException("AI 返回文本为空，请重试")
    }

    private fun extractSseResponse(rawSse: String): ExtractedChatResponse {
        val contentBuilder = StringBuilder()
        val reasoningBuilder = StringBuilder()
        val refusalBuilder = StringBuilder()
        var finishReason: String? = null

        rawSse.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (!line.startsWith("data:")) return@forEach
            val data = line.removePrefix("data:").trim()
            if (data.isBlank() || data == "[DONE]") return@forEach
            val chunk = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: return@forEach
            val first = (chunk["choices"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return@forEach
            first["finish_reason"]?.asPlainText()?.takeIf { it.isNotBlank() }?.let { finishReason = it }
            val container = (first["delta"] as? JsonObject) ?: (first["message"] as? JsonObject) ?: return@forEach

            val chunkContent = mutableListOf<String>()
            val chunkReasoning = mutableListOf<String>()
            collectContentElement(container["content"], chunkContent, chunkReasoning, preserveWhitespace = true)
            chunkContent.forEach { contentBuilder.append(it) }
            chunkReasoning.forEach { reasoningBuilder.append(it) }

            for (key in listOf("reasoning_content", "reasoning", "thinking", "thought")) {
                val rParts = mutableListOf<String>()
                collectReasoningElement(container[key], rParts, preserveWhitespace = true)
                rParts.forEach { reasoningBuilder.append(it) }
            }
            container["refusal"]?.asPlainText()?.takeIf { it.isNotEmpty() }?.let { refusalBuilder.append(it) }
        }

        return ExtractedChatResponse(
            content = contentBuilder.toString().trim(),
            reasoningContent = reasoningBuilder.toString().trim(),
            finishReason = finishReason,
            refusal = refusalBuilder.toString().trim().takeIf { it.isNotBlank() }
        )
    }

    private fun collectContentElement(
        element: JsonElement?,
        contentOut: MutableList<String>,
        reasoningOut: MutableList<String>,
        preserveWhitespace: Boolean = false
    ) {
        if (element == null || element is JsonNull) return
        val accept: (String) -> Boolean = if (preserveWhitespace) { s -> s.isNotEmpty() } else { s -> s.isNotBlank() }
        when (element) {
            is JsonPrimitive -> {
                element.contentOrNull?.takeIf(accept)?.let { contentOut += it }
            }
            is JsonArray -> {
                element.forEach { part ->
                    when (part) {
                        is JsonPrimitive -> part.contentOrNull?.takeIf(accept)?.let { contentOut += it }
                        is JsonObject -> {
                            val type = part["type"]?.asPlainText()?.lowercase().orEmpty()
                            if (type in setOf("thinking", "reasoning", "thought", "redacted_thinking")) {
                                val rText = extractPartText(part, listOf("thinking", "reasoning", "thought", "text", "content"), preserveWhitespace)
                                if (accept(rText)) reasoningOut += rText
                            } else {
                                val text = extractPartText(part, listOf("text", "output_text", "content", "value"), preserveWhitespace)
                                if (accept(text)) contentOut += text
                            }
                        }
                        else -> Unit
                    }
                }
            }
            is JsonObject -> {
                val text = extractPartText(element, listOf("text", "output_text", "content", "value"), preserveWhitespace)
                if (accept(text)) contentOut += text
            }
        }
    }

    private fun collectReasoningElement(
        element: JsonElement?,
        out: MutableList<String>,
        preserveWhitespace: Boolean = false
    ) {
        if (element == null || element is JsonNull) return
        val accept: (String) -> Boolean = if (preserveWhitespace) { s -> s.isNotEmpty() } else { s -> s.isNotBlank() }
        when (element) {
            is JsonPrimitive -> element.contentOrNull?.takeIf(accept)?.let { out += it }
            is JsonArray -> element.forEach { collectReasoningElement(it, out, preserveWhitespace) }
            is JsonObject -> {
                val text = extractPartText(element, listOf("text", "thinking", "reasoning", "content", "summary"), preserveWhitespace)
                if (accept(text)) out += text
            }
        }
    }

    private fun extractPartText(
        obj: JsonObject,
        keys: List<String>,
        preserveWhitespace: Boolean = false
    ): String {
        val accept: (String) -> Boolean = if (preserveWhitespace) { s -> s.isNotEmpty() } else { s -> s.isNotBlank() }
        for (key in keys) {
            val el = obj[key] ?: continue
            if (el is JsonNull) continue
            when (el) {
                is JsonPrimitive -> el.contentOrNull?.takeIf(accept)?.let { return it }
                is JsonObject -> {
                    el["value"]?.asPlainText()?.takeIf(accept)?.let { return it }
                    el["text"]?.asPlainText()?.takeIf(accept)?.let { return it }
                }
                is JsonArray -> {
                    val joined = el.mapNotNull { it.asPlainText().takeIf(accept) }.joinToString(if (preserveWhitespace) "" else "\n")
                    if (accept(joined)) return joined
                }
            }
        }
        return ""
    }

    private fun extractToolCallArguments(element: JsonElement?): String? {
        val arr = element as? JsonArray ?: return null
        for (item in arr) {
            val fn = (item as? JsonObject)?.get("function") as? JsonObject ?: continue
            val args = fn["arguments"]?.asPlainText()?.trim().orEmpty()
            if (args.isNotBlank()) return args
        }
        return null
    }

    private fun JsonElement.asPlainText(): String = when (this) {
        is JsonNull -> ""
        is JsonPrimitive -> contentOrNull.orEmpty()
        else -> ""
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

    companion object {
        private fun defaultHttpTransport(
            endpoint: String,
            apiKey: String,
            requestBody: String,
            readTimeoutMs: Int
        ): HttpCallResult {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = readTimeoutMs
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
            }
            return try {
                conn.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(requestBody)
                }
                val statusCode = conn.responseCode
                val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
                val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                HttpCallResult(statusCode = statusCode, body = responseText)
            } finally {
                conn.disconnect()
            }
        }
    }
}
