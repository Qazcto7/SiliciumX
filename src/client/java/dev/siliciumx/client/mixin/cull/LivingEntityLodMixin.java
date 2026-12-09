package dev.siliciumx.client.mixin.cull;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.siliciumx.config.SiliciumXConfig;
import dev.siliciumx.metrics.SiliciumXMetrics;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Skips worn-head item model extraction ({@link ItemModelResolver#updateForLiving}) for distant
 * non-player mobs beyond {@code distantEntityLodDistance}, avoiding per-frame item model resolution
 * when sub-pixel head decorations are invisible.
 *
 * <p>Players are never affected.</p>
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityLodMixin<T extends LivingEntity, S extends LivingEntityRenderState> {
	@WrapOperation(
		method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemModelResolver;updateForLiving(Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/entity/LivingEntity;)V"
		)
	)
	private void siliciumx$skipDistantHeadItemResolve(
		ItemModelResolver resolver,
		ItemStackRenderState itemState,
		ItemStack stack,
		ItemDisplayContext context,
		LivingEntity entity,
		Operation<Void> original,
		T livingEntity,
		S renderState,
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
