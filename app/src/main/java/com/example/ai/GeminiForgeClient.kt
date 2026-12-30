package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.bedrock.ModBlueprint
import com.example.bedrock.ModStyle
import com.example.bedrock.ServerWorldConfig
import com.example.bedrock.TemplateType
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

private const val TAG = "GeminiForgeClient"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class ChatTurn(val isUser: Boolean, val text: String)

class GeminiForgeClient {

    private val modSystemInstruction = content {
        text(
            "You are the built-in AI assistant inside Bedrock AI Forge. " +
                "You ONLY create Minecraft Bedrock Edition 1.21.0+ Add-Ons (.mcaddon containing Behavior Pack BP/ and Resource Pack RP/ with manifest.json, .geo.json, animations, animation_controllers, render_controllers, and @minecraft/server Script API). " +
                "NEVER generate Java Edition mods, Minecraft Forge, NeoForge, Fabric, Gradle, .jar, mods.toml, fabric.mod.json, or Java code. " +
                "Help users design Bedrock vehicles, dinosaurs, creatures, crops, weapons, and buildings. " +
                "Ask 1 to 2 short, friendly follow-up questions about style (Blocky Vanilla vs Smooth Animated), " +
                "animations, colors, abilities, fuel/repair mechanics, or sounds until the design is clear. " +
                "When the user gives enough detail or asks you to build it, summarize the Bedrock BP/RP rig and tell them they can tap 'Build Bedrock Add-On' to export the .mcaddon."
        )
    }

    private val serverSystemInstruction = content {
        text(
            "You are the 24/7 Minecraft Bedrock Dedicated Server World Builder AI. " +
                "You ONLY build Minecraft Bedrock Edition 1.21.0+ servers (server.properties with server-port=19132, biomes_client.json, @minecraft/server world_builder.js, permissions.json, world_behavior_packs.json, world_resource_packs.json). " +
                "NEVER generate Java Edition server configs (server.jar, Spigot, Paper, Forge, Fabric, Bukkit). " +
                "Help users design 100-player always-on Bedrock worlds: biomes, spawn hub buildings, cities, arenas, trade roads, and server rules. " +
                "Ask concise follow-ups when helpful and confirm they can tap 'Build Server World' to generate the Bedrock config bundle."
        )
    }

    private val modBlueprintSchema = Schema.obj(
        properties = mapOf(
            "id" to Schema.string(description = "snake_case Minecraft Bedrock Add-On identifier without namespace"),
            "displayName" to Schema.string(description = "Human readable Bedrock Add-On name"),
            "description" to Schema.string(description = "One-sentence Bedrock 1.21.0+ Add-On (.mcaddon) description"),
            "templateType" to Schema.enumeration(
                values = TemplateType.entries.map { it.name },
                description = "Closest verified pre-rigged template"
            ),
            "primaryColorHex" to Schema.string(description = "Hex color like #22C55E"),
            "secondaryColorHex" to Schema.string(description = "Hex color like #1E293B"),
            "accentColorHex" to Schema.string(description = "Hex color like #38BDF8"),
            "speed" to Schema.double(description = "Entity speed between 0.15 and 0.9"),
            "health" to Schema.integer(description = "Entity health between 20 and 500"),
            "attackDamage" to Schema.integer(description = "Attack or item damage between 1 and 40"),
            "hasFuelSystem" to Schema.boolean(description = "True for vehicles using fuel"),
            "hasRepairSystem" to Schema.boolean(description = "True for repairable vehicles"),
            "animations" to Schema.array(items = Schema.string(), description = "Animation names"),
            "abilities" to Schema.array(items = Schema.string(), description = "Special mod abilities"),
            "sounds" to Schema.array(items = Schema.string(), description = "Bedrock sound IDs"),
            "customScriptSnippet" to Schema.string(description = "Short extra @minecraft/server JS comment/hook")
        ),
        optionalProperties = listOf("customScriptSnippet")
    )

    private val serverWorldSchema = Schema.obj(
        properties = mapOf(
            "serverName" to Schema.string(description = "Short server name"),
            "motd" to Schema.string(description = "Server message of the day"),
            "levelName" to Schema.string(description = "World folder name with no spaces"),
            "gameMode" to Schema.enumeration(listOf("survival", "creative", "adventure")),
            "difficulty" to Schema.enumeration(listOf("peaceful", "easy", "normal", "hard")),
            "biomePreset" to Schema.string(description = "Short biome theme label"),
            "skyColorHex" to Schema.string(description = "Hex color"),
            "fogColorHex" to Schema.string(description = "Hex color"),
            "waterColorHex" to Schema.string(description = "Hex color"),
            "spawnStructures" to Schema.array(items = Schema.string(), description = "3 to 5 spawn buildings/arenas"),
            "rulesSummary" to Schema.string(description = "Concise server rules summary")
        )
    )

    private fun createChatModel(modelName: String, level: ThinkingLevel, system: Content): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = system,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private fun createJsonModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val modChatPrimary by lazy { createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, modSystemInstruction) }
    private val modChatFallback by lazy { createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, modSystemInstruction) }
    private val serverChatPrimary by lazy { createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, serverSystemInstruction) }
    private val serverChatFallback by lazy { createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, serverSystemInstruction) }

    private val modJsonPrimary by lazy { createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, modBlueprintSchema) }
    private val modJsonFallback by lazy { createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, modBlueprintSchema) }
    private val serverJsonPrimary by lazy { createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, serverWorldSchema) }
    private val serverJsonFallback by lazy { createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, serverWorldSchema) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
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
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        isServerChannel: Boolean,
        history: List<ChatTurn>,
        userText: String,
        attachedImage: Bitmap? = null,
        attachedModelSummary: String? = null,
        onChunk: (String) -> Unit
    ): String {
        val primary = if (isServerChannel) serverChatPrimary else modChatPrimary
        val fallback = if (isServerChannel) serverChatFallback else modChatFallback
        val historyContent = history.takeLast(14).map { turn ->
            content(if (turn.isUser) "user" else "model") { text(turn.text) }
        }
        val promptContent = content("user") {
            if (attachedImage != null) image(attachedImage)
            val fullPrompt = buildString {
                append(userText)
                if (!attachedModelSummary.isNullOrBlank()) {
                    append("\n[Uploaded 3D Model Analysis: ")
                    append(attachedModelSummary)
                    append("]")
                }
            }
            text(fullPrompt)
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = historyContent)
            val buffer = StringBuilder()
            chat.sendMessageStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun generateModBlueprint(
        conversationSummary: String,
        style: ModStyle,
        attachedImage: Bitmap? = null,
        attachedModelSummary: String? = null
    ): ModBlueprint {
        val prompt = content {
            if (attachedImage != null) image(attachedImage)
            text(
                "Create a structured Minecraft Bedrock 1.21.0+ mod specification from this design conversation.\n" +
                    "Visual style: ${style.label}.\n" +
                    (if (!attachedModelSummary.isNullOrBlank()) "Uploaded 3D model details: $attachedModelSummary\n" else "") +
                    "Conversation:\n$conversationSummary"
            )
        }

        val jsonString = runWithFallback(modJsonPrimary, modJsonFallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        val json = JSONObject(jsonString)
        val rawTemplate = json.optString("templateType", TemplateType.SPORTS_CAR.name)
        val template = TemplateType.entries.firstOrNull { it.name == rawTemplate } ?: TemplateType.SPORTS_CAR
        val abilitiesArr = json.optJSONArray("abilities")
        val animationsArr = json.optJSONArray("animations")
        val soundsArr = json.optJSONArray("sounds")

        return ModBlueprint(
            id = json.optString("id", template.defaultId).lowercase().replace(Regex("[^a-z0-9_]"), "_"),
            displayName = json.optString("displayName", template.displayName),
            description = json.optString("description", "Custom Bedrock 1.21.0+ ${template.displayName} mod."),
            templateType = template,
            style = style,
            primaryColorHex = normalizeHex(json.optString("primaryColorHex", "#22C55E"), "#22C55E"),
            secondaryColorHex = normalizeHex(json.optString("secondaryColorHex", "#1E293B"), "#1E293B"),
            accentColorHex = normalizeHex(json.optString("accentColorHex", "#38BDF8"), "#38BDF8"),
            speed = json.optDouble("speed", 0.42).coerceIn(0.15, 0.9),
            health = json.optInt("health", 80).coerceIn(20, 500),
            attackDamage = json.optInt("attackDamage", 8).coerceIn(1, 40),
            hasFuelSystem = json.optBoolean("hasFuelSystem", template.category == "vehicle"),
            hasRepairSystem = json.optBoolean("hasRepairSystem", template.category == "vehicle"),
            animations = (0 until (animationsArr?.length() ?: 0)).mapNotNull { animationsArr?.optString(it) }.ifEmpty { listOf("idle", "move", "action") },
            abilities = (0 until (abilitiesArr?.length() ?: 0)).mapNotNull { abilitiesArr?.optString(it) }.ifEmpty { listOf("Custom Ability") },
            sounds = (0 until (soundsArr?.length() ?: 0)).mapNotNull { soundsArr?.optString(it) }.ifEmpty { listOf("random.pop") },
            customScriptSnippet = json.optString("customScriptSnippet", "")
        )
    }

    suspend fun generateServerWorldConfig(
        conversationSummary: String,
        currentHostIp: String,
        currentPort: Int
    ): ServerWorldConfig {
        val prompt = "Design a 100-player 24/7 Minecraft Bedrock server world configuration from this conversation:\n$conversationSummary"
        val jsonString = runWithFallback(serverJsonPrimary, serverJsonFallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        val json = JSONObject(jsonString)
        val structsArr = json.optJSONArray("spawnStructures")
        val structures = (0 until (structsArr?.length() ?: 0))
            .mapNotNull { structsArr?.optString(it) }
            .ifEmpty { listOf("Emerald Spawn Hub", "PVP Neon Arena", "Auto-Paved Trade Road") }

        return ServerWorldConfig(
            serverName = json.optString("serverName", "Bedrock Forge 100P"),
            motd = json.optString("motd", "AI-Built 24/7 Bedrock World"),
            hostIp = currentHostIp,
            port = currentPort,
            maxPlayers = 100,
            gameMode = json.optString("gameMode", "survival"),
            difficulty = json.optString("difficulty", "normal"),
            levelName = json.optString("levelName", "ForgeWorld").replace(Regex("[^a-zA-Z0-9_]"), "").ifBlank { "ForgeWorld" },
            biomePreset = json.optString("biomePreset", "Emerald Citadel"),
            skyColorHex = normalizeHex(json.optString("skyColorHex", "#1D3557"), "#1D3557"),
            fogColorHex = normalizeHex(json.optString("fogColorHex", "#0E1A2B"), "#0E1A2B"),
            waterColorHex = normalizeHex(json.optString("waterColorHex", "#22D3EE"), "#22D3EE"),
            spawnStructures = structures,
            rulesSummary = json.optString("rulesSummary", "KeepInventory ON, 24/7 Watchdog Active")
        )
    }

    private fun normalizeHex(raw: String, fallback: String): String {
        val trimmed = raw.trim()
        val withHash = if (trimmed.startsWith("#")) trimmed else "#$trimmed"
        return if (Regex("^#[0-9A-Fa-f]{6}$").matches(withHash)) withHash.uppercase() else fallback
    }
}
