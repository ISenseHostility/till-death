package isensehostility.tilldeath.platform;

import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

/** Something to walk in, as good as netherite, that does something of its own as well. */
public abstract class Footwear extends ArmorItem {
	/** Nobody else wears this, so the game's list of materials does not have to know about it. */
	private static final Holder<ArmorMaterial> PATENT = Holder.direct(new ArmorMaterial(
		Map.of(ArmorItem.Type.BOOTS, 3), 15, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.LEATHER), List.of(new ArmorMaterial.Layer(Game.id("platform"))), 3, 0.1F
	));

	protected Footwear(Item.Properties properties) {
		super(PATENT, ArmorItem.Type.BOOTS, properties.durability(481));
	}

	/** Each tick that somebody has it on. */
	protected abstract void worn(ServerLevel level, LivingEntity by, ItemStack stack);

	protected final void scuff(ItemStack stack, LivingEntity by) {
		stack.hurtAndBreak(1, by, EquipmentSlot.FEET);
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity by, int slot, boolean selected) {
		if (level instanceof ServerLevel server && by instanceof LivingEntity living && living.getItemBySlot(EquipmentSlot.FEET) == stack) {
			this.worn(server, living, stack);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(this.getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
