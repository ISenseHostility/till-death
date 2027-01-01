package isensehostility.tilldeath.item;

import isensehostility.tilldeath.creature.Nightshade;
import isensehostility.tilldeath.platform.Gadget;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** On a napkin, in eyeliner. It works once: then the two of you are even. */
public class PhoneNumber extends Gadget {
	public PhoneNumber(Item.Properties properties) {
		super(properties);
	}

	@Override
	protected boolean used(Level level, Player player, ItemStack held, InteractionHand hand) {
		this.rest(player, held, 40);
		if (level instanceof ServerLevel server && player instanceof ServerPlayer caller && Nightshade.call(server, caller)) {
			Game.use(held, 1, player);
		}
		return true;
	}
}
