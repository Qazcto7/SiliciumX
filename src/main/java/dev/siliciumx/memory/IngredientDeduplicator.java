package dev.siliciumx.memory;

import dev.siliciumx.metrics.SiliciumXMetrics;
import net.minecraft.core.HolderSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Lock-free fixed-size canonicalization pool for immutable {@link Ingredient} instances.
 *
 * <p>Bounded at 2048 slots so it never grows unboundedly or leaks across datapack reloads while
 * eliminating thousands of duplicate {@code Ingredient} objects across Vanilla and modded recipes.</p>
 */
public final class IngredientDeduplicator {
	private static final int SIZE = 2048;
	private static final int MASK = SIZE - 1;
	private static final AtomicReferenceArray<Entry> TABLE = new AtomicReferenceArray<>(SIZE);

	private record Entry(HolderSet<Item> values, Ingredient ingredient) {
	}

	private IngredientDeduplicator() {
	}

	private static int slotFor(HolderSet<Item> values) {
		int h = values.hashCode();
		h ^= (h >>> 16);
		return h & MASK;
	}

	public static Ingredient lookup(HolderSet<Item> values) {
		if (values == null) {
			return null;
		}
		Entry entry = TABLE.get(slotFor(values));
		if (entry != null && (entry.values == values || entry.values.equals(values))) {
			SiliciumXMetrics.increment(SiliciumXMetrics.Counter.INGREDIENTS_DEDUPED);
			return entry.ingredient;
		}
		return null;
	}

	public static void store(HolderSet<Item> values, Ingredient ingredient) {
		if (values == null || ingredient == null) {
			return;
		}
		TABLE.lazySet(slotFor(values), new Entry(values, ingredient));
	}

	public static void clear() {
		for (int i = 0; i < SIZE; i++) {
			TABLE.lazySet(i, null);
		}
	}
}
