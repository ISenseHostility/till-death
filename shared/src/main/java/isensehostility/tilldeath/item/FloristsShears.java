package isensehostility.tilldeath.item;

import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.block.CreepingRose;
import isensehostility.tilldeath.platform.Blade;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Whatever they cut, withers. Used in the air, they plant a ring of roses around whoever holds them. */
public class FloristsShears extends Blade {
	private static final int ROSES = 14;

	public FloristsShears(Item.Properties properties) {
		super(properties, 3, -2.2F);
	}

	@Override
	protected void cut(ServerLevel level, LivingEntity target, LivingEntity by) {
		Game.give(target, "wither", 80, 1);
		target.playSound(Noises.SNIP, 0.6F, 1.3F);
	}

	@Override
	protected boolean used(Level level, Player player, ItemStack held, InteractionHand hand) {
		player.playSound(Noises.SNIP, 1, 0.9F);
		this.rest(player, held, 200);
		if (level instanceof ServerLevel server) {
			for (int i = 0; i < ROSES; i++) {
				double angle = i * Math.PI * 2 / ROSES;
				CreepingRose.sow(server, player.position().add(Math.cos(angle) * 2.8, 0, Math.sin(angle) * 2.8), true);
			}
			Game.wear(held, player, hand);
		}
		return true;
	}
}
