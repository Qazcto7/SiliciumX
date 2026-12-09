package dev.siliciumx.client.mixin.hud;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.siliciumx.compat.ModCompatibility;
import dev.siliciumx.config.SiliciumXConfig;
import dev.siliciumx.metrics.SiliciumXMetrics;
import dev.siliciumx.util.RollingTimingWindow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugColumn;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import net.minecraft.client.gui.components.debug.DebugGroups;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Throttles F3 debug text entry regeneration on MC 26.4 ({@link DebugColumn} architecture) to a
 * configurable interval (default 50 ms = 20 Hz) while preserving full-framerate rendering for F3
 * performance charts and optionally appending a compact single-line SiliciumX telemetry readout.
 */
@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	@Final
	private Font font;

	@Shadow
	@Final
	private DebugColumn leftColumn;

	@Shadow
	@Final
	private DebugColumn rightColumn;

	@Unique
	private long siliciumx$lastRefreshMs;
	@Unique
	private long siliciumx$lastEntriesVersion;
	@Unique
	private boolean siliciumx$lastOverlayVisible;
	@Unique
	private boolean siliciumx$lastShowF3Summary;
	@Unique
	private boolean siliciumx$useCachedFrame;
	@Unique
	private int siliciumx$lastScaledWidth;
	@Unique
	private List<DebugGroupContents> siliciumx$cachedLeftGroups;
	@Unique
	private List<DebugGroupContents> siliciumx$cachedRightGroups;
	@Unique
	private DebugGroupContents siliciumx$cachedSummaryGroup;

	@Inject(method = "<init>(Lnet/minecraft/client/Minecraft;)V", at = @At("RETURN"))
	private void siliciumx$initCacheState(Minecraft minecraft, CallbackInfo ci) {
		this.siliciumx$lastEntriesVersion = -1L;
		this.siliciumx$cachedLeftGroups = new ArrayList<>();
		this.siliciumx$cachedRightGroups = new ArrayList<>();
	}

	@Unique
	private void siliciumx$ensureLists() {
		if (this.siliciumx$cachedLeftGroups == null) {
			this.siliciumx$cachedLeftGroups = new ArrayList<>();
		}
		if (this.siliciumx$cachedRightGroups == null) {
			this.siliciumx$cachedRightGroups = new ArrayList<>();
		}
	}

	@Inject(
		method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;nextStratum()V",
			ordinal = 0
		)
	)
	private void siliciumx$decideRefresh(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		this.siliciumx$ensureLists();
		SiliciumXConfig cfg = SiliciumXConfig.get();
		int intervalMs = cfg.debugHudUpdateIntervalMs;
		long entriesVersion = this.minecraft.debugEntries.getCurrentlyEnabledVersion();
		boolean overlayVisible = this.minecraft.debugEntries.isOverlayVisible();
		boolean showSummary = cfg.showF3Summary;
		long now = Util.getMillis();

		boolean hasCached = !this.siliciumx$cachedLeftGroups.isEmpty() || !this.siliciumx$cachedRightGroups.isEmpty();
		if (intervalMs > 0
			&& hasCached
			&& entriesVersion == this.siliciumx$lastEntriesVersion
			&& overlayVisible == this.siliciumx$lastOverlayVisible
			&& showSummary == this.siliciumx$lastShowF3Summary
			&& (now - this.siliciumx$lastRefreshMs) < intervalMs
		) {
			this.siliciumx$useCachedFrame = true;
			SiliciumXMetrics.increment(SiliciumXMetrics.Counter.DEBUG_HUD_REBUILDS_SKIPPED);
		} else {
			this.siliciumx$useCachedFrame = false;
			this.siliciumx$lastRefreshMs = now;
			this.siliciumx$lastEntriesVersion = entriesVersion;
			this.siliciumx$lastOverlayVisible = overlayVisible;
			this.siliciumx$lastShowF3Summary = showSummary;
			this.siliciumx$cachedLeftGroups.clear();
			this.siliciumx$cachedRightGroups.clear();
			if (showSummary && overlayVisible) {
				DebugGroupContents summary = new DebugGroupContents(DebugGroups.MISC);
				summary.lines().add(buildF3SummaryLine());
				this.siliciumx$cachedSummaryGroup = summary;
			} else {
				this.siliciumx$cachedSummaryGroup = null;
			}
		}
	}

	@WrapWithCondition(
		method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/debug/DebugScreenEntry;display(Lnet/minecraft/client/gui/components/debug/DebugScreenDisplayer;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/chunk/LevelChunk;)V"
		)
	)
	private boolean siliciumx$skipRedundantEntryDisplay(
		DebugScreenEntry entry,
		DebugScreenDisplayer displayer,
		Level level,
		LevelChunk clientChunk,
		LevelChunk serverChunk
	) {
		return !this.siliciumx$useCachedFrame;
	}

	@WrapOperation(
		method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/debug/DebugColumn;add(Lnet/minecraft/client/gui/components/debug/DebugGroupContents;Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I)V"
		)
	)
	private void siliciumx$captureOrDeferColumnAdd(
		DebugColumn column,
		DebugGroupContents contents,
		GuiGraphicsExtractor graphics,
		Font font,
		int scaledWidth,
		Operation<Void> original
	) {
		this.siliciumx$lastScaledWidth = scaledWidth;
		if (this.siliciumx$useCachedFrame) {
			return;
		}
		this.siliciumx$ensureLists();
		if (column == this.leftColumn) {
			this.siliciumx$cachedLeftGroups.add(contents);
		} else if (column == this.rightColumn) {
			this.siliciumx$cachedRightGroups.add(contents);
		}
		original.call(column, contents, graphics, font, scaledWidth);
	}

	@Inject(
		method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
		at = @At(
			value = "INVOKE",
			target = "Lorg/joml/Matrix3x2fStack;popMatrix()Lorg/joml/Matrix3x2fStack;",
			ordinal = 0
		)
	)
	private void siliciumx$replayCachedColumnsAndSummary(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		int width = this.siliciumx$lastScaledWidth > 0 ? this.siliciumx$lastScaledWidth : graphics.guiWidth();
		if (this.siliciumx$useCachedFrame) {
			this.siliciumx$ensureLists();
			for (int i = 0, n = this.siliciumx$cachedLeftGroups.size(); i < n; i++) {
				this.leftColumn.add(this.siliciumx$cachedLeftGroups.get(i), graphics, this.font, width);
			}
			for (int i = 0, n = this.siliciumx$cachedRightGroups.size(); i < n; i++) {
				this.rightColumn.add(this.siliciumx$cachedRightGroups.get(i), graphics, this.font, width);
			}
		}
		DebugGroupContents summary = this.siliciumx$cachedSummaryGroup;
		if (summary != null && SiliciumXConfig.get().showF3Summary && this.minecraft.debugEntries.isOverlayVisible()) {
			this.leftColumn.add(summary, graphics, this.font, width);
		}
	}

	@Inject(method = "clearChunkCache()V", at = @At("HEAD"))
	private void siliciumx$invalidateOnChunkChange(CallbackInfo ci) {
		this.siliciumx$lastRefreshMs = 0L;
		this.siliciumx$useCachedFrame = false;
	}

	@Inject(method = "clearColumnCache()V", at = @At("HEAD"))
	private void siliciumx$invalidateOnColumnClear(CallbackInfo ci) {
		this.siliciumx$lastRefreshMs = 0L;
		this.siliciumx$useCachedFrame = false;
		if (this.siliciumx$cachedLeftGroups != null) {
			this.siliciumx$cachedLeftGroups.clear();
		}
		if (this.siliciumx$cachedRightGroups != null) {
			this.siliciumx$cachedRightGroups.clear();
		}
		this.siliciumx$cachedSummaryGroup = null;
	}

	@Inject(method = "reset()V", at = @At("HEAD"))
	private void siliciumx$invalidateOnReset(CallbackInfo ci) {
		this.siliciumx$lastRefreshMs = 0L;
		this.siliciumx$useCachedFrame = false;
		this.siliciumx$lastEntriesVersion = -1L;
		if (this.siliciumx$cachedLeftGroups != null) {
			this.siliciumx$cachedLeftGroups.clear();
		}
		if (this.siliciumx$cachedRightGroups != null) {
			this.siliciumx$cachedRightGroups.clear();
		}
		this.siliciumx$cachedSummaryGroup = null;
	}

	@Unique
	private static String buildF3SummaryLine() {
		ModCompatibility compat = ModCompatibility.get();
		int active = compat.countActive();
		int yielded = compat.countByState(ModCompatibility.State.YIELDED_TO_MOD);
		RollingTimingWindow.Snapshot frame = SiliciumXMetrics.clientFrameSnapshot();
		long culled = SiliciumXMetrics.get(SiliciumXMetrics.Counter.PARTICLES_CULLED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.PARTICLE_SPAWNS_SKIPPED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.ENTITIES_CULLED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.BLOCK_ENTITIES_CULLED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.SIGN_TEXT_PASSES_SKIPPED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.NAMETAGS_CULLED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.COSMETIC_LAYERS_CULLED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.ITEM_GLINTS_CULLED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.ITEM_STACKS_SIMPLIFIED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.ITEM_FRAME_ITEMS_CULLED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.DISTANT_ENTITY_LOD_SAVED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.MENU_BLUR_PASSES_SKIPPED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.WEATHER_COLUMNS_SKIPPED)
			+ SiliciumXMetrics.get(SiliciumXMetrics.Counter.SOUNDS_CULLED);
		long lmSkipped = SiliciumXMetrics.get(SiliciumXMetrics.Counter.LIGHTMAP_PASSES_SKIPPED);

		if (frame.samples() > 0) {
			return String.format(
				Locale.ROOT,
				"[SiliciumX] %d active (%d yield) | FT p95=%.1fms | culled=%,d | lmSkip=%,d",
				active, yielded, frame.p95Ms(), culled, lmSkipped
			);
		}
		return String.format(
			Locale.ROOT,
			"[SiliciumX] %d active (%d yield) | culled=%,d | lmSkip=%,d",
			active, yielded, culled, lmSkipped
		);
	}
}
