package isensehostility.tilldeath.item;

import isensehostility.tilldeath.platform.Gadget;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Black lace. Whoever holds it comes down slowly, and looks good doing so. */
public class Parasol extends Gadget {
	public Parasol(Item.Properties properties) {
		super(properties);
	}

	@Override
	protected void carried(ServerLevel level, Entity by, ItemStack stack) {
		if (!(by instanceof LivingEntity one) || one.onGround() || one.isInWater() || one.isShiftKeyDown() || one.isFallFlying()) {
			return;
		}
		boolean isMain = one.getMainHandItem() == stack;
		if (!isMain && one.getOffhandItem() != stack) {
			return;
		}
		boolean isOpen = one.hasEffect(MobEffects.SLOW_FALLING);
		if (isOpen || one.fallDistance > 1.2) {
			if (one.tickCount % 5 == 0 || !isOpen) {
				Game.give(one, "slow_falling", 12, 0);
			}
			if (one.tickCount % 40 == 0) {
				Game.wear(stack, one, isMain ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
			}
		}
	}
}
