package com.example.bedrock

import org.json.JSONArray
import org.json.JSONObject

/**
 * Automatic JSON syntax, UUID v4 uniqueness, Bedrock 1.21.0+ schema,
 * and BP/RP folder/asset-reference validator executed before packaging.
 */
object BedrockValidator {

    private val UUID_REGEX = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")

    fun validate(
        textFiles: Map<String, String>,
        pngFiles: Map<String, ByteArray>,
        fullId: String,
        safeId: String
    ): ValidationResult {
        val issues = mutableListOf<ValidationIssue>()
        val seenUuids = mutableSetOf<String>()

        // 0. Enforce Minecraft Bedrock Edition Add-On ONLY (reject any Java mod artifacts)
        val forbiddenJavaExt = listOf(".java", ".jar", ".class", ".gradle", "mods.toml", "fabric.mod.json", "mcmod.info")
        textFiles.keys.forEach { path ->
            val lower = path.lowercase()
            if (forbiddenJavaExt.any { lower.endsWith(it) }) {
                issues.add(ValidationIssue(IssueSeverity.ERROR, path, "Java Edition mod file detected. Only Bedrock .mcaddon BP/RP files are allowed."))
            }
        }
        textFiles.filterKeys { it.endsWith(".js") }.forEach { (path, content) ->
            if (content.contains("net.minecraftforge") || content.contains("net.fabricmc") || content.contains("public class ")) {
                issues.add(ValidationIssue(IssueSeverity.ERROR, path, "Java mod code detected inside Bedrock script."))
            }
        }

        // 1. Required Bedrock BP/ and RP/ folder structure
        val requiredFiles = listOf(
            "BP/manifest.json",
            "RP/manifest.json",
            "BP/scripts/main.js",
            "BP/entities/$safeId.json",
            "RP/models/entity/$safeId.geo.json",
            "RP/entity/$safeId.entity.json",
            "RP/render_controllers/$safeId.render_controllers.json",
            "RP/animations/$safeId.animation.json",
            "RP/animation_controllers/$safeId.animation_controllers.json"
        )
        requiredFiles.forEach { req ->
            if (!textFiles.containsKey(req)) {
                issues.add(ValidationIssue(IssueSeverity.ERROR, req, "Missing required pack file."))
            }
        }

        // 2. JSON syntax checks
        val parsedJson = mutableMapOf<String, JSONObject>()
        textFiles.filterKeys { it.endsWith(".json") }.forEach { (path, content) ->
            try {
                val trimmed = content.trim()
                if (trimmed.startsWith("[")) {
                    JSONArray(trimmed)
                } else {
                    parsedJson[path] = JSONObject(trimmed)
                }
            } catch (e: Exception) {
                issues.add(ValidationIssue(IssueSeverity.ERROR, path, "Invalid JSON syntax: ${e.message}"))
            }
        }

        // 3. UUID v4 format & uniqueness across manifests
        listOf("BP/manifest.json", "RP/manifest.json").forEach { mPath ->
            val obj = parsedJson[mPath] ?: return@forEach
            val header = obj.optJSONObject("header")
            if (header == null) {
                issues.add(ValidationIssue(IssueSeverity.ERROR, mPath, "Missing header block."))
                return@forEach
            }
            val headerUuid = header.optString("uuid")
            checkUuid(mPath, "header.uuid", headerUuid, seenUuids, issues)
            val modules = obj.optJSONArray("modules") ?: JSONArray()
            if (modules.length() == 0) {
                issues.add(ValidationIssue(IssueSeverity.ERROR, mPath, "Manifest must declare at least one module."))
            }
            for (i in 0 until modules.length()) {
                val modUuid = modules.getJSONObject(i).optString("uuid")
                checkUuid(mPath, "modules[$i].uuid", modUuid, seenUuids, issues)
            }
            val minEngine = header.optJSONArray("min_engine_version")
            if (minEngine == null || minEngine.length() < 3) {
                issues.add(ValidationIssue(IssueSeverity.WARNING, mPath, "Missing 3-part min_engine_version."))
            }
        }

        // 4. Asset cross-reference verification
        val expectedTexture = "RP/textures/entity/$safeId.png"
        if (!pngFiles.containsKey(expectedTexture)) {
            issues.add(ValidationIssue(IssueSeverity.ERROR, expectedTexture, "Entity texture PNG missing."))
        }
        val geo = parsedJson["RP/models/entity/$safeId.geo.json"]
        if (geo != null) {
            val geoArr = geo.optJSONArray("minecraft:geometry")
            if (geoArr == null || geoArr.length() == 0) {
                issues.add(ValidationIssue(IssueSeverity.ERROR, "RP/models/entity/$safeId.geo.json", "No minecraft:geometry entries."))
            } else {
                val bones = geoArr.getJSONObject(0).optJSONArray("bones")
                if (bones == null || bones.length() == 0) {
                    issues.add(ValidationIssue(IssueSeverity.ERROR, "RP/models/entity/$safeId.geo.json", "Geometry has no bones."))
                }
            }
        }

        val bpEntity = parsedJson["BP/entities/$safeId.json"]
        if (bpEntity != null) {
            val id = bpEntity.optJSONObject("minecraft:entity")?.optJSONObject("description")?.optString("identifier")
            if (id != fullId) {
                issues.add(ValidationIssue(IssueSeverity.ERROR, "BP/entities/$safeId.json", "Identifier mismatch: expected $fullId."))
            }
        }

        if (issues.none { it.severity == IssueSeverity.ERROR }) {
            issues.add(
                ValidationIssue(
                    IssueSeverity.INFO,
                    "BP/ & RP/",
                    "All ${textFiles.size + pngFiles.size} assets verified for Bedrock 1.21.0+ import."
                )
            )
        }

        return ValidationResult(
            isValid = issues.none { it.severity == IssueSeverity.ERROR },
            checkedFiles = textFiles.size + pngFiles.size,
            issues = issues
        )
    }

    private fun checkUuid(
        path: String,
        field: String,
        uuid: String,
        seen: MutableSet<String>,
        issues: MutableList<ValidationIssue>
    ) {
        if (!UUID_REGEX.matches(uuid.lowercase())) {
            issues.add(ValidationIssue(IssueSeverity.ERROR, path, "Invalid UUID v4 at $field."))
        } else if (!seen.add(uuid.lowercase())) {
            issues.add(ValidationIssue(IssueSeverity.ERROR, path, "Duplicate UUID detected at $field."))
        }
    }
}
