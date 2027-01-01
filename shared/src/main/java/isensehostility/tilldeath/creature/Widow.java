package isensehostility.tilldeath.creature;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.Song;
import isensehostility.tilldeath.platform.Beast;
import isensehostility.tilldeath.platform.Facts;
import isensehostility.tilldeath.platform.Game;
import isensehostility.tilldeath.platform.Notes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Countess, vampire, eleven times a widow. She mourns in front of her altar until somebody walks in. Whatever she does,
 * she shows it first. What the Organist plays decides how hard she is to beat, and a pipe that is struck while it sounds
 * takes the ground from under her feet.
 */
public class Widow extends Beast implements Enemy, Motion.Maker {
	private static final EntityDataAccessor<Integer> DOING = SynchedEntityData.defineId(Widow.class, EntityDataSerializers.INT);

	private static final int RISES_FOR = 56;
	private static final int SWEEPS_AT = 13;
	private static final int SWEEPS_FOR = 22;
	private static final int LUNGES_AT = 15;
	private static final int LUNGES_FOR = 27;
	private static final int ROSES_AT = 26;
	private static final int ROSES_FOR = 34;
	private static final int FLIES_FOR = 74;
	private static final int REELS_FOR = 80;
	/** How far into the church someone has to come before she notices. */
	private static final double NOTICES = 13;
	private static final double HALL = 40;
	/** No single blow does more than this to her, whatever it was struck with. */
	private static final float AT_MOST = 32;

	public enum Doing {
		MOURNING, RISING, STALKING, SWEEPING, LUNGING, CASTING, FLYING, REELING
	}

	private final ServerBossEvent bar = Game.bossBar(this, BossEvent.BossBarColor.RED);
	private BlockPos home = BlockPos.ZERO;
	private int homeYaw;
	private int since;
	private int rests;
	private int alone;
	private boolean isRoused;
	/** She has just been loaded, in the middle of a fight. */
	private boolean isBack;
	private Vec3 aim = Vec3.ZERO;
	private final List<Vec3> roses = new ArrayList<>();
	private final Set<LivingEntity> struck = new HashSet<>();

	// How far she is into each pose, for whoever draws her
	private float raise;
	private float raiseO;
	private float swing;
	private float swingO;
	private float crouch;
	private float crouchO;
	private float bats;
	private float batsO;
	private float grief = 1;
	private float griefO = 1;

	public Widow(EntityType<? extends Widow> type, Level level) {
		super(type, level);
		this.setExperience(250);
		this.bar.setVisible(false);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 260).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.ATTACK_DAMAGE, 10).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	protected void facts(Facts facts) {
		facts.define(DOING, 0);
	}

	public Doing doing() {
		return Doing.values()[Math.floorMod(this.entityData.get(DOING), Doing.values().length)];
	}

	private void begin(Doing what) {
		this.entityData.set(DOING, what.ordinal());
		this.since = 0;
		boolean flies = what == Doing.FLYING;
		this.setNoGravity(flies);
		this.noPhysics = flies;
	}

	public boolean isMourning() {
		return this.doing() == Doing.MOURNING;
	}

	/** Below half of her health she stops being polite. */
	public boolean isFurious() {
		return this.getHealth() < this.getMaxHealth() * 0.5F;
	}

	/** Where she stands when nothing is the matter. */
	public void moveIn(BlockPos pos, float yaw) {
		this.home = pos;
		this.homeYaw = Math.round(yaw);
	}

	private Vec3 altar() {
		return Vec3.atBottomCenterOf(this.home);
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

	private @Nullable Organist organist(ServerLevel level) {
		Organist nearest = null;
		for (Organist other : level.getEntitiesOfClass(Organist.class, new AABB(this.home).inflate(HALL))) {
			if (!other.isWed() && (nearest == null || this.distanceToSqr(other) < this.distanceToSqr(nearest))) {
				nearest = other;
			}
		}
		return nearest;
	}

	// ---- One tick at a time

	@Override
	protected void live(ServerLevel level) {
		this.since++;
		this.bar.setProgress(Math.min(1, this.getHealth() / this.getMaxHealth()));
		if (this.home.equals(BlockPos.ZERO)) {
			this.moveIn(this.blockPosition(), this.getYRot());
		}
		Doing doing = this.doing();
		if (doing == Doing.MOURNING) {
			this.mourn(level);
			return;
		}

		if (this.isBack) {
			this.isBack = false;
			// She may have been on the wing, inside of a wall.
			if (!level.noCollision(this, this.getBoundingBox())) {
				Vec3 altar = this.altar();
				this.teleportTo(altar.x, altar.y, altar.z);
			}
		}
		Player player = this.rival(level, HALL);
		if (player == null) {
			this.getNavigation().stop();
			if (++this.alone > 160) {
				this.retreat(level);
			}
			return;
		}
		this.alone = 0;
		Organist organist = this.organist(level);
		if (organist != null && organist.isBound() && !organist.isFighting() && doing != Doing.RISING) {
			organist.accompany();
		}
		Song song = organist == null ? Song.SILENCE : organist.song();
		if (song == Song.REQUIEM && this.since % 20 == 0 && doing != Doing.REELING) {
			this.mend(level, 1.5F);
		}
		switch (doing) {
			case RISING -> this.rise(level, player);
			case STALKING -> this.stalk(level, player, song);
			case SWEEPING -> this.sweep(level, player, song);
			case LUNGING -> this.lunge(level, player, song);
			case CASTING -> this.cast(level, player, song);
			case FLYING -> this.fly(level, player);
			case REELING -> {
				if (this.since % 8 == 0) {
					level.sendParticles(ParticleTypes.ENCHANTED_HIT, this.getX(), this.getY() + 2.3, this.getZ(), 5, 0.4, 0.1, 0.4, 0.05);
				}
				if (this.since > REELS_FOR) {
					this.rests = 10;
					this.begin(Doing.STALKING);
				}
			}
			default -> {
			}
		}
	}

	private void mourn(ServerLevel level) {
		this.setDeltaMovement(0, Math.min(0, this.getDeltaMovement().y), 0);
		this.setYRot(this.homeYaw);
		this.yBodyRot = this.homeYaw;
		this.yHeadRot = this.homeYaw;
		if (this.since % 10 == 0) {
			Player player = this.rival(level, NOTICES);
			if (player != null && Math.abs(player.getY() - this.getY()) < 6 && this.hasLineOfSight(player)) {
				this.rouse(level);
			}
		}
	}

	/** Somebody has walked in. */
	public void rouse(ServerLevel level) {
		if (!this.isMourning()) {
			return;
		}
		this.begin(Doing.RISING);
		this.alone = 0;
		this.isRoused = false;
		level.playSound(null, this.getX(), this.getY(), this.getZ(), Noises.WAKE, this.getSoundSource(), 4, 1);
		Organist organist = this.organist(level);
		if (organist != null) {
			organist.summon();
		}
		for (ServerPlayer guest : this.guests(level)) {
			Game.tell(guest, Component.translatable("entity.tilldeath.widow.rises." + this.random.nextInt(3)));
			Game.award(guest, "uninvited");
		}
	}

	private void rise(ServerLevel level, Player player) {
		if (this.since > 14) {
			this.turnTo(player, 7);
		}
		if (this.since % 6 == 0) {
			level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 0.3, this.getZ(), 5, 0.8, 0.1, 0.8, 0.03);
		}
		if (this.since > RISES_FOR) {
			this.bar.setVisible(true);
			this.playSound(Noises.LAUGH, 2, 0.75F);
			Organist organist = this.organist(level);
			if (organist != null) {
				organist.accompany();
			}
			this.rests = 12;
			this.begin(Doing.STALKING);
		}
	}

	/** Everybody has left, or can no longer object. */
	private void retreat(ServerLevel level) {
		level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1, this.getZ(), 30, 0.4, 0.9, 0.4, 0.02);
		this.setHealth(this.getMaxHealth());
		this.bar.setVisible(false);
		this.alone = 0;
		this.begin(Doing.MOURNING);
		Vec3 altar = this.altar();
		this.teleportTo(altar.x, altar.y, altar.z);
		Organist organist = this.organist(level);
		if (organist != null) {
			organist.rest();
		}
	}

	private void turnTo(Player player, float by) {
		this.getLookControl().setLookAt(player, 40, 40);
		this.setYRot(Mth.approachDegrees(this.getYRot(), (float) (Mth.atan2(player.getZ() - this.getZ(), player.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90, by));
		this.yBodyRot = this.getYRot();
	}

	private int rest(Song song, int ticks) {
		float times = (this.isFurious() ? 0.7F : 1) * (song == Song.TOCCATA ? 0.45F : 1);
		return Math.round(ticks * times);
	}

	private void stalk(ServerLevel level, Player player, Song song) {
		this.getLookControl().setLookAt(player, 40, 40);
		if (this.since % 5 == 0) {
			this.getNavigation().moveTo(player, song == Song.TOCCATA ? 1.5 : this.isFurious() ? 1.25 : 1.05);
		}
		if (!this.isRoused && this.isFurious()) {
			this.isRoused = true;
			this.takeWing(level);
			return;
		}
		if (--this.rests > 0) {
			return;
		}

		double far = this.distanceTo(player);
		int chance = this.random.nextInt(10);
		if (far < 3.6) {
			if (chance < (song == Song.NOCTURNE ? 4 : 1)) {
				this.takeWing(level);
			} else if (chance < 6 || !this.isFurious()) {
				this.playSound(Noises.WIND_UP, 1.4F, 0.6F);
				this.struck.clear();
				this.begin(Doing.SWEEPING);
			} else {
				this.sow();
			}
		} else if (far < 14 && chance < 5 && this.hasLineOfSight(player)) {
			this.getNavigation().stop();
			this.playSound(Noises.DASH, 1.6F, 0.7F);
			this.struck.clear();
			this.begin(Doing.LUNGING);
		} else if (chance < 8) {
			this.sow();
		} else {
			this.takeWing(level);
		}
	}

	private void sweep(ServerLevel level, Player player, Song song) {
		if (this.since < SWEEPS_AT) {
			this.turnTo(player, 14);
		} else if (this.since == SWEEPS_AT) {
			this.playSound(Noises.SWEEP, 1.8F, 0.6F);
			Vec3 ahead = Vec3.directionFromRotation(0, this.getYRot());
			for (int i = -4; i <= 4; i++) {
				Vec3 out = Vec3.directionFromRotation(0, this.getYRot() + i * 22).scale(2.7);
				level.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX() + out.x, this.getY() + 1.1, this.getZ() + out.z, 1, 0, 0, 0, 0);
			}
			for (LivingEntity near : this.near(level, 4)) {
				Vec3 to = near.position().subtract(this.position()).multiply(1, 0, 1);
				if (to.length() < 1 || to.normalize().dot(ahead) > -0.1) {
					this.cut(level, near, 10, song);
				}
			}
		} else if (this.since > SWEEPS_FOR) {
			this.rests = this.rest(song, 22);
			this.begin(Doing.STALKING);
		}
	}

	private void lunge(ServerLevel level, Player player, Song song) {
		if (this.since < LUNGES_AT) {
			this.turnTo(player, 16);
			this.aim = player.position().subtract(this.position()).multiply(1, 0, 1).normalize();
			// Shows where she is going to be.
			for (int i = 1; i < 9 && this.since % 3 == 0; i++) {
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX() + this.aim.x * i, this.getY() + 0.1, this.getZ() + this.aim.z * i, 1, 0.08, 0, 0.08, 0);
			}
			return;
		}
		if (this.since < LUNGES_FOR - 4) {
			this.setDeltaMovement(this.aim.x * 1.15, this.getDeltaMovement().y, this.aim.z * 1.15);
			Game.nudge(this);
			level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.9, this.getZ(), 6, 0.3, 0.6, 0.3, 0.01);
			for (LivingEntity near : this.near(level, 1.1)) {
				this.cut(level, near, 12, song);
			}
		} else {
			this.setDeltaMovement(this.getDeltaMovement().multiply(0.4, 1, 0.4));
		}
		if (this.since > LUNGES_FOR) {
			this.rests = this.rest(song, 30);
			this.begin(Doing.STALKING);
		}
	}

	private void sow() {
		this.getNavigation().stop();
		this.playSound(Noises.ROSES, 1.6F, 0.8F);
		this.roses.clear();
		this.begin(Doing.CASTING);
	}

	/** Thorns come up where people are standing, and where they are about to. */
	private void cast(ServerLevel level, Player player, Song song) {
		this.turnTo(player, 12);
		if (this.since == 5) {
			for (ServerPlayer guest : this.guests(level)) {
				if (isFair(guest)) {
					this.roses.add(guest.position());
					for (int i = 0; i < (this.isFurious() ? 4 : 2); i++) {
						double angle = this.random.nextDouble() * Math.PI * 2;
						this.roses.add(guest.position().add(Math.cos(angle) * 3.6, 0, Math.sin(angle) * 3.6));
					}
				}
			}
		}
		if (this.since > 5 && this.since < ROSES_AT && this.since % 3 == 0) {
			for (Vec3 rose : this.roses) {
				for (int i = 0; i < 9; i++) {
					double angle = i * Math.PI * 2 / 9 + this.since * 0.1;
					level.sendParticles(ParticleTypes.WITCH, rose.x + Math.cos(angle) * 1.6, rose.y + 0.1, rose.z + Math.sin(angle) * 1.6, 1, 0, 0, 0, 0);
				}
			}
		}
		if (this.since == ROSES_AT) {
			this.struck.clear();
			for (Vec3 rose : this.roses) {
				level.playSound(null, rose.x, rose.y, rose.z, Noises.THORNS, this.getSoundSource(), 1.2F, 0.7F);
				level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, rose.x, rose.y + 0.4, rose.z, 12, 0.7, 0.5, 0.7, 0.2);
				level.sendParticles(ParticleTypes.SMOKE, rose.x, rose.y + 0.5, rose.z, 14, 0.7, 0.6, 0.7, 0.02);
				for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(rose.x - 1.6, rose.y - 0.5, rose.z - 1.6, rose.x + 1.6, rose.y + 1.4, rose.z + 1.6), this::isPrey)) {
					if (this.struck.add(near) && Game.hurt(level, near, this.damageSources().indirectMagic(this, this), 8)) {
						Game.give(near, "wither", 60, 0);
					}
				}
			}
		}
		if (this.since > ROSES_FOR) {
			this.rests = this.rest(song, 26);
			this.begin(Doing.STALKING);
		}
	}

	private void takeWing(ServerLevel level) {
		this.getNavigation().stop();
		this.playSound(Noises.WINGS, 2, 0.6F);
		this.puff(level);
		this.struck.clear();
		this.begin(Doing.FLYING);
	}

	/** A cloud of bats. Nothing in it can be hit, but it can bite. */
	private void fly(ServerLevel level, Player player) {
		Vec3 to;
		if (this.since < FLIES_FOR - 24) {
			double angle = this.since * 0.16 + this.getId();
			to = player.position().add(Math.cos(angle) * 3.2, 1.4 + Math.sin(this.since * 0.23) * 1.3, Math.sin(angle) * 3.2);
		} else {
			// Back together, behind whoever was looking at her.
			if (this.since == FLIES_FOR - 24) {
				this.aim = this.behind(level, player);
			}
			to = this.aim;
		}
		Vec3 way = to.subtract(this.position());
		this.setDeltaMovement(this.getDeltaMovement().scale(0.7).add(way.scale(Math.min(1, 0.55 / Math.max(0.01, way.length())) * 0.3)));
		Game.nudge(this);
		if (this.since % 9 == 0) {
			this.playSound(Noises.SQUEAK, 0.8F, 0.7F + this.random.nextFloat() * 0.4F);
		}
		if (this.since % 12 == 0) {
			for (LivingEntity near : this.near(level, 0.9)) {
				if (Game.hurt(level, near, this.damageSources().mobAttack(this), 4)) {
					this.mend(level, 2);
				}
			}
		}
		if (this.since > FLIES_FOR) {
			this.setDeltaMovement(Vec3.ZERO);
			this.teleportTo(this.aim.x, this.aim.y, this.aim.z);
			this.puff(level);
			this.playSound(Noises.WINGS, 1.6F, 0.5F);
			this.struck.clear();
			this.begin(Doing.SWEEPING);
		}
	}

	private Vec3 behind(ServerLevel level, Player player) {
		for (int i = 0; i < 12; i++) {
			Vec3 spot = player.position().subtract(Vec3.directionFromRotation(0, player.getYRot() + (i % 2 == 0 ? 1 : -1) * i * 14).scale(2.6));
			spot = new Vec3(spot.x, player.getY(), spot.z);
			AABB room = this.getDimensions(this.getPose()).makeBoundingBox(spot);
			if (level.noCollision(this, room) && !level.noCollision(this, room.move(0, -1.2, 0))) {
				return spot;
			}
		}
		return this.altar();
	}

	private void puff(ServerLevel level) {
		level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1, this.getZ(), 26, 0.35, 0.8, 0.35, 0.03);
		level.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 1, this.getZ(), 20, 0.4, 0.8, 0.4, 0.05);
	}

	private boolean isPrey(LivingEntity other) {
		return other != this && other.isAlive() && !(other instanceof Organist) && !(other instanceof Player player && !isFair(player));
	}

	private List<LivingEntity> near(ServerLevel level, double reach) {
		return level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(reach, 0.6, reach), this::isPrey);
	}

	private void cut(ServerLevel level, LivingEntity target, float damage, Song song) {
		if (!this.struck.add(target) || !Game.hurt(level, target, this.damageSources().mobAttack(this), damage)) {
			return;
		}
		Vec3 to = target.position().subtract(this.position()).normalize();
		target.push(to.x * 0.5, 0.25, to.z * 0.5);
		Game.nudge(target);
		// What she takes, she keeps.
		this.mend(level, song == Song.REQUIEM ? 14 : 6);
		this.playSound(Noises.DRINK, 0.8F, 0.6F);
	}

	private void mend(ServerLevel level, float much) {
		if (this.getHealth() < this.getMaxHealth()) {
			this.heal(much);
			level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.6, this.getZ(), 1 + (int) (much / 5), 0.4, 0.5, 0.4, 0);
		}
	}

	/** Somebody has choked the organ in the middle of a bar. She was dancing to that. */
	public void reel(ServerLevel level) {
		Doing doing = this.doing();
		if (doing == Doing.MOURNING || doing == Doing.RISING) {
			return;
		}
		if (doing == Doing.FLYING) {
			this.puff(level);
			// She may be in the middle of a wall.
			if (!level.noCollision(this, this.getBoundingBox())) {
				Vec3 altar = this.altar();
				this.teleportTo(altar.x, altar.y, altar.z);
			}
		}
		this.setDeltaMovement(Vec3.ZERO);
		this.getNavigation().stop();
		this.playSound(Noises.STAGGER, 2, 1.5F);
		this.begin(Doing.REELING);
	}

	// ---- What is done to her

	@Override
	protected boolean struck(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
			// The End has many edges, and she is not that easy to get rid of.
			Vec3 altar = this.altar();
			this.teleportTo(altar.x, altar.y, altar.z);
			this.setDeltaMovement(Vec3.ZERO);
			this.fallDistance = 0;
			return false;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return this.suffer(level, source, damage);
		}
		Doing doing = this.doing();
		if (doing == Doing.MOURNING) {
			if (source.getEntity() instanceof Player player && isFair(player)) {
				this.rouse(level);
			}
			return false;
		}
		if (doing == Doing.RISING || doing == Doing.FLYING || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)) {
			return false;
		}
		if (source.is(DamageTypeTags.IS_PROJECTILE)) {
			damage *= 0.7F;
		}
		if (doing == Doing.REELING) {
			damage *= 1.6F;
			level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.2, this.getZ(), 12, 0.3, 0.5, 0.3, 0.3);
		}
		return this.suffer(level, source, Math.min(damage, AT_MOST));
	}

	@Override
	public void die(DamageSource source) {
		boolean wasDead = this.dead;
		super.die(source);
		if (wasDead || !this.dead || !(this.level() instanceof ServerLevel level)) {
			return;
		}
		this.bar.setVisible(false);
		this.playSound(Noises.GONE, 1.5F, 1.4F);
		this.puff(level);
		for (ServerPlayer guest : this.guests(level)) {
			Game.award(guest, "widow");
		}
		Organist organist = this.organist(level);
		if (organist != null) {
			organist.release(level);
		}
	}

	// ---- What she looks like

	@Override
	public void aiStep() {
		super.aiStep();
		if (!this.level().isClientSide()) {
			return;
		}
		Doing doing = this.doing();
		this.raiseO = this.raise;
		this.swingO = this.swing;
		this.crouchO = this.crouch;
		this.batsO = this.bats;
		this.griefO = this.grief;
		this.since = doing == Doing.SWEEPING ? this.since + 1 : 0;
		boolean isSwinging = doing == Doing.SWEEPING && this.since >= SWEEPS_AT - 2;
		this.raise += ((doing == Doing.SWEEPING && !isSwinging || doing == Doing.CASTING ? 1 : 0) - this.raise) * 0.28F;
		this.swing += ((isSwinging || doing == Doing.LUNGING ? 1 : 0) - this.swing) * (isSwinging ? 0.55F : 0.25F);
		this.crouch += ((doing == Doing.LUNGING ? 0.6F : doing == Doing.REELING ? 1 : 0) - this.crouch) * 0.25F;
		// She takes her time to look up.
		this.grief = Mth.approach(this.grief, doing == Doing.MOURNING ? 1 : 0, 0.05F);
		this.bats = Mth.approach(this.bats, doing == Doing.FLYING ? 1 : 0, 0.17F);
		if (this.bats > 0.3F && this.tickCount % 2 == 0) {
			this.level().addParticle(ParticleTypes.SMOKE, this.getRandomX(0.9), this.getRandomY(), this.getRandomZ(0.9), 0, 0, 0);
		}
	}

	@Override
	public void move(Motion motion, float partialTick) {
		motion.a = Mth.lerp(partialTick, this.raiseO, this.raise);
		motion.b = Mth.lerp(partialTick, this.swingO, this.swing);
		motion.c = Mth.lerp(partialTick, this.crouchO, this.crouch);
		motion.d = Mth.lerp(partialTick, this.batsO, this.bats);
		motion.e = Mth.lerp(partialTick, this.griefO, this.grief);
		motion.on = this.isMourning();
		motion.look = 0;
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
		notes.put("Awake", !this.isMourning());
		notes.put("Roused", this.isRoused);
		notes.put("HomeX", this.home.getX());
		notes.put("HomeY", this.home.getY());
		notes.put("HomeZ", this.home.getZ());
		notes.put("HomeYaw", this.homeYaw);
	}

	@Override
	protected void read(Notes notes) {
		this.home = new BlockPos(notes.get("HomeX", 0), notes.get("HomeY", 0), notes.get("HomeZ", 0));
		this.homeYaw = notes.get("HomeYaw", 0);
		this.isRoused = notes.get("Roused", false);
		boolean awake = notes.get("Awake", false);
		this.begin(awake ? Doing.STALKING : Doing.MOURNING);
		// If nobody is there any more by now, she does not wait long for them.
		this.alone = awake ? 140 : 0;
		this.isBack = awake;
		this.bar.setVisible(awake);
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
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return !this.isMourning() && this.doing() != Doing.FLYING;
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
		this.playSound(Noises.STEP, 0.4F, 0.8F);
	}

	@Override
	public float getVoicePitch() {
		return 0.7F;
	}

	/** For the altar: calls her back. */
	public static void recall(ServerLevel level, BlockPos pos, float yaw) {
		Widow widow = Game.settle(level, Content.WIDOW, pos, yaw, one -> one.moveIn(pos, yaw));
		if (widow != null) {
			widow.rouse(level);
		}
	}
}
