package dev.siliciumx.mixin.memory;

import dev.siliciumx.memory.BiomeTempCache;
import dev.siliciumx.metrics.SiliciumXMetrics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces Vanilla's per-{@link Biome} {@code ThreadLocal<Long2FloatLinkedOpenHashMap>} lookup in
 * {@code Biome.getTemperature(BlockPos, int)} with SiliciumX's shared epoch-cleared
 * {@link BiomeTempCache}, preventing per-biome ThreadLocal memory retention across world reloads.
 *
 * <p>Automatically yields to Lithium ({@code mixin.world.temperature_cache}), MemoryLeakFix,
 * AllTheLeaks, and ModernFix.</p>
 */
@Mixin(Biome.class)
public abstract class BiomeTemperatureCacheMixin {
	@Shadow
	private float getHeightAdjustedTemperature(BlockPos pos, int seaLevel) {
		throw new AssertionError();
	}

	@Inject(method = "getTemperature(Lnet/minecraft/core/BlockPos;I)F", at = @At("HEAD"), cancellable = true)
	private void siliciumx$sharedBiomeTemperatureCache(BlockPos pos, int seaLevel, CallbackInfoReturnable<Float> cir) {
		long posLong = pos.asLong();
		BiomeTempCache cache = BiomeTempCache.current();
		float cached = cache.get(this, posLong, seaLevel);
		if (!Float.isNaN(cached)) {
			cir.setReturnValue(cached);
			return;
		}
		float computed = this.getHeightAdjustedTemperature(pos, seaLevel);
		cache.put(this, posLong, seaLevel, computed);
		SiliciumXMetrics.increment(SiliciumXMetrics.Counter.MEMORY_LEAKS_PREVENTED);
		cir.setReturnValue(computed);
	}
}
