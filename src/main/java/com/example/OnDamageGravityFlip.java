package com.example;

import gravity_changer.api.GravityChangerAPI;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Direction;

public class OnDamageGravityFlip implements ModInitializer {
	public static final String MOD_ID = "ondamagegravityflip";
	public static final String META_PREFIX = "ODGF:";

	private static final Direction[] DIRECTIONS = Direction.values();
	private static final Map<UUID, Long> LAST_FLIP_TICK = new HashMap<>();

	@Override
	public void onInitialize() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamageTaken, damageTaken, blocked) -> {
			if (!(entity instanceof ServerPlayerEntity player) || isReplayServer(player.getServer())) {
				return;
			}
			if (damageTaken <= 0.0F) {
				return;
			}
			if (player.isDead() || player.getHealth() <= 0.0F) {
				resetGravity(player);
				return;
			}

			long tick = player.getWorld().getTime();
			Long lastTick = LAST_FLIP_TICK.get(player.getUuid());
			if (lastTick != null && lastTick == tick) {
				return;
			}

			LAST_FLIP_TICK.put(player.getUuid(), tick);
			Direction direction = DIRECTIONS[ThreadLocalRandom.current().nextInt(DIRECTIONS.length)];
			GravityChangerAPI.setBaseGravityDirection((Entity) player, direction);
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (isReplayServer(server)) {
				return;
			}
			for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
				if (player.getY() >= 500.0) {
					resetGravity(player);
					player.kill();
					continue;
				}
				if (player.isDead() || player.getHealth() <= 0.0F || player.isRemoved()) {
					resetGravity(player);
					continue;
				}
				publishCarrier(player, GravityChangerAPI.getGravityDirection(player));
			}
		});
	}

	private static void resetGravity(ServerPlayerEntity player) {
		GravityChangerAPI.setBaseGravityDirection(player, Direction.DOWN);
		publishCarrier(player, Direction.DOWN);
	}

	public static void publishCarrier(ServerPlayerEntity player, Direction direction) {
		Text current = player.getCustomName();
		if (direction == null || direction == Direction.DOWN) {
			if (current != null && current.getString().startsWith(META_PREFIX)) {
				player.setCustomName(null);
			}
			return;
		}

		String encoded = META_PREFIX + direction.name();
		if (current == null || !current.getString().equals(encoded)) {
			player.setCustomName(Text.literal(encoded));
			player.setCustomNameVisible(false);
		}
	}

	private static boolean isReplayServer(MinecraftServer server) {
		if (server == null) {
			return false;
		}
		String name = server.getClass().getName().toLowerCase();
		return name.contains("replay") || name.contains("flashback");
	}
}
