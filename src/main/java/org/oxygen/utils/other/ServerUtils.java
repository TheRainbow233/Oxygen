package org.oxygen.utils.other;


import org.oxygen.annotations.EventTarget;
import org.oxygen.event.events.PacketEvent;
import org.oxygen.event.events.TickEvent;
import org.oxygen.module.modules.world.Check;
import org.oxygen.utils.MinecraftWrapper;
import org.oxygen.utils.timer.TimeHelper;
import com.google.common.base.Predicate;
import com.google.common.collect.Iterables;
import com.google.common.collect.Lists;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.entity.Entity;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S3FPacketCustomPayload;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;

public class ServerUtils {
	public static ServerUtils INSTANCE;

    public boolean isHypixelScoreboard = false;
	public boolean isHypixelC0F = false;
	public boolean isHypixelS3F = false;

	Minecraft mc = Minecraft.getMinecraft();
	TimeHelper timer = new TimeHelper();


	public static Server server = Server.Unknown;

	public ServerUtils() {
		INSTANCE = this;
	}

	public void reset() {
		server = Server.Unknown;
		isHypixelScoreboard = false;
		isHypixelC0F = false;
		isHypixelS3F = false;
	}

	@EventTarget
	public void onPacket(PacketEvent e) {
		if (!MinecraftWrapper.isInGame()) {
			return;
		}
        if (e.getPacketType() == PacketEvent.PacketType.Recieve) {
				Packet<?> packet = e.getPacket();
				if (packet instanceof S3FPacketCustomPayload) {
					processS3F((S3FPacketCustomPayload) packet);
				}
			}
	}

	@EventTarget
	public void onPacket(TickEvent e) {
		if (!MinecraftWrapper.isInGame()) {
			return;
		}
			if (timer.isDelayComplete(1000)) {
				processScoreboard();
				if (!isOnHypixel()) {
					tick();
				} else {
					server = Server.Hypixel;
				}
				timer.reset();
			}
	}

	public void processS3F(S3FPacketCustomPayload packet) {
		if (isHypixelS3F) return;
		try {
			PacketBuffer data = packet.getBufferData();
			if (data == null) return;
			int start = data.readerIndex();
			int length = data.writerIndex() - start;
			if (length <= 0) return;
			byte[] bytes = new byte[length];
			data.getBytes(start, bytes);
			String payload = new String(bytes, StandardCharsets.UTF_8);
			if (payload.contains("BungeeCord (Hypixel) <- vanilla")) {
				isHypixelS3F = true;
			}
		} catch (Exception ignored) {
		}
	}

	public boolean isOnHypixel() {
		return isHypixelScoreboard && !mc.isSingleplayer();
	}

	public void processScoreboard() {
		if (!MinecraftWrapper.isInGame()) return;
		Scoreboard scoreboard = this.mc.theWorld.getScoreboard();
		ScoreObjective scoreobjective = null;
		ScorePlayerTeam scoreplayerteam = scoreboard.getPlayersTeam(this.mc.thePlayer.getName());

		if (scoreplayerteam != null) {
			int i1 = scoreplayerteam.getChatFormat().getColorIndex();

			if (i1 >= 0) {
				scoreobjective = scoreboard.getObjectiveInDisplaySlot(3 + i1);
			}
		}

		ScoreObjective scoreobjective1 = scoreobjective != null ? scoreobjective
				: scoreboard.getObjectiveInDisplaySlot(1);

		if (scoreobjective1 != null) {
			fakeRenderScoreboard(scoreobjective1);
		}
	}

	private void fakeRenderScoreboard(ScoreObjective objective) {
		Scoreboard scoreboard = objective.getScoreboard();
		Collection collection = scoreboard.getSortedScores(objective);
		ArrayList arraylist = Lists.newArrayList(Iterables.filter(collection, new Predicate() {

			public boolean apply(Score p_apply_1_) {
				return p_apply_1_.getPlayerName() != null && !p_apply_1_.getPlayerName().startsWith("#");
			}

			public boolean apply(Object p_apply_1_) {
				return this.apply((Score) p_apply_1_);
			}
		}));

		ArrayList arraylist1;

		if (arraylist.size() > 15) {
			arraylist1 = Lists.newArrayList(Iterables.skip(arraylist, collection.size() - 15));
		} else {
			arraylist1 = arraylist;
		}

		for (Object b : arraylist1) {
			Score score1 = (Score) b;
			ScorePlayerTeam scoreplayerteam1 = scoreboard.getPlayersTeam(score1.getPlayerName());
			String s1 = ScorePlayerTeam.formatPlayerName(scoreplayerteam1, score1.getPlayerName());
			int chars = 0;
			String str = "www.hypixel.net";

			for (char c : str.toCharArray()) {
				if (s1.contains(String.valueOf(c))) chars++;
			}

			if (chars == str.length() && ServerUtils.server != Server.Hypixel) {
				ServerUtils.server = Server.Hypixel;
				ServerUtils.INSTANCE.isHypixelScoreboard = true;
			}
		}
	}

	public void tick() {
		if (mc.isSingleplayer()) {
			server = Server.SinglePlayer;
		} else {
			if (!MinecraftWrapper.isInGame()) return;
			ServerData data = mc.getCurrentServerData();
			String motd = data.serverMOTD;

			if (motd.contains("Mineplex")) {
				server = Server.Mineplex;
			} else if (motd.contains("CubeCraft")) {
				server = Server.CubeCraft;
			} else {
				server = Server.Unknown;
			}
		}
	}

	public static boolean isHypixelLobby() {
		if (!Check.getHypixelLobby().getValue() || !MinecraftWrapper.isInWorld())
			return false;
		String[] strings = new String[] {"CLICK TO PLAY", "点击开始游戏"};
		for (Entity entity : MinecraftWrapper.getWorld().loadedEntityList) {
			if (entity.getName().startsWith("§e§l")) {
				for (String string : strings) {
					if (entity.getName().equals("§e§l" + string)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	public enum Server {
		Hypixel, HypixelCN, Mineplex, CubeCraft, Unknown, SinglePlayer
	}
}
