package com.example.bedrock

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object McAddonPackager {

    fun writeMcAddon(context: Context, pkg: GeneratedModPackage): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val slug = pkg.blueprint.id.ifBlank { "bedrock_addon" }
        val file = File(dir, "$slug.mcaddon")
        val bpRoot = "${slug}_BP"
        val rpRoot = "${slug}_RP"
        fun mapEntry(path: String): String = when {
            path.startsWith("BP/") -> "$bpRoot/${path.removePrefix("BP/")}"
            path.startsWith("RP/") -> "$rpRoot/${path.removePrefix("RP/")}"
            else -> path
        }
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            pkg.textFiles.forEach { (path, content) ->
                zip.putNextEntry(ZipEntry(mapEntry(path)))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            pkg.pngFiles.forEach { (path, bytes) ->
                zip.putNextEntry(ZipEntry(mapEntry(path)))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return file
    }

    fun writeServerWorldZip(
        context: Context,
        config: ServerWorldConfig,
        deployedMods: List<GeneratedModPackage>
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val slug = config.levelName.lowercase().replace(Regex("[^a-z0-9_]"), "_").ifBlank { "forge_world" }
        val file = File(dir, "${slug}_24x7_server.zip")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            fun addText(path: String, text: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(text.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            addText("server.properties", config.serverProperties)
            addText("permissions.json", config.permissionsJson)
            addText("allowlist.json", config.allowlistJson)
            addText("worlds/${config.levelName}/world_behavior_packs.json", config.worldBehaviorPacksJson)
            addText("worlds/${config.levelName}/world_resource_packs.json", config.worldResourcePacksJson)
            addText("resource_packs/forge_world/biomes_client.json", config.biomesClientJson)
            addText("behavior_packs/forge_world/scripts/world_builder.js", config.worldBuilderScript)
            addText("server-agent.js", buildCompanionAgentScript(config.port))

            deployedMods.forEach { mod ->
                mod.textFiles.forEach { (p, c) ->
                    addText("mods/${mod.blueprint.id}/$p", c)
                }
                mod.pngFiles.forEach { (p, b) ->
                    zip.putNextEntry(ZipEntry("mods/${mod.blueprint.id}/$p"))
                    zip.write(b)
                    zip.closeEntry()
                }
            }
        }
        return file
    }

    fun writeCompanionAgentFile(context: Context, port: Int = 19132): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "server-agent.js")
        file.writeText(buildCompanionAgentScript(port), Charsets.UTF_8)
        return file
    }

    fun buildDefaultServerProperties(config: ServerWorldConfig): String = """
        # Bedrock AI Forge — 24/7 100-Player Server Configuration
        server-name=${config.serverName}
        gamemode=${config.gameMode}
        force-gamemode=false
        difficulty=${config.difficulty}
        allow-cheats=${config.allowCheats}
        max-players=${config.maxPlayers}
        online-mode=${config.onlineMode}
        allow-list=false
        server-port=${config.port}
        server-portv6=${config.port + 1}
        view-distance=${config.viewDistance}
        tick-distance=${config.tickDistance}
        player-idle-timeout=0
        max-threads=8
        level-name=${config.levelName}
        default-player-permission-level=member
        texturepack-required=false
        content-log-file-enabled=true
        compression-threshold=1
        server-authoritative-movement=server-auth
        motd=${config.motd}
    """.trimIndent()

    fun buildPermissionsJson(ops: List<ServerOperator>): String {
        val arr = JSONArray()
        ops.forEach { op ->
            arr.put(JSONObject().apply {
                put("permission", op.permission.jsonValue)
                put("xuid", op.xuid.ifBlank { "pending_${op.gamertag.lowercase().replace(Regex("[^a-z0-9]"), "")}" })
                put("name", op.gamertag)
            })
        }
        return arr.toString(2)
    }

    fun buildPackLinksJson(mods: List<GeneratedModPackage>, isBehavior: Boolean): String {
        val arr = JSONArray()
        mods.forEach { mod ->
            arr.put(JSONObject().apply {
                put("pack_id", if (isBehavior) mod.bpHeaderUuid else mod.rpHeaderUuid)
                put("version", JSONArray(listOf(1, 0, 0)))
            })
        }
        return arr.toString(2)
    }

    fun buildDefaultBiomesClientJson(skyHex: String, fogHex: String, waterHex: String): String {
        return JSONObject().apply {
            put("biomes", JSONObject().apply {
                put("default", JSONObject().apply {
                    put("water_surface_color", waterHex)
                    put("water_fog_color", fogHex)
                    put("water_surface_transparency", 0.68)
                    put("fog_color", fogHex)
                    put("fog_identifier", "minecraft:fog_default")
                })
                put("plains", JSONObject().apply {
                    put("sky_color", skyHex)
                    put("fog_color", fogHex)
                    put("water_surface_color", waterHex)
                })
            })
        }.toString(2)
    }

    fun buildDefaultWorldBuilderScript(config: ServerWorldConfig): String {
        val structuresList = config.spawnStructures.joinToString(", ") { "\"$it\"" }
        return """
            // Generated by Bedrock AI Forge — Automated Spawn & Structure Builder
            import { world, system } from "@minecraft/server";

            const STRUCTURES = [$structuresList];
            let builtOnce = false;

            world.afterEvents.playerSpawn.subscribe((ev) => {
              if (builtOnce) return;
              builtOnce = true;
              const dim = ev.player.dimension;
              const p = ev.player.location;
              const bx = Math.floor(p.x);
              const by = Math.floor(p.y);
              const bz = Math.floor(p.z);

              system.run(() => {
                // Build Emerald Spawn Hub Platform
                dim.runCommandAsync(`fill ${'$'}{bx - 12} ${'$'}{by - 1} ${'$'}{bz - 12} ${'$'}{bx + 12} ${'$'}{by - 1} ${'$'}{bz + 12} stonebrick`);
                dim.runCommandAsync(`fill ${'$'}{bx - 12} ${'$'}{by - 1} ${'$'}{bz - 12} ${'$'}{bx + 12} ${'$'}{by - 1} ${'$'}{bz - 12} emerald_block`);
                dim.runCommandAsync(`fill ${'$'}{bx - 12} ${'$'}{by - 1} ${'$'}{bz + 12} ${'$'}{bx + 12} ${'$'}{by - 1} ${'$'}{bz + 12} emerald_block`);
                // Four Spawn Beacon Pillars
                for (const dx of [-10, 10]) {
                  for (const dz of [-10, 10]) {
                    dim.runCommandAsync(`fill ${'$'}{bx + dx} ${'$'}{by} ${'$'}{bz + dz} ${'$'}{bx + dx} ${'$'}{by + 6} ${'$'}{bz + dz} deepslate_bricks`);
                    dim.runCommandAsync(`setblock ${'$'}{bx + dx} ${'$'}{by + 7} ${'$'}{bz + dz} sea_lantern`);
                  }
                }
                // Auto-Paved Trade Road (North-South)
                dim.runCommandAsync(`fill ${'$'}{bx - 2} ${'$'}{by - 1} ${'$'}{bz + 13} ${'$'}{bx + 2} ${'$'}{by - 1} ${'$'}{bz + 64} polished_deepslate`);
                world.sendMessage(`§a[Forge Server] §fBuilt spawn structures: ${'$'}{STRUCTURES.join(" • ")}`);
              });
            });
        """.trimIndent()
    }

    fun buildCompanionAgentScript(bedrockPort: Int = 19132): String = """
        #!/usr/bin/env node
        /**
         * Bedrock AI Forge — 24/7 Server Companion Agent (server-agent.js)
         * Drop this file on any Linux VPS, Pterodactyl container, or cloud host:
         *   AGENT_TOKEN=your-secret-token PORT=8787 node server-agent.js
         *
         * Features:
         *  - Keeps Bedrock Dedicated Server (BDS) alive 24/7 with auto-restart watchdog
         *  - Exposes live public IP & Bedrock UDP port ($bedrockPort) to the Android app
         *  - Accepts one-tap .mcaddon / world / OP list deployments from Bedrock AI Forge
         */
        const http = require("http");
        const fs = require("fs");
        const path = require("path");
        const { spawn } = require("child_process");

        const AGENT_PORT = Number(process.env.PORT || 8787);
        const BEDROCK_PORT = Number(process.env.BEDROCK_PORT || $bedrockPort);
        const AGENT_TOKEN = process.env.AGENT_TOKEN || "change-me-in-env";
        const BDS_DIR = process.env.BDS_DIR || path.join(__dirname, "bedrock_server");
        let bdsProc = null;

        function ensureDirs() {
          ["behavior_packs", "resource_packs", "worlds/ForgeWorld"].forEach((d) => {
            fs.mkdirSync(path.join(BDS_DIR, d), { recursive: true });
          });
        }

        function startBedrockWatchdog() {
          const bin = path.join(BDS_DIR, process.platform === "win32" ? "bedrock_server.exe" : "bedrock_server");
          if (!fs.existsSync(bin)) {
            console.log("[agent] Place BDS binary in", BDS_DIR, "— running API standby mode.");
            return;
          }
          const launch = () => {
            console.log("[agent] Starting 24/7 Bedrock Dedicated Server on port", BEDROCK_PORT);
            bdsProc = spawn(bin, [], { cwd: BDS_DIR, env: { ...process.env, LD_LIBRARY_PATH: "." }, stdio: "inherit" });
            bdsProc.on("exit", (code) => {
              console.warn("[agent] BDS exited with code", code, "— restarting in 5s...");
              setTimeout(launch, 5000);
            });
          };
          launch();
        }

        function authorized(req) {
          if (AGENT_TOKEN === "change-me-in-env") return true;
          return req.headers.authorization === `Bearer ${'$'}{AGENT_TOKEN}`;
        }

        function sendJson(res, status, data) {
          res.writeHead(status, { "Content-Type": "application/json" });
          res.end(JSON.stringify(data));
        }

        const server = http.createServer((req, res) => {
          if (!authorized(req)) return sendJson(res, 401, { error: "Unauthorized" });

          if (req.method === "GET" && req.url === "/status") {
            return sendJson(res, 200, {
              online: true,
              ip: process.env.PUBLIC_IP || req.socket.localAddress?.replace("::ffff:", "") || "127.0.0.1",
              port: BEDROCK_PORT,
              maxPlayers: 100,
              bdsRunning: Boolean(bdsProc),
              uptimeSec: Math.floor(process.uptime()),
            });
          }

          let body = "";
          req.on("data", (chunk) => (body += chunk));
          req.on("end", () => {
            if (req.method === "POST" && req.url === "/ops") {
              ensureDirs();
              fs.writeFileSync(path.join(BDS_DIR, "permissions.json"), body || "[]", "utf8");
              return sendJson(res, 200, { ok: true, message: "permissions.json updated" });
            }
            if (req.method === "POST" && req.url === "/deploy") {
              ensureDirs();
              const payload = JSON.parse(body || "{}");
              if (payload.serverProperties) {
                fs.writeFileSync(path.join(BDS_DIR, "server.properties"), payload.serverProperties, "utf8");
              }
              if (payload.permissionsJson) {
                fs.writeFileSync(path.join(BDS_DIR, "permissions.json"), payload.permissionsJson, "utf8");
              }
              if (payload.files && typeof payload.files === "object") {
                for (const [relPath, content] of Object.entries(payload.files)) {
                  const safeRel = path.normalize(relPath).replace(/^(\.\.(\/|\\|${'$'}))+/g, "");
                  const target = path.join(BDS_DIR, safeRel);
                  fs.mkdirSync(path.dirname(target), { recursive: true });
                  fs.writeFileSync(target, String(content), "utf8");
                }
              }
              if (bdsProc) bdsProc.stdin?.write("reload\n");
              return sendJson(res, 200, { ok: true, ip: process.env.PUBLIC_IP || "127.0.0.1", port: BEDROCK_PORT });
            }
            sendJson(res, 404, { error: "Not found" });
          });
        });

        ensureDirs();
        startBedrockWatchdog();
        server.listen(AGENT_PORT, "0.0.0.0", () => {
          console.log(`[agent] Bedrock AI Forge companion listening on :${'$'}{AGENT_PORT}`);
        });
    """.trimIndent()
}
