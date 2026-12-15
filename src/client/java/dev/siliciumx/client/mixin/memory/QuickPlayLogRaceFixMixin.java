package dev.siliciumx.client.mixin.memory;

import dev.siliciumx.metrics.SiliciumXMetrics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.quickplay.QuickPlayLog;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Eliminates the Vanilla async race condition in {@link QuickPlayLog#log(Minecraft)} where
 * {@code IO-Worker} reads {@code minecraft.gameMode.getPlayerMode()} after the client has
 * already left the world or reloaded resources, causing an uncaught {@link NullPointerException}.
 *
 * <p>By capturing the immutable {@link GameType} on the Render thread before the IO task is
 * scheduled, the background writer never dereferences a nulled {@code minecraft.gameMode} and
 * still writes the session entry cleanly with zero TOCTOU race window.</p>
 */
@Mixin(QuickPlayLog.class)
public abstract class QuickPlayLogRaceFixMixin {
	@Unique
	private volatile GameType siliciumx$capturedGameType;

	@Inject(method = "log", at = @At("HEAD"))
	private void siliciumx$captureGameTypeOnRenderThread(Minecraft minecraft, CallbackInfo ci) {
		MultiPlayerGameMode gameMode = minecraft != null ? minecraft.gameMode : null;
		this.siliciumx$capturedGameType = gameMode != null ? gameMode.getPlayerMode() : null;
	}

	@Redirect(
		method = "lambda$log$0",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;getPlayerMode()Lnet/minecraft/world/level/GameType;"
		)
	)
	private GameType siliciumx$safeGetPlayerMode(@Nullable MultiPlayerGameMode gameMode) {
		GameType captured = this.siliciumx$capturedGameType;
		if (gameMode == null) {
			SiliciumXMetrics.increment(SiliciumXMetrics.Counter.MEMORY_LEAKS_PREVENTED);
			return captured != null ? captured : GameType.DEFAULT_MODE;
		}
		return captured != null ? captured : gameMode.getPlayerMode();
	}
}
