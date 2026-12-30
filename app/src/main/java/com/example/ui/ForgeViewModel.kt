package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.ChatTurn
import com.example.ai.GeminiForgeClient
import com.example.bedrock.BedrockPackGenerator
import com.example.bedrock.GeneratedModPackage
import com.example.bedrock.McAddonPackager
import com.example.bedrock.ModBlueprint
import com.example.bedrock.ModStyle
import com.example.bedrock.ModelAssetConverter
import com.example.bedrock.OpPermission
import com.example.bedrock.PreRiggedTemplates
import com.example.bedrock.RiggedGeometry
import com.example.bedrock.ServerOperator
import com.example.bedrock.ServerWorldConfig
import com.example.bedrock.TemplateType
import com.example.bedrock.UploadedModelAsset
import com.example.data.ChatMessageEntity
import com.example.data.ForgeDatabase
import com.example.data.ForgePreferences
import com.example.data.ForgeSettings
import com.example.data.OperatorEntity
import com.example.data.SavedModEntity
import com.example.network.ServerAgentClient
import com.example.ui.components.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

private const val TAG = "ForgeViewModel"

class ForgeViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val db = ForgeDatabase.getInstance(appContext)
    private val modDao = db.savedModDao()
    private val opDao = db.operatorDao()
    private val chatDao = db.chatMessageDao()
    private val prefs = ForgePreferences(appContext)
    private val aiClient = GeminiForgeClient()
    private val agentClient = ServerAgentClient()

    val settings: StateFlow<ForgeSettings> = prefs.settings.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), ForgeSettings()
    )

    val savedModEntities: StateFlow<List<SavedModEntity>> = modDao.observeAll().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val operators: StateFlow<List<ServerOperator>> = opDao.observeAll()
        .map { list ->
            list.map { e ->
                ServerOperator(
                    gamertag = e.gamertag,
                    xuid = e.xuid,
                    permission = OpPermission.entries.firstOrNull { it.jsonValue == e.permission } ?: OpPermission.OPERATOR,
                    addedAt = e.addedAt
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val modMessages: StateFlow<List<ChatMessageEntity>> = chatDao.observeChannel("mod").stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val serverMessages: StateFlow<List<ChatMessageEntity>> = chatDao.observeChannel("server").stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val _selectedStyle = MutableStateFlow(ModStyle.BLOCKY)
    val selectedStyle: StateFlow<ModStyle> = _selectedStyle.asStateFlow()

    private val _previewTemplate = MutableStateFlow(TemplateType.SPORTS_CAR)
    val previewTemplate: StateFlow<TemplateType> = _previewTemplate.asStateFlow()

    private val _previewGeometry = MutableStateFlow(
        PreRiggedTemplates.build(TemplateType.SPORTS_CAR, "apex_coupe", "#22C55E", "#1E293B", "#38BDF8")
    )
    val previewGeometry: StateFlow<RiggedGeometry> = _previewGeometry.asStateFlow()

    private val _previewTitle = MutableStateFlow("Sports Car Rig")
    val previewTitle: StateFlow<String> = _previewTitle.asStateFlow()

    private val _activeMod = MutableStateFlow<GeneratedModPackage?>(null)
    val activeMod: StateFlow<GeneratedModPackage?> = _activeMod.asStateFlow()

    private val _uploadedModel = MutableStateFlow<UploadedModelAsset?>(null)
    val uploadedModel: StateFlow<UploadedModelAsset?> = _uploadedModel.asStateFlow()

    private val _attachedImageBitmap = MutableStateFlow<Bitmap?>(null)
    val attachedImageBitmap: StateFlow<Bitmap?> = _attachedImageBitmap.asStateFlow()

    private val _attachedImagePng = MutableStateFlow<ByteArray?>(null)
    private val _attachedImageName = MutableStateFlow<String?>(null)
    val attachedImageName: StateFlow<String?> = _attachedImageName.asStateFlow()

    private val _modStreamingText = MutableStateFlow<String?>(null)
    val modStreamingText: StateFlow<String?> = _modStreamingText.asStateFlow()

    private val _serverStreamingText = MutableStateFlow<String?>(null)
    val serverStreamingText: StateFlow<String?> = _serverStreamingText.asStateFlow()

    private val _isBusyMod = MutableStateFlow(false)
    val isBusyMod: StateFlow<Boolean> = _isBusyMod.asStateFlow()

    private val _isBusyServer = MutableStateFlow(false)
    val isBusyServer: StateFlow<Boolean> = _isBusyServer.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _serverConfig = MutableStateFlow(
        ServerWorldConfig().let { base ->
            base.copy(
                biomesClientJson = McAddonPackager.buildDefaultBiomesClientJson(base.skyColorHex, base.fogColorHex, base.waterColorHex),
                worldBuilderScript = McAddonPackager.buildDefaultWorldBuilderScript(base),
                serverProperties = McAddonPackager.buildDefaultServerProperties(base),
                permissionsJson = "[]",
                worldBehaviorPacksJson = "[]",
                worldResourcePacksJson = "[]"
            )
        }
    )
    val serverConfig: StateFlow<ServerWorldConfig> = _serverConfig.asStateFlow()

    init {
        viewModelScope.launch {
            if (chatDao.observeChannel("mod").first().isEmpty()) {
                chatDao.insert(
                    ChatMessageEntity(
                        channel = "mod",
                        isUser = false,
                        text = appContext.getString(R.string.mod_greeting)
                    )
                )
            }
            if (chatDao.observeChannel("server").first().isEmpty()) {
                chatDao.insert(
                    ChatMessageEntity(
                        channel = "server",
                        isUser = false,
                        text = appContext.getString(R.string.server_greeting)
                    )
                )
            }
        }
        viewModelScope.launch {
            settings.collect { s ->
                val cur = _serverConfig.value
                val updated = cur.copy(
                    hostIp = s.serverHostIp,
                    port = s.serverPort,
                    serverName = s.serverName
                )
                _serverConfig.value = updated.copy(
                    serverProperties = McAddonPackager.buildDefaultServerProperties(updated)
                )
            }
        }
        viewModelScope.launch {
            operators.collect { ops ->
                val permJson = McAddonPackager.buildPermissionsJson(ops)
                _serverConfig.value = _serverConfig.value.copy(permissionsJson = permJson)
            }
        }
        viewModelScope.launch {
            savedModEntities.collect { entities ->
                val deployed = entities.filter { it.deployedToServer }.map { e ->
                    BedrockPackGenerator.generatePackage(
                        ModBlueprint(
                            id = e.modId,
                            displayName = e.displayName,
                            description = e.description,
                            templateType = TemplateType.entries.firstOrNull { it.name == e.templateType } ?: TemplateType.SPORTS_CAR,
                            style = ModStyle.entries.firstOrNull { it.name == e.style } ?: ModStyle.BLOCKY,
                            primaryColorHex = e.primaryColorHex,
                            secondaryColorHex = e.secondaryColorHex,
                            accentColorHex = e.accentColorHex
                        )
                    ).copy(bpHeaderUuid = e.bpHeaderUuid, rpHeaderUuid = e.rpHeaderUuid)
                }
                _serverConfig.value = _serverConfig.value.copy(
                    worldBehaviorPacksJson = McAddonPackager.buildPackLinksJson(deployed, isBehavior = true),
                    worldResourcePacksJson = McAddonPackager.buildPackLinksJson(deployed, isBehavior = false)
                )
            }
        }
    }

    fun clearBanners() {
        _statusBanner.value = null
        _errorBanner.value = null
    }

    fun setStyle(style: ModStyle) {
        _selectedStyle.value = style
    }

    fun selectTemplatePreset(type: TemplateType, promptText: String) {
        _previewTemplate.value = type
        _uploadedModel.value = null
        val (p, s, a) = when (type) {
            TemplateType.SPORTS_CAR -> Triple("#22C55E", "#1E293B", "#38BDF8")
            TemplateType.BIPEDAL_DINO -> Triple("#F59E0B", "#78350F", "#EF4444")
            TemplateType.CUSTOM_CROP -> Triple("#10B981", "#047857", "#FACC15")
            TemplateType.SWORD_TOOL -> Triple("#38BDF8", "#334155", "#F59E0B")
            else -> Triple("#22C55E", "#1E293B", "#38BDF8")
        }
        _previewGeometry.value = PreRiggedTemplates.build(type, type.defaultId, p, s, a)
        _previewTitle.value = "${type.displayName} Rig"
        sendModMessage(promptText)
    }

    fun attach3dModel(uri: Uri) {
        viewModelScope.launch {
            try {
                val asset = withContext(Dispatchers.IO) {
                    val fileName = queryFileName(uri) ?: "uploaded_model.obj"
                    val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Could not read selected file.")
                    ModelAssetConverter.convert(fileName, bytes, "#38BDF8")
                }
                _uploadedModel.value = asset
                _previewGeometry.value = asset.geometry
                _previewTitle.value = asset.fileName
                _statusBanner.value = "Loaded ${asset.fileName}: ${asset.summary}"
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse uploaded 3D model", e)
                _errorBanner.value = "Could not load 3D file: ${e.localizedMessage ?: "unsupported format"}"
            }
        }
    }

    fun attachImage(uri: Uri) {
        viewModelScope.launch {
            try {
                val (bmp, pngBytes, name) = withContext(Dispatchers.IO) {
                    val fileName = queryFileName(uri) ?: "texture.png"
                    val raw = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Could not read image.")
                    val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size)
                        ?: throw IllegalStateException("Unsupported image format.")
                    // Cap inline bitmap size well below 20MB Gemini payload limit
                    val scaled = scaleBitmapIfNeeded(decoded, maxDim = 512)
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
                    Triple(scaled, out.toByteArray(), fileName)
                }
                _attachedImageBitmap.value = bmp
                _attachedImagePng.value = pngBytes
                _attachedImageName.value = name
                _statusBanner.value = "Attached $name for Gemini vision & RP texture binding."
            } catch (e: Exception) {
                Log.e(TAG, "Failed to attach image", e)
                _errorBanner.value = "Image attach failed: ${e.localizedMessage ?: "unknown error"}"
            }
        }
    }

    fun clearAttachments() {
        _uploadedModel.value = null
        _attachedImageBitmap.value = null
        _attachedImagePng.value = null
        _attachedImageName.value = null
    }

    fun sendModMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isBusyMod.value) return
        val modelSnap = _uploadedModel.value
        val imgSnap = _attachedImageBitmap.value
        val imgNameSnap = _attachedImageName.value
        val attachLabel = listOfNotNull(modelSnap?.fileName, imgNameSnap).joinToString(" + ").ifBlank { null }

        viewModelScope.launch {
            _isBusyMod.value = true
            _errorBanner.value = null
            _modStreamingText.value = ""
            try {
                val history = modMessages.value.map { ChatTurn(it.isUser, it.text) }
                chatDao.insert(ChatMessageEntity(channel = "mod", isUser = true, text = text, attachmentLabel = attachLabel))
                val reply = aiClient.streamChatReply(
                    isServerChannel = false,
                    history = history,
                    userText = text,
                    attachedImage = imgSnap,
                    attachedModelSummary = modelSnap?.summary,
                    onChunk = { accumulated -> _modStreamingText.value = accumulated }
                )
                _modStreamingText.value = null
                if (reply.isNotBlank()) {
                    chatDao.insert(ChatMessageEntity(channel = "mod", isUser = false, text = reply))
                }
            } catch (e: CancellationException) {
                _modStreamingText.value = null
                throw e
            } catch (e: Exception) {
                _modStreamingText.value = null
                Log.e(TAG, "Mod chat failed", e)
                _errorBanner.value = e.localizedMessage ?: "Gemini chat request failed."
            } finally {
                _isBusyMod.value = false
            }
        }
    }

    fun forgeModNow(extraPrompt: String = "") {
        if (_isBusyMod.value) return
        val modelSnap = _uploadedModel.value
        val imgSnap = _attachedImageBitmap.value
        val pngSnap = _attachedImagePng.value
        val style = _selectedStyle.value

        viewModelScope.launch {
            _isBusyMod.value = true
            _errorBanner.value = null
            try {
                val convo = buildString {
                    modMessages.value.takeLast(12).forEach { m ->
                        append(if (m.isUser) "User: " else "AI: ")
                        appendLine(m.text)
                    }
                    if (extraPrompt.isNotBlank()) appendLine("User: $extraPrompt")
                }.ifBlank { "Build a ${_previewTemplate.value.displayName} in ${style.label}." }

                val blueprint = aiClient.generateModBlueprint(
                    conversationSummary = convo,
                    style = style,
                    attachedImage = imgSnap,
                    attachedModelSummary = modelSnap?.summary
                )
                val pkg = withContext(Dispatchers.Default) {
                    BedrockPackGenerator.generatePackage(
                        blueprint = blueprint,
                        customGeometry = modelSnap?.geometry,
                        customModelName = modelSnap?.fileName,
                        customTexturePng = pngSnap
                    )
                }
                val newId = modDao.insert(
                    SavedModEntity(
                        modId = pkg.blueprint.id,
                        displayName = pkg.blueprint.displayName,
                        description = pkg.blueprint.description,
                        templateType = pkg.blueprint.templateType.name,
                        style = pkg.blueprint.style.name,
                        primaryColorHex = pkg.blueprint.primaryColorHex,
                        secondaryColorHex = pkg.blueprint.secondaryColorHex,
                        accentColorHex = pkg.blueprint.accentColorHex,
                        speed = pkg.blueprint.speed,
                        health = pkg.blueprint.health,
                        attackDamage = pkg.blueprint.attackDamage,
                        abilitiesCsv = pkg.blueprint.abilities.joinToString(","),
                        soundsCsv = pkg.blueprint.sounds.joinToString(","),
                        bpHeaderUuid = pkg.bpHeaderUuid,
                        bpModuleUuid = pkg.bpModuleUuid,
                        rpHeaderUuid = pkg.rpHeaderUuid,
                        rpModuleUuid = pkg.rpModuleUuid,
                        customModelName = pkg.customModelName,
                        geometryJson = pkg.geometry.toBedrockGeoJson()
                    )
                )
                val savedPkg = pkg.copy(localId = newId)
                _activeMod.value = savedPkg
                _previewTemplate.value = savedPkg.blueprint.templateType
                _previewGeometry.value = savedPkg.geometry
                _previewTitle.value = savedPkg.blueprint.displayName
                _statusBanner.value = "Forged ${savedPkg.blueprint.displayName}! Validated ${savedPkg.validation.checkedFiles} files (${savedPkg.validation.errorCount} errors)."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mod generation failed", e)
                _errorBanner.value = e.localizedMessage ?: "Failed to forge mod."
            } finally {
                _isBusyMod.value = false
            }
        }
    }

    fun loadSavedMod(entity: SavedModEntity) {
        viewModelScope.launch(Dispatchers.Default) {
            val type = TemplateType.entries.firstOrNull { it.name == entity.templateType } ?: TemplateType.SPORTS_CAR
            val style = ModStyle.entries.firstOrNull { it.name == entity.style } ?: ModStyle.BLOCKY
            val geo = try {
                ModelAssetConverter.convert("${entity.modId}.geo.json", entity.geometryJson.toByteArray(), entity.primaryColorHex).geometry
            } catch (_: Exception) {
                PreRiggedTemplates.build(type, entity.modId, entity.primaryColorHex, entity.secondaryColorHex, entity.accentColorHex)
            }
            val bp = ModBlueprint(
                id = entity.modId,
                displayName = entity.displayName,
                description = entity.description,
                templateType = type,
                style = style,
                primaryColorHex = entity.primaryColorHex,
                secondaryColorHex = entity.secondaryColorHex,
                accentColorHex = entity.accentColorHex,
                speed = entity.speed,
                health = entity.health,
                attackDamage = entity.attackDamage,
                abilities = entity.abilitiesCsv.split(",").filter { it.isNotBlank() },
                sounds = entity.soundsCsv.split(",").filter { it.isNotBlank() }
            )
            val pkg = BedrockPackGenerator.generatePackage(bp, customGeometry = geo, customModelName = entity.customModelName)
                .copy(
                    localId = entity.id,
                    bpHeaderUuid = entity.bpHeaderUuid,
                    bpModuleUuid = entity.bpModuleUuid,
                    rpHeaderUuid = entity.rpHeaderUuid,
                    rpModuleUuid = entity.rpModuleUuid,
                    deployedToServer = entity.deployedToServer
                )
            _activeMod.value = pkg
            _previewTemplate.value = type
            _previewGeometry.value = pkg.geometry
            _previewTitle.value = entity.displayName
            _selectedStyle.value = style
        }
    }

    fun deleteSavedMod(id: Long) {
        viewModelScope.launch {
            modDao.deleteById(id)
            if (_activeMod.value?.localId == id) _activeMod.value = null
        }
    }

    suspend fun exportMcAddonFile(pkg: GeneratedModPackage): File = withContext(Dispatchers.IO) {
        McAddonPackager.writeMcAddon(appContext, pkg)
    }

    suspend fun exportCompanionAgentFile(): File = withContext(Dispatchers.IO) {
        McAddonPackager.writeCompanionAgentFile(appContext, _serverConfig.value.port)
    }

    suspend fun exportServerWorldZip(): File = withContext(Dispatchers.IO) {
        val deployed = savedModEntities.value.filter { it.deployedToServer }.map { e ->
            val type = TemplateType.entries.firstOrNull { it.name == e.templateType } ?: TemplateType.SPORTS_CAR
            val style = ModStyle.entries.firstOrNull { it.name == e.style } ?: ModStyle.BLOCKY
            BedrockPackGenerator.generatePackage(
                ModBlueprint(
                    id = e.modId, displayName = e.displayName, description = e.description,
                    templateType = type, style = style, primaryColorHex = e.primaryColorHex,
                    secondaryColorHex = e.secondaryColorHex, accentColorHex = e.accentColorHex
                )
            )
        }
        McAddonPackager.writeServerWorldZip(appContext, _serverConfig.value, deployed)
    }

    fun deployModToServer(pkg: GeneratedModPackage) {
        viewModelScope.launch {
            _errorBanner.value = null
            if (pkg.localId > 0) modDao.setDeployed(pkg.localId, true)
            _activeMod.value = pkg.copy(deployedToServer = true)

            val s = settings.value
            val result = agentClient.deployToServer(s.agentUrl, s.agentToken, _serverConfig.value, pkg)
            if (result.success) {
                if (result.liveIp != null && result.livePort != null) {
                    prefs.updateLiveEndpoint(result.liveIp, result.livePort)
                    _serverConfig.value = _serverConfig.value.copy(
                        hostIp = result.liveIp,
                        port = result.livePort,
                        isLiveFromAgent = true,
                        lastSyncedAt = System.currentTimeMillis()
                    )
                }
                _statusBanner.value = "${pkg.blueprint.displayName} is LIVE on 24/7 server!"
                NotificationHelper.showDeploymentNotification(
                    appContext,
                    "Mod Deployed Live",
                    "${pkg.blueprint.displayName} added to ${_serverConfig.value.serverName}"
                )
            } else {
                _statusBanner.value = result.message
                NotificationHelper.showDeploymentNotification(
                    appContext,
                    "Mod Staged for Server World",
                    "${pkg.blueprint.displayName} linked to world_behavior_packs.json"
                )
            }
        }
    }

    fun sendServerMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isBusyServer.value) return
        viewModelScope.launch {
            _isBusyServer.value = true
            _errorBanner.value = null
            _serverStreamingText.value = ""
            try {
                val history = serverMessages.value.map { ChatTurn(it.isUser, it.text) }
                chatDao.insert(ChatMessageEntity(channel = "server", isUser = true, text = text))
                val reply = aiClient.streamChatReply(
                    isServerChannel = true,
                    history = history,
                    userText = text,
                    onChunk = { accumulated -> _serverStreamingText.value = accumulated }
                )
                _serverStreamingText.value = null
                if (reply.isNotBlank()) {
                    chatDao.insert(ChatMessageEntity(channel = "server", isUser = false, text = reply))
                }
            } catch (e: CancellationException) {
                _serverStreamingText.value = null
                throw e
            } catch (e: Exception) {
                _serverStreamingText.value = null
                Log.e(TAG, "Server AI chat failed", e)
                _errorBanner.value = e.localizedMessage ?: "Server AI request failed."
            } finally {
                _isBusyServer.value = false
            }
        }
    }

    fun buildServerWorldNow() {
        if (_isBusyServer.value) return
        viewModelScope.launch {
            _isBusyServer.value = true
            _errorBanner.value = null
            try {
                val convo = buildString {
                    serverMessages.value.takeLast(12).forEach { m ->
                        append(if (m.isUser) "User: " else "AI: ")
                        appendLine(m.text)
                    }
                }.ifBlank { "Build a 100-player emerald citadel survival world with a PvP arena and auto-paved roads." }

                val s = settings.value
                val generated = aiClient.generateServerWorldConfig(convo, s.serverHostIp, s.serverPort)
                val full = generated.copy(
                    biomesClientJson = McAddonPackager.buildDefaultBiomesClientJson(generated.skyColorHex, generated.fogColorHex, generated.waterColorHex),
                    worldBuilderScript = McAddonPackager.buildDefaultWorldBuilderScript(generated),
                    serverProperties = McAddonPackager.buildDefaultServerProperties(generated),
                    permissionsJson = McAddonPackager.buildPermissionsJson(operators.value),
                    worldBehaviorPacksJson = _serverConfig.value.worldBehaviorPacksJson,
                    worldResourcePacksJson = _serverConfig.value.worldResourcePacksJson
                )
                _serverConfig.value = full
                val deployRes = agentClient.deployToServer(s.agentUrl, s.agentToken, full)
                _statusBanner.value = if (deployRes.success) {
                    "Server world '${full.serverName}' built & deployed live!"
                } else {
                    "Built '${full.serverName}' (100P config, biomes, builder script & OP rules ready)."
                }
                NotificationHelper.showDeploymentNotification(
                    appContext,
                    "24/7 Server World Ready",
                    "${full.serverName} (${full.maxPlayers} players) generated."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Server build failed", e)
                _errorBanner.value = e.localizedMessage ?: "Failed to build server world."
            } finally {
                _isBusyServer.value = false
            }
        }
    }

    fun checkServerAgentStatus() {
        viewModelScope.launch {
            val s = settings.value
            val status = agentClient.fetchStatus(s.agentUrl, s.agentToken)
            if (status.online && status.ip.isNotBlank()) {
                prefs.updateLiveEndpoint(status.ip, status.port)
                _serverConfig.value = _serverConfig.value.copy(
                    hostIp = status.ip,
                    port = status.port,
                    isLiveFromAgent = true,
                    lastSyncedAt = System.currentTimeMillis()
                )
                _statusBanner.value = "Live agent online: ${status.ip}:${status.port}"
            } else {
                _serverConfig.value = _serverConfig.value.copy(isLiveFromAgent = false)
                _statusBanner.value = status.message
            }
        }
    }

    fun addOperator(gamertag: String, xuid: String, permission: OpPermission) {
        val cleanName = gamertag.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            opDao.upsert(OperatorEntity(cleanName, xuid.trim(), permission.jsonValue))
            _statusBanner.value = "Added $cleanName as ${permission.label}."
        }
    }

    fun updateOperatorRole(op: ServerOperator, newPermission: OpPermission) {
        viewModelScope.launch {
            opDao.upsert(OperatorEntity(op.gamertag, op.xuid, newPermission.jsonValue, op.addedAt))
        }
    }

    fun removeOperator(gamertag: String) {
        viewModelScope.launch {
            opDao.deleteByName(gamertag)
            _statusBanner.value = "Removed $gamertag from server permissions."
        }
    }

    fun syncOpsToServer() {
        viewModelScope.launch {
            val s = settings.value
            val res = agentClient.pushOps(s.agentUrl, s.agentToken, _serverConfig.value.permissionsJson)
            _statusBanner.value = res.message
        }
    }

    fun saveSettings(newSettings: ForgeSettings) {
        viewModelScope.launch {
            prefs.saveSettings(newSettings)
            _statusBanner.value = "Settings saved."
        }
    }

    fun runExternal3dGenerator(provider: String, prompt: String) {
        viewModelScope.launch {
            val s = settings.value
            val key = if (provider.equals("Tripo3D", true)) s.tripoApiKey else s.meshyApiKey
            val res = agentClient.submitExternal3dJob(provider, key, prompt)
            if (res.success) _statusBanner.value = res.message else _errorBanner.value = res.message
        }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            modDao.clearAll()
            opDao.clearAll()
            chatDao.clearChannel("mod")
            chatDao.clearChannel("server")
            _activeMod.value = null
            chatDao.insert(ChatMessageEntity(channel = "mod", isUser = false, text = appContext.getString(R.string.mod_greeting)))
            chatDao.insert(ChatMessageEntity(channel = "server", isUser = false, text = appContext.getString(R.string.server_greeting)))
            _statusBanner.value = "Local workspace reset."
        }
    }

    private fun queryFileName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmapIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(src.width, src.height)
        if (largest <= maxDim) return src
        val ratio = maxDim.toFloat() / largest
        return Bitmap.createScaledBitmap(src, (src.width * ratio).toInt().coerceAtLeast(1), (src.height * ratio).toInt().coerceAtLeast(1), true)
    }
}
