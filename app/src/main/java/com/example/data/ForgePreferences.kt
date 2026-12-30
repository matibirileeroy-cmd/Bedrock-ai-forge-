package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.forgeDataStore by preferencesDataStore(name = "forge_settings")

data class ForgeSettings(
    val agentUrl: String = "",
    val agentToken: String = "",
    val pterodactylUrl: String = "",
    val serverHostIp: String = "play.bedrockforge.local",
    val serverPort: Int = 19132,
    val serverName: String = "Bedrock Forge 100P",
    val tripoApiKey: String = "",
    val meshyApiKey: String = ""
)

class ForgePreferences(private val context: Context) {
    private object Keys {
        val AGENT_URL = stringPreferencesKey("agent_url")
        val AGENT_TOKEN = stringPreferencesKey("agent_token")
        val PTERODACTYL_URL = stringPreferencesKey("pterodactyl_url")
        val SERVER_IP = stringPreferencesKey("server_host_ip")
        val SERVER_PORT = intPreferencesKey("server_port")
        val SERVER_NAME = stringPreferencesKey("server_name")
        val TRIPO_KEY = stringPreferencesKey("tripo_api_key")
        val MESHY_KEY = stringPreferencesKey("meshy_api_key")
    }

    val settings: Flow<ForgeSettings> = context.forgeDataStore.data.map { p ->
        ForgeSettings(
            agentUrl = p[Keys.AGENT_URL].orEmpty(),
            agentToken = p[Keys.AGENT_TOKEN].orEmpty(),
            pterodactylUrl = p[Keys.PTERODACTYL_URL].orEmpty(),
            serverHostIp = p[Keys.SERVER_IP] ?: "play.bedrockforge.local",
            serverPort = p[Keys.SERVER_PORT] ?: 19132,
            serverName = p[Keys.SERVER_NAME] ?: "Bedrock Forge 100P",
            tripoApiKey = p[Keys.TRIPO_KEY].orEmpty(),
            meshyApiKey = p[Keys.MESHY_KEY].orEmpty()
        )
    }

    suspend fun saveSettings(s: ForgeSettings) {
        context.forgeDataStore.edit { p ->
            p[Keys.AGENT_URL] = s.agentUrl.trim()
            p[Keys.AGENT_TOKEN] = s.agentToken.trim()
            p[Keys.PTERODACTYL_URL] = s.pterodactylUrl.trim()
            p[Keys.SERVER_IP] = s.serverHostIp.trim().ifBlank { "play.bedrockforge.local" }
            p[Keys.SERVER_PORT] = if (s.serverPort in 1..65535) s.serverPort else 19132
            p[Keys.SERVER_NAME] = s.serverName.trim().ifBlank { "Bedrock Forge 100P" }
            p[Keys.TRIPO_KEY] = s.tripoApiKey.trim()
            p[Keys.MESHY_KEY] = s.meshyApiKey.trim()
        }
    }

    suspend fun updateLiveEndpoint(ip: String, port: Int) {
        context.forgeDataStore.edit { p ->
            p[Keys.SERVER_IP] = ip.trim()
            p[Keys.SERVER_PORT] = if (port in 1..65535) port else 19132
        }
    }
}
