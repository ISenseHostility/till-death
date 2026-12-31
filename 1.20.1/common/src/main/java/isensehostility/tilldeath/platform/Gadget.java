package isensehostility.tilldeath.platform;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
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

	@Override
	public boolean canBeDepleted() {
		return this.isMendable() && super.canBeDepleted();
	}

	protected final void rest(Player player, ItemStack held, int ticks) {
		player.getCooldowns().addCooldown(this, ticks);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		return this.used(level, player, held, hand) ? InteractionResultHolder.sidedSuccess(held, level.isClientSide()) : InteractionResultHolder.pass(held);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || !this.usedOn(context.getLevel(), context.getClickedPos(), player, context.getItemInHand(), context.getHand())) {
			return InteractionResult.PASS;
		}
		return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity by, int slot, boolean selected) {
		if (level instanceof ServerLevel server) {
			this.carried(server, by, stack);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(this.getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
