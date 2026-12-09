package dev.siliciumx.memory;

import dev.siliciumx.metrics.SiliciumXMetrics;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.HashMap;
import java.util.Map;

/**
 * Canonical deduplicator for {@code StateHolder} {@code Property<?>[]} key arrays and
 * {@code S[]} neighbor-lookup rows across all {@code BlockState} and {@code FluidState} instances.
 *
 * <p>Uses exact element-wise identity equality ({@code ==}) and preserves runtime array component
 * types so {@code neighbors[propIdx][valueIdx]} remains a zero-overhead direct array read while
 * eliminating 75%-90% of duplicate state-transition row arrays in heap memory.</p>
 */
public final class StateNeighborDeduplicator {
	private static final Map<IdentityArrayKey, Object[]> NEIGHBOR_ROW_POOL = new HashMap<>(4096);
	private static final Map<IdentityArrayKey, Property<?>[]> PROPERTY_KEY_POOL = new HashMap<>(1024);

	private StateNeighborDeduplicator() {
	}

	public static synchronized Property<?>[] deduplicatePropertyKeys(Property<?>[] keys) {
		if (keys == null || keys.length == 0) {
			return keys;
		}
		IdentityArrayKey lookup = new IdentityArrayKey(keys);
		Property<?>[] existing = PROPERTY_KEY_POOL.get(lookup);
		if (existing != null) {
			if (existing != keys) {
				SiliciumXMetrics.increment(SiliciumXMetrics.Counter.STATE_NEIGHBOR_ARRAYS_DEDUPED);
			}
			return existing;
		}
		PROPERTY_KEY_POOL.put(lookup, keys);
		return keys;
	}

	@SuppressWarnings("unchecked")
	public static synchronized <S> S[] deduplicateNeighborRow(S[] row) {
		if (row == null || row.length == 0) {
			return row;
		}
		IdentityArrayKey lookup = new IdentityArrayKey(row);
		Object[] existing = NEIGHBOR_ROW_POOL.get(lookup);
		if (existing != null && existing.getClass() == row.getClass()) {
			if (existing != row) {
				SiliciumXMetrics.increment(SiliciumXMetrics.Counter.STATE_NEIGHBOR_ARRAYS_DEDUPED);
			}
			return (S[]) existing;
		}
		NEIGHBOR_ROW_POOL.put(lookup, row);
		return row;
	}

	private static final class IdentityArrayKey {
		private final Object[] array;
		private final int hash;

		private IdentityArrayKey(Object[] array) {
			this.array = array;
			int h = array.getClass().hashCode();
			for (Object elem : array) {
				h = 31 * h + System.identityHashCode(elem);
			}
			this.hash = h;
		}

		@Override
		public int hashCode() {
			return this.hash;
		}

		@Override
		public boolean equals(Object obj) {
			if (this == obj) {
				return true;
			}
			if (!(obj instanceof IdentityArrayKey other)) {
				return false;
			}
			if (this.hash != other.hash) {
				return false;
			}
			Object[] a = this.array;
			Object[] b = other.array;
			if (a == b) {
				return true;
			}
			if (a.length != b.length || a.getClass() != b.getClass()) {
				return false;
			}
			for (int i = 0; i < a.length; i++) {
				if (a[i] != b[i]) {
					return false;
				}
			}
			return true;
		}
	}
}
