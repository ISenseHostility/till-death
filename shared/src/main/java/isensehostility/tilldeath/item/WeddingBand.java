package isensehostility.tilldeath.item;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.creature.Organist;
import isensehostility.tilldeath.platform.Gadget;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Till death. Death has to ask twice, though, and may only do so every so often. Used, it calls whoever wears the other one. */
public class WeddingBand extends Gadget {
	/** In seconds. How far along it is shows as its durability. */
	public static final int RESTS = 1200;

	public WeddingBand(Item.Properties properties) {
		super(properties);
	}

	@Override
	protected void carried(ServerLevel level, Entity by, ItemStack stack) {
		if (stack.getDamageValue() > 0 && level.getGameTime() % 20 == 0) {
			stack.setDamageValue(stack.getDamageValue() - 1);
		}
	}

	@Override
	protected boolean used(Level level, Player player, ItemStack held, InteractionHand hand) {
		this.rest(player, held, 60);
		player.playSound(Noises.CHIME, 1, 0.8F);
		if (player instanceof ServerPlayer caller) {
			Organist.call(caller);
		}
		return true;
	}

	@Override
	protected boolean isMendable() {
		return false;
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return stack.getDamageValue() > 0;
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return stack.getDamageValue() == 0;
	}

	/** Somebody is about to die. Returns whether they are not. */
	public static boolean holds(ServerPlayer player, DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.is(Content.WEDDING_BAND) && stack.getDamageValue() == 0) {
				stack.setDamageValue(RESTS - 1);
				player.setHealth(6);
				player.clearFire();
				Game.give(player, "regeneration", 300, 1);
				Game.give(player, "absorption", 200, 1);
				ServerLevel level = (ServerLevel) player.level();
				level.playSound(null, player.getX(), player.getY(), player.getZ(), Noises.VOW, player.getSoundSource(), 0.8F, 1.3F);
				level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.2, player.getZ(), 24, 0.7, 0.8, 0.7, 0);
				Game.tell(player, Component.translatable("item.tilldeath.wedding_band.holds"));
				Game.award(player, "vow");
				return true;
			}
		}
		return false;
	}
}
