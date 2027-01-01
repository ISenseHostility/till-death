package isensehostility.tilldeath.item;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.platform.Footwear;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** They step over whole blocks, and onto whoever happens to be below. */
public class PlatformBoots extends Footwear {
	private static final float ENOUGH = 1.3F;
	private static final float AT_MOST = 20;

	public PlatformBoots(Item.Properties properties) {
		super(properties);
	}

	private static boolean isWornBy(LivingEntity who) {
		return who.getItemBySlot(EquipmentSlot.FEET).is(Content.PLATFORM_BOOTS);
	}

	/** Whether somebody steps up whole blocks. Sneaking is for those who want to stay where they are. */
	public static boolean lift(LivingEntity who) {
		return who instanceof Player && !who.isShiftKeyDown() && isWornBy(who);
	}

	private static boolean isBelow(LivingEntity by, LivingEntity other) {
		return other != by && other.isAlive() && other.isPickable() && !other.isPassengerOfSameVehicle(by) && !(other instanceof TamableAnimal pet && pet.isOwnedBy(by))
				&& !(other instanceof Player player && (player.isSpectator() || player.isCreative() || by instanceof Player one && !one.canHarmPlayer(player)))
				&& other.getY() + other.getBbHeight() < by.getY() + 0.8;
	}

	@Override
	protected void worn(ServerLevel level, LivingEntity by, ItemStack stack) {
		float fallen = (float) by.fallDistance;
		if (fallen < ENOUGH || by.isFallFlying() || by.isSpectator()) {
			return;
		}
		// Whoever falls fast would be past them by the next tick.
		double ahead = Math.min(2.5, 0.3 + Math.sqrt(0.16 * fallen));
		AABB sole = by.getBoundingBox();
		sole = new AABB(sole.minX - 0.2, sole.minY - ahead, sole.minZ - 0.2, sole.maxX + 0.2, sole.minY + 0.3, sole.maxZ + 0.2);
		boolean isHit = false;
		for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, sole, other -> isBelow(by, other))) {
			if (Game.hurt(level, other, by instanceof Player player ? level.damageSources().playerAttack(player) : level.damageSources().mobAttack(by), Math.min(AT_MOST, 4 + fallen * 1.5F))) {
				isHit = true;
				level.sendParticles(ParticleTypes.CRIT, other.getX(), other.getY() + other.getBbHeight(), other.getZ(), 14, 0.3, 0.1, 0.3, 0.4);
			}
		}
		if (!isHit) {
			return;
		}
		by.fallDistance = 0;
		Vec3 way = by.getDeltaMovement();
		by.setDeltaMovement(way.x, 0.62, way.z);
		Game.nudge(by);
		level.playSound(null, by.getX(), by.getY(), by.getZ(), Noises.STOMP, by.getSoundSource(), 1, 1.1F);
		this.scuff(stack, by);
		if (by instanceof ServerPlayer player) {
			Game.award(player, "made_for_walking");
		}
	}
}
