package dev.siliciumx.memory;

import java.util.Arrays;

/**
 * Shared per-thread bounded primitive cache replacing Vanilla's per-{@code Biome}
 * {@code ThreadLocal<Long2FloatLinkedOpenHashMap>}.
 *
 * <p>Vanilla allocates a separate 1024-entry {@code Long2FloatLinkedOpenHashMap} per biome per
 * thread (68+ maps per worker thread) and retains stale entries across world reloads. This single
 * shared per-thread table cuts memory overhead by ~68x and clears automatically on world transitions
 * via {@link #invalidateAll()}.</p>
 */
public final class BiomeTempCache {
	private static final int SIZE = 1024;
	private static final int MASK = SIZE - 1;
	private static volatile int GLOBAL_EPOCH;

	private static final ThreadLocal<BiomeTempCache> THREAD_CACHE = ThreadLocal.withInitial(BiomeTempCache::new);

	private final Object[] biomes = new Object[SIZE];
	private final long[] positions = new long[SIZE];
	private final int[] seaLevels = new int[SIZE];
	private final float[] temperatures = new float[SIZE];
	private int localEpoch;

	private BiomeTempCache() {
		this.localEpoch = GLOBAL_EPOCH;
	}

	public static BiomeTempCache current() {
		BiomeTempCache cache = THREAD_CACHE.get();
		int epoch = GLOBAL_EPOCH;
		if (cache.localEpoch != epoch) {
			Arrays.fill(cache.biomes, null);
			cache.localEpoch = epoch;
		}
		return cache;
	}

	public static void invalidateAll() {
		GLOBAL_EPOCH++;
	}

	private static int slotFor(Object biome, long posLong, int seaLevel) {
		long h = posLong * 0x9E3779B97F4A7C15L;
		h ^= (long) System.identityHashCode(biome) * 0xBF58476D1CE4E5B9L;
		h ^= (long) seaLevel * 0x94D049BB133111EBL;
		return (int) (h ^ (h >>> 32)) & MASK;
	}

	/**
	 * Returns cached temperature or {@link Float#NaN} on cache miss.
	 */
	public float get(Object biome, long posLong, int seaLevel) {
		int slot = slotFor(biome, posLong, seaLevel);
		if (this.biomes[slot] == biome && this.positions[slot] == posLong && this.seaLevels[slot] == seaLevel) {
			return this.temperatures[slot];
		}
		return Float.NaN;
	}

	public void put(Object biome, long posLong, int seaLevel, float temperature) {
		int slot = slotFor(biome, posLong, seaLevel);
		this.biomes[slot] = biome;
		this.positions[slot] = posLong;
		this.seaLevels[slot] = seaLevel;
		this.temperatures[slot] = temperature;
	}
}
