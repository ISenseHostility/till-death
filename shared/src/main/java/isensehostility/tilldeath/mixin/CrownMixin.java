package isensehostility.tilldeath.mixin;

import isensehostility.tilldeath.item.RoseCrown;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Taking it away again would be too late: a wither rose hurts at once, and again with every touch. */
@Mixin(LivingEntity.class)
public class CrownMixin {
	@Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
	private void tilldeath$wearCrown(MobEffectInstance effect, CallbackInfoReturnable<Boolean> info) {
		if (effect.getDescriptionId().equals("effect.minecraft.wither") && RoseCrown.isWornBy((LivingEntity) (Object) this)) {
			info.setReturnValue(false);
		}
	}
}
