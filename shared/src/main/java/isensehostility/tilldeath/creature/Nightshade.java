package isensehostility.tilldeath.creature;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.Song;
import isensehostility.tilldeath.block.DanceFloor;
import isensehostility.tilldeath.block.Neon;
import isensehostility.tilldeath.platform.Beast;
import isensehostility.tilldeath.platform.Facts;
import isensehostility.tilldeath.platform.Game;
import isensehostility.tilldeath.platform.Notes;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was hired for husband number nine, and runs a club on what that paid. She fights like a duelist: whoever swings all the
 * time has every third blow caught and returned. Her blade flashes just before it comes down, and that is when to hit it.
 * Three rounds, each to its own rules. Once she has lost she owes the winner a night, and wants a rematch.
 */
public class Nightshade extends Beast implements Motion.Maker, Musician {
	private static final EntityDataAccessor<Integer> DOING = SynchedEntityData.defineId(Nightshade.class, EntityDataSerializers.INT);
	/** Her blade is about to come down. */
	private static final EntityDataAccessor<Boolean> FLASHING = SynchedEntityData.defineId(Nightshade.class, EntityDataSerializers.BOOLEAN);
	/** Whether the scythe is two sickles now. */
	private static final EntityDataAccessor<Boolean> SPLIT = SynchedEntityData.defineId(Nightshade.class, EntityDataSerializers.BOOLEAN);
	/** Whether the club is, which it only ever is at night. */
	private static final EntityDataAccessor<Boolean> OPEN = SynchedEntityData.defineId(Nightshade.class, EntityDataSerializers.BOOLEAN);

	private static final int RISES_FOR = 64;
	private static final int SPLITS_FOR = 56;
	private static final int REELS_FOR = 54;
	private static final int YIELDS_FOR = 150;
	/** From one landing to the next: two beats of Curfew. */
	private static final int LEAPS_EVERY = 20;
	/** How long she stays on the ground before that, for everybody to see where she is going. */
	private static final int LEAPS_AFTER = 8;
	private static final double HALL = 32;
	private static final double ARM = 3.4;
	/** No single blow does more than this to her, whatever it was struck with. */
	private static final float AT_MOST = 30;
	/** Of a blow that she saw coming, this much gets through. */
	private static final float GUARDED = 0.35F;
	private static final float REELING_TIMES = 1.5F;
	/** So many blows too many, and she catches one. Each of them counts for a little over a second. */
	private static final float PATIENCE = 2;
	private static final float COOLS_BY = 0.04F;
	/** Whoever has swung this recently was not waiting for her blade to flash. */
	private static final int HASTY = 9;
	/** How far the cables of her lights go. */
	private static final int CABLES = 20;
	/** A night, in ticks. */
	private static final int NIGHT = 12000;
	/** Of all evenings at home, she turns up on one in this many. */
	private static final int SELDOM = 5;

	public enum Doing {
		LEANING, RISING, CIRCLING, SLASHING, HOOKING, FLURRYING, RETURNING, POUNCING, STOMPING, SPLITTING, REELING, YIELDING, HOSTING, VISITING, SIDING;

		private static final int[] NONE = {};

		/** When her blade comes down, in ticks from the beginning. */
		private int[] strikes() {
			return switch (this) {
				case SLASHING -> new int[] {24};
				case HOOKING -> new int[] {20, 42};
				case FLURRYING -> new int[] {16, 30, 44, 66};
				case RETURNING -> new int[] {7};
				default -> NONE;
			};
		}

		private int leaps() {
			return this == STOMPING ? 4 : this == POUNCING ? 1 : 0;
		}

		/** When everything that hurts about it is over. */
		private int over() {
			int[] strikes = this.strikes();
			return strikes.length > 0 ? strikes[strikes.length - 1] : this.leaps() * LEAPS_EVERY;
		}

		private boolean isAttack() {
			return this.over() > 0;
		}
	}

	private static final Doing[] ALL = Doing.values();

	private final ServerBossEvent bar = Game.bossBar(this, BossEvent.BossBarColor.PURPLE);
	private BlockPos home = BlockPos.ZERO;
	private int homeYaw;
	/** How far in front of her there is anything to light. */
	private int cables = CABLES;
	/** Whether this is her club, rather than somebody's front door. */
	private boolean isHost = true;
	private int since;
	private int rests;
	private int alone;
	private int round = 1;
	/** For how long the music has been playing. What she does in the last round depends on it. */
	private int sung;
	private boolean isRoundOver;
	/** Her last hit point is gone. She has not noticed yet. */
	private boolean isBeaten;
	/** Something that nobody argues with is happening to her. */
	private boolean isDoomed;
	private float heat;
	private int turns = 1;
	private int stuck;
	private Vec3 from = Vec3.ZERO;
	private Vec3 aim = Vec3.ZERO;
	private final Set<LivingEntity> struck = new HashSet<>();
	private final Map<UUID, Long> swings = new HashMap<>();
	private @Nullable Projectile returned;
	private @Nullable Entity sender;
	private int spoke = -1;

	// The lights
	private int sweeps = -CABLES;
	private int dark;

	// Afterwards
	/** Whom she owes something, or has come to see. */
	private String friend = "";
	/** Of a night that she spends somewhere else, in ticks. Nought if nobody has asked her to. */
	private int left;
	private boolean hasAsked;
	/** Those who are out with somebody right now. */
	private static final Set<Nightshade> OUT = new LinkedHashSet<>();

	// How far she is into each pose, for whoever draws her
	private final Blend wind = new Blend();
	private final Blend swing = new Blend();
	private final Blend crouch = new Blend();
	private final Blend guard = new Blend();
	private final Blend calm = new Blend();
	private final Blend leap = new Blend();
	private final Blend side = new Blend();

	/** Something that takes its time. */
	private static final class Blend {
		private float now;
		private float before;

		private void ease(float to, float by) {
			this.before = this.now;
			this.now += (to - this.now) * by;
		}

		private float at(float partialTick) {
			return Mth.lerp(partialTick, this.before, this.now);
		}
	}

	public Nightshade(EntityType<? extends Nightshade> type, Level level) {
		super(type, level);
		this.bar.setVisible(false);
		this.calm.now = 1;
		this.calm.before = 1;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 210).add(Attributes.MOVEMENT_SPEED, 0.31).add(Attributes.ATTACK_DAMAGE, 10).add(Attributes.KNOCKBACK_RESISTANCE, 0.85).add(Attributes.ARMOR, 4).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	protected void facts(Facts facts) {
		facts.define(DOING, 0);
		facts.define(FLASHING, false);
		facts.define(SPLIT, false);
		facts.define(OPEN, false);
	}

	public Doing doing() {
		return ALL[Math.floorMod(this.entityData.get(DOING), ALL.length)];
	}

	private void begin(Doing what) {
		this.entityData.set(DOING, what.ordinal());
		this.entityData.set(FLASHING, false);
		this.since = 0;
	}

	/** Whether this is the one who runs the place. */
	public boolean isHost() {
		return this.isHost;
	}

	public boolean isLeaning() {
		return this.doing() == Doing.LEANING;
	}

	/** Whether she has lost, and is over it. */
	public boolean isHosting() {
		return this.doing() == Doing.HOSTING;
	}

	/** Whether she is paying off her debt. */
	public boolean isSiding() {
		return !this.isHost && this.left > 0;
	}

	public boolean isOpen() {
		return this.entityData.get(OPEN);
	}

	public boolean isFlashing() {
		return this.entityData.get(FLASHING);
	}

	public int round() {
		return this.round;
	}

	private boolean isFighting() {
		return switch (this.doing()) {
			case CIRCLING, SLASHING, HOOKING, FLURRYING, RETURNING, POUNCING, STOMPING, SPLITTING, REELING -> true;
			default -> false;
		};
	}

	@Override
	public Song song() {
		return switch (this.doing()) {
			case LEANING, HOSTING -> this.isOpen() ? Song.BELLADONNA : Song.SILENCE;
			// The record stops between the rounds, so that it starts again with the next one: everybody has to hear the same beat.
			case RISING, SPLITTING, YIELDING, VISITING, SIDING -> Song.SILENCE;
			default -> this.entityData.get(OPEN) ? Song.CURFEW : Song.SILENCE;
		};
	}

	/** Where she stands when nobody wants anything from her. */
	public void moveIn(BlockPos pos, float yaw, int cables) {
		this.home = pos;
		this.homeYaw = Math.round(yaw);
		this.cables = Math.max(CABLES, cables);
	}

	private void goHome() {
		this.teleportTo(this.home.getX() + 0.5, this.home.getY(), this.home.getZ() + 0.5);
		this.setDeltaMovement(Vec3.ZERO);
		this.fallDistance = 0;
	}

	private @Nullable Player rival(ServerLevel level, double within) {
		return level.getNearestPlayer(this.home.getX() + 0.5, this.home.getY(), this.home.getZ() + 0.5, within, other -> other instanceof Player player && isFair(player));
	}

	private static boolean isFair(Player player) {
		return !player.isCreative() && !player.isSpectator() && player.isAlive();
	}

	private List<ServerPlayer> guests(ServerLevel level) {
		return level.getEntitiesOfClass(ServerPlayer.class, new AABB(this.home).inflate(HALL));
	}

	private void announce(ServerLevel level, Component what) {
		this.guests(level).forEach(guest -> Game.tell(guest, what));
	}

	private static Component line(String what, Object... with) {
		return Component.translatable("entity.tilldeath.nightshade." + what, with);
	}

	private int pick(int variants) {
		// Not the same thing twice in a row
		int pick = this.random.nextInt(variants);
		if (pick == this.spoke) {
			pick = (pick + 1) % variants;
		}
		this.spoke = pick;
		return pick;
	}

	private void say(ServerPlayer to, String what, int variants) {
		Game.tell(to, line(variants > 0 ? what + "." + this.pick(variants) : what));
	}

	// ---- One tick at a time

	@Override
	protected void live(ServerLevel level) {
		this.since++;
		if (this.home.equals(BlockPos.ZERO)) {
			this.moveIn(this.blockPosition(), this.getYRot(), 0);
		}
		this.kick(level);
		if (this.isSiding()) {
			this.side(level);
			return;
		}
		if (this.isHost) {
			this.light(level);
		}
		switch (this.doing()) {
			case LEANING, HOSTING -> this.lean(level);
			case VISITING -> this.visit(level);
			case YIELDING -> this.surrender(level);
			case SIDING -> this.leave(level, null);
			default -> this.fight(level);
		}
	}

	/** Goes round the club and sees to it that everything that should be on is, one row after the other. */
	private void light(ServerLevel level) {
		if (!this.isFighting() && this.doing() != Doing.RISING && this.doing() != Doing.YIELDING) {
			boolean isOpen = !Game.isDay(level);
			if (isOpen != this.isOpen()) {
				this.entityData.set(OPEN, isOpen);
				this.sweeps = -CABLES;
				this.dark = 0;
				if (isOpen) {
					this.playSound(Noises.NEON, 1.5F, 0.8F);
				}
			}
		}
		if (this.sweeps > this.cables) {
			if (++this.dark > 600) {
				this.dark = 0;
				this.sweeps = -CABLES;
			}
			return;
		}
		// Whatever is further away than that is the way out, and goes up.
		boolean isOutside = this.sweeps > CABLES;
		Direction ahead = Direction.fromYRot(this.homeYaw);
		Direction aside = ahead.getClockWise();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int side = isOutside ? -15 : -CABLES; side <= (isOutside ? 15 : CABLES); side++) {
			pos.set(this.home.getX() + ahead.getStepX() * this.sweeps + aside.getStepX() * side, this.home.getY(), this.home.getZ() + ahead.getStepZ() * this.sweeps + aside.getStepZ() * side);
			if (level.isLoaded(pos)) {
				for (int y = -4; y <= (isOutside ? 21 : 9); y++) {
					Neon.turn(level, pos.setY(this.home.getY() + y), this.isOpen());
				}
			}
		}
		this.sweeps++;
	}

	private static boolean isDancing(ServerLevel level, Player player) {
		BlockPos below = player.blockPosition().below();
		return level.getBlockState(below).is(Content.DANCE_FLOOR) || level.getBlockState(below.below()).is(Content.DANCE_FLOOR);
	}

	private void lean(ServerLevel level) {
		if (this.isHost && this.left > 0 && (--this.left == 0 || !this.isOpen())) {
			this.leave(level, line(this.isOpen() ? "side.leaves" : "rematch.late"));
			return;
		}
		this.getNavigation().stop();
		this.setDeltaMovement(0, Math.min(0, this.getDeltaMovement().y), 0);
		if (this.position().distanceToSqr(Vec3.atBottomCenterOf(this.home)) > 4) {
			this.goHome();
		}
		Player near = level.getNearestPlayer(this, 9);
		this.setYRot(this.homeYaw);
		this.yBodyRot = this.homeYaw;
		if (near != null) {
			this.getLookControl().setLookAt(near, 15, 25);
		}
		if (this.since % 10 != 0 || !this.isOpen()) {
			return;
		}
		for (ServerPlayer guest : this.guests(level)) {
			if (Math.abs(guest.getY() - this.getY()) > 5 || this.distanceToSqr(guest) > 20 * 20 || guest.isSpectator()) {
				continue;
			}
			Game.award(guest, "past_the_bouncer");
			if (this.isLeaning() && isFair(guest) && isDancing(level, guest)) {
				this.rouse(level);
				return;
			}
		}
	}

	/** Somebody has walked onto her dance floor, or asked for it in some other way. */
	public void rouse(ServerLevel level) {
		Doing doing = this.doing();
		if (doing != Doing.LEANING && doing != Doing.VISITING && doing != Doing.HOSTING) {
			return;
		}
		if (!this.isHost) {
			this.moveIn(this.blockPosition(), this.getYRot(), 0);
		}
		this.entityData.set(OPEN, true);
		this.entityData.set(SPLIT, false);
		this.begin(Doing.RISING);
		this.round = 1;
		this.alone = 0;
		this.heat = 0;
		this.isRoundOver = false;
		this.swings.clear();
		this.setHealth(this.getMaxHealth());
		this.playSound(Noises.SCRATCH, 2, 0.8F);
		for (ServerPlayer guest : this.guests(level)) {
			this.say(guest, Game.has(guest, "nightshade") ? "again" : "rises", 3);
		}
	}

	private void retreat(ServerLevel level) {
		if (!this.isHost) {
			this.leave(level, line("rematch.won"));
			return;
		}
		this.puff(level);
		this.setHealth(this.getMaxHealth());
		this.bar.setVisible(false);
		this.alone = 0;
		this.entityData.set(SPLIT, false);
		this.begin(Doing.LEANING);
		this.goHome();
	}

	private void fight(ServerLevel level) {
		this.bar.setProgress(Math.min(1, this.getHealth() / this.getMaxHealth()));
		this.heat = Math.max(0, this.heat - COOLS_BY);
		this.sung = this.song() == Song.CURFEW ? this.sung + 1 : 0;
		if (this.isBeaten) {
			this.isBeaten = false;
			this.giveIn(level);
			return;
		}
		if (this.isRoundOver) {
			this.isRoundOver = false;
			this.nextRound(level);
			return;
		}
		Player player = this.rival(level, HALL);
		if (player == null) {
			this.getNavigation().stop();
			if (this.doing().isAttack()) {
				this.begin(Doing.CIRCLING);
			}
			if (++this.alone > 160) {
				this.retreat(level);
			}
			return;
		}
		this.alone = 0;
		switch (this.doing()) {
			case RISING -> this.rise(level, player);
			case CIRCLING -> this.circle(level, player);
			case SPLITTING -> this.change(level, player);
			case REELING -> this.reel(level);
			case POUNCING, STOMPING -> this.stomp(level, player);
			default -> this.strike(level, player);
		}
	}

	private void rise(ServerLevel level, Player player) {
		this.turnTo(player, 9);
		if (this.since == 34) {
			this.announce(level, line("hint"));
			this.playSound(Noises.UNSHEATHE, 1.5F, 0.7F);
		}
		if (this.since > RISES_FOR) {
			this.bar.setVisible(true);
			this.bell(level);
		}
	}

	private void bell(ServerLevel level) {
		this.playSound(Noises.BELL, 2.5F, 1);
		this.rests = 20;
		this.sung = 0;
		this.begin(Doing.CIRCLING);
	}

	private void turnTo(Entity other, float by) {
		this.getLookControl().setLookAt(other, 40, 40);
		this.setYRot(Mth.approachDegrees(this.getYRot(), (float) (Mth.atan2(other.getZ() - this.getZ(), other.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90, by));
		this.yBodyRot = this.getYRot();
	}

	/** Round and round, just out of reach, until she sees something she likes. */
	private void circle(ServerLevel level, LivingEntity other) {
		double far = this.distanceTo(other);
		boolean isLevel = Math.abs(other.getY() - this.getY()) < 1.8;
		this.stuck = isLevel && far < 7 ? 0 : this.stuck + 1;
		if (far > 4.6 || !isLevel) {
			this.getLookControl().setLookAt(other, 40, 40);
			if (this.since % 5 == 0) {
				this.getNavigation().moveTo(other, 1.3);
			}
		} else {
			this.getNavigation().stop();
			this.turnTo(other, 20);
			this.strafe(level, other, far);
		}
		if (--this.rests > 0) {
			return;
		}
		if (this.stuck > 40 && far < 20) {
			this.stuck = 0;
			this.start(Doing.POUNCING);
			return;
		}
		if (this.round == 3 && !this.isSiding() && far < 14) {
			// The last round is danced. She only ever takes off on the beat.
			if (this.turns % 2 == 0) {
				if (this.sung % LEAPS_EVERY == 0) {
					this.start(Doing.STOMPING);
				}
				return;
			}
		}
		if (far < ARM && isLevel) {
			boolean isSplit = this.entityData.get(SPLIT);
			this.start(isSplit ? Doing.FLURRYING : this.random.nextInt(5) < 2 ? Doing.HOOKING : Doing.SLASHING);
		} else if (far > 7 && this.random.nextInt(30) == 0) {
			this.start(Doing.POUNCING);
		} else if (far < 4.6) {
			// In for the blow
			Vec3 to = other.position().subtract(this.position()).multiply(1, 0, 1).normalize();
			this.setDeltaMovement(to.x * 0.3, this.getDeltaMovement().y, to.z * 0.3);
		}
	}

	private void strafe(ServerLevel level, LivingEntity other, double far) {
		if (this.random.nextInt(50) == 0) {
			this.turns += 2;
		}
		int way = this.turns % 4 < 2 ? 1 : -1;
		Vec3 to = other.position().subtract(this.position()).multiply(1, 0, 1).normalize();
		double in = Math.max(-0.14, Math.min(0.14, (far - 3.4) * 0.12));
		Vec3 go = new Vec3(-to.z * way * 0.15 + to.x * in, 0, to.x * way * 0.15 + to.z * in);
		AABB there = this.getBoundingBox().move(go.x * 5, 0.1, go.z * 5);
		if (!level.noCollision(this, there.move(0, 0.9, 0)) || level.noCollision(this, there.move(0, -1.3, 0))) {
			this.turns += 2;
			return;
		}
		this.setDeltaMovement(go.x, this.getDeltaMovement().y, go.z);
	}

	private void start(Doing what) {
		this.getNavigation().stop();
		this.struck.clear();
		this.turns++;
		this.from = this.position();
		this.aim = this.position();
		if (what.leaps() == 0) {
			this.playSound(Noises.UNSHEATHE, 1.2F, this.entityData.get(SPLIT) ? 1.4F : 0.8F);
		}
		this.begin(what);
	}

	private int rest() {
		return this.round == 1 ? 30 : this.round == 2 ? 24 : 16;
	}

	/** How long her blade flashes before it comes down. */
	private int warning() {
		return 11 - this.round;
	}

	private void strike(ServerLevel level, LivingEntity other) {
		Doing doing = this.doing();
		int next = -1;
		for (int at : doing.strikes()) {
			if (at >= this.since) {
				next = at;
				break;
			}
		}
		if (next > this.since) {
			this.turnTo(other, doing == Doing.RETURNING ? 30 : 15);
			double far = this.distanceTo(other);
			if (far > 2.2 && far < 7 && next - this.since > 3) {
				Vec3 to = other.position().subtract(this.position()).multiply(1, 0, 1).normalize();
				double fast = Math.min(0.26, (far - 2) * 0.12);
				this.setDeltaMovement(to.x * fast, this.getDeltaMovement().y, to.z * fast);
			}
			if (next - this.since == this.warning() && doing != Doing.RETURNING && !this.isSiding()) {
				this.entityData.set(FLASHING, true);
				this.playSound(Noises.GLINT, 1.6F, 1);
				Vec3 blade = this.position().add(Vec3.directionFromRotation(0, this.getYRot()).scale(0.5)).add(0, 1.9, 0);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, blade.x, blade.y, blade.z, 10, 0.25, 0.25, 0.25, 0.15);
			}
			return;
		}
		if (next == this.since) {
			this.entityData.set(FLASHING, false);
			this.cut(level, switch (doing) {
				case RETURNING -> 15;
				case FLURRYING -> 7;
				default -> 11;
			}, doing == Doing.RETURNING ? 1.1 : 0.45);
			return;
		}
		if (this.since > doing.over() + 18) {
			this.rests = this.rest();
			this.begin(Doing.CIRCLING);
		}
	}

	private void cut(ServerLevel level, float damage, double push) {
		this.struck.clear();
		this.playSound(Noises.SWEEP, 1.5F, this.entityData.get(SPLIT) ? 1.3F : 0.75F);
		Vec3 ahead = Vec3.directionFromRotation(0, this.getYRot());
		this.setDeltaMovement(ahead.x * 0.35, this.getDeltaMovement().y, ahead.z * 0.35);
		Game.nudge(this);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX() + ahead.x * 1.8, this.getY() + 1.2, this.getZ() + ahead.z * 1.8, 1, 0, 0, 0, 0);
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(ARM, 0.7, ARM), this::isPrey)) {
			Vec3 to = near.position().subtract(this.position()).multiply(1, 0, 1);
			if (to.length() < 1 || to.length() < ARM + near.getBbWidth() * 0.5 && to.normalize().dot(ahead) > 0.25) {
				this.hit(level, near, damage, push);
				if (this.doing() == Doing.REELING) {
					// Somebody has caught it.
					return;
				}
			}
		}
	}

	private void hit(ServerLevel level, LivingEntity target, float damage, double push) {
		if (!this.struck.add(target) || !Game.hurt(level, target, this.damageSources().mobAttack(this), damage)) {
			return;
		}
		Vec3 to = target.position().subtract(this.position()).multiply(1, 0, 1).normalize();
		target.push(to.x * push, 0.2, to.z * push);
		Game.nudge(target);
	}

	/** Where somebody would land if they were to fall now. */
	private static Vec3 ground(ServerLevel level, Vec3 under) {
		BlockPos.MutableBlockPos pos = BlockPos.containing(under).mutable();
		for (int i = 0; i < 5 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); i++) {
			pos.move(0, -1, 0);
		}
		return new Vec3(under.x, Math.min(under.y, pos.getY()), under.z);
	}

	/** Up in the air, and down again on whoever has not looked at the floor. */
	private void stomp(ServerLevel level, LivingEntity other) {
		Doing doing = this.doing();
		int step = this.since % LEAPS_EVERY;
		int leap = this.since / LEAPS_EVERY;
		if (this.since > doing.over()) {
			this.turnTo(other, 6);
			if (this.since > doing.over() + 22) {
				this.rests = this.rest();
				this.begin(Doing.CIRCLING);
			}
			return;
		}
		if (step == 0 && leap > 0) {
			this.land(level);
		}
		if (leap >= doing.leaps()) {
			return;
		}
		if (step == 1 || step == 0 && leap > 0) {
			this.from = this.position();
			this.aim = ground(level, other.position());
			if (step == 0 || leap == 0) {
				this.warn(level);
			}
		}
		if (step < LEAPS_AFTER) {
			this.turnTo(other, 25);
			this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
			return;
		}
		if (step == LEAPS_AFTER) {
			this.playSound(Noises.WIND_UP, 1.2F, 0.8F);
			this.from = this.position();
		}
		// Exactly so fast that she comes down when the beat does
		float took = LEAPS_EVERY - LEAPS_AFTER;
		Vec3 now = this.arc((step - LEAPS_AFTER) / took);
		Vec3 then = this.arc((step + 1 - LEAPS_AFTER) / took);
		this.setDeltaMovement(then.subtract(now));
		Game.nudge(this);
		this.fallDistance = 0;
	}

	private Vec3 arc(float part) {
		Vec3 flat = this.from.lerp(this.aim, part);
		return flat.add(0, 4 * 2.4 * part * (1 - part), 0);
	}

	private void warn(ServerLevel level) {
		BlockPos floor = BlockPos.containing(this.aim.x, this.aim.y - 0.5, this.aim.z);
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				if (x * x + z * z <= 5 && !DanceFloor.warn(level, floor.offset(x, 0, z), LEAPS_EVERY)) {
					level.sendParticles(ParticleTypes.WITCH, floor.getX() + x + 0.5, this.aim.y + 0.1, floor.getZ() + z + 0.5, 3, 0.25, 0, 0.25, 0);
				}
			}
		}
		this.playSound(Noises.THUMP, 1.2F, 1.2F);
	}

	private void land(ServerLevel level) {
		this.struck.clear();
		this.playSound(Noises.STOMP, 2, 0.8F);
		level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.1, this.getZ(), 16, 0.9, 0.05, 0.9, 0.05);
		level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 0.2, this.getZ(), 20, 1.1, 0.1, 1.1, 0.4);
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(2.2, 0.4, 2.2), this::isPrey)) {
			if (near.position().subtract(this.position()).horizontalDistance() < 2.5) {
				this.hit(level, near, 11, 0.5);
			}
		}
	}

	private void reel(ServerLevel level) {
		if (this.since % 8 == 0) {
			level.sendParticles(ParticleTypes.ENCHANTED_HIT, this.getX(), this.getY() + 2.2, this.getZ(), 5, 0.35, 0.1, 0.35, 0.05);
		}
		if (this.since > REELS_FOR) {
			this.rests = 12;
			this.begin(Doing.CIRCLING);
		}
	}

	/** Somebody has hit her blade at the very moment it came down. */
	public void parried(ServerLevel level, ServerPlayer by) {
		if (!this.isFighting() || this.doing() == Doing.REELING || this.doing() == Doing.SPLITTING || this.isSiding()) {
			return;
		}
		Vec3 away = this.position().subtract(by.position()).multiply(1, 0, 1).normalize();
		this.getNavigation().stop();
		this.begin(Doing.REELING);
		this.heat = 0;
		this.setDeltaMovement(away.x * 0.4, 0.1, away.z * 0.4);
		this.playSound(Noises.PARRY, 2, 1.1F);
		this.playSound(Noises.STAGGER, 1.2F, 1.6F);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX() - away.x * 0.8, this.getY() + 1.4, this.getZ() - away.z * 0.8, 24, 0.2, 0.2, 0.2, 0.5);
		if (this.random.nextInt(2) == 0) {
			this.say(by, "parried", 3);
		}
		Game.award(by, "your_turn");
	}

	/** Once too often. */
	private void caught(ServerLevel level, Player whose) {
		this.heat = 0;
		this.start(Doing.RETURNING);
		this.playSound(Noises.PARRY, 2, 0.75F);
		Vec3 to = whose.position().subtract(this.position()).multiply(1, 0, 1).normalize();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX() + to.x * 0.8, this.getY() + 1.4, this.getZ() + to.z * 0.8, 16, 0.15, 0.15, 0.15, 0.4);
		if (whose instanceof ServerPlayer player) {
			this.say(player, "caught", 4);
		}
	}

	/** The music stops, and so does she, for as long as it takes to change the rules. */
	private void nextRound(ServerLevel level) {
		this.round++;
		this.heat = 0;
		this.turns = 0;
		this.getNavigation().stop();
		this.setDeltaMovement(Vec3.ZERO);
		this.playSound(Noises.SCRATCH, 2.5F, 0.7F);
		this.begin(Doing.SPLITTING);
		this.announce(level, line("round." + this.round));
	}

	private void change(ServerLevel level, Player player) {
		this.turnTo(player, 8);
		if (this.since == 26) {
			this.entityData.set(SPLIT, true);
			this.playSound(Noises.PARRY, 2, this.round == 2 ? 0.6F : 1.4F);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 1.5, this.getZ(), 30, 0.5, 0.3, 0.5, 0.4);
			level.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 1.2, this.getZ(), 24, 0.5, 0.7, 0.5, 0.05);
		}
		if (this.since > SPLITS_FOR) {
			this.bell(level);
		}
	}

	private void puff(ServerLevel level) {
		level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1, this.getZ(), 20, 0.35, 0.8, 0.35, 0.02);
		level.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 1, this.getZ(), 24, 0.4, 0.8, 0.4, 0.05);
	}

	private boolean isPrey(LivingEntity other) {
		if (this.isSiding()) {
			return this.isFoe(other, this.friend(this.level().getServer()));
		}
		return other != this && other.isAlive() && !(other instanceof Organist) && !(other instanceof Florist) && !(other instanceof Nightshade) && !(other instanceof Player player && !isFair(player));
	}

	// ---- What is done to her

	@Override
	protected boolean struck(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
			if (this.isHost) {
				this.goHome();
			}
			return false;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			this.isDoomed = true;
			return this.suffer(level, source, damage);
		}
		Doing doing = this.doing();
		ServerPlayer player = source.getEntity() instanceof ServerPlayer one && isFair(one) ? one : null;
		if (this.isSiding()) {
			return this.struckOutside(level, source, damage, player);
		}
		if (doing == Doing.LEANING || doing == Doing.VISITING) {
			if (player != null && doing == Doing.LEANING && !this.isOpen()) {
				this.say(player, "closed", 3);
			} else if (player != null) {
				this.rouse(level);
			}
			return false;
		}
		if (doing == Doing.HOSTING) {
			if (player != null) {
				this.say(player, "hit", 3);
			}
			return false;
		}
		if (!this.isFighting() || doing == Doing.SPLITTING || this.isBeaten || this.isRoundOver || isNothing(source)) {
			return false;
		}
		if (source.getDirectEntity() instanceof Projectile shot && doing != Doing.REELING) {
			this.returned = shot;
			this.sender = source.getEntity();
			return false;
		}
		if (player != null && source.getDirectEntity() == player && !source.is(DamageTypes.THORNS) && doing != Doing.REELING) {
			long now = level.getGameTime();
			Long before = this.swings.put(player.getUUID(), now);
			boolean isHasty = before != null && now - before < HASTY;
			if (this.isFlashing() && !isHasty) {
				this.parried(level, player);
				return false;
			}
			this.heat++;
			if (this.heat > PATIENCE && (doing == Doing.CIRCLING || doing.strikes().length > 0 && doing != Doing.RETURNING && this.since <= doing.over())) {
				this.caught(level, player);
				return false;
			}
		}
		if (doing == Doing.REELING) {
			damage *= REELING_TIMES;
			level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.2, this.getZ(), 12, 0.3, 0.5, 0.3, 0.3);
		} else if (!doing.isAttack() || this.since <= doing.over()) {
			damage *= GUARDED;
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 1.3, this.getZ(), 5, 0.3, 0.3, 0.3, 0.2);
		}
		return this.suffer(level, source, Math.min(damage, AT_MOST));
	}

	/** What happens to her without anybody meaning it. */
	private static boolean isNothing(DamageSource source) {
		return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING);
	}

	/** What was shot at her has bounced off by now. She sees to it that it gets back to where it came from. */
	private void kick(ServerLevel level) {
		Projectile shot = this.returned;
		Entity to = this.sender;
		this.returned = null;
		this.sender = null;
		if (shot == null || shot.isRemoved()) {
			return;
		}
		this.playSound(Noises.STOMP, 1.2F, 1.5F);
		Vec3 start = this.position().add(0, 1.1, 0);
		Vec3 way = to == null || to == this ? shot.getDeltaMovement().scale(-1) : to.position().add(0, to.getBbHeight() * 0.6, 0).subtract(start);
		double far = way.length();
		if (far < 0.01) {
			return;
		}
		way = way.scale(1 / far);
		shot.setPos(start.x + way.x * 0.9, start.y, start.z + way.z * 0.9);
		shot.setOwner(this);
		shot.setDeltaMovement(way.scale(2.2).add(0, far * 0.006, 0));
		Game.nudge(shot);
		level.sendParticles(ParticleTypes.CRIT, start.x + way.x, start.y, start.z + way.z, 8, 0.1, 0.1, 0.1, 0.3);
		if (to instanceof ServerPlayer player) {
			if (!this.isSiding()) {
				this.say(player, "arrow", 3);
			}
			Game.award(player, "no_returns");
		}
	}

	/** Each round has to be won by itself, and the last one does not kill her either. She has a club to run. */
	@Override
	public void setHealth(float health) {
		if (!this.isDoomed && this.level() instanceof ServerLevel) {
			if (this.isSiding()) {
				health = Math.max(1, health);
			} else if (this.isFighting() && this.round < 3 && health <= this.getMaxHealth() * (3 - this.round) / 3) {
				health = this.getMaxHealth() * (3 - this.round) / 3;
				this.isRoundOver = true;
			} else if (this.isFighting() && health <= 0) {
				health = 1;
				this.isBeaten = true;
			}
		}
		super.setHealth(health);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		this.bar.setVisible(false);
	}

	private void giveIn(ServerLevel level) {
		this.getNavigation().stop();
		this.setDeltaMovement(Vec3.ZERO);
		this.removeAllEffects();
		this.bar.setVisible(false);
		this.begin(Doing.YIELDING);
		this.playSound(Noises.STAGGER, 2, 1.5F);
		for (ItemStack stack : Game.roll(level, this.isHost ? "gameplay/nightshade_yields" : "gameplay/nightshade_rematch", this.position())) {
			Block.popResource(level, this.blockPosition(), stack);
		}
		ExperienceOrb.award(level, this.position(), this.isHost ? 220 : 80);
		for (ServerPlayer guest : this.guests(level)) {
			Game.award(guest, "nightshade");
			if (!this.isHost) {
				Game.award(guest, "rematch");
			}
		}
		this.announce(level, line("beaten.0"));
	}

	private void surrender(ServerLevel level) {
		this.setDeltaMovement(0, Math.min(0, this.getDeltaMovement().y), 0);
		Player player = level.getNearestPlayer(this, HALL);
		if (player != null && this.since > 40) {
			this.turnTo(player, 6);
		}
		if (this.since == 64) {
			this.announce(level, this.isHost ? line("beaten.1") : line("rematch.lost"));
		}
		if (this.since < YIELDS_FOR) {
			return;
		}
		List<ServerPlayer> winners = this.guests(level).stream().filter(guest -> guest.isAlive() && !guest.isSpectator()).toList();
		if (winners.isEmpty()) {
			// She does not write this down twice, so she waits until somebody is there to take it.
			this.since = YIELDS_FOR - 1;
			return;
		}
		winners.forEach(guest -> Game.hand(guest, new ItemStack(Content.PHONE_NUMBER)));
		this.playSound(Noises.GIFT, 0.8F, 1);
		this.setHealth(this.getMaxHealth());
		this.entityData.set(SPLIT, false);
		if (this.isHost) {
			this.announce(level, line("beaten.2"));
			this.puff(level);
			this.begin(Doing.HOSTING);
			this.goHome();
		} else {
			this.leave(level, line("beaten.2"));
		}
	}

	// ---- Afterwards

	private void leave(ServerLevel level, @Nullable Component word) {
		if (word != null) {
			this.guests(level).forEach(guest -> Game.tell(guest, word));
			ServerPlayer player = this.friend(level.getServer());
			if (player != null) {
				Game.tell(player, word);
			}
		}
		this.bar.setVisible(false);
		this.puff(level);
		this.playSound(Noises.WINGS, 1.2F, 0.7F);
		this.discard();
	}

	@Override
	protected boolean isSociable() {
		return true;
	}

	@Override
	protected void met(ServerLevel level, ServerPlayer player, ItemStack held) {
		if (this.isSiding()) {
			this.say(player, "side.talk", 4);
			return;
		}
		switch (this.doing()) {
			case LEANING -> {
				if (!this.isOpen()) {
					this.say(player, "closed", 3);
				} else if (isFair(player)) {
					this.rouse(level);
				}
			}
			case VISITING -> {
				if (isFair(player)) {
					this.rouse(level);
				}
			}
			case HOSTING -> {
				if (!this.isOpen()) {
					this.say(player, "closed", 3);
				} else if (held.is(Content.FLYER) && isFair(player)) {
					Game.use(held, 1, player);
					this.rouse(level);
				} else {
					this.getLookControl().setLookAt(player, 40, 40);
					this.say(player, "talk", 9);
				}
			}
			default -> {
			}
		}
	}

	private @Nullable ServerPlayer friend(@Nullable MinecraftServer server) {
		return server == null || this.friend.isEmpty() ? null : server.getPlayerList().getPlayer(UUID.fromString(this.friend));
	}

	/** Somebody dials the number. Returns whether she is on her way. */
	public static boolean call(ServerLevel level, ServerPlayer by) {
		for (Nightshade other : level.getEntitiesOfClass(Nightshade.class, by.getBoundingBox().inflate(48))) {
			if (other.isSiding() ? other.friend.equals(by.getUUID().toString()) : other.isHost) {
				Game.tell(by, line("here"));
				return false;
			}
		}
		for (Nightshade other : OUT) {
			if (!other.isRemoved() && other.friend.equals(by.getUUID().toString())) {
				Game.tell(by, line("here"));
				return false;
			}
		}
		if (level.dimension() == Level.OVERWORLD && Game.isDay(level)) {
			Game.tell(by, line("asleep"));
			return false;
		}
		Nightshade her = Game.settle(level, Content.NIGHTSHADE, by.blockPosition(), by.getYRot(), one -> {
			one.isHost = false;
			one.friend = by.getUUID().toString();
			one.left = NIGHT;
			one.moveIn(by.blockPosition(), by.getYRot(), 0);
			one.entityData.set(SPLIT, true);
			one.begin(Doing.SIDING);
		});
		if (her == null) {
			return false;
		}
		Vec3 spot = Organist.beside(her, level, by);
		her.teleportTo(spot.x, spot.y, spot.z);
		OUT.add(her);
		her.puff(level);
		her.playSound(Noises.STOMP, 1.5F, 0.9F);
		her.say(by, "side.comes", 3);
		Game.award(by, "speed_dial");
		return true;
	}

	/** Once a tick, for everyone who is out with somebody: whoever goes somewhere else is not to be left alone there. */
	public static void keepUp(MinecraftServer server) {
		for (Nightshade one : List.copyOf(OUT)) {
			if (one.isRemoved() || !one.isSiding() || !(one.level() instanceof ServerLevel here) || here.getServer() != server) {
				OUT.remove(one);
				continue;
			}
			ServerPlayer friend = one.friend(server);
			if (friend == null) {
				continue;
			}
			if (one.tickCount % 20 < 2) {
				Game.stay(here, one.blockPosition());
			}
			if (!friend.isAlive() || friend.isSpectator()) {
				continue;
			}
			ServerLevel there = (ServerLevel) friend.level();
			double far = there == here ? one.distanceToSqr(friend) : Double.MAX_VALUE;
			if (far > 24 * 24 && (there != here || friend.onGround() || far > 48 * 48)) {
				Vec3 spot = Organist.beside(one, there, friend);
				Game.stay(there, friend.blockPosition());
				one.getNavigation().stop();
				one.begin(Doing.SIDING);
				if (there == here) {
					one.teleportTo(spot.x, spot.y, spot.z);
				} else {
					Game.carry(one, there, spot);
				}
			}
		}
	}

	private boolean isFoe(LivingEntity other, @Nullable Player friend) {
		if (other == this || !other.isAlive() || other instanceof Player || other instanceof Organist || other instanceof Nightshade || other instanceof TamableAnimal pet && pet.isTame()) {
			return false;
		}
		if (other instanceof Widow widow) {
			return !widow.isMourning();
		}
		if (other instanceof Florist florist) {
			return florist.isFighting();
		}
		if (friend != null && (friend.getLastHurtMob() == other && friend.tickCount - friend.getLastHurtMobTimestamp() < 200 || friend.getLastHurtByMob() == other)) {
			return other instanceof Mob;
		}
		if (other instanceof Mob mob && (mob.getTarget() == this || friend != null && mob.getTarget() == friend)) {
			return true;
		}
		return other instanceof Enemy && !(other instanceof NeutralMob) && !(other instanceof AbstractPiglin);
	}

	private @Nullable LivingEntity foe(ServerLevel level, Player friend) {
		LivingEntity best = null;
		double least = Double.MAX_VALUE;
		for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, friend.getBoundingBox().inflate(16, 6, 16), one -> this.isFoe(one, friend))) {
			double far = other.distanceToSqr(this) * (other instanceof Widow || other instanceof Florist ? 0.2 : 1);
			if (far < least && this.hasLineOfSight(other)) {
				least = far;
				best = other;
			}
		}
		return best;
	}

	/** One tick of the night that she owes somebody. */
	private void side(ServerLevel level) {
		ServerPlayer friend = this.friend(level.getServer());
		if (friend == null || !friend.isAlive() || friend.level() != level) {
			// Not her night that is going by.
			this.getNavigation().stop();
			if (this.doing() != Doing.SIDING) {
				this.begin(Doing.SIDING);
			}
			return;
		}
		if (this.tickCount % 40 == 0) {
			this.heal(2);
		}
		if (this.getHealth() <= 1.5F) {
			this.leave(level, line("side.done"));
			return;
		}
		if (--this.left <= 1) {
			this.leave(level, line("side.leaves"));
			return;
		}
		if (this.left == 1200) {
			this.say(friend, "side.late", 0);
		}
		LivingEntity foe = this.foe(level, friend);
		Doing doing = this.doing();
		if (foe instanceof Widow && !this.hasAsked) {
			this.hasAsked = true;
			this.say(friend, "side.widow", 0);
		}
		if (doing.isAttack()) {
			LivingEntity other = foe == null ? friend : foe;
			if (doing.leaps() > 0) {
				if (foe == null && this.since % LEAPS_EVERY < LEAPS_AFTER) {
					this.begin(Doing.SIDING);
				} else {
					this.stomp(level, other);
				}
			} else {
				this.strike(level, other);
			}
			return;
		}
		if (foe != null) {
			if (doing != Doing.CIRCLING) {
				this.rests = 5;
				this.begin(Doing.CIRCLING);
			}
			this.round = 2;
			this.circle(level, foe);
			return;
		}
		if (doing != Doing.SIDING) {
			this.begin(Doing.SIDING);
		}
		double far = this.distanceTo(friend);
		if (far > 4.5) {
			if (this.since % 8 == 0) {
				this.getNavigation().moveTo(friend, far > 9 ? 1.4 : 1.05);
			}
		} else {
			if (far < 3) {
				this.getNavigation().stop();
			}
			this.getLookControl().setLookAt(friend, 20, 25);
		}
	}

	/** Two blows out of three she catches, even those of a widow. */
	private boolean struckOutside(ServerLevel level, DamageSource source, float damage, @Nullable ServerPlayer player) {
		if (player != null || source.getEntity() instanceof Player || isNothing(source)) {
			if (player != null) {
				this.say(player, "side.hit", 2);
			}
			return false;
		}
		if (source.getDirectEntity() instanceof Projectile shot) {
			this.returned = shot;
			this.sender = source.getEntity();
			return false;
		}
		if (source.getEntity() != null && this.random.nextInt(3) > 0) {
			this.playSound(Noises.PARRY, 1, 1);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 1.3, this.getZ(), 8, 0.3, 0.3, 0.3, 0.3);
			return false;
		}
		return this.suffer(level, source, Math.min(damage * 0.7F, AT_MOST));
	}

	// ---- Evenings at home

	private static final class Evening {
		private boolean wasDay;
		private int in = -1;
	}

	private static final Map<MinecraftServer, Evening> EVENINGS = new WeakHashMap<>();

	/** Once a tick. Every now and then, when it gets dark, she remembers that she has lost to somebody. */
	public static void goOut(MinecraftServer server) {
		ServerLevel level = server.overworld();
		Evening evening = EVENINGS.computeIfAbsent(server, one -> new Evening());
		if (Game.isDay(level)) {
			evening.wasDay = true;
			evening.in = -1;
			return;
		}
		if (evening.wasDay) {
			evening.wasDay = false;
			evening.in = 100 + level.getRandom().nextInt(1500);
		}
		if (evening.in >= 0 && --evening.in < 0) {
			for (ServerPlayer player : List.copyOf(level.players())) {
				BlockPos bed = Game.bed(player);
				if (bed != null && isFair(player) && level.getRandom().nextInt(SELDOM) == 0 && Game.has(player, "nightshade") && bed.closerThan(player.blockPosition(), 64)) {
					drop(level, player);
				}
			}
		}
	}

	/** She is outside. Returns whether there was anywhere for her to stand. */
	public static boolean drop(ServerLevel level, ServerPlayer on) {
		for (Nightshade other : level.getEntitiesOfClass(Nightshade.class, on.getBoundingBox().inflate(64))) {
			if (other.isAlive()) {
				return false;
			}
		}
		for (int i = 0; i < 32; i++) {
			double angle = level.getRandom().nextDouble() * Math.PI * 2;
			double far = 9 + level.getRandom().nextInt(9);
			BlockPos there = BlockPos.containing(on.getX() + Math.cos(angle) * far, on.getY(), on.getZ() + Math.sin(angle) * far);
			BlockPos spot = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, there);
			if (Math.abs(spot.getY() - on.getY()) > 12 || !level.getFluidState(spot.below()).isEmpty() || !level.noCollision(Content.NIGHTSHADE.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(spot)))) {
				continue;
			}
			float yaw = (float) (Mth.atan2(on.getZ() - spot.getZ(), on.getX() - spot.getX()) * Mth.RAD_TO_DEG) - 90;
			Nightshade her = Game.settle(level, Content.NIGHTSHADE, spot, yaw, one -> {
				one.isHost = false;
				one.friend = on.getUUID().toString();
				one.moveIn(spot, yaw, 0);
				one.begin(Doing.VISITING);
			});
			if (her != null) {
				her.puff(level);
				her.playSound(Noises.STOMP, 2.5F, 0.7F);
				Game.tell(on, line("rematch.comes"));
				return true;
			}
		}
		return false;
	}

	private void visit(ServerLevel level) {
		ServerPlayer friend = this.friend(level.getServer());
		if (Game.isDay(level) && level.dimension() == Level.OVERWORLD) {
			this.leave(level, line("rematch.late"));
			return;
		}
		if (friend == null || !friend.isAlive() || friend.level() != level || this.distanceToSqr(friend) > 64 * 64) {
			if (++this.alone > 400) {
				this.leave(level, null);
			}
			return;
		}
		this.alone = 0;
		double far = this.distanceTo(friend);
		this.getLookControl().setLookAt(friend, 25, 25);
		if (far > 5) {
			if (this.since % 10 == 0) {
				this.getNavigation().moveTo(friend, 0.9);
			}
		} else {
			this.getNavigation().stop();
		}
		if (far < 8 && !this.hasAsked && this.hasLineOfSight(friend)) {
			this.hasAsked = true;
			this.say(friend, "rematch.ask", 3);
		}
	}

	/** For the turntable: a club has opened, and there she is, until the sun comes up. */
	public static void open(ServerLevel level, BlockPos pos, ServerPlayer by) {
		float yaw = (float) (Mth.atan2(by.getZ() - pos.getZ() - 0.5, by.getX() - pos.getX() - 0.5) * Mth.RAD_TO_DEG) - 90;
		Nightshade her = Game.settle(level, Content.NIGHTSHADE, pos, yaw, one -> {
			one.left = NIGHT;
			one.moveIn(pos, yaw, 0);
		});
		if (her != null) {
			her.puff(level);
			her.rouse(level);
		}
	}

	// ---- What she looks like

	@Override
	public void aiStep() {
		super.aiStep();
		if (!this.level().isClientSide()) {
			return;
		}
		Audience.listener.accept(this);
		Doing doing = this.doing();
		this.since = doing.isAttack() ? this.since + 1 : 0;
		boolean isDrawn = false;
		boolean isOut = false;
		float which = this.side.now < 0 ? -1 : 1;
		int[] strikes = doing.strikes();
		for (int i = 0; i < strikes.length; i++) {
			if (this.since <= strikes[i] + 5) {
				isOut = this.since >= strikes[i] - 2;
				isDrawn = !isOut;
				which = i % 2 == 0 ? 1 : -1;
				break;
			}
		}
		int step = this.since % LEAPS_EVERY;
		boolean isUp = doing.leaps() > 0 && this.since < doing.over() && step >= LEAPS_AFTER - 1;
		this.wind.ease(isDrawn || doing == Doing.SPLITTING ? 1 : 0, isOut ? 0.8F : 0.3F);
		this.swing.ease(isOut ? 1 : 0, isOut ? 0.7F : 0.25F);
		this.crouch.ease(doing == Doing.REELING || doing == Doing.YIELDING ? 1 : doing.leaps() > 0 && !isUp && this.since <= doing.over() ? 0.5F : 0, 0.25F);
		this.guard.ease(doing == Doing.CIRCLING || doing == Doing.RETURNING && this.since < 5 ? 1 : 0, 0.25F);
		this.calm.ease(doing == Doing.LEANING || doing == Doing.HOSTING || doing == Doing.VISITING || doing == Doing.SIDING ? 1 : 0, 0.12F);
		this.leap.ease(isUp ? 1 : 0, 0.4F);
		this.side.ease(which, 0.4F);
	}

	@Override
	public void move(Motion motion, float partialTick) {
		motion.a = this.wind.at(partialTick);
		motion.b = this.swing.at(partialTick);
		motion.c = this.crouch.at(partialTick);
		motion.d = this.guard.at(partialTick);
		motion.e = this.calm.at(partialTick);
		motion.f = this.leap.at(partialTick);
		motion.g = this.side.at(partialTick);
		motion.on = this.entityData.get(SPLIT);
		// Leaning on the decks, with both hands free
		motion.seated = this.doing() == Doing.LEANING || this.doing() == Doing.HOSTING;
		motion.look = this.isFlashing() ? 1 : 0;
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		this.bar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		this.bar.removePlayer(player);
	}

	@Override
	protected void write(Notes notes) {
		Doing doing = this.doing();
		notes.put("Host", this.isHost);
		notes.put("Awake", !this.isSiding() && (this.isFighting() || doing == Doing.RISING));
		notes.put("Beaten", doing == Doing.HOSTING);
		notes.put("Yielding", doing == Doing.YIELDING ? this.since : -1);
		notes.put("Round", this.round);
		notes.put("Open", this.isOpen());
		notes.put("HomeX", this.home.getX());
		notes.put("HomeY", this.home.getY());
		notes.put("HomeZ", this.home.getZ());
		notes.put("HomeYaw", this.homeYaw);
		notes.put("Cables", this.cables);
		notes.put("Friend", this.friend);
		notes.put("Left", this.left);
		notes.put("Asked", this.hasAsked);
	}

	@Override
	protected void read(Notes notes) {
		this.home = new BlockPos(notes.get("HomeX", 0), notes.get("HomeY", 0), notes.get("HomeZ", 0));
		this.homeYaw = notes.get("HomeYaw", 0);
		this.cables = Math.max(CABLES, notes.get("Cables", CABLES));
		this.isHost = notes.get("Host", true);
		this.round = Math.max(1, Math.min(3, notes.get("Round", 1)));
		this.friend = notes.get("Friend", "");
		this.left = notes.get("Left", 0);
		this.hasAsked = notes.get("Asked", false);
		this.entityData.set(OPEN, notes.get("Open", false));
		boolean isAwake = notes.get("Awake", false);
		int yielding = notes.get("Yielding", -1);
		this.entityData.set(SPLIT, this.isSiding() || isAwake && this.round > 1 || yielding >= 0);
		this.begin(this.isSiding() ? Doing.SIDING : yielding >= 0 ? Doing.YIELDING : isAwake ? Doing.CIRCLING : !this.isHost ? Doing.VISITING : notes.get("Beaten", false) ? Doing.HOSTING : Doing.LEANING);
		this.since = Math.max(0, yielding);
		// If nobody is there any more by now, she does not wait long for them.
		this.alone = isAwake ? 140 : 0;
		this.bar.setVisible(isAwake);
		if (this.isSiding() && !this.level().isClientSide()) {
			OUT.add(this);
		}
	}

	@Override
	protected boolean hooksShields() {
		return true;
	}

	@Override
	public float maxUpStep() {
		return 1.1F;
	}

	@Override
	protected boolean isLight() {
		return true;
	}

	@Override
	protected boolean isRooted() {
		return true;
	}

	@Override
	protected boolean shrugsOff(String effect) {
		return effect.equals("poison") || effect.equals("slowness");
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return this.isFighting() || this.isSiding();
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Noises.HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Noises.HURT;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		this.playSound(Noises.HEEL, 0.5F, 0.9F + this.random.nextFloat() * 0.15F);
	}

	@Override
	public float getVoicePitch() {
		return 0.95F;
	}
}
