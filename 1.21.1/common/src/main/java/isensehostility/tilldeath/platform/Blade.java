package isensehostility.tilldeath.platform;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Something with an edge, as good as netherite, that does something of its own as well. */
public abstract class Blade extends SwordItem {
	/** @param damage on top of what netherite does */
	protected Blade(Item.Properties properties, int damage, float speed) {
		super(Tiers.NETHERITE, properties.attributes(SwordItem.createAttributes(Tiers.NETHERITE, damage, speed)));
	}

	/** It has just hit somebody. */
	protected void cut(ServerLevel level, LivingEntity target, LivingEntity by) {
	}

	/** Used in the air. Asked on both sides, but only the server acts. */
	protected boolean used(Level level, Player player, ItemStack held, InteractionHand hand) {
		return false;
	}

	protected final void rest(Player player, ItemStack held, int ticks) {
		player.getCooldowns().addCooldown(this, ticks);
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity by) {
		if (by.level() instanceof ServerLevel level) {
			this.cut(level, target, by);
		}
		return super.hurtEnemy(stack, target, by);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		return this.used(level, player, held, hand) ? InteractionResultHolder.sidedSuccess(held, level.isClientSide()) : InteractionResultHolder.pass(held);
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(this.getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
