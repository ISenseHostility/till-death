package isensehostility.tilldeath.test.stage.mixin;

import isensehostility.tilldeath.test.stage.Stage;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	/** Only the script looks around. */
	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void tilldeath$handsOff(CallbackInfo ci) {
		if (Stage.isUp()) {
			ci.cancel();
		}
	}
}
