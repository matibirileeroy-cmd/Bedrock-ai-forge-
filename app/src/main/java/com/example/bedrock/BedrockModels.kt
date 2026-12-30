package com.example.bedrock

import org.json.JSONArray
import org.json.JSONObject

enum class ModStyle(val label: String, val shortLabel: String) {
    BLOCKY("Blocky Vanilla Style", "Blocky Vanilla"),
    SMOOTH("Smooth & Realistic With Animations", "Smooth Animated")
}

enum class TemplateType(
    val displayName: String,
    val category: String,
    val defaultId: String,
    val defaultBones: List<String>
) {
    SPORTS_CAR(
        displayName = "Sports Car",
        category = "vehicle",
        defaultId = "apex_coupe",
        defaultBones = listOf("root", "body", "chassis", "wheel_fl", "wheel_fr", "wheel_bl", "wheel_br", "steering_wheel", "spoiler", "headlights")
    ),
    SUV(
        displayName = "SUV",
        category = "vehicle",
        defaultId = "trail_suv",
        defaultBones = listOf("root", "body", "cabin", "roof_rack", "wheel_fl", "wheel_fr", "wheel_bl", "wheel_br", "spare_wheel")
    ),
    BIPEDAL_DINO(
        displayName = "Bipedal Dinosaur",
        category = "creature",
        defaultId = "ember_rex",
        defaultBones = listOf("root", "body", "neck", "head", "jaw", "leg_l", "leg_r", "arm_l", "arm_r", "tail", "tail_tip")
    ),
    QUADRUPED_CREATURE(
        displayName = "Quadruped Creature",
        category = "creature",
        defaultId = "moss_stalker",
        defaultBones = listOf("root", "body", "head", "jaw", "leg_fl", "leg_fr", "leg_bl", "leg_br", "tail")
    ),
    CUSTOM_CROP(
        displayName = "Custom Crop",
        category = "crop",
        defaultId = "star_berry",
        defaultBones = listOf("root", "soil_base", "stem_0", "stem_1", "leaf_l", "leaf_r", "fruit_cluster")
    ),
    SWORD_TOOL(
        displayName = "Sword / Tool",
        category = "weapon",
        defaultId = "volt_blade",
        defaultBones = listOf("root", "handle", "guard", "blade", "gem_core", "tip")
    ),
    BUILDING_STRUCTURE(
        displayName = "Building Structure",
        category = "building",
        defaultId = "forge_hub",
        defaultBones = listOf("root", "foundation", "wall_front", "wall_back", "wall_left", "wall_right", "pillars", "roof", "door_frame")
    )
}

data class Vec3(val x: Float, val y: Float, val z: Float)

data class BoneBox(
    val originX: Float,
    val originY: Float,
    val originZ: Float,
    val sizeX: Float,
    val sizeY: Float,
    val sizeZ: Float,
    val colorHex: String,
    val inflate: Float = 0f,
    val uvX: Int = 0,
    val uvY: Int = 0
)

data class BoneDef(
    val name: String,
    val parent: String? = null,
    val pivot: Vec3 = Vec3(0f, 0f, 0f),
    val rotation: Vec3 = Vec3(0f, 0f, 0f),
    val cubes: List<BoneBox> = emptyList()
)

data class RiggedGeometry(
    val identifier: String,
    val textureWidth: Int = 64,
    val textureHeight: Int = 64,
    val bones: List<BoneDef>,
    val sourceFormat: String = "pre-rigged"
) {
    fun toBedrockGeoJson(): String {
        val root = JSONObject()
        root.put("format_version", "1.12.0")
        val geoArr = JSONArray()
        val geoObj = JSONObject()

        val desc = JSONObject().apply {
            put("identifier", identifier)
            put("texture_width", textureWidth)
            put("texture_height", textureHeight)
            put("visible_bounds_width", 4)
            put("visible_bounds_height", 3)
            put("visible_bounds_offset", JSONArray(listOf(0, 1.5, 0)))
        }
        geoObj.put("description", desc)

        val bonesArr = JSONArray()
        for (bone in bones) {
            val bObj = JSONObject()
            bObj.put("name", bone.name)
            if (bone.parent != null) bObj.put("parent", bone.parent)
            bObj.put("pivot", JSONArray(listOf(bone.pivot.x.toDouble(), bone.pivot.y.toDouble(), bone.pivot.z.toDouble())))
            if (bone.rotation.x != 0f || bone.rotation.y != 0f || bone.rotation.z != 0f) {
                bObj.put("rotation", JSONArray(listOf(bone.rotation.x.toDouble(), bone.rotation.y.toDouble(), bone.rotation.z.toDouble())))
            }
            if (bone.cubes.isNotEmpty()) {
                val cubesArr = JSONArray()
                for (c in bone.cubes) {
                    val cObj = JSONObject().apply {
                        put("origin", JSONArray(listOf(c.originX.toDouble(), c.originY.toDouble(), c.originZ.toDouble())))
                        put("size", JSONArray(listOf(c.sizeX.toDouble(), c.sizeY.toDouble(), c.sizeZ.toDouble())))
                        put("uv", JSONArray(listOf(c.uvX, c.uvY)))
                        if (c.inflate != 0f) put("inflate", c.inflate.toDouble())
                    }
                    cubesArr.put(cObj)
                }
                bObj.put("cubes", cubesArr)
            }
            bonesArr.put(bObj)
        }
        geoObj.put("bones", bonesArr)
        geoArr.put(geoObj)
        root.put("minecraft:geometry", geoArr)
        return root.toString(2)
    }
}

data class ModBlueprint(
    val id: String,
    val namespace: String = "addon",
    val displayName: String,
    val description: String,
    val templateType: TemplateType,
    val style: ModStyle,
    val primaryColorHex: String = "#22C55E",
    val secondaryColorHex: String = "#1E293B",
    val accentColorHex: String = "#38BDF8",
    val speed: Double = 0.42,
    val health: Int = 80,
    val attackDamage: Int = 8,
    val hasFuelSystem: Boolean = true,
    val hasRepairSystem: Boolean = true,
    val animations: List<String> = listOf("idle", "move", "action"),
    val abilities: List<String> = listOf("Turbo Boost", "Repair Wrench"),
    val sounds: List<String> = listOf("mob.iron_golem.walk", "random.pop"),
    val customScriptSnippet: String = ""
)

enum class IssueSeverity { ERROR, WARNING, INFO }

data class ValidationIssue(
    val severity: IssueSeverity,
    val path: String,
    val message: String
)

data class ValidationResult(
    val isValid: Boolean,
    val checkedFiles: Int,
    val issues: List<ValidationIssue>
) {
    val errorCount: Int get() = issues.count { it.severity == IssueSeverity.ERROR }
    val warningCount: Int get() = issues.count { it.severity == IssueSeverity.WARNING }
}

data class UploadedModelAsset(
    val fileName: String,
    val format: String,
    val vertexCount: Int,
    val partCount: Int,
    val detectedBones: List<String>,
    val geometry: RiggedGeometry,
    val summary: String
)

data class GeneratedModPackage(
    val localId: Long = 0,
    val blueprint: ModBlueprint,
    val geometry: RiggedGeometry,
    val bpHeaderUuid: String,
    val bpModuleUuid: String,
    val rpHeaderUuid: String,
    val rpModuleUuid: String,
    val textFiles: Map<String, String>,
    val pngFiles: Map<String, ByteArray>,
    val validation: ValidationResult,
    val customModelName: String? = null,
    val customTextureUploaded: Boolean = false,
    val deployedToServer: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

enum class OpPermission(val jsonValue: String, val label: String) {
    OPERATOR("operator", "OP"),
    MEMBER("member", "Member"),
    VISITOR("visitor", "Visitor")
}

data class ServerOperator(
    val gamertag: String,
    val xuid: String,
    val permission: OpPermission = OpPermission.OPERATOR,
    val addedAt: Long = System.currentTimeMillis()
)

data class ServerWorldConfig(
    val serverName: String = "Bedrock Forge 100P",
    val motd: String = "AI-Built 24/7 Bedrock World",
    val hostIp: String = "play.bedrockforge.local",
    val port: Int = 19132,
    val maxPlayers: Int = 100,
    val gameMode: String = "survival",
    val difficulty: String = "normal",
    val viewDistance: Int = 16,
    val tickDistance: Int = 6,
    val onlineMode: Boolean = true,
    val allowCheats: Boolean = true,
    val levelName: String = "ForgeWorld",
    val biomePreset: String = "Emerald Citadel & Cyber Dunes",
    val skyColorHex: String = "#1D3557",
    val fogColorHex: String = "#0E1A2B",
    val waterColorHex: String = "#22D3EE",
    val spawnStructures: List<String> = listOf("Emerald Spawn Hub", "PVP Neon Arena", "Auto-Paved Trade Road"),
    val rulesSummary: String = "KeepInventory ON, PvP Arena Zone, 24/7 Anti-Idle Watchdog",
    val biomesClientJson: String = "",
    val worldBuilderScript: String = "",
    val serverProperties: String = "",
    val allowlistJson: String = "[]",
    val permissionsJson: String = "[]",
    val worldBehaviorPacksJson: String = "[]",
    val worldResourcePacksJson: String = "[]",
    val isLiveFromAgent: Boolean = false,
    val lastSyncedAt: Long = 0L
)
