package dev.siliciumx.mixin.memory;

import dev.siliciumx.memory.IngredientDeduplicator;
import net.minecraft.core.HolderSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Deduplicates immutable {@link Ingredient} instances created via
 * {@link Ingredient#of(HolderSet)} across Vanilla and modded recipes.
 */
@Mixin(Ingredient.class)
public abstract class IngredientDedupMixin {
	@Inject(
		method = "of(Lnet/minecraft/core/HolderSet;)Lnet/minecraft/world/item/crafting/Ingredient;",
		at = @At("HEAD"),
		cancellable = true
	)
	private static void siliciumx$lookupCanonicalIngredient(
		HolderSet<Item> values,
		CallbackInfoReturnable<Ingredient> cir
	) {
		Ingredient existing = IngredientDeduplicator.lookup(values);
		if (existing != null) {
			cir.setReturnValue(existing);
		}
	}

	@Inject(
		method = "of(Lnet/minecraft/core/HolderSet;)Lnet/minecraft/world/item/crafting/Ingredient;",
		at = @At("RETURN")
	)
	private static void siliciumx$storeCanonicalIngredient(
		HolderSet<Item> values,
		CallbackInfoReturnable<Ingredient> cir
	) {
		IngredientDeduplicator.store(values, cir.getReturnValue());
	}
}
