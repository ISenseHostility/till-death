package isensehostility.tilldeath.platform;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Something with an edge, as good as netherite, that does something of its own as well. */
public abstract class Blade extends Item {
	/** @param damage on top of what netherite does */
	protected Blade(Item.Properties properties, int damage, float speed) {
		super(properties.sword(ToolMaterial.NETHERITE, damage, speed));
	}

	/** It has just hit somebody. */
	protected void cut(ServerLevel level, LivingEntity target, LivingEntity by) {
	}

	/** Used in the air. Asked on both sides, but only the server acts. */
	protected boolean used(Level level, Player player, ItemStack held, InteractionHand hand) {
		return false;
	}

	protected final void rest(Player player, ItemStack held, int ticks) {
		player.getCooldowns().addCooldown(held, ticks);
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity by) {
		if (by.level() instanceof ServerLevel level) {
			this.cut(level, target, by);
		}
		super.hurtEnemy(stack, target, by);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		return this.used(level, player, player.getItemInHand(hand), hand) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable(this.getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
