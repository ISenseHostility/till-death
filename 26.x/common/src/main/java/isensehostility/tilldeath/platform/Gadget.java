package isensehostility.tilldeath.platform;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** An item that does something when it is used, and says so. */
public abstract class Gadget extends Item {
	protected Gadget(Item.Properties properties) {
		super(properties);
	}

	/** Used in the air. Returns whether that did anything. Asked on both sides, but only the server acts. */
	protected boolean used(Level level, Player player, ItemStack held, InteractionHand hand) {
		return false;
	}

	/** Used on a block. */
	protected boolean usedOn(Level level, BlockPos pos, Player player, ItemStack held, InteractionHand hand) {
		return false;
	}

	/** Each tick that somebody has it on them. */
	protected void carried(ServerLevel level, Entity by, ItemStack stack) {
	}

	/** Whether anything other than time, such as Mending, may repair it. Later versions ask a tag instead. */
	protected boolean isMendable() {
		return true;
	}

	protected final void rest(Player player, ItemStack held, int ticks) {
		player.getCooldowns().addCooldown(held, ticks);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		return this.used(level, player, player.getItemInHand(hand), hand) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || !this.usedOn(context.getLevel(), context.getClickedPos(), player, context.getItemInHand(), context.getHand())) {
			return InteractionResult.PASS;
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity by, @Nullable EquipmentSlot slot) {
		this.carried(level, by, stack);
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable(this.getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
