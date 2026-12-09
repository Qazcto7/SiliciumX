package dev.siliciumx.client.mixin.cull;

import dev.siliciumx.client.SiliciumXClientState;
import dev.siliciumx.config.SiliciumXConfig;
import dev.siliciumx.metrics.SiliciumXMetrics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Caches {@link EntityRenderer#getPackedLightCoords(Entity, float)} per entity and block cell for a
 * short configurable TTL (default 2 ticks), eliminating per-frame {@code Vec3}/{@code BlockPos}
 * allocations and redundant light engine lookups for entities that stay in the same block.
 *
 * <p>Automatically yields when Iris, Oculus, or dynamic lighting mods are installed.</p>
 */
@Mixin(EntityRenderer.class)
public abstract class EntityLightCacheMixin<T extends Entity> {
	@Inject(
		method = "getPackedLightCoords(Lnet/minecraft/world/entity/Entity;F)I",
		at = @At("HEAD"),
		cancellable = true
	)
	private void siliciumx$lookupCachedEntityLight(T entity, float partialTick, CallbackInfoReturnable<Integer> cir) {
		int ttl = SiliciumXConfig.get().entityLightCacheTtlTicks;
		if (ttl <= 0 || entity == null || entity.isOnFire()) {
			return;
		}
		Level level = entity.level();
		if (level == null || !Minecraft.getInstance().isSameThread()) {
			return;
		}
		long posKey = BlockPos.asLong(
			Mth.floor(entity.getX()),
			Mth.floor(entity.getEyeY()),
			Mth.floor(entity.getZ())
		);
		int cached = SiliciumXClientState.entityLightCache().get(entity.getId(), posKey, level.getGameTime(), ttl);
		if (cached >= 0) {
			SiliciumXMetrics.increment(SiliciumXMetrics.Counter.ENTITY_LIGHT_CACHE_HITS);
			cir.setReturnValue(cached);
		}
	}

	@Inject(
		method = "getPackedLightCoords(Lnet/minecraft/world/entity/Entity;F)I",
		at = @At("RETURN")
	)
	private void siliciumx$storeCachedEntityLight(T entity, float partialTick, CallbackInfoReturnable<Integer> cir) {
		int ttl = SiliciumXConfig.get().entityLightCacheTtlTicks;
		if (ttl <= 0 || entity == null || entity.isOnFire()) {
			return;
		}
		Level level = entity.level();
		if (level == null || !Minecraft.getInstance().isSameThread()) {
			return;
		}
		long posKey = BlockPos.asLong(
			Mth.floor(entity.getX()),
			Mth.floor(entity.getEyeY()),
			Mth.floor(entity.getZ())
		);
		SiliciumXClientState.entityLightCache().put(entity.getId(), posKey, level.getGameTime(), cir.getReturnValueI());
	}
}
