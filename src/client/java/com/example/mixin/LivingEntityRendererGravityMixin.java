package com.example.mixin;

import com.mojang.logging.LogUtils;
import com.example.OnDamageGravityFlip;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererGravityMixin {
	@Unique private static final Logger ODGF_LOGGER = LogUtils.getLogger();
	@Unique private static final Map<UUID, Direction> ODGF_LAST_LOGGED = new HashMap<>();

	@Unique
	private static Quaternionf odgf$gravityRotation(Direction gravity) {
		return new Quaternionf().rotationTo(
			0.0F, 1.0F, 0.0F,
			-gravity.getOffsetX(), -gravity.getOffsetY(), -gravity.getOffsetZ()
		);
	}

	@Inject(method = "setupTransforms", at = @At("TAIL"))
	private void odgf$applyReplayVisualGravity(LivingEntity entity, MatrixStack matrices,
			float animationProgress, float bodyYaw, float tickDelta, float scale, CallbackInfo ci) {
		if (!(entity instanceof AbstractClientPlayerEntity player) || !odgf$isInReplay()) {
			return;
		}

		Direction direction = odgf$decodeCarrier(player.getCustomName());
		Direction last = ODGF_LAST_LOGGED.get(player.getUuid());
		if (last != direction) {
			ODGF_LAST_LOGGED.put(player.getUuid(), direction);
			Vector3f offset = odgf$worldOffset(direction);
			ODGF_LOGGER.info("[ODGF] replay render dir={} bbHeight={} pivotY={} worldOffset=({},{},{})",
				direction, player.getHeight(), 0.0F, offset.x, offset.y, offset.z);
		}

		if (direction == null || direction == Direction.DOWN) {
			return;
		}

		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-(180.0F - bodyYaw)));
		Vector3f worldOffset = odgf$worldOffset(direction);
		if (worldOffset.lengthSquared() != 0.0F) {
			matrices.translate(worldOffset.x, worldOffset.y, worldOffset.z);
		}
		matrices.multiply(odgf$gravityRotation(direction));
		float yawFix = direction == Direction.UP ? 180.0F : 0.0F;
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - bodyYaw + yawFix));
	}

	@Unique
	private static Vector3f odgf$worldOffset(Direction direction) {
		return new Vector3f();
	}

	@Unique
	private static Direction odgf$decodeCarrier(Text customName) {
		if (customName == null) {
			return null;
		}
		String raw = customName.getString();
		if (!raw.startsWith(OnDamageGravityFlip.META_PREFIX)) {
			return null;
		}
		try {
			return Direction.valueOf(raw.substring(OnDamageGravityFlip.META_PREFIX.length()));
		} catch (IllegalArgumentException ignored) {
			return null;
		}
	}

	@Unique
	private static boolean odgf$isInReplay() {
		if (MinecraftClient.getInstance().getServer() == null) {
			return false;
		}
		String name = MinecraftClient.getInstance().getServer().getClass().getName().toLowerCase();
		return name.contains("replay") || name.contains("flashback");
	}
}
