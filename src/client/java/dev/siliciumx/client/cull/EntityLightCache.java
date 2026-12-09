package dev.siliciumx.client.cull;

import java.util.Arrays;

/**
 * Zero-allocation primitive open-addressed cache for per-entity packed light values.
 *
 * <p>Keyed by {@code (entityId, packedBlockPos)} with a short game-tick TTL (default 2 ticks = 100 ms),
 * avoiding repeated {@code Vec3}/{@code BlockPos} allocations and {@code LevelLightEngine} queries
 * for stationary or same-block entities on crowded worlds and servers.</p>
 */
public final class EntityLightCache {
	private static final int EMPTY_ID = Integer.MIN_VALUE;

	private final int mask;
	private final int[] entityIds;
	private final long[] blockPositions;
	private final long[] cachedTicks;
	private final int[] packedLights;

	public EntityLightCache(int capacityPowerOfTwo) {
		int cap = 1;
		while (cap < Math.max(64, capacityPowerOfTwo)) {
			cap <<= 1;
		}
		this.mask = cap - 1;
		this.entityIds = new int[cap];
		this.blockPositions = new long[cap];
		this.cachedTicks = new long[cap];
		this.packedLights = new int[cap];
		Arrays.fill(this.entityIds, EMPTY_ID);
	}

	private static int mix(int id) {
		int h = id * 0x9E3779B9;
		return h ^ (h >>> 16);
	}

	/**
	 * Looks up a cached packed light value. Returns {@code -1} on miss or expiration.
	 */
	public int get(int entityId, long blockPosLong, long gameTime, int ttlTicks) {
		if (entityId == EMPTY_ID || ttlTicks <= 0) {
			return -1;
		}
		int slot = mix(entityId) & this.mask;
		if (this.entityIds[slot] == entityId && this.blockPositions[slot] == blockPosLong) {
			long age = gameTime - this.cachedTicks[slot];
			if (age >= 0L && age < ttlTicks) {
				return this.packedLights[slot];
			}
		}
		return -1;
	}

	public void put(int entityId, long blockPosLong, long gameTime, int packedLight) {
		if (entityId == EMPTY_ID || packedLight < 0) {
			return;
		}
		int slot = mix(entityId) & this.mask;
		this.entityIds[slot] = entityId;
		this.blockPositions[slot] = blockPosLong;
		this.cachedTicks[slot] = gameTime;
		this.packedLights[slot] = packedLight;
	}

	public void clear() {
		Arrays.fill(this.entityIds, EMPTY_ID);
	}
}
