package isensehostility.tilldeath.item;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.creature.Nightshade;
import isensehostility.tilldeath.platform.Blade;
import isensehostility.tilldeath.platform.Game;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Quick, and made to get in the way of things. Raised just in time, it throws whoever strikes off their feet. */
public class Sickle extends Blade {
	/** For so many ticks it catches whatever comes from ahead. */
	private static final int GUARDS = 10;
	/** And for so many of those it does more than that. */
	private static final int JUST_IN_TIME = 6;
	/** What a second one in the other hand adds to both. */
	private static final int SECOND = 4;

	private record Guard(long since, int more, InteractionHand hand) {
	}

	private static final Map<Player, Guard> RAISED = new WeakHashMap<>();

	public Sickle(Item.Properties properties) {
		super(properties, 1, -1.7F);
	}

	@Override
	protected boolean used(Level level, Player player, ItemStack held, InteractionHand hand) {
		player.playSound(Noises.UNSHEATHE, 0.8F, 1.5F);
		this.rest(player, held, 24);
		if (level instanceof ServerLevel server) {
			boolean isPair = player.getMainHandItem().is(Content.SICKLE) && player.getOffhandItem().is(Content.SICKLE);
			RAISED.put(player, new Guard(server.getGameTime(), isPair ? SECOND : 0, hand));
		}
		return true;
	}

	/** Somebody is about to be hurt. Returns whether it has been caught instead. */
	public static boolean catches(ServerPlayer player, DamageSource source) {
		Guard guard = RAISED.get(player);
		Vec3 from = source.getSourcePosition();
		if (guard == null || from == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.BYPASSES_SHIELD) || player.getAbilities().invulnerable) {
			return false;
		}
		ServerLevel level = (ServerLevel) player.level();
		long since = level.getGameTime() - guard.since;
		ItemStack held = player.getItemInHand(guard.hand);
		Vec3 to = from.subtract(player.position()).multiply(1, 0, 1);
		if (since < 0 || since > GUARDS + guard.more || !held.is(Content.SICKLE) || to.lengthSqr() > 1.0E-4 && to.normalize().dot(Vec3.directionFromRotation(0, player.getYRot())) < 0) {
			return false;
		}
		Vec3 ahead = player.getEyePosition().add(player.getLookAngle().scale(0.8));
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, ahead.x, ahead.y - 0.2, ahead.z, 12, 0.2, 0.2, 0.2, 0.3);
		Game.wear(held, player, guard.hand);
		boolean isPerfect = since <= JUST_IN_TIME + guard.more;
		level.playSound(null, player.getX(), player.getY(), player.getZ(), Noises.PARRY, player.getSoundSource(), 1, isPerfect ? 1.15F : 0.85F);
		if (isPerfect && source.getDirectEntity() instanceof LivingEntity striker) {
			if (striker instanceof Nightshade nightshade) {
				nightshade.parried(level, player);
			} else {
				Vec3 away = striker.position().subtract(player.position()).multiply(1, 0, 1).normalize();
				striker.push(away.x * 0.6, 0.25, away.z * 0.6);
				Game.nudge(striker);
				Game.give(striker, "slowness", 60, 3);
				Game.give(striker, "weakness", 60, 1);
				level.sendParticles(ParticleTypes.CRIT, striker.getX(), striker.getY() + striker.getBbHeight() * 0.8, striker.getZ(), 12, 0.3, 0.2, 0.3, 0.3);
			}
		}
		return true;
	}
}
