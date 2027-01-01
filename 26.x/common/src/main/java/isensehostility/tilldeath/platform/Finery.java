package isensehostility.tilldeath.platform;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Something to wear on one's head. It is no armour. */
public abstract class Finery extends Gadget {
	protected Finery(Item.Properties properties) {
		super(properties);
	}

	/** Each tick that somebody has it on. */
	protected abstract void worn(ServerLevel level, LivingEntity by);

	@Override
	protected void carried(ServerLevel level, Entity by, ItemStack stack) {
		if (by instanceof LivingEntity living && living.getItemBySlot(EquipmentSlot.HEAD) == stack) {
			this.worn(level, living);
		}
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		return held.get(DataComponents.EQUIPPABLE).swapWithEquipmentSlot(held, player);
	}
}
