package org.oxygen.utils.other

import net.minecraft.client.Minecraft
import net.minecraft.network.play.server.S3FPacketCustomPayload
import net.minecraft.scoreboard.ScoreObjective
import net.minecraft.scoreboard.ScorePlayerTeam
import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.PacketEvent
import org.oxygen.event.events.TickEvent
import org.oxygen.module.modules.world.Check.Companion.HypixelLobby
import org.oxygen.utils.MinecraftWrapper
import org.oxygen.utils.timer.TimeHelper
import java.nio.charset.StandardCharsets

object ServerUtils {

    var isHypixelC0F = false
    var isHypixelS3F = false

    private val mc: Minecraft = Minecraft.getMinecraft()
    private val timer = TimeHelper()

    var server: Server = Server.Unknown
    var scoreboard: ScoreboardServer = ScoreboardServer.Unknown

    fun reset() {
        server = Server.Unknown
        scoreboard = ScoreboardServer.Unknown
        isHypixelC0F = false
        isHypixelS3F = false
    }

    @EventTarget
    fun onPacket(event: PacketEvent) {
        if (!MinecraftWrapper.isInGame) return
        if (event.packetType != PacketEvent.PacketType.Recieve) return
        val packet = event.packet
        if (packet is S3FPacketCustomPayload) {
            processS3F(packet)
        }
    }

    @EventTarget
    fun onPacket(event: TickEvent) {
        if (!MinecraftWrapper.isInGame) return
        if (!timer.isDelayComplete(1000.0)) return

        processScoreboard()
        if (!isOnHypixel()) {
            tick()
        } else {
            server = Server.Hypixel
        }
        timer.reset()
    }

    fun processS3F(packet: S3FPacketCustomPayload) {
        if (isHypixelS3F) return
        try {
            val data = packet.bufferData ?: return
            val start = data.readerIndex()
            val length = data.writerIndex() - start
            if (length <= 0) return
            val bytes = ByteArray(length)
            data.getBytes(start, bytes)
            val payload = String(bytes, StandardCharsets.UTF_8)
            if (payload.contains("BungeeCord (Hypixel) <- vanilla")) {
                isHypixelS3F = true
            }
        } catch (_: Exception) {
        }
    }

    fun isOnHypixel(): Boolean = scoreboard == ScoreboardServer.Hypixel && !mc.isSingleplayer

    fun processScoreboard() {
        if (!MinecraftWrapper.isInGame) return
        val world = mc.theWorld ?: return
        val player = mc.thePlayer ?: return
        val scoreboard = world.scoreboard ?: return

        var targeted: ScoreObjective? = null
        val playerTeam = scoreboard.getPlayersTeam(player.name)
        if (playerTeam != null) {
            val colorIndex = playerTeam.chatFormat.colorIndex
            if (colorIndex >= 0) {
                targeted = scoreboard.getObjectiveInDisplaySlot(3 + colorIndex)
            }
        }

        val objective = targeted ?: scoreboard.getObjectiveInDisplaySlot(1)
        if (objective != null) {
            renderScoreboard(objective)
        }
    }

    private fun renderScoreboard(objective: ScoreObjective) {
        val sb = objective.scoreboard
        val all = sb.getSortedScores(objective)
        val filtered = all.filter { it.playerName != null && !it.playerName.startsWith("#") }
        val shown = if (filtered.size > 15) {
            filtered.drop((all.size - 15).coerceAtLeast(0))
        } else {
            filtered
        }

        for (score in shown) {
            val team = sb.getPlayersTeam(score.playerName)
            val line = ScorePlayerTeam.formatPlayerName(team, score.playerName)

            when {
                line.equals("§eplay.rewound.c§d§r§ec", ignoreCase = true) -> {
                    server = Server.RewoundCC
                    scoreboard = ScoreboardServer.REWOUNDCC
                }
                line.equals("§ewww.hypixel.to§e§r§eday", ignoreCase = true) -> {
                    server = Server.HypixelTD
                    scoreboard = ScoreboardServer.HypixelTD
                }
            }
            val hypixelNet = "www.hypixel.net"
            val chars = hypixelNet.count { line.contains(it.toString()) }
            if (chars == hypixelNet.length && server != Server.Hypixel) {
                server = Server.Hypixel
                scoreboard = ScoreboardServer.Hypixel
            }
        }
    }

    fun tick() {
        if (mc.isSingleplayer) {
            server = Server.SinglePlayer
            return
        }
        if (!MinecraftWrapper.isInGame) return
        val data = mc.currentServerData ?: return
        val motd = data.serverMOTD ?: return

        server = when {
            motd.contains("Mineplex") -> Server.Mineplex
            motd.contains("CubeCraft") -> Server.CubeCraft
            motd.contains("REWOUND") -> Server.RewoundCC
            motd.contains("Project Legacy | Hypixel Recreation") -> Server.HypixelTD
            else -> Server.Unknown
        }
    }

    fun isServerLobby(): Boolean {
        if (!HypixelLobby.value || !MinecraftWrapper.isInWorld) return false
        val world = MinecraftWrapper.world ?: return false
        val strings = arrayOf("CLICK TO PLAY", "点击开始游戏")
        for (entity in world.loadedEntityList) {
            if (entity.name.startsWith("§e§l")) {
                for (text in strings) {
                    if (entity.name == "§e§l$text") {
                        return true
                    }
                }
            }
        }
        return false
    }

    enum class Server {
        HypixelTD, RewoundCC, Hypixel, Mineplex, CubeCraft, Unknown, SinglePlayer
    }

    enum class ScoreboardServer {
        HypixelTD, REWOUNDCC, Hypixel, Unknown
    }
}
