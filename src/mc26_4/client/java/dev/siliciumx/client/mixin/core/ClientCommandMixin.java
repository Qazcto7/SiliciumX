package dev.siliciumx.client.mixin.core;

import com.mojang.brigadier.CommandDispatcher;
import dev.siliciumx.command.SiliciumXCommand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.CommonListenerCookie;
import net.minecraft.commands.CommandBox;
import net.minecraft.commands.SuggestionBox;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

/**
 * Enables native zero-dependency client-side {@code /siliciumx} execution and Tab completion on
 * MC 26.4 when connected to remote multiplayer servers that do not expose {@code /siliciumx}.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientCommandMixin extends ClientCommonPacketListenerImpl {
	@Unique
	private static volatile Field siliciumx$dispatcherField;
	@Unique
	private static volatile boolean siliciumx$dispatcherLookupDone;

	@Unique
	private SuggestionBox siliciumx$lastSuggestionBox;
	@Unique
	private boolean siliciumx$serverHasCommand;

	protected ClientCommandMixin(Minecraft minecraft, Connection connection, CommonListenerCookie cookie) {
		super(minecraft, connection, cookie);
	}

	@Inject(method = "tick()V", at = @At("HEAD"))
	private void siliciumx$syncClientCommandSuggestions(CallbackInfo ci) {
		SuggestionBox current = this.commandSuggestions;
		if (current == null || current == this.siliciumx$lastSuggestionBox) {
			return;
		}
		this.siliciumx$lastSuggestionBox = current;
		CommandDispatcher<SuggestionContext> dispatcher = siliciumx$extractDispatcher(current);
		if (dispatcher != null) {
			this.siliciumx$serverHasCommand = dispatcher.getRoot().getChild("siliciumx") != null;
			if (!this.siliciumx$serverHasCommand) {
				SiliciumXCommand.registerClientSuggestions(dispatcher);
			}
		} else {
			this.siliciumx$serverHasCommand = false;
		}
	}

	@Inject(method = "sendCommand(Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true)
	private void siliciumx$handleClientSideCommand(String command, CallbackInfo ci) {
		if (!this.siliciumx$serverHasCommand
			&& SiliciumXCommand.tryExecuteClientCommand(
				command,
				this.minecraft.getSingleplayerServer() == null,
				this::siliciumx$sendLocalMessage
			)
		) {
			ci.cancel();
		}
	}

	@Unique
	@SuppressWarnings("unchecked")
	private static CommandDispatcher<SuggestionContext> siliciumx$extractDispatcher(SuggestionBox box) {
		if (!siliciumx$dispatcherLookupDone) {
			try {
				Field f = CommandBox.class.getDeclaredField("dispatcher");
				f.setAccessible(true);
				siliciumx$dispatcherField = f;
			} catch (ReflectiveOperationException ignored) {
				siliciumx$dispatcherField = null;
			} finally {
				siliciumx$dispatcherLookupDone = true;
			}
		}
		Field f = siliciumx$dispatcherField;
		if (f == null) {
			return null;
		}
		try {
			return (CommandDispatcher<SuggestionContext>) f.get(box);
		} catch (IllegalAccessException ignored) {
			return null;
		}
	}

	@Unique
	private void siliciumx$sendLocalMessage(Component message) {
		if (this.minecraft.player != null) {
			this.minecraft.player.sendSystemMessage(message);
		} else {
			this.minecraft.gui.hud.getChat().addClientSystemMessage(message);
		}
	}
}
