package isensehostility.tilldeath.mixin;

import isensehostility.tilldeath.item.Sickle;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A blow that is caught never happened. */
@Mixin(Player.class)
public class ParryMixin {
	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void tilldeath$parry(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> info) {
		if ((Object) this instanceof ServerPlayer player && damage > 0 && Sickle.catches(player, source)) {
			info.setReturnValue(false);
		}
	}
}
