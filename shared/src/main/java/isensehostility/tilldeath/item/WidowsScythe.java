package isensehostility.tilldeath.item;

import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.platform.Blade;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What it takes, whoever swings it may keep a little of. Used in the air, it carries them off the way it carried her. */
public class WidowsScythe extends Blade {
	public WidowsScythe(Item.Properties properties) {
		super(properties, 5, -2.8F);
	}

	@Override
	protected void cut(ServerLevel level, LivingEntity target, LivingEntity by) {
		if (by.getHealth() < by.getMaxHealth()) {
			by.heal(1.5F);
			level.sendParticles(ParticleTypes.HEART, by.getX(), by.getY() + by.getBbHeight() * 0.8, by.getZ(), 1, 0.3, 0.2, 0.3, 0);
		}
	}

	@Override
	protected boolean used(Level level, Player player, ItemStack held, InteractionHand hand) {
		Vec3 look = player.getLookAngle();
		player.setDeltaMovement(look.x * 1.5, Math.max(0.25, look.y * 1.1), look.z * 1.5);
		player.fallDistance = 0;
		player.playSound(Noises.WINGS, 1, 0.8F);
		if (level instanceof ServerLevel server) {
			server.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 1, player.getZ(), 18, 0.3, 0.6, 0.3, 0.03);
			Game.wear(held, player, hand);
			this.rest(player, held, 90);
		}
		return true;
	}
}
