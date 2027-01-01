package isensehostility.tilldeath.mixin;

import isensehostility.tilldeath.item.PlatformBoots;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Soles this thick do not notice a block. Asked on both sides, because players take their own steps. */
@Mixin(LivingEntity.class)
public class StepMixin {
	@Inject(method = "maxUpStep", at = @At("RETURN"), cancellable = true)
	private void tilldeath$stepUp(CallbackInfoReturnable<Float> info) {
		if (info.getReturnValue() < 1 && PlatformBoots.lift((LivingEntity) (Object) this)) {
			info.setReturnValue(1.0F);
		}
	}
}
