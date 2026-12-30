package com.example.bedrock

object PreRiggedTemplates {

    fun build(
        type: TemplateType,
        identifier: String,
        primaryHex: String,
        secondaryHex: String,
        accentHex: String
    ): RiggedGeometry {
        val geoId = "geometry.addon.$identifier"
        return when (type) {
            TemplateType.SPORTS_CAR -> sportsCar(geoId, primaryHex, secondaryHex, accentHex)
            TemplateType.SUV -> suv(geoId, primaryHex, secondaryHex, accentHex)
            TemplateType.BIPEDAL_DINO -> bipedalDino(geoId, primaryHex, secondaryHex, accentHex)
            TemplateType.QUADRUPED_CREATURE -> quadruped(geoId, primaryHex, secondaryHex, accentHex)
            TemplateType.CUSTOM_CROP -> customCrop(geoId, primaryHex, secondaryHex, accentHex)
            TemplateType.SWORD_TOOL -> swordTool(geoId, primaryHex, secondaryHex, accentHex)
            TemplateType.BUILDING_STRUCTURE -> building(geoId, primaryHex, secondaryHex, accentHex)
        }
    }

    private fun sportsCar(geoId: String, p: String, s: String, a: String) = RiggedGeometry(
        identifier = geoId,
        textureWidth = 128,
        textureHeight = 128,
        bones = listOf(
            BoneDef("root", null, Vec3(0f, 0f, 0f)),
            BoneDef(
                "body", "root", Vec3(0f, 7f, 0f),
                cubes = listOf(
                    BoneBox(-11f, 4f, -20f, 22f, 6f, 40f, p, uvX = 0, uvY = 0),
                    BoneBox(-9.5f, 10f, -9f, 19f, 5.5f, 19f, s, uvX = 0, uvY = 46),
                    BoneBox(-10f, 6f, -21.5f, 20f, 3f, 2f, s, uvX = 0, uvY = 72)
                )
            ),
            BoneDef(
                "chassis", "body", Vec3(0f, 4f, 0f),
                cubes = listOf(
                    BoneBox(-11.5f, 2.5f, -19f, 23f, 2f, 38f, "#111827", uvX = 0, uvY = 80)
                )
            ),
            BoneDef(
                "headlights", "body", Vec3(0f, 7f, -20f),
                cubes = listOf(
                    BoneBox(-9.5f, 6.5f, -20.8f, 5f, 2.2f, 1f, a, uvX = 96, uvY = 0),
                    BoneBox(4.5f, 6.5f, -20.8f, 5f, 2.2f, 1f, a, uvX = 96, uvY = 8),
                    BoneBox(-9.5f, 6.8f, 19.6f, 6f, 2f, 1f, "#EF4444", uvX = 96, uvY = 16),
                    BoneBox(3.5f, 6.8f, 19.6f, 6f, 2f, 1f, "#EF4444", uvX = 96, uvY = 24)
                )
            ),
            BoneDef(
                "spoiler", "body", Vec3(0f, 12f, 18f),
                cubes = listOf(
                    BoneBox(-11f, 12.5f, 16f, 22f, 1.5f, 5f, a, uvX = 64, uvY = 46),
                    BoneBox(-6.5f, 10f, 17f, 1.5f, 3f, 2f, s, uvX = 64, uvY = 56),
                    BoneBox(5f, 10f, 17f, 1.5f, 3f, 2f, s, uvX = 72, uvY = 56)
                )
            ),
            BoneDef(
                "steering_wheel", "body", Vec3(-4f, 11f, -6f),
                cubes = listOf(
                    BoneBox(-6f, 10f, -6.5f, 4f, 3f, 1.2f, a, uvX = 96, uvY = 32)
                )
            ),
            BoneDef(
                "wheel_fl", "root", Vec3(-11f, 4f, -13f),
                cubes = listOf(
                    BoneBox(-13.5f, 0f, -17f, 3.5f, 8f, 8f, "#0F172A", uvX = 0, uvY = 100),
                    BoneBox(-13.9f, 2f, -15f, 0.8f, 4f, 4f, a, uvX = 24, uvY = 100)
                )
            ),
            BoneDef(
                "wheel_fr", "root", Vec3(11f, 4f, -13f),
                cubes = listOf(
                    BoneBox(10f, 0f, -17f, 3.5f, 8f, 8f, "#0F172A", uvX = 0, uvY = 100),
                    BoneBox(13.1f, 2f, -15f, 0.8f, 4f, 4f, a, uvX = 24, uvY = 100)
                )
            ),
            BoneDef(
                "wheel_bl", "root", Vec3(-11f, 4f, 12f),
                cubes = listOf(
                    BoneBox(-13.8f, 0f, 8f, 3.8f, 8f, 8f, "#0F172A", uvX = 0, uvY = 100),
                    BoneBox(-14.2f, 2f, 10f, 0.8f, 4f, 4f, a, uvX = 24, uvY = 100)
                )
            ),
            BoneDef(
                "wheel_br", "root", Vec3(11f, 4f, 12f),
                cubes = listOf(
                    BoneBox(10f, 0f, 8f, 3.8f, 8f, 8f, "#0F172A", uvX = 0, uvY = 100),
                    BoneBox(13.4f, 2f, 10f, 0.8f, 4f, 4f, a, uvX = 24, uvY = 100)
                )
            )
        )
    )

    private fun suv(geoId: String, p: String, s: String, a: String) = RiggedGeometry(
        identifier = geoId,
        textureWidth = 128,
        textureHeight = 128,
        bones = listOf(
            BoneDef("root", null, Vec3(0f, 0f, 0f)),
            BoneDef(
                "body", "root", Vec3(0f, 9f, 0f),
                cubes = listOf(
                    BoneBox(-12f, 6f, -21f, 24f, 9f, 42f, p, uvX = 0, uvY = 0),
                    BoneBox(-12.5f, 4f, -22f, 25f, 3f, 44f, "#111827", uvX = 0, uvY = 52)
                )
            ),
            BoneDef(
                "cabin", "body", Vec3(0f, 15f, 2f),
                cubes = listOf(
                    BoneBox(-11f, 15f, -9f, 22f, 10f, 28f, s, uvX = 0, uvY = 76),
                    BoneBox(-9.5f, 16.5f, -10f, 19f, 6f, 1.5f, a, uvX = 64, uvY = 0)
                )
            ),
            BoneDef(
                "roof_rack", "cabin", Vec3(0f, 25.5f, 4f),
                cubes = listOf(
                    BoneBox(-9f, 25f, -6f, 1.5f, 2f, 22f, a, uvX = 96, uvY = 0),
                    BoneBox(7.5f, 25f, -6f, 1.5f, 2f, 22f, a, uvX = 96, uvY = 24),
                    BoneBox(-9f, 25.8f, -4f, 18f, 1f, 2f, a, uvX = 64, uvY = 12),
                    BoneBox(-9f, 25.8f, 10f, 18f, 1f, 2f, a, uvX = 64, uvY = 16)
                )
            ),
            BoneDef(
                "spare_wheel", "body", Vec3(0f, 12f, 22f),
                cubes = listOf(
                    BoneBox(-5f, 8f, 20.8f, 10f, 10f, 3.5f, "#0F172A", uvX = 96, uvY = 48)
                )
            ),
            BoneDef("wheel_fl", "root", Vec3(-12f, 5f, -13f), cubes = listOf(BoneBox(-15f, 0f, -18f, 4f, 10f, 10f, "#0F172A", uvX = 0, uvY = 108))),
            BoneDef("wheel_fr", "root", Vec3(12f, 5f, -13f), cubes = listOf(BoneBox(11f, 0f, -18f, 4f, 10f, 10f, "#0F172A", uvX = 0, uvY = 108))),
            BoneDef("wheel_bl", "root", Vec3(-12f, 5f, 13f), cubes = listOf(BoneBox(-15f, 0f, 8f, 4f, 10f, 10f, "#0F172A", uvX = 0, uvY = 108))),
            BoneDef("wheel_br", "root", Vec3(12f, 5f, 13f), cubes = listOf(BoneBox(11f, 0f, 8f, 4f, 10f, 10f, "#0F172A", uvX = 0, uvY = 108)))
        )
    )

    private fun bipedalDino(geoId: String, p: String, s: String, a: String) = RiggedGeometry(
        identifier = geoId,
        textureWidth = 128,
        textureHeight = 128,
        bones = listOf(
            BoneDef("root", null, Vec3(0f, 0f, 0f)),
            BoneDef(
                "body", "root", Vec3(0f, 18f, 0f),
                cubes = listOf(
                    BoneBox(-7f, 14f, -10f, 14f, 14f, 22f, p, uvX = 0, uvY = 0),
                    BoneBox(-2f, 28f, -6f, 4f, 3f, 14f, a, uvX = 64, uvY = 0)
                )
            ),
            BoneDef(
                "neck", "body", Vec3(0f, 22f, -10f),
                cubes = listOf(BoneBox(-4.5f, 20f, -18f, 9f, 10f, 10f, s, uvX = 0, uvY = 38))
            ),
            BoneDef(
                "head", "neck", Vec3(0f, 28f, -16f),
                cubes = listOf(
                    BoneBox(-5.5f, 25f, -30f, 11f, 9f, 15f, p, uvX = 40, uvY = 38),
                    BoneBox(-5.8f, 30f, -24f, 2f, 2f, 2f, a, uvX = 96, uvY = 0),
                    BoneBox(3.8f, 30f, -24f, 2f, 2f, 2f, a, uvX = 96, uvY = 6)
                )
            ),
            BoneDef(
                "jaw", "head", Vec3(0f, 25f, -18f),
                cubes = listOf(
                    BoneBox(-4.5f, 21f, -29f, 9f, 4f, 12f, s, uvX = 0, uvY = 64)
                )
            ),
            BoneDef(
                "leg_l", "root", Vec3(-6f, 16f, 2f),
                cubes = listOf(
                    BoneBox(-10f, 8f, -3f, 5.5f, 10f, 8f, p, uvX = 46, uvY = 64),
                    BoneBox(-9.5f, 0f, -5f, 4.5f, 8f, 9f, s, uvX = 74, uvY = 64)
                )
            ),
            BoneDef(
                "leg_r", "root", Vec3(6f, 16f, 2f),
                cubes = listOf(
                    BoneBox(4.5f, 8f, -3f, 5.5f, 10f, 8f, p, uvX = 46, uvY = 64),
                    BoneBox(5f, 0f, -5f, 4.5f, 8f, 9f, s, uvX = 74, uvY = 64)
                )
            ),
            BoneDef(
                "arm_l", "body", Vec3(-7f, 18f, -9f),
                cubes = listOf(BoneBox(-9.5f, 13f, -12f, 2.5f, 6f, 3f, s, uvX = 96, uvY = 16))
            ),
            BoneDef(
                "arm_r", "body", Vec3(7f, 18f, -9f),
                cubes = listOf(BoneBox(7f, 13f, -12f, 2.5f, 6f, 3f, s, uvX = 96, uvY = 16))
            ),
            BoneDef(
                "tail", "body", Vec3(0f, 20f, 12f),
                cubes = listOf(BoneBox(-4.5f, 17f, 12f, 9f, 8f, 14f, p, uvX = 0, uvY = 88))
            ),
            BoneDef(
                "tail_tip", "tail", Vec3(0f, 20f, 26f),
                cubes = listOf(BoneBox(-2.5f, 18.5f, 26f, 5f, 5f, 12f, a, uvX = 48, uvY = 88))
            )
        )
    )

    private fun quadruped(geoId: String, p: String, s: String, a: String) = RiggedGeometry(
        identifier = geoId,
        textureWidth = 64,
        textureHeight = 64,
        bones = listOf(
            BoneDef("root", null, Vec3(0f, 0f, 0f)),
            BoneDef(
                "body", "root", Vec3(0f, 12f, 0f),
                cubes = listOf(BoneBox(-6f, 9f, -11f, 12f, 10f, 22f, p, uvX = 0, uvY = 0))
            ),
            BoneDef(
                "head", "body", Vec3(0f, 15f, -11f),
                cubes = listOf(
                    BoneBox(-4.5f, 13f, -20f, 9f, 8f, 9f, s, uvX = 0, uvY = 32),
                    BoneBox(-5f, 21f, -16f, 2f, 3f, 2f, a, uvX = 36, uvY = 32),
                    BoneBox(3f, 21f, -16f, 2f, 3f, 2f, a, uvX = 44, uvY = 32)
                )
            ),
            BoneDef(
                "jaw", "head", Vec3(0f, 13f, -16f),
                cubes = listOf(BoneBox(-3f, 11f, -22f, 6f, 3f, 5f, a, uvX = 36, uvY = 38))
            ),
            BoneDef("leg_fl", "root", Vec3(-4.5f, 9f, -8f), cubes = listOf(BoneBox(-6f, 0f, -10f, 3.5f, 9f, 3.5f, s, uvX = 0, uvY = 50))),
            BoneDef("leg_fr", "root", Vec3(4.5f, 9f, -8f), cubes = listOf(BoneBox(2.5f, 0f, -10f, 3.5f, 9f, 3.5f, s, uvX = 0, uvY = 50))),
            BoneDef("leg_bl", "root", Vec3(-4.5f, 9f, 8f), cubes = listOf(BoneBox(-6f, 0f, 6f, 3.5f, 9f, 3.5f, s, uvX = 0, uvY = 50))),
            BoneDef("leg_br", "root", Vec3(4.5f, 9f, 8f), cubes = listOf(BoneBox(2.5f, 0f, 6f, 3.5f, 9f, 3.5f, s, uvX = 0, uvY = 50))),
            BoneDef("tail", "body", Vec3(0f, 16f, 11f), cubes = listOf(BoneBox(-1.5f, 13f, 11f, 3f, 3f, 9f, a, uvX = 20, uvY = 50)))
        )
    )

    private fun customCrop(geoId: String, p: String, s: String, a: String) = RiggedGeometry(
        identifier = geoId,
        textureWidth = 64,
        textureHeight = 64,
        bones = listOf(
            BoneDef("root", null, Vec3(0f, 0f, 0f)),
            BoneDef("soil_base", "root", Vec3(0f, 0f, 0f), cubes = listOf(BoneBox(-8f, 0f, -8f, 16f, 2.5f, 16f, "#5C4033", uvX = 0, uvY = 0))),
            BoneDef("stem_0", "root", Vec3(0f, 2.5f, 0f), cubes = listOf(BoneBox(-1.8f, 2.5f, -1.8f, 3.6f, 9f, 3.6f, p, uvX = 0, uvY = 20))),
            BoneDef("stem_1", "stem_0", Vec3(0f, 11.5f, 0f), cubes = listOf(BoneBox(-1.2f, 11.5f, -1.2f, 2.4f, 8f, 2.4f, s, uvX = 16, uvY = 20))),
            BoneDef("leaf_l", "stem_0", Vec3(-1.5f, 9f, 0f), rotation = Vec3(0f, 0f, 20f), cubes = listOf(BoneBox(-8.5f, 9f, -3f, 7f, 1.5f, 6f, p, uvX = 0, uvY = 36))),
            BoneDef("leaf_r", "stem_0", Vec3(1.5f, 10f, 0f), rotation = Vec3(0f, 0f, -20f), cubes = listOf(BoneBox(1.5f, 10f, -3f, 7f, 1.5f, 6f, p, uvX = 0, uvY = 36))),
            BoneDef(
                "fruit_cluster", "stem_1", Vec3(0f, 19.5f, 0f),
                cubes = listOf(
                    BoneBox(-3.5f, 17.5f, -3.5f, 7f, 6.5f, 7f, a, uvX = 32, uvY = 32),
                    BoneBox(-2f, 24f, -2f, 4f, 2f, 4f, p, uvX = 32, uvY = 48)
                )
            )
        )
    )

    private fun swordTool(geoId: String, p: String, s: String, a: String) = RiggedGeometry(
        identifier = geoId,
        textureWidth = 64,
        textureHeight = 64,
        bones = listOf(
            BoneDef("root", null, Vec3(0f, 0f, 0f)),
            BoneDef("handle", "root", Vec3(0f, 5f, 0f), cubes = listOf(BoneBox(-1.6f, 0f, -1.6f, 3.2f, 9f, 3.2f, s, uvX = 0, uvY = 0))),
            BoneDef("guard", "handle", Vec3(0f, 9.5f, 0f), cubes = listOf(BoneBox(-7f, 9f, -2.5f, 14f, 2.8f, 5f, a, uvX = 16, uvY = 0))),
            BoneDef("gem_core", "guard", Vec3(0f, 10.4f, 0f), cubes = listOf(BoneBox(-2f, 8.6f, -3f, 4f, 3.6f, 6f, p, uvX = 16, uvY = 12))),
            BoneDef("blade", "guard", Vec3(0f, 12f, 0f), cubes = listOf(BoneBox(-2.8f, 11.8f, -1.1f, 5.6f, 20f, 2.2f, p, uvX = 0, uvY = 16))),
            BoneDef("tip", "blade", Vec3(0f, 31.8f, 0f), cubes = listOf(BoneBox(-1.8f, 31.8f, -0.9f, 3.6f, 5f, 1.8f, a, uvX = 20, uvY = 24)))
        )
    )

    private fun building(geoId: String, p: String, s: String, a: String) = RiggedGeometry(
        identifier = geoId,
        textureWidth = 128,
        textureHeight = 128,
        bones = listOf(
            BoneDef("root", null, Vec3(0f, 0f, 0f)),
            BoneDef("foundation", "root", Vec3(0f, 0f, 0f), cubes = listOf(BoneBox(-18f, 0f, -16f, 36f, 3f, 32f, s, uvX = 0, uvY = 0))),
            BoneDef("wall_back", "foundation", Vec3(0f, 3f, 14f), cubes = listOf(BoneBox(-16f, 3f, 12f, 32f, 18f, 3f, p, uvX = 0, uvY = 36))),
            BoneDef("wall_left", "foundation", Vec3(-15f, 3f, 0f), cubes = listOf(BoneBox(-16f, 3f, -13f, 3f, 18f, 25f, p, uvX = 0, uvY = 58))),
            BoneDef("wall_right", "foundation", Vec3(15f, 3f, 0f), cubes = listOf(BoneBox(13f, 3f, -13f, 3f, 18f, 25f, p, uvX = 0, uvY = 58))),
            BoneDef(
                "wall_front", "foundation", Vec3(0f, 3f, -13f),
                cubes = listOf(
                    BoneBox(-16f, 3f, -14f, 11f, 18f, 3f, p, uvX = 64, uvY = 36),
                    BoneBox(5f, 3f, -14f, 11f, 18f, 3f, p, uvX = 64, uvY = 36),
                    BoneBox(-5f, 15f, -14f, 10f, 6f, 3f, p, uvX = 64, uvY = 60)
                )
            ),
            BoneDef("door_frame", "wall_front", Vec3(0f, 3f, -14f), cubes = listOf(BoneBox(-5.5f, 3f, -15f, 11f, 12.5f, 1.5f, a, uvX = 64, uvY = 72))),
            BoneDef(
                "pillars", "foundation", Vec3(0f, 3f, 0f),
                cubes = listOf(
                    BoneBox(-17.5f, 3f, -15.5f, 4f, 20f, 4f, a, uvX = 96, uvY = 0),
                    BoneBox(13.5f, 3f, -15.5f, 4f, 20f, 4f, a, uvX = 96, uvY = 0),
                    BoneBox(-17.5f, 3f, 11.5f, 4f, 20f, 4f, a, uvX = 96, uvY = 0),
                    BoneBox(13.5f, 3f, 11.5f, 4f, 20f, 4f, a, uvX = 96, uvY = 0)
                )
            ),
            BoneDef(
                "roof", "foundation", Vec3(0f, 21f, 0f),
                cubes = listOf(
                    BoneBox(-19f, 21f, -17f, 38f, 4f, 34f, s, uvX = 0, uvY = 86),
                    BoneBox(-13f, 25f, -11f, 26f, 4f, 22f, a, uvX = 56, uvY = 86)
                )
            )
        )
    )
}
