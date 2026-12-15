package dev.siliciumx.mixin.memory;

import dev.siliciumx.metrics.SiliciumXMetrics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Releases retained {@link Brain} memories and combat/target entity references when a
 * {@link LivingEntity} is permanently removed ({@code KILLED} or {@code DISCARDED}).
 *
 * <p>Chunk unloads ({@code UNLOADED_TO_CHUNK}) are intentionally untouched so persistent villager
 * job sites, home beds, and AI state remain 100% Vanilla-faithful.</p>
 */
@Mixin(LivingEntity.class)
public abstract class EntityRemovalLeakFixMixin {
	@Shadow
	protected Brain<?> brain;

	@Shadow
	protected EntityReference<Player> lastHurtByPlayer;

	@Shadow
	private EntityReference<LivingEntity> lastHurtByMob;

	@Shadow
	private LivingEntity lastHurtMob;

	@Inject(method = "remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V", at = @At("TAIL"))
	private void siliciumx$clearRetainedEntityReferences(Entity.RemovalReason reason, CallbackInfo ci) {
		if (reason != Entity.RemovalReason.KILLED && reason != Entity.RemovalReason.DISCARDED) {
			return;
		}
		boolean cleared = false;
		if (this.brain != null) {
			this.brain.clearMemories();
			cleared = true;
		}
		if (this.lastHurtMob != null) {
			this.lastHurtMob = null;
			cleared = true;
		}
		if (this.lastHurtByMob != null) {
			this.lastHurtByMob = null;
			cleared = true;
		}
		if (this.lastHurtByPlayer != null) {
			this.lastHurtByPlayer = null;
			cleared = true;
		}
		if ((Object) this instanceof Mob mob && mob.getTarget() != null) {
			mob.setTarget(null);
			cleared = true;
		}
		if (cleared) {
			SiliciumXMetrics.increment(SiliciumXMetrics.Counter.MEMORY_LEAKS_PREVENTED);
		}
	}
}
