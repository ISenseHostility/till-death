package isensehostility.tilldeath.platform;

import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import org.jspecify.annotations.Nullable;

/** Something to walk in, as good as netherite, that does something of its own as well. */
public abstract class Footwear extends Item {
	private static final ArmorMaterial PATENT = new ArmorMaterial(
		37, Map.of(ArmorType.BOOTS, 3), 15, SoundEvents.ARMOR_EQUIP_LEATHER, 3, 0.1F, ItemTags.REPAIRS_LEATHER_ARMOR, ResourceKey.create(EquipmentAssets.ROOT_ID, Game.id("platform"))
	);

	protected Footwear(Item.Properties properties) {
		super(properties.humanoidArmor(PATENT, ArmorType.BOOTS));
	}

	/** Each tick that somebody has it on. */
	protected abstract void worn(ServerLevel level, LivingEntity by, ItemStack stack);

	protected final void scuff(ItemStack stack, LivingEntity by) {
		stack.hurtAndBreak(1, by, EquipmentSlot.FEET);
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity by, @Nullable EquipmentSlot slot) {
		if (by instanceof LivingEntity living && living.getItemBySlot(EquipmentSlot.FEET) == stack) {
			this.worn(level, living, stack);
		}
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable(this.getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
