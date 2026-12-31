package isensehostility.tilldeath.test.stage.mixin;

import isensehostility.tilldeath.test.stage.Stage;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatListener.class)
public abstract class ChatListenerMixin {
	@Inject(method = "handleSystemMessage", at = @At("HEAD"))
	private void tilldeath$heard(Component message, boolean remote, CallbackInfo ci) {
		Stage.LISTENERS.forEach(listener -> listener.shown(message.getString(), false));
	}

	@Inject(method = "handleOverlay", at = @At("HEAD"))
	private void tilldeath$shown(Component message, CallbackInfo ci) {
		Stage.LISTENERS.forEach(listener -> listener.shown(message.getString(), true));
	}
}
