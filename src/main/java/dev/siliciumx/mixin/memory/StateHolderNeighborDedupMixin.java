package dev.siliciumx.mixin.memory;

import dev.siliciumx.memory.StateNeighborDeduplicator;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Deduplicates immutable {@code propertyKeys} arrays and {@code neighbors[i]} transition rows
 * inside {@link StateHolder} at bootstrap, substantially cutting BlockState/FluidState heap usage
 * when FerriteCore is not installed.
 */
@Mixin(StateHolder.class)
public abstract class StateHolderNeighborDedupMixin<O, S> {
	@Shadow
	@Final
	@Mutable
	private Property<?>[] propertyKeys;

	@Shadow
	private S[][] neighbors;

	@Inject(
		method = "<init>(Ljava/lang/Object;[Lnet/minecraft/world/level/block/state/properties/Property;[Ljava/lang/Comparable;)V",
		at = @At("RETURN")
	)
	private void siliciumx$deduplicatePropertyKeys(
		O owner,
		Property<?>[] propertyKeys,
		Comparable<?>[] propertyValues,
		CallbackInfo ci
	) {
		this.propertyKeys = StateNeighborDeduplicator.deduplicatePropertyKeys(this.propertyKeys);
	}

	@Inject(method = "initializeNeighbors([[Ljava/lang/Object;)V", at = @At("TAIL"))
	private void siliciumx$deduplicateNeighborRows(S[][] neighbors, CallbackInfo ci) {
		S[][] table = this.neighbors;
		if (table == null) {
			return;
		}
		for (int i = 0; i < table.length; i++) {
			S[] row = table[i];
			if (row != null && row.length > 0) {
				table[i] = StateNeighborDeduplicator.deduplicateNeighborRow(row);
			}
		}
	}
}
