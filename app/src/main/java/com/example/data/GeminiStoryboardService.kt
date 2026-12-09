package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiStoryboardService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class GeminiStoryboardService {

    private val bridgeOptionSchema = Schema.obj(
        properties = mapOf(
            "branch" to Schema.enumeration(listOf("A", "B", "C"), "Branch letter A, B, or C"),
            "modeLabel" to Schema.string("Short style label e.g. Option A · Tactical / Kinetic"),
            "stageTitle" to Schema.string("Punchy 3-6 word title for this un-generated in-between beat"),
            "transitionBeat" to Schema.string("2 sentences describing what visually bridges the two frames"),
            "fillInTheBlankScript" to Schema.string("Short playable screenplay beat with dialogue, SFX, and literal [CATALYST], [CAMERA], [PROP], [TWIST] fill-in-the-blank tokens"),
            "flowOrWhiskPrompt" to Schema.string("Ready-to-paste Google Flow or Whisk image/video prompt to generate the missing intermediate frame, including [CAMERA] and [PROP]"),
            "fitAnalysis" to Schema.string("1 concise sentence evaluating how well this bridges or productively clashes between the two ideas")
        )
    )

    private val bridgeSynthesisSchema = Schema.obj(
        properties = mapOf(
            "options" to Schema.array(
                items = bridgeOptionSchema,
                description = "Exactly 3 distinct branching options: A (Tactical/Kinetic), B (Comedic/Chaotic Twist), C (Atmospheric/Mythic)"
            )
        )
    )

    private val bridgeSystemInstruction = content {
        text(
            "You are a visionary storyboard director and narrative bridge architect for Google Flow & Whisk visual sequences. " +
                "Given two adjacent keyframes (From Shot -> To Shot) plus the broader asymmetric multi-row storyboard context, synthesize 3 vivid, " +
                "distinct branching options for the un-generated stage in between: Option A (Tactical / Kinetic), " +
                "Option B (Comedic / Chaotic Twist), and Option C (Atmospheric / Mythic Scale). " +
                "Include literal tokens [CATALYST], [CAMERA], [PROP], and [TWIST] inside each fillInTheBlankScript and flowOrWhiskPrompt " +
                "so the creator can dynamically swap variables on the fly."
        )
    }

    private fun createStructuredBridgeModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = bridgeSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = bridgeSynthesisSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryBridgeModel by lazy {
        createStructuredBridgeModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackBridgeModel by lazy {
        createStructuredBridgeModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val chatSystemInstruction = content {
        text(
            "You are the FlowWhisk Writers' Room co-director. Help the creator brainstorm scripts, dialogue beats, " +
                "camera transitions, and bold structural experiments connecting their custom multi-row Google Flow & Whisk storyboard. " +
                "Explicitly explore BOTH ideas that seamlessly fit between frames AND wild, unexpected, or mismatched ideas that " +
                "'shouldn't fit' yet spark hilarious or mythic creative breakthroughs. Keep responses punchy, structured, and immediately usable as storyboard beats or Flow/Whisk prompts."
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = chatSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun synthesizeBridgeOptions(
        bridgeId: String,
        fromSlot: String,
        fromShot: ShotAsset,
        fromTake: Int,
        toSlot: String,
        toShot: ShotAsset,
        toTake: Int,
        blanks: BlankSlots,
        boardSummary: String
    ): Map<String, BridgeOption> {
        val prompt = buildString {
            appendLine("Synthesize 3 branching in-between stage options (A, B, C) for $bridgeId ($fromSlot -> $toSlot).")
            appendLine("FROM SHOT ($fromSlot, Take $fromTake/${fromShot.takesCount}): \"${fromShot.stem}\" [${fromShot.origin.badge}] — ${fromShot.visual}")
            appendLine("TO SHOT ($toSlot, Take $toTake/${toShot.takesCount}): \"${toShot.stem}\" [${toShot.origin.badge}] — ${toShot.visual}")
            appendLine("FULL 4-QUADRANT CONTEXT: $boardSummary")
            appendLine("CURRENT BLANK SEEDS: [CATALYST]=${blanks.catalyst}, [CAMERA]=${blanks.camera}, [PROP]=${blanks.prop}, [TWIST]=${blanks.twist}")
            appendLine("Remember to embed literal tokens [CATALYST], [CAMERA], [PROP], and [TWIST] inside fillInTheBlankScript and flowOrWhiskPrompt so the user can interactively swap them.")
        }

        val jsonText = runWithFallback(primaryBridgeModel, fallbackBridgeModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response while synthesizing $bridgeId.")
        }

        val root = JSONObject(jsonText)
        val optionsArray = root.getJSONArray("options")
        val result = linkedMapOf<String, BridgeOption>()
        for (i in 0 until optionsArray.length()) {
            val item = optionsArray.getJSONObject(i)
            val branch = item.optString("branch").uppercase().takeIf { it in setOf("A", "B", "C") }
                ?: listOf("A", "B", "C").getOrElse(i) { "A" }
            result[branch] = BridgeOption(
                branch = branch,
                modeLabel = item.optString("modeLabel", "Option $branch"),
                stageTitle = item.optString("stageTitle", "In-Between Stage $branch"),
                transitionBeat = item.optString("transitionBeat"),
                fillInTheBlankScript = item.optString("fillInTheBlankScript"),
                flowOrWhiskPrompt = item.optString("flowOrWhiskPrompt"),
                fitAnalysis = item.optString("fitAnalysis"),
                generatedByAi = true
            )
        }
        if (result.isEmpty()) {
            throw IllegalStateException("No bridge options were returned for $bridgeId.")
        }
        return result
    }

    suspend fun streamWritersRoomReply(
        history: List<ChatMessage>,
        storyboardContext: String,
        userMessage: String,
        onPartialUpdate: (String) -> Unit
    ): String {
        val sdkHistory = mutableListOf<Content>()
        // Ground conversation in current live 4-quadrant setup on the first turn
        sdkHistory.add(content("user") { text("LIVE STORYBOARD SNAPSHOT:\n$storyboardContext") })
        sdkHistory.add(content("model") { text("Locked in on your 4-quadrant setup and active bridges. Ready to pitch script ideas, wild clashes, or smooth glue beats!") })
        history.takeLast(12).forEach { msg ->
            sdkHistory.add(
                content(if (msg.fromUser) "user" else "model") { text(msg.text) }
            )
        }

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = sdkHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialUpdate(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }
}
