package isensehostility.tilldeath.test.stage.mixin;

import isensehostility.tilldeath.test.stage.Stage;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Shadow
	public boolean noRender;

	@Inject(method = "runTick", at = @At("HEAD"))
	private void tilldeath$sometimes(CallbackInfo ci) {
		this.noRender = !Stage.draws();
	}

	@Inject(method = "tick", at = @At("RETURN"))
	private void tilldeath$ticked(CallbackInfo ci) {
		Stage.ticked((Minecraft) (Object) this);
	}

	/** Never more than one tick at a time, so that nothing goes by unseen on a slow machine. */
	@Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/DeltaTracker$Timer;advanceTime(JZ)I"))
	private int tilldeath$oneByOne(DeltaTracker.Timer timer, long millis, boolean advance) {
		int ticks = timer.advanceTime(millis, advance);
		return Stage.isUp() ? Math.min(1, ticks) : ticks;
	}

	@Inject(method = "isWindowActive", at = @At("HEAD"), cancellable = true)
	private void tilldeath$alwaysActive(CallbackInfoReturnable<Boolean> cir) {
		if (Stage.isUp()) {
			cir.setReturnValue(true);
		}
	}
}
