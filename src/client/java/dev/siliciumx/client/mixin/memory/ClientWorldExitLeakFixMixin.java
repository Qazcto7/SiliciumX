package dev.siliciumx.client.mixin.memory;

import dev.siliciumx.memory.BiomeTempCache;
import dev.siliciumx.metrics.SiliciumXMetrics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Clears retained {@code crosshairPickEntity} and {@code hitResult} entity references on
 * {@link Minecraft#clearClientLevel(Screen)} so disconnected worlds, chunks, and entities are
 * immediately eligible for GC instead of staying pinned in heap memory.
 */
@Mixin(Minecraft.class)
public abstract class ClientWorldExitLeakFixMixin {
	@Shadow
	public Entity crosshairPickEntity;

	@Shadow
	public HitResult hitResult;

	@Shadow
	@Final
	private EntityRenderDispatcher entityRenderDispatcher;

	@Inject(method = "clearClientLevel(Lnet/minecraft/client/gui/screens/Screen;)V", at = @At("TAIL"))
	private void siliciumx$clearStaleWorldReferences(Screen screen, CallbackInfo ci) {
		boolean cleared = false;
		if (this.crosshairPickEntity != null) {
			this.crosshairPickEntity = null;
			cleared = true;
		}
		if (this.hitResult != null) {
			this.hitResult = null;
			cleared = true;
		}
		if (this.entityRenderDispatcher != null && this.entityRenderDispatcher.crosshairPickEntity != null) {
			this.entityRenderDispatcher.crosshairPickEntity = null;
			cleared = true;
		}
		BiomeTempCache.invalidateAll();
		if (cleared) {
			SiliciumXMetrics.increment(SiliciumXMetrics.Counter.MEMORY_LEAKS_PREVENTED);
		}
	}
}
