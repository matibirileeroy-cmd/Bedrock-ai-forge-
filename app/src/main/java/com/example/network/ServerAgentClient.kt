package com.example.network

import com.example.bedrock.GeneratedModPackage
import com.example.bedrock.ServerWorldConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AgentStatusResponse(
    val online: Boolean,
    val ip: String,
    val port: Int,
    val maxPlayers: Int,
    val message: String
)

data class AgentActionResult(
    val success: Boolean,
    val liveIp: String? = null,
    val livePort: Int? = null,
    val message: String
)

class ServerAgentClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchStatus(agentUrl: String, token: String): AgentStatusResponse = withContext(Dispatchers.IO) {
        val cleanUrl = agentUrl.trim().trimEnd('/')
        if (cleanUrl.isBlank()) {
            return@withContext AgentStatusResponse(false, "", 19132, 100, "No companion agent URL configured.")
        }
        try {
            val req = Request.Builder()
                .url("$cleanUrl/status")
                .apply { if (token.isNotBlank()) header("Authorization", "Bearer $token") }
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext AgentStatusResponse(false, "", 19132, 100, "Agent returned HTTP ${resp.code}.")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                AgentStatusResponse(
                    online = json.optBoolean("online", true),
                    ip = json.optString("ip", ""),
                    port = json.optInt("port", 19132),
                    maxPlayers = json.optInt("maxPlayers", 100),
                    message = "Connected to live 24/7 server agent"
                )
            }
        } catch (e: Exception) {
            AgentStatusResponse(false, "", 19132, 100, e.localizedMessage ?: "Connection failed.")
        }
    }

    suspend fun pushOps(agentUrl: String, token: String, permissionsJson: String): AgentActionResult =
        withContext(Dispatchers.IO) {
            val cleanUrl = agentUrl.trim().trimEnd('/')
            if (cleanUrl.isBlank()) {
                return@withContext AgentActionResult(false, message = "Saved locally. Configure Server Agent URL in Settings to push live.")
            }
            try {
                val req = Request.Builder()
                    .url("$cleanUrl/ops")
                    .apply { if (token.isNotBlank()) header("Authorization", "Bearer $token") }
                    .post(permissionsJson.toRequestBody(jsonMedia))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        AgentActionResult(true, message = "Synced permissions.json to live server.")
                    } else {
                        AgentActionResult(false, message = "Server returned HTTP ${resp.code}.")
                    }
                }
            } catch (e: Exception) {
                AgentActionResult(false, message = "OP sync failed: ${e.localizedMessage ?: "network error"}")
            }
        }

    suspend fun deployToServer(
        agentUrl: String,
        token: String,
        config: ServerWorldConfig,
        mod: GeneratedModPackage? = null
    ): AgentActionResult = withContext(Dispatchers.IO) {
        val cleanUrl = agentUrl.trim().trimEnd('/')
        if (cleanUrl.isBlank()) {
            return@withContext AgentActionResult(
                success = false,
                message = "Staged locally into server world bundle. Add your VPS/Pterodactyl Server Agent URL in Settings for live push."
            )
        }
        try {
            val filesObj = JSONObject()
            filesObj.put("worlds/${config.levelName}/world_behavior_packs.json", config.worldBehaviorPacksJson)
            filesObj.put("worlds/${config.levelName}/world_resource_packs.json", config.worldResourcePacksJson)
            filesObj.put("resource_packs/forge_world/biomes_client.json", config.biomesClientJson)
            filesObj.put("behavior_packs/forge_world/scripts/world_builder.js", config.worldBuilderScript)

            if (mod != null) {
                val prefix = if (mod.blueprint.id.isNotBlank()) mod.blueprint.id else "custom_mod"
                mod.textFiles.forEach { (p, c) ->
                    val mapped = when {
                        p.startsWith("BP/") -> "behavior_packs/$prefix/${p.removePrefix("BP/")}"
                        p.startsWith("RP/") -> "resource_packs/$prefix/${p.removePrefix("RP/")}"
                        else -> p
                    }
                    filesObj.put(mapped, c)
                }
            }

            val payload = JSONObject().apply {
                put("serverProperties", config.serverProperties)
                put("permissionsJson", config.permissionsJson)
                put("files", filesObj)
            }

            val req = Request.Builder()
                .url("$cleanUrl/deploy")
                .apply { if (token.isNotBlank()) header("Authorization", "Bearer $token") }
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty().ifBlank { "{}" })
                    AgentActionResult(
                        success = true,
                        liveIp = json.optString("ip").ifBlank { null },
                        livePort = if (json.has("port")) json.optInt("port", config.port) else null,
                        message = "Deployed & reloaded live on 24/7 server!"
                    )
                } else {
                    AgentActionResult(false, message = "Agent rejected deploy (HTTP ${resp.code}).")
                }
            }
        } catch (e: Exception) {
            AgentActionResult(false, message = "Deploy failed: ${e.localizedMessage ?: "network error"}")
        }
    }

    /**
     * Optional Tripo3D or Meshy external mesh task submission when user supplies an API key in Settings.
     */
    suspend fun submitExternal3dJob(provider: String, apiKey: String, prompt: String): AgentActionResult =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) {
                return@withContext AgentActionResult(false, message = "Enter a $provider API key in Settings first.")
            }
            val (url, bodyJson) = if (provider.equals("Tripo3D", ignoreCase = true)) {
                "https://api.tripo3d.ai/v2/openapi/task" to JSONObject().apply {
                    put("type", "text_to_model")
                    put("prompt", prompt)
                }
            } else {
                "https://api.meshy.ai/v2/text-to-3d" to JSONObject().apply {
                    put("mode", "preview")
                    put("prompt", prompt)
                    put("art_style", "realistic")
                }
            }
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $apiKey")
                    .post(bodyJson.toString().toRequestBody(jsonMedia))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        AgentActionResult(true, message = "$provider 3D mesh job queued! Download the .glb when finished and import it here.")
                    } else {
                        AgentActionResult(false, message = "$provider returned HTTP ${resp.code}. Verify your API key.")
                    }
                }
            } catch (e: Exception) {
                AgentActionResult(false, message = "$provider request failed: ${e.localizedMessage ?: "network error"}")
            }
        }
}
