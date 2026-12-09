package dev.siliciumx.mixin.core;

import com.mojang.brigadier.CommandDispatcher;
import dev.siliciumx.command.SiliciumXCommand;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Registers the {@code /siliciumx} command natively via Brigadier on MC 26.4 without requiring
 * Fabric API at runtime.
 */
@Mixin(Commands.class)
public abstract class CommandsMixin {
	@Inject(
		method = "registerVanillaCommands(Lcom/mojang/brigadier/CommandDispatcher;Lnet/minecraft/commands/Commands$CommandSelection;Lnet/minecraft/commands/CommandBuildContext;)V",
		at = @At("TAIL")
	)
	private static void siliciumx$registerCommands(
		CommandDispatcher<CommandSourceStack> dispatcher,
		Commands.CommandSelection selection,
		CommandBuildContext context,
		CallbackInfo ci
	) {
		SiliciumXCommand.register(dispatcher);
	}
}
