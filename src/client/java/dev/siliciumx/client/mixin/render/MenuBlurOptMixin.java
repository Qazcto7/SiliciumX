package dev.siliciumx.client.mixin.render;

import dev.siliciumx.config.SiliciumXConfig;
import dev.siliciumx.metrics.SiliciumXMetrics;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips the fullscreen multi-pass Gaussian blur shader in {@link Screen#extractBlurredBackground}
 * when {@code skipMenuBackgroundBlur} is enabled, slashing GPU load and heat while inventories,
 * chests, or pause menus are open while preserving Vanilla's crisp translucent menu backdrop.
 */
@Mixin(Screen.class)
public abstract class MenuBlurOptMixin {
	@Inject(
		method = "extractBlurredBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
		at = @At("HEAD"),
		cancellable = true
	)
	private void siliciumx$skipMenuBackgroundBlur(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (SiliciumXConfig.get().skipMenuBackgroundBlur) {
			SiliciumXMetrics.increment(SiliciumXMetrics.Counter.MENU_BLUR_PASSES_SKIPPED);
			ci.cancel();
		}
	}
}
