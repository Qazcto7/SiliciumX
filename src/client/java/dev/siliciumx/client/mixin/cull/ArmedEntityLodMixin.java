package dev.siliciumx.client.mixin.cull;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.siliciumx.config.SiliciumXConfig;
import dev.siliciumx.metrics.SiliciumXMetrics;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Skips main-hand and off-hand item model extraction inside
 * {@link ArmedEntityRenderState#extractArmedEntityRenderState} for distant non-player mobs beyond
 * {@code distantEntityLodDistance}, avoiding redundant model baking before distant held-item
 * culling.
 *
 * <p>Players are never affected so PvP weapon visibility stays 100% intact at all ranges.</p>
 */
@Mixin(ArmedEntityRenderState.class)
public abstract class ArmedEntityLodMixin {
	@WrapOperation(
		method = "extractArmedEntityRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;Lnet/minecraft/client/renderer/item/ItemModelResolver;F)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemModelResolver;updateForLiving(Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/entity/LivingEntity;)V"
		)
	)
	private static void siliciumx$skipDistantHeldItemResolve(
		ItemModelResolver resolver,
		ItemStackRenderState itemState,
		ItemStack stack,
		ItemDisplayContext context,
		LivingEntity entity,
		Operation<Void> original,
		LivingEntity targetEntity,
		ArmedEntityRenderState renderState,
		ItemModelResolver itemModelResolver,
		float partialTick
	) {
		if (!(entity instanceof Player)
			&& renderState.distanceToCameraSq > SiliciumXConfig.get().distantEntityLodDistanceSq()
		) {
			itemState.clear();
			SiliciumXMetrics.increment(SiliciumXMetrics.Counter.DISTANT_ENTITY_LOD_SAVED);
			return;
		}
		original.call(resolver, itemState, stack, context, entity);
	}
}
