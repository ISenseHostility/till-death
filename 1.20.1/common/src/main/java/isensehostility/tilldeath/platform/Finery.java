package isensehostility.tilldeath.platform;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Something to wear on one's head. It is no armour. */
public abstract class Finery extends Gadget implements Equipable {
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
	public EquipmentSlot getEquipmentSlot() {
		return EquipmentSlot.HEAD;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		return this.swapWithEquipmentSlot(this, level, player, hand);
	}
}
