package dev.siliciumx;

import dev.siliciumx.memory.BiomeTempCache;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BiomeTempCacheTest {
	@Test
	void cachesPerBiomePositionAndClearsOnEpochInvalidation() {
		BiomeTempCache.invalidateAll();
		Object biomeA = new Object();
		Object biomeB = new Object();
		long pos = 0x123456789ABCDEFL;

		BiomeTempCache cache = BiomeTempCache.current();
		assertTrue(Float.isNaN(cache.get(biomeA, pos, 63)));

		cache.put(biomeA, pos, 63, 0.8f);
		cache.put(biomeB, pos, 63, -0.5f);

		assertEquals(0.8f, cache.get(biomeA, pos, 63), 1e-6f);
		assertEquals(-0.5f, cache.get(biomeB, pos, 63), 1e-6f);
		assertTrue(Float.isNaN(cache.get(biomeA, pos, 64)));

		BiomeTempCache.invalidateAll();
		BiomeTempCache refreshed = BiomeTempCache.current();
		assertTrue(Float.isNaN(refreshed.get(biomeA, pos, 63)));
		assertTrue(Float.isNaN(refreshed.get(biomeB, pos, 63)));
	}
}
