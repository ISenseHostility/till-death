package isensehostility.tilldeath.mixin;

import isensehostility.tilldeath.item.WeddingBand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only when no totem has helped does the vow have to. */
@Mixin(LivingEntity.class)
public class VowMixin {
	@Inject(method = "checkTotemDeathProtection", at = @At("RETURN"), cancellable = true)
	private void tilldeath$keepVow(DamageSource source, CallbackInfoReturnable<Boolean> info) {
		if (!info.getReturnValue() && (Object) this instanceof ServerPlayer player && WeddingBand.holds(player, source)) {
			info.setReturnValue(true);
		}
	}
}
