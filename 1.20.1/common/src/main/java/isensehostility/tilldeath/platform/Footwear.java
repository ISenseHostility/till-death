package isensehostility.tilldeath.platform;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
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
import org.jspecify.annotations.Nullable;

/** Something to walk in, as good as netherite, that does something of its own as well. */
public abstract class Footwear extends ArmorItem {
	/** What it is made of. Its name says where the texture is, and that has to be with the game's own: only one loader knows better. */
	private enum Leather implements ArmorMaterial {
		PATENT;

		@Override
		public int getDurabilityForType(ArmorItem.Type type) {
			return 481;
		}

		@Override
		public int getDefenseForType(ArmorItem.Type type) {
			return 3;
		}

		@Override
		public int getEnchantmentValue() {
			return 15;
		}

		@Override
		public SoundEvent getEquipSound() {
			return SoundEvents.ARMOR_EQUIP_LEATHER;
		}

		@Override
		public Ingredient getRepairIngredient() {
			return Ingredient.of(Items.LEATHER);
		}

		@Override
		public String getName() {
			return "tilldeath_platform";
		}

		@Override
		public float getToughness() {
			return 3;
		}

		@Override
		public float getKnockbackResistance() {
			return 0.1F;
		}
	}

	protected Footwear(Item.Properties properties) {
		super(Leather.PATENT, ArmorItem.Type.BOOTS, properties);
	}

	/** Each tick that somebody has it on. */
	protected abstract void worn(ServerLevel level, LivingEntity by, ItemStack stack);

	protected final void scuff(ItemStack stack, LivingEntity by) {
		stack.hurtAndBreak(1, by, one -> one.broadcastBreakEvent(EquipmentSlot.FEET));
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity by, int slot, boolean selected) {
		if (level instanceof ServerLevel server && by instanceof LivingEntity living && living.getItemBySlot(EquipmentSlot.FEET) == stack) {
			this.worn(server, living, stack);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(this.getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
