package com.example;

import gravity_changer.api.GravityChangerAPI;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Direction;

@Environment(EnvType.CLIENT)
public class OnDamageGravityFlipClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.world == null || isInReplay(client)) {
				return;
			}
			reconcileLocalCarrier(client.player);
		});
	}

	private void reconcileLocalCarrier(ClientPlayerEntity player) {
		if (player == null) {
			return;
		}

		Direction direction;
		try {
			direction = GravityChangerAPI.getGravityDirection(player);
		} catch (Throwable ignored) {
			return;
		}
		if (direction == null) {
			direction = Direction.DOWN;
		}

		Text current = player.getCustomName();
		String currentString = current == null ? null : current.getString();
		if (direction == Direction.DOWN) {
			if (currentString != null && currentString.startsWith(OnDamageGravityFlip.META_PREFIX)) {
				player.setCustomName(null);
			}
			return;
		}

		String desired = OnDamageGravityFlip.META_PREFIX + direction.name();
		if (!desired.equals(currentString)) {
			player.setCustomName(Text.literal(desired));
			player.setCustomNameVisible(false);
		}
	}

	private static boolean isInReplay(MinecraftClient client) {
		if (client.getServer() == null) {
			return false;
		}
		String name = client.getServer().getClass().getName().toLowerCase();
		return name.contains("replay") || name.contains("flashback");
	}
}
