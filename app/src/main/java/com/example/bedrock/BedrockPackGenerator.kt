package com.example.bedrock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.UUID

object BedrockPackGenerator {

    fun generatePackage(
        blueprint: ModBlueprint,
        customGeometry: RiggedGeometry? = null,
        customModelName: String? = null,
        customTexturePng: ByteArray? = null
    ): GeneratedModPackage {
        val safeId = blueprint.id.lowercase().replace(Regex("[^a-z0-9_]"), "_").ifBlank { "custom_addon" }
        val ns = blueprint.namespace.lowercase().replace(Regex("[^a-z0-9_]"), "_").let {
            if (it.isBlank() || it in setOf("forge", "fabric", "neoforge", "java", "minecraft")) "addon" else it
        }
        val fullId = "$ns:$safeId"

        val bpHeaderUuid = UUID.randomUUID().toString()
        val bpModuleUuid = UUID.randomUUID().toString()
        val rpHeaderUuid = UUID.randomUUID().toString()
        val rpModuleUuid = UUID.randomUUID().toString()
        val scriptModuleUuid = UUID.randomUUID().toString()

        val geometry = customGeometry ?: PreRiggedTemplates.build(
            type = blueprint.templateType,
            identifier = safeId,
            primaryHex = blueprint.primaryColorHex,
            secondaryHex = blueprint.secondaryColorHex,
            accentHex = blueprint.accentColorHex
        )

        val textFiles = linkedMapOf<String, String>()
        // Behavior Pack
        textFiles["BP/manifest.json"] = buildBpManifest(blueprint, bpHeaderUuid, bpModuleUuid, scriptModuleUuid, rpHeaderUuid)
        textFiles["BP/scripts/main.js"] = buildMainScript(blueprint, fullId, safeId)
        textFiles["BP/entities/$safeId.json"] = buildEntityBehavior(blueprint, fullId, safeId)
        textFiles["BP/loot_tables/entities/$safeId.json"] = buildLootTable(blueprint)

        if (blueprint.templateType == TemplateType.SWORD_TOOL) {
            textFiles["BP/items/$safeId.json"] = buildWeaponItem(blueprint, fullId, safeId)
        } else if (blueprint.templateType == TemplateType.CUSTOM_CROP) {
            textFiles["BP/blocks/$safeId.json"] = buildCropBlock(blueprint, fullId, safeId)
        }

        // Resource Pack
        textFiles["RP/manifest.json"] = buildRpManifest(blueprint, rpHeaderUuid, rpModuleUuid)
        textFiles["RP/models/entity/$safeId.geo.json"] = geometry.toBedrockGeoJson()
        textFiles["RP/entity/$safeId.entity.json"] = buildClientEntity(fullId, safeId, geometry.identifier)
        textFiles["RP/render_controllers/$safeId.render_controllers.json"] = buildRenderController(safeId)
        textFiles["RP/animations/$safeId.animation.json"] = buildAnimations(blueprint, safeId, geometry.bones.map { it.name })
        textFiles["RP/animation_controllers/$safeId.animation_controllers.json"] = buildAnimationController(safeId)
        textFiles["RP/textures/item_texture.json"] = buildItemTextureJson(safeId)
        textFiles["RP/texts/en_US.lang"] = buildLangFile(blueprint, fullId, safeId)
        textFiles["RP/texts/languages.json"] = JSONArray(listOf("en_US")).toString(2)

        // Binary PNG textures synthesized via Canvas (or user upload)
        val textureBytes = customTexturePng ?: synthesizeTexturePng(
            width = 128,
            height = 128,
            primaryHex = blueprint.primaryColorHex,
            secondaryHex = blueprint.secondaryColorHex,
            accentHex = blueprint.accentColorHex,
            smooth = blueprint.style == ModStyle.SMOOTH
        )
        val iconBytes = synthesizePackIconPng(
            primaryHex = blueprint.primaryColorHex,
            accentHex = blueprint.accentColorHex
        )

        val pngFiles = linkedMapOf(
            "RP/textures/entity/$safeId.png" to textureBytes,
            "RP/textures/items/$safeId.png" to iconBytes,
            "BP/pack_icon.png" to iconBytes,
            "RP/pack_icon.png" to iconBytes
        )

        val validation = BedrockValidator.validate(textFiles, pngFiles, fullId, safeId)

        return GeneratedModPackage(
            blueprint = blueprint.copy(id = safeId, namespace = ns),
            geometry = geometry,
            bpHeaderUuid = bpHeaderUuid,
            bpModuleUuid = bpModuleUuid,
            rpHeaderUuid = rpHeaderUuid,
            rpModuleUuid = rpModuleUuid,
            textFiles = textFiles,
            pngFiles = pngFiles,
            validation = validation,
            customModelName = customModelName,
            customTextureUploaded = customTexturePng != null
        )
    }

    private fun buildBpManifest(
        bp: ModBlueprint,
        headerUuid: String,
        dataUuid: String,
        scriptUuid: String,
        rpHeaderUuid: String
    ): String {
        val manifest = JSONObject().apply {
            put("format_version", 2)
            put("header", JSONObject().apply {
                put("name", "${bp.displayName} (BP)")
                put("description", bp.description)
                put("uuid", headerUuid)
                put("version", JSONArray(listOf(1, 0, 0)))
                put("min_engine_version", JSONArray(listOf(1, 21, 0)))
            })
            put("modules", JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "data")
                    put("uuid", dataUuid)
                    put("version", JSONArray(listOf(1, 0, 0)))
                })
                put(JSONObject().apply {
                    put("type", "script")
                    put("language", "javascript")
                    put("uuid", scriptUuid)
                    put("entry", "scripts/main.js")
                    put("version", JSONArray(listOf(1, 0, 0)))
                })
            })
            put("dependencies", JSONArray().apply {
                put(JSONObject().apply {
                    put("uuid", rpHeaderUuid)
                    put("version", JSONArray(listOf(1, 0, 0)))
                })
                put(JSONObject().apply {
                    put("module_name", "@minecraft/server")
                    put("version", "1.15.0")
                })
            })
        }
        return manifest.toString(2)
    }

    private fun buildRpManifest(bp: ModBlueprint, headerUuid: String, moduleUuid: String): String {
        val manifest = JSONObject().apply {
            put("format_version", 2)
            put("header", JSONObject().apply {
                put("name", "${bp.displayName} (RP)")
                put("description", "${bp.style.label} resource pack for ${bp.displayName}")
                put("uuid", headerUuid)
                put("version", JSONArray(listOf(1, 0, 0)))
                put("min_engine_version", JSONArray(listOf(1, 21, 0)))
            })
            put("modules", JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "resources")
                    put("uuid", moduleUuid)
                    put("version", JSONArray(listOf(1, 0, 0)))
                })
            })
        }
        return manifest.toString(2)
    }

    private fun buildEntityBehavior(bp: ModBlueprint, fullId: String, safeId: String): String {
        val isVehicle = bp.templateType == TemplateType.SPORTS_CAR || bp.templateType == TemplateType.SUV
        val components = JSONObject().apply {
            put("minecraft:type_family", JSONObject().put("family", JSONArray(listOf(bp.templateType.category, safeId, "bedrock_addon"))))
            put("minecraft:collision_box", JSONObject().apply {
                put("width", if (isVehicle) 1.8 else if (bp.templateType == TemplateType.BUILDING_STRUCTURE) 2.5 else 1.2)
                put("height", if (bp.templateType == TemplateType.BIPEDAL_DINO) 2.4 else if (bp.templateType == TemplateType.BUILDING_STRUCTURE) 2.6 else 1.4)
            })
            put("minecraft:health", JSONObject().apply {
                put("value", bp.health)
                put("max", bp.health)
            })
            put("minecraft:movement", JSONObject().put("value", bp.speed))
            put("minecraft:movement.basic", JSONObject())
            put("minecraft:jump.static", JSONObject())
            put("minecraft:physics", JSONObject())
            put("minecraft:pushable", JSONObject().apply {
                put("is_pushable", !isVehicle && bp.templateType != TemplateType.BUILDING_STRUCTURE)
                put("is_pushable_by_piston", true)
            })
            if (isVehicle) {
                put("minecraft:rideable", JSONObject().apply {
                    put("seat_count", if (bp.templateType == TemplateType.SUV) 4 else 2)
                    put("family_types", JSONArray(listOf("player")))
                    put("interact_text", "action.interact.drive")
                    put("seats", JSONArray().apply {
                        put(JSONObject().put("position", JSONArray(listOf(-0.4, 0.7, 0.1))))
                        put(JSONObject().put("position", JSONArray(listOf(0.4, 0.7, 0.1))))
                    })
                })
                put("minecraft:input_ground_controlled", JSONObject())
                put("minecraft:can_power_jump", JSONObject())
            } else if (bp.templateType == TemplateType.BIPEDAL_DINO || bp.templateType == TemplateType.QUADRUPED_CREATURE) {
                put("minecraft:attack", JSONObject().put("damage", bp.attackDamage))
                put("minecraft:behavior.random_stroll", JSONObject().apply {
                    put("priority", 6)
                    put("speed_multiplier", 0.9)
                })
                put("minecraft:behavior.look_at_player", JSONObject().apply {
                    put("priority", 7)
                    put("look_distance", 10.0)
                })
            }
            put("minecraft:loot", JSONObject().put("table", "loot_tables/entities/$safeId.json"))
        }

        val root = JSONObject().apply {
            put("format_version", "1.21.0")
            put("minecraft:entity", JSONObject().apply {
                put("description", JSONObject().apply {
                    put("identifier", fullId)
                    put("is_spawnable", true)
                    put("is_summonable", true)
                    put("is_experimental", false)
                })
                put("components", components)
            })
        }
        return root.toString(2)
    }

    private fun buildWeaponItem(bp: ModBlueprint, fullId: String, safeId: String): String {
        val root = JSONObject().apply {
            put("format_version", "1.21.0")
            put("minecraft:item", JSONObject().apply {
                put("description", JSONObject().apply {
                    put("identifier", fullId)
                    put("menu_category", JSONObject().put("category", "equipment"))
                })
                put("components", JSONObject().apply {
                    put("minecraft:display_name", JSONObject().put("value", bp.displayName))
                    put("minecraft:icon", JSONObject().put("texture", safeId))
                    put("minecraft:max_stack_size", 1)
                    put("minecraft:damage", bp.attackDamage)
                    put("minecraft:hand_equipped", true)
                    put("minecraft:durability", JSONObject().put("max_durability", 1850))
                })
            })
        }
        return root.toString(2)
    }

    private fun buildCropBlock(bp: ModBlueprint, fullId: String, safeId: String): String {
        val root = JSONObject().apply {
            put("format_version", "1.21.0")
            put("minecraft:block", JSONObject().apply {
                put("description", JSONObject().apply {
                    put("identifier", fullId)
                    put("menu_category", JSONObject().put("category", "nature"))
                })
                put("components", JSONObject().apply {
                    put("minecraft:display_name", bp.displayName)
                    put("minecraft:destructible_by_mining", JSONObject().put("seconds_to_destroy", 0.5))
                    put("minecraft:light_emission", 4)
                    put("minecraft:collision_box", false)
                    put("minecraft:selection_box", true)
                })
            })
        }
        return root.toString(2)
    }

    private fun buildLootTable(bp: ModBlueprint): String {
        val drop = when (bp.templateType) {
            TemplateType.SPORTS_CAR, TemplateType.SUV -> "minecraft:iron_ingot"
            TemplateType.BIPEDAL_DINO, TemplateType.QUADRUPED_CREATURE -> "minecraft:leather"
            TemplateType.CUSTOM_CROP -> "minecraft:golden_carrot"
            else -> "minecraft:emerald"
        }
        val root = JSONObject().apply {
            put("pools", JSONArray().apply {
                put(JSONObject().apply {
                    put("rolls", 1)
                    put("entries", JSONArray().apply {
                        put(JSONObject().apply {
                            put("type", "item")
                            put("name", drop)
                            put("weight", 1)
                        })
                    })
                })
            })
        }
        return root.toString(2)
    }

    private fun buildClientEntity(fullId: String, safeId: String, geoId: String): String {
        val root = JSONObject().apply {
            put("format_version", "1.10.0")
            put("minecraft:client_entity", JSONObject().apply {
                put("description", JSONObject().apply {
                    put("identifier", fullId)
                    put("materials", JSONObject().put("default", "entity_alphatest"))
                    put("textures", JSONObject().put("default", "textures/entity/$safeId"))
                    put("geometry", JSONObject().put("default", geoId))
                    put("animations", JSONObject().apply {
                        put("idle", "animation.$safeId.idle")
                        put("move", "animation.$safeId.move")
                        put("action", "animation.$safeId.action")
                        put("controller", "controller.animation.$safeId.main")
                    })
                    put("scripts", JSONObject().put("animate", JSONArray(listOf("controller"))))
                    put("render_controllers", JSONArray(listOf("controller.render.$safeId")))
                    put("spawn_egg", JSONObject().apply {
                        put("base_color", "#22C55E")
                        put("overlay_color", "#38BDF8")
                    })
                })
            })
        }
        return root.toString(2)
    }

    private fun buildRenderController(safeId: String): String {
        val root = JSONObject().apply {
            put("format_version", "1.8.0")
            put("render_controllers", JSONObject().apply {
                put("controller.render.$safeId", JSONObject().apply {
                    put("geometry", "Geometry.default")
                    put("materials", JSONArray().put(JSONObject().put("*", "Material.default")))
                    put("textures", JSONArray(listOf("Texture.default")))
                })
            })
        }
        return root.toString(2)
    }

    private fun buildAnimations(bp: ModBlueprint, safeId: String, boneNames: List<String>): String {
        val moveBones = JSONObject()
        val idleBones = JSONObject()
        val actionBones = JSONObject()

        val hasWheels = boneNames.any { it.startsWith("wheel_") }
        if (hasWheels) {
            for (w in boneNames.filter { it.startsWith("wheel_") }) {
                moveBones.put(w, JSONObject().put("rotation", JSONArray(listOf("query.anim_time * 360.0", 0, 0))))
            }
            if ("steering_wheel" in boneNames) {
                moveBones.put("steering_wheel", JSONObject().put("rotation", JSONArray(listOf(0, 0, "math.sin(query.anim_time * 180) * 14"))))
            }
            if ("body" in boneNames) {
                idleBones.put("body", JSONObject().put("position", JSONArray(listOf(0, "math.sin(query.anim_time * 360) * 0.08", 0))))
            }
        } else if (bp.templateType == TemplateType.BIPEDAL_DINO || bp.templateType == TemplateType.QUADRUPED_CREATURE) {
            for (leg in boneNames.filter { it.startsWith("leg_") }) {
                val sign = if (leg.endsWith("l") || leg.endsWith("fl") || leg.endsWith("br")) "1" else "-1"
                moveBones.put(leg, JSONObject().put("rotation", JSONArray(listOf("math.sin(query.anim_time * 280) * 28 * $sign", 0, 0))))
            }
            if ("jaw" in boneNames) {
                actionBones.put("jaw", JSONObject().put("rotation", JSONArray(listOf("math.abs(math.sin(query.anim_time * 360)) * 32", 0, 0))))
            }
            if ("tail" in boneNames) {
                idleBones.put("tail", JSONObject().put("rotation", JSONArray(listOf(0, "math.sin(query.anim_time * 120) * 16", 0))))
            }
        } else if (bp.templateType == TemplateType.CUSTOM_CROP) {
            idleBones.put("stem_0", JSONObject().put("rotation", JSONArray(listOf("math.sin(query.anim_time * 90) * 4", 0, 0))))
            actionBones.put("fruit_cluster", JSONObject().put("scale", JSONArray(listOf("1.0 + math.sin(query.anim_time * 180) * 0.12", "1.0 + math.sin(query.anim_time * 180) * 0.12", "1.0 + math.sin(query.anim_time * 180) * 0.12"))))
        } else {
            idleBones.put("root", JSONObject().put("position", JSONArray(listOf(0, "math.sin(query.anim_time * 110) * 0.25", 0))))
        }

        val root = JSONObject().apply {
            put("format_version", "1.8.0")
            put("animations", JSONObject().apply {
                put("animation.$safeId.idle", JSONObject().apply {
                    put("loop", true)
                    put("bones", idleBones)
                })
                put("animation.$safeId.move", JSONObject().apply {
                    put("loop", true)
                    put("bones", moveBones)
                })
                put("animation.$safeId.action", JSONObject().apply {
                    put("loop", true)
                    put("bones", actionBones)
                })
            })
        }
        return root.toString(2)
    }

    private fun buildAnimationController(safeId: String): String {
        val root = JSONObject().apply {
            put("format_version", "1.10.0")
            put("animation_controllers", JSONObject().apply {
                put("controller.animation.$safeId.main", JSONObject().apply {
                    put("initial_state", "idle")
                    put("states", JSONObject().apply {
                        put("idle", JSONObject().apply {
                            put("animations", JSONArray(listOf("idle")))
                            put("transitions", JSONArray().put(JSONObject().put("moving", "query.ground_speed > 0.1")))
                        })
                        put("moving", JSONObject().apply {
                            put("animations", JSONArray(listOf("move")))
                            put("transitions", JSONArray().put(JSONObject().put("idle", "query.ground_speed <= 0.1")))
                        })
                    })
                })
            })
        }
        return root.toString(2)
    }

    private fun buildItemTextureJson(safeId: String): String {
        return JSONObject().apply {
            put("resource_pack_name", "bedrock_$safeId")
            put("texture_name", "atlas.items")
            put("texture_data", JSONObject().put(safeId, JSONObject().put("textures", "textures/items/$safeId")))
        }.toString(2)
    }

    private fun buildLangFile(bp: ModBlueprint, fullId: String, safeId: String): String {
        return """
            entity.$fullId.name=${bp.displayName}
            item.spawn_egg.entity.$fullId.name=Spawn ${bp.displayName}
            item.$fullId.name=${bp.displayName}
            tile.$fullId.name=${bp.displayName}
            action.interact.drive=Drive ${bp.displayName}
            pack.$safeId.desc=${bp.description}
        """.trimIndent()
    }

    private fun buildMainScript(bp: ModBlueprint, fullId: String, safeId: String): String {
        val isVehicle = bp.templateType == TemplateType.SPORTS_CAR || bp.templateType == TemplateType.SUV
        val vehicleBlock = if (isVehicle) """
            // Fuel, Turbo Boost & Crash Damage / Repair System
            const fuelMap = new Map();
            const MAX_FUEL = 100;

            system.runInterval(() => {
              for (const dimName of ["overworld", "nether", "the_end"]) {
                const entities = world.getDimension(dimName).getEntities({ type: "$fullId" });
                for (const vehicle of entities) {
                  const id = vehicle.id;
                  const fuel = fuelMap.get(id) ?? MAX_FUEL;
                  const vel = vehicle.getVelocity();
                  const speed = Math.hypot(vel.x, vel.z);
                  if (speed > 0.08 && fuel > 0) {
                    fuelMap.set(id, Math.max(0, fuel - 0.12));
                  }
                  if (fuel <= 12) {
                    vehicle.dimension.spawnParticle("minecraft:basic_smoke_particle", vehicle.location);
                  }
                }
              }
            }, 20);

            world.beforeEvents.playerInteractWithEntity.subscribe((ev) => {
              if (ev.target.typeId !== "$fullId") return;
              const item = ev.itemStack?.typeId ?? "";
              if (item === "minecraft:coal" || item === "minecraft:blaze_rod") {
                ev.cancel = true;
                system.run(() => {
                  fuelMap.set(ev.target.id, MAX_FUEL);
                  ev.player.sendMessage("§a[Forge] Refueled ${bp.displayName} to 100%!");
                });
              } else if (item === "minecraft:iron_ingot") {
                ev.cancel = true;
                system.run(() => {
                  const hp = ev.target.getComponent("minecraft:health");
                  hp?.resetToMaxValue();
                  ev.player.sendMessage("§b[Forge] Repaired ${bp.displayName} chassis!");
                });
              }
            });
        """.trimIndent() else """
            // Custom Ability Trigger Loop
            world.afterEvents.entityHitEntity.subscribe((ev) => {
              if (ev.damagingEntity.typeId === "$fullId") {
                ev.hitEntity.dimension.spawnParticle("minecraft:critical_hit_emitter", ev.hitEntity.location);
              }
            });
        """.trimIndent()

        return """
            // Minecraft Bedrock Edition 1.21.0+ Behavior Pack Script (@minecraft/server 1.15.0)
            // Add-On: ${bp.displayName} ($fullId) | Format: .mcaddon (BP + RP) — NOT a Java mod
            import { world, system } from "@minecraft/server";

            world.afterEvents.worldInitialize.subscribe(() => {
              world.sendMessage("§a[Bedrock Add-On] §fLoaded ${bp.displayName} ($fullId)");
            });

            $vehicleBlock

            // Chat command helper: !spawn_$safeId
            world.beforeEvents.chatSend.subscribe((ev) => {
              if (ev.message.trim().toLowerCase() === "!spawn_$safeId") {
                ev.cancel = true;
                system.run(() => {
                  ev.sender.dimension.spawnEntity("$fullId", ev.sender.location);
                  ev.sender.sendMessage("§aSpawned ${bp.displayName}!");
                });
              }
            });
            ${if (bp.customScriptSnippet.isNotBlank()) "\n// AI Custom Logic\n${bp.customScriptSnippet}" else ""}
        """.trimIndent()
    }

    fun synthesizeTexturePng(
        width: Int,
        height: Int,
        primaryHex: String,
        secondaryHex: String,
        accentHex: String,
        smooth: Boolean
    ): ByteArray {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val primary = parseSafeColor(primaryHex, Color.rgb(34, 197, 94))
        val secondary = parseSafeColor(secondaryHex, Color.rgb(30, 41, 59))
        val accent = parseSafeColor(accentHex, Color.rgb(56, 189, 248))

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (smooth) {
            paint.shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(primary, secondary, accent),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.shader = null
            paint.color = Color.argb(90, 255, 255, 255)
            canvas.drawRect(0f, height * 0.12f, width.toFloat(), height * 0.18f, paint)
        } else {
            // Crisp Minecraft voxel pixel grid texture
            val cell = (width / 16).coerceAtLeast(4)
            for (y in 0 until height step cell) {
                for (x in 0 until width step cell) {
                    val idx = ((x / cell) * 7 + (y / cell) * 13) % 10
                    paint.color = when {
                        idx < 5 -> primary
                        idx < 8 -> secondary
                        else -> accent
                    }
                    canvas.drawRect(x.toFloat(), y.toFloat(), (x + cell).toFloat(), (y + cell).toFloat(), paint)
                }
            }
        }
        // Subtle UV panel borders for crisp Bedrock shading
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.argb(70, 0, 0, 0)
        canvas.drawRect(2f, 2f, width - 2f, height - 2f, paint)

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        return out.toByteArray()
    }

    private fun synthesizePackIconPng(primaryHex: String, accentHex: String): ByteArray {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#0E1116"))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = parseSafeColor(primaryHex, Color.rgb(34, 197, 94))
        canvas.drawRoundRect(20f, 20f, 108f, 108f, 20f, 20f, p)
        p.color = parseSafeColor(accentHex, Color.rgb(56, 189, 248))
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        canvas.drawRoundRect(30f, 30f, 98f, 98f, 14f, 14f, p)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        return out.toByteArray()
    }

    fun parseSafeColor(hex: String, fallback: Int): Int {
        return try {
            val cleaned = if (hex.startsWith("#")) hex else "#$hex"
            Color.parseColor(cleaned)
        } catch (_: Exception) {
            fallback
        }
    }
}
