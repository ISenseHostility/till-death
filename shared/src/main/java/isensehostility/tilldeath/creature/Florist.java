package isensehostility.tilldeath.creature;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.Song;
import isensehostility.tilldeath.block.CreepingRose;
import isensehostility.tilldeath.block.PrizeRose;
import isensehostility.tilldeath.platform.Facts;
import isensehostility.tilldeath.platform.Game;
import isensehostility.tilldeath.platform.Notes;
import isensehostility.tilldeath.platform.Trader;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Supplied the flowers for eleven funerals, and was not impressed by any of them. Neither is she by armour: nothing she
 * does is stopped by it. Her prize roses take a part of every blow for her, but when she lunges she never looks where she
 * is going. Once she has been beaten she respects whoever did it, and opens a shop wherever they put up her stall.
 */
public class Florist extends Trader implements Motion.Maker, Musician {
	private static final EntityDataAccessor<Integer> DOING = SynchedEntityData.defineId(Florist.class, EntityDataSerializers.INT);
	/** Whether her music box is wound up. Only asked once she keeps a shop. */
	private static final EntityDataAccessor<Boolean> WOUND = SynchedEntityData.defineId(Florist.class, EntityDataSerializers.BOOLEAN);

	private static final int RISES_FOR = 50;
	private static final int SNIPS_AT = 12;
	private static final int SNIPS_AGAIN_AT = 23;
	private static final int SNIPS_FOR = 32;
	/** From here on she does not look any more. */
	private static final int AIMS_FOR = 14;
	private static final int LUNGES_AT = 20;
	private static final int LUNGES_FOR = 34;
	private static final int PLANTS_AT = 12;
	private static final int PLANTS_FOR = 62;
	private static final int TWIRLS_AT = 16;
	private static final int TWIRLS_FOR = 54;
	private static final int REELS_FOR = 90;
	private static final int YIELDS_FOR = 130;
	private static final double NOTICES = 11;
	private static final double HALL = 32;
	private static final int BEDS = 24;
	/** No single blow does more than this to her, whatever it was struck with. */
	private static final float AT_MOST = 30;
	/** How much of a blow each of her favourites takes for her. */
	private static final float SHARE = 0.125F;
	/** What it costs her to cut one of them herself. */
	private static final float GRIEF = 20;
	private static final int NEIGHBOURHOOD = 24;
	/** From further away than this she comes to the counter. */
	private static final double ARM = 5;

	public enum Doing {
		TENDING, RISING, STALKING, SNIPPING, LUNGING, PLANTING, TWIRLING, REELING, YIELDING, KEEPING
	}

	private final ServerBossEvent bar = Game.bossBar(this, BossEvent.BossBarColor.GREEN);
	private BlockPos home = BlockPos.ZERO;
	private int homeYaw;
	private int since;
	private int rests;
	private int alone;
	private boolean isFedUp;
	/** Her last hit point is gone. She has not noticed yet. */
	private boolean isBeaten;
	/** Something that nobody argues with is happening to her. */
	private boolean isDoomed;
	private boolean hasCut;
	private Vec3 aim = Vec3.ZERO;
	private List<BlockPos> favourites = List.of();
	private final Set<LivingEntity> struck = new HashSet<>();
	/** Where everybody was a moment ago. Whoever is still there has something grow on them. */
	private final Map<UUID, Vec3> standing = new HashMap<>();

	// Her shop
	/** Where her stall is, if somebody has put it up for her. */
	private BlockPos stall = BlockPos.ZERO;
	private long day = -1;
	private int spoke = -1;

	// How far she is into each pose, for whoever draws her
	private final Blend raise = new Blend();
	private final Blend thrust = new Blend();
	private final Blend crouch = new Blend();
	private final Blend open = new Blend();
	private final Blend calm = new Blend();
	private final Blend spin = new Blend();

	/** Something between 0 and 1 that takes its time. */
	private static final class Blend {
		private float now;
		private float before;

		private void ease(float to, float by) {
			this.before = this.now;
			this.now += (to - this.now) * by;
		}

		private void go(float to, float by) {
			this.before = this.now;
			this.now = Mth.approach(this.now, to, by);
		}

		private float at(float partialTick) {
			return Mth.lerp(partialTick, this.before, this.now);
		}
	}

	public Florist(EntityType<? extends Florist> type, Level level) {
		super(type, level);
		this.bar.setVisible(false);
		this.calm.now = 1;
		this.calm.before = 1;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 220).add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.ARMOR, 4).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	protected void facts(Facts facts) {
		facts.define(DOING, 0);
		facts.define(WOUND, false);
	}

	public Doing doing() {
		return Doing.values()[Math.floorMod(this.entityData.get(DOING), Doing.values().length)];
	}

	private void begin(Doing what) {
		this.entityData.set(DOING, what.ordinal());
		this.since = 0;
	}

	public boolean isTending() {
		return this.doing() == Doing.TENDING;
	}

	/** Whether she has been beaten, and has made her peace with it. */
	public boolean isKeeping() {
		return this.doing() == Doing.KEEPING;
	}

	public boolean isHired() {
		return !this.stall.equals(BlockPos.ZERO);
	}

	private boolean isFighting() {
		return switch (this.doing()) {
			case STALKING, SNIPPING, LUNGING, PLANTING, TWIRLING, REELING -> true;
			default -> false;
		};
	}

	/** Below half of her health she has had enough. */
	public boolean isFurious() {
		return this.getHealth() < this.getMaxHealth() * 0.5F;
	}

	@Override
	public Song song() {
		return switch (this.doing()) {
			case TENDING -> Song.POTPOURRI;
			case RISING, YIELDING -> Song.SILENCE;
			case KEEPING -> this.entityData.get(WOUND) ? Song.POTPOURRI : Song.SILENCE;
			default -> Song.DEADHEADING;
		};
	}

	/** Where she stands when nothing is the matter. */
	public void moveIn(BlockPos pos, float yaw) {
		this.home = pos;
		this.homeYaw = Math.round(yaw);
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
		return Component.translatable("entity.tilldeath.florist." + what, with);
	}

	// ---- Her favourites

	private void admire(ServerLevel level) {
		this.favourites = PrizeRose.around(level, this.home, BEDS);
	}

	/** Those that still stand between her and harm. */
	public int standing(Level level) {
		int count = 0;
		for (BlockPos pos : this.favourites) {
			if (level.isLoaded(pos) && PrizeRose.isIntact(level.getBlockState(pos))) {
				count++;
			}
		}
		return count;
	}

	/** Somebody has laid hands on one of her roses. Returns whether there is anybody here who minds. */
	public static boolean minds(ServerLevel level, BlockPos rose, ServerPlayer player) {
		boolean minds = false;
		for (Florist florist : level.getEntitiesOfClass(Florist.class, new AABB(rose).inflate(BEDS + 8))) {
			if (florist.isKeeping() || florist.doing() == Doing.YIELDING || !isFair(player)) {
				continue;
			}
			minds = true;
			if (florist.isTending()) {
				florist.rouse(level);
			} else {
				Game.tell(player, line("hands_off", PrizeRose.name(rose)));
			}
		}
		return minds;
	}

	// ---- One tick at a time

	@Override
	protected void live(ServerLevel level) {
		this.since++;
		if (this.home.equals(BlockPos.ZERO)) {
			this.moveIn(this.blockPosition(), this.getYRot());
		}
		switch (this.doing()) {
			case TENDING -> this.tend(level);
			case YIELDING -> this.surrender(level);
			case KEEPING -> this.keep(level);
			default -> this.fight(level);
		}
	}

	private void tend(ServerLevel level) {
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
		if (!this.isTending()) {
			return;
		}
		this.begin(Doing.RISING);
		this.alone = 0;
		this.isFedUp = false;
		this.hasCut = false;
		this.standing.clear();
		this.admire(level);
		this.favourites.forEach(rose -> PrizeRose.regrow(level, rose));
		this.playSound(Noises.SNIP, 2, 0.6F);
		for (ServerPlayer guest : this.guests(level)) {
			Game.tell(guest, line("rises." + this.verdict(guest)));
			Game.award(guest, "trespassing");
		}
	}

	private static int wears(Player player, String metal) {
		int pieces = 0;
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			String name = BuiltInRegistries.ITEM.getKey(player.getItemBySlot(slot).getItem()).getPath();
			if (name.startsWith(metal) || metal.isEmpty() && !player.getItemBySlot(slot).isEmpty()) {
				pieces++;
			}
		}
		return pieces;
	}

	/** What she makes of somebody, at first sight. */
	private String verdict(Player player) {
		if (wears(player, "netherite_") > 0) {
			return "netherite." + this.random.nextInt(3);
		}
		return wears(player, "") == 0 ? "bare" : "plain." + this.random.nextInt(3);
	}

	/** Everybody has left, or can no longer object. */
	private void retreat(ServerLevel level) {
		this.puff(level);
		this.setHealth(this.getMaxHealth());
		this.bar.setVisible(false);
		this.alone = 0;
		this.begin(Doing.TENDING);
		this.goHome();
		CreepingRose.wilt(level, this.home, BEDS);
		this.admire(level);
		this.favourites.forEach(rose -> PrizeRose.regrow(level, rose));
	}

	private void fight(ServerLevel level) {
		this.bar.setProgress(Math.min(1, this.getHealth() / this.getMaxHealth()));
		if (this.isBeaten) {
			this.isBeaten = false;
			this.giveIn(level);
			return;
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
		if (this.favourites.isEmpty() && this.tickCount % 40 == 0) {
			// After the world was closed in the middle of a fight
			this.admire(level);
		}
		if (this.doing() != Doing.RISING && this.tickCount % 34 == 0) {
			this.creep(level);
		}
		switch (this.doing()) {
			case RISING -> this.rise(level, player);
			case STALKING -> this.stalk(level, player);
			case SNIPPING -> this.snip(level, player);
			case LUNGING -> this.lunge(level, player);
			case PLANTING -> this.plant(level, player);
			case TWIRLING -> this.twirl(level);
			case REELING -> {
				if (this.since % 8 == 0) {
					level.sendParticles(ParticleTypes.FALLING_WATER, this.getX(), this.getY() + 1.8, this.getZ(), 6, 0.2, 0.1, 0.2, 0);
				}
				if (this.since > REELS_FOR) {
					this.rests = 8;
					this.begin(Doing.STALKING);
				}
			}
			default -> {
			}
		}
	}

	private void rise(ServerLevel level, Player player) {
		if (this.since > 10) {
			this.turnTo(player, 8);
		}
		if (this.since % 5 == 0) {
			// Anybody who pays attention now knows what she is fond of.
			for (BlockPos rose : this.favourites) {
				this.thread(level, rose);
			}
		}
		if (this.since == RISES_FOR - 14 || this.since == RISES_FOR - 6) {
			this.playSound(Noises.SNIP, 2, 1);
		}
		if (this.since > RISES_FOR) {
			this.bar.setVisible(true);
			this.rests = 12;
			this.begin(Doing.STALKING);
		}
	}

	/** Shows that one of her roses has to do with her. */
	private void thread(ServerLevel level, BlockPos rose) {
		Vec3 from = new Vec3(rose.getX() + 0.5, rose.getY() + 1.4, rose.getZ() + 0.5);
		Vec3 to = this.position().add(0, 1.3, 0).subtract(from);
		for (int i = 0; i < 12; i++) {
			Vec3 at = from.add(to.scale(i / 12.0));
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		}
	}

	private void turnTo(Player player, float by) {
		this.getLookControl().setLookAt(player, 40, 40);
		this.setYRot(Mth.approachDegrees(this.getYRot(), (float) (Mth.atan2(player.getZ() - this.getZ(), player.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90, by));
		this.yBodyRot = this.getYRot();
	}

	private int rest(int ticks) {
		return Math.round(ticks * (this.isFurious() ? 0.65F : 1));
	}

	/** Nobody stands still on her soil for long. */
	private void creep(ServerLevel level) {
		for (ServerPlayer guest : this.guests(level)) {
			Vec3 before = this.standing.put(guest.getUUID(), guest.position());
			if (isFair(guest) && before != null && before.distanceToSqr(guest.position()) < 1.5 * 1.5) {
				CreepingRose.sow(level, guest.position(), false);
			}
		}
	}

	private void stalk(ServerLevel level, Player player) {
		this.getLookControl().setLookAt(player, 40, 40);
		if (this.since % 5 == 0) {
			this.getNavigation().moveTo(player, this.isFurious() ? 1.3 : 1.1);
		}
		if (!this.isFedUp && this.isFurious()) {
			this.isFedUp = true;
			this.announce(level, line("furious"));
			this.start(Doing.TWIRLING);
			return;
		}
		if (--this.rests > 0) {
			return;
		}

		double far = this.distanceTo(player);
		int chance = this.random.nextInt(10);
		if (far < 3.8) {
			this.start(chance < 7 || !this.isFurious() ? Doing.SNIPPING : Doing.TWIRLING);
		} else if (far < 15 && chance < 6 && this.hasLineOfSight(player)) {
			if (!this.hasCut) {
				this.announce(level, line("hint"));
			}
			this.start(Doing.LUNGING);
		} else {
			this.start(chance < 9 || !this.isFurious() ? Doing.PLANTING : Doing.TWIRLING);
		}
	}

	private void start(Doing what) {
		this.getNavigation().stop();
		this.struck.clear();
		this.playSound(what == Doing.SNIPPING || what == Doing.LUNGING ? Noises.UNSHEATHE : Noises.ROSES, 1.5F, what == Doing.LUNGING ? 0.7F : 1);
		this.begin(what);
	}

	/** Once, and once more for whoever thought that was it. */
	private void snip(ServerLevel level, Player player) {
		if (this.since < SNIPS_AT || this.since > SNIPS_AT + 2 && this.since < SNIPS_AGAIN_AT - 2) {
			this.turnTo(player, 13);
		}
		if (this.since == SNIPS_AT || this.since == SNIPS_AGAIN_AT) {
			this.struck.clear();
			this.playSound(Noises.SNIP, 1.8F, this.since == SNIPS_AT ? 0.9F : 0.75F);
			Vec3 ahead = Vec3.directionFromRotation(0, this.getYRot());
			this.setDeltaMovement(ahead.x * 0.45, this.getDeltaMovement().y, ahead.z * 0.45);
			Game.nudge(this);
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX() + ahead.x * 2, this.getY() + 1.1, this.getZ() + ahead.z * 2, 1, 0, 0, 0, 0);
			for (LivingEntity near : this.near(level, 3)) {
				Vec3 to = near.position().subtract(this.position()).multiply(1, 0, 1);
				if (to.length() < 1 || to.normalize().dot(ahead) > 0.3) {
					this.cut(level, near, 7);
				}
			}
		} else if (this.since > SNIPS_FOR) {
			this.rests = this.rest(24);
			this.begin(Doing.STALKING);
		}
	}

	private void lunge(ServerLevel level, Player player) {
		if (this.since < LUNGES_AT) {
			if (this.since < AIMS_FOR) {
				this.turnTo(player, 18);
				this.aim = player.position().subtract(this.position()).multiply(1, 0, 1).normalize();
			}
			if (this.since % 2 == 0) {
				for (int i = 1; i < 14; i++) {
					level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX() + this.aim.x * i, this.getY() + 0.15, this.getZ() + this.aim.z * i, 1, 0.06, 0, 0.06, 0);
				}
			}
			return;
		}
		if (this.since == LUNGES_AT) {
			this.playSound(Noises.DASH, 1.6F, 0.9F);
		}
		if (this.since < LUNGES_FOR - 4) {
			this.setDeltaMovement(this.aim.x * 1.25, this.getDeltaMovement().y, this.aim.z * 1.25);
			Game.nudge(this);
			level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.9, this.getZ(), 6, 0.3, 0.6, 0.3, 0.01);
			for (LivingEntity near : this.near(level, 1.2)) {
				this.cut(level, near, 9);
			}
			if (this.isFurious() && this.since % 3 == 0) {
				CreepingRose.sow(level, this.position(), false);
			}
			for (BlockPos rose : this.favourites) {
				double x = rose.getX() + 0.5 - this.getX();
				double z = rose.getZ() + 0.5 - this.getZ();
				// What is behind her by now she has missed.
				if (x * x + z * z < 2.1 * 2.1 && x * this.aim.x + z * this.aim.z > -0.5 && Math.abs(rose.getY() - this.getY()) < 2.5 && PrizeRose.isIntact(level.getBlockState(rose))) {
					this.cutFavourite(level, rose);
					return;
				}
			}
		} else {
			this.setDeltaMovement(this.getDeltaMovement().multiply(0.4, 1, 0.4));
		}
		if (this.since == LUNGES_FOR - 4) {
			this.playSound(Noises.SNIP, 1.8F, 0.8F);
		}
		if (this.since > LUNGES_FOR) {
			this.rests = this.rest(32);
			this.begin(Doing.STALKING);
		}
	}

	/** Eleven years of care, and then this. */
	private void cutFavourite(ServerLevel level, BlockPos rose) {
		PrizeRose.cut(level, rose);
		this.hasCut = true;
		this.setDeltaMovement(Vec3.ZERO);
		this.playSound(Noises.STAGGER, 2, 1.5F);
		this.announce(level, line("cut." + this.random.nextInt(4), PrizeRose.name(rose)));
		CreepingRose.wilt(level, this.home, BEDS);
		for (ServerPlayer guest : this.guests(level)) {
			Game.award(guest, "pruned");
		}
		this.begin(Doing.REELING);
		this.setHealth(this.getHealth() - GRIEF);
	}

	/** One after another, wherever people are at that moment. */
	private void plant(ServerLevel level, Player player) {
		this.turnTo(player, 10);
		if (this.since >= PLANTS_AT && (this.since - PLANTS_AT) % (this.isFurious() ? 7 : 9) == 0 && this.since < PLANTS_FOR - 10) {
			for (ServerPlayer guest : this.guests(level)) {
				if (isFair(guest)) {
					CreepingRose.sow(level, guest.position(), false);
					for (int i = 0; i < (this.isFurious() ? 2 : 1); i++) {
						double angle = this.random.nextDouble() * Math.PI * 2;
						CreepingRose.sow(level, guest.position().add(Math.cos(angle) * 1.7, 0, Math.sin(angle) * 1.7), false);
					}
				}
			}
			this.playSound(Noises.PLANT, 1, 0.7F + this.random.nextFloat() * 0.3F);
		}
		if (this.since > PLANTS_FOR) {
			this.rests = this.rest(20);
			this.begin(Doing.STALKING);
		}
	}

	/** Ring after ring of them, outwards, each with a gap in it. */
	private void twirl(ServerLevel level) {
		int ring = (this.since - TWIRLS_AT) / 9;
		if (this.since >= TWIRLS_AT && (this.since - TWIRLS_AT) % 9 == 0 && ring < 4) {
			if (ring == 0) {
				this.aim = new Vec3(this.random.nextDouble() * Math.PI * 2, 0, 0);
			}
			double wide = 2.4 + ring * 2.2;
			int count = (int) (wide * 5.5);
			for (int i = 0; i < count; i++) {
				double angle = i * Math.PI * 2 / count;
				if (Math.abs(Mth.wrapDegrees((float) Math.toDegrees(angle - this.aim.x - ring * 0.9))) > 28) {
					CreepingRose.sow(level, this.position().add(Math.cos(angle) * wide, 0, Math.sin(angle) * wide), false);
				}
			}
			this.playSound(Noises.PLANT, 1.5F, 0.6F + ring * 0.12F);
		}
		if (this.since > TWIRLS_AT - 4 && this.since < TWIRLS_FOR - 8 && this.since % 4 == 0) {
			this.struck.clear();
			for (LivingEntity near : this.near(level, 1.2)) {
				this.cut(level, near, 4);
			}
		}
		if (this.since > TWIRLS_FOR) {
			this.rests = this.rest(26);
			this.begin(Doing.STALKING);
		}
	}

	private void puff(ServerLevel level) {
		level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1, this.getZ(), 22, 0.35, 0.8, 0.35, 0.02);
		level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 1, this.getZ(), 18, 0.4, 0.8, 0.4, 0.05);
	}

	private boolean isPrey(LivingEntity other) {
		return other != this && other.isAlive() && !(other instanceof Organist) && !(other instanceof Florist) && !(other instanceof Player player && !isFair(player));
	}

	private List<LivingEntity> near(ServerLevel level, double reach) {
		return level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(reach, 0.6, reach), this::isPrey);
	}

	/** Through netherite as through anything else. */
	private void cut(ServerLevel level, LivingEntity target, float damage) {
		if (!this.struck.add(target) || !Game.hurt(level, target, this.damageSources().indirectMagic(this, this), damage)) {
			return;
		}
		Vec3 to = target.position().subtract(this.position()).normalize();
		target.push(to.x * 0.4, 0.2, to.z * 0.4);
		Game.nudge(target);
	}

	// ---- What is done to her

	@Override
	protected boolean struck(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
			this.goHome();
			return false;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			this.isDoomed = true;
			return this.suffer(level, source, damage);
		}
		Doing doing = this.doing();
		if (doing == Doing.TENDING) {
			if (source.getEntity() instanceof Player player && isFair(player)) {
				this.rouse(level);
			}
			return false;
		}
		if (doing == Doing.KEEPING) {
			if (source.getEntity() instanceof ServerPlayer player) {
				this.say(player, "hit", 2);
			}
			return false;
		}
		if (!this.isFighting() || this.isBeaten || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.WITHER) || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.IN_WALL)) {
			return false;
		}
		if (source.is(DamageTypeTags.IS_PROJECTILE)) {
			damage *= 0.7F;
		}
		if (doing == Doing.REELING) {
			damage *= 1.6F;
			level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.2, this.getZ(), 12, 0.3, 0.5, 0.3, 0.3);
		}
		int standing = this.standing(level);
		boolean isHurt = this.suffer(level, source, Math.min(damage * (1 - Math.min(4, standing) * SHARE), AT_MOST));
		if (isHurt && standing > 0) {
			for (BlockPos rose : this.favourites) {
				if (PrizeRose.isIntact(level.getBlockState(rose))) {
					this.thread(level, rose);
				}
			}
		}
		return isHurt;
	}

	/** She does not die of it. She has a business to run. */
	@Override
	public void setHealth(float health) {
		if (health <= 0 && !this.isDoomed && this.level() instanceof ServerLevel && this.isFighting()) {
			this.isBeaten = true;
			health = 1;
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
		this.playSound(Noises.STAGGER, 2, 1.3F);
		CreepingRose.wilt(level, this.home, BEDS);
		for (ItemStack stack : Game.roll(level, "gameplay/florist_yields", this.position())) {
			Block.popResource(level, this.blockPosition(), stack);
		}
		ExperienceOrb.award(level, this.position(), 200);
		for (ServerPlayer guest : this.guests(level)) {
			Game.award(guest, "florist");
		}
		this.announce(level, line("beaten.0"));
	}

	private void surrender(ServerLevel level) {
		this.setDeltaMovement(0, Math.min(0, this.getDeltaMovement().y), 0);
		Player player = level.getNearestPlayer(this, HALL);
		if (player != null && this.since > 30) {
			this.turnTo(player, 6);
		}
		if (this.since == 60) {
			this.announce(level, line("beaten.1"));
		}
		if (this.since >= YIELDS_FOR) {
			List<ServerPlayer> winners = this.guests(level).stream().filter(guest -> guest.isAlive() && !guest.isSpectator()).toList();
			if (winners.isEmpty()) {
				// She does not do this twice, so she waits until somebody is there to take it.
				this.since = YIELDS_FOR - 1;
				return;
			}
			winners.forEach(guest -> Game.hand(guest, new ItemStack(Content.FLOWER_STALL)));
			this.playSound(Noises.GIFT, 0.8F, 1);
			this.announce(level, line("beaten.2"));
			this.setHealth(this.getMaxHealth());
			this.favourites.forEach(rose -> PrizeRose.regrow(level, rose));
			this.alone = 0;
			this.begin(Doing.KEEPING);
		}
	}

	// ---- Her shop

	/** What somebody had sold before she had to pack up, and on which day. */
	private record Sold(long day, String sales) {
	}

	/** Otherwise moving the stall would fill the shelf again. Not worth saving: nobody restarts a server for a crown. */
	private static final Map<MinecraftServer, Deque<Sold>> SOLD = new WeakHashMap<>();

	/** Somebody has put up a stall, or knocks on it. Whoever is free comes, and if nobody is, she does all the same. */
	public static @Nullable Florist hire(ServerLevel level, BlockPos stall, Direction facing, @Nullable ServerPlayer by) {
		Florist florist = null;
		for (Florist other : level.getEntitiesOfClass(Florist.class, new AABB(stall).inflate(NEIGHBOURHOOD))) {
			if (other.isKeeping() && other.stall.equals(stall)) {
				florist = other;
				break;
			}
			if (other.isKeeping() && !other.isBusy(level) && (florist == null || other.distanceToSqr(Vec3.atCenterOf(stall)) < florist.distanceToSqr(Vec3.atCenterOf(stall)))) {
				florist = other;
			}
		}
		if (florist == null || !florist.stall.equals(stall)) {
			BlockPos spot = behind(level, stall, facing);
			if (florist == null) {
				florist = Game.settle(level, Content.FLORIST, spot, facing.toYRot(), one -> one.keepAt(spot, facing, stall));
				if (florist != null) {
					florist.unpack(level);
				}
			} else {
				florist.puff(level);
				florist.keepAt(spot, facing, stall);
				florist.goHome();
			}
			if (florist != null) {
				florist.puff(level);
				florist.playSound(Noises.PLANT, 1, 0.8F);
			}
		}
		if (florist != null && by != null) {
			Game.award(by, "open_for_business");
			Game.tell(by, line("opens"));
		}
		return florist;
	}

	/** Whether she has a stall already, and it is still there. */
	private boolean isBusy(ServerLevel level) {
		return this.isHired() && (!level.isLoaded(this.stall) || level.getBlockState(this.stall).is(Content.FLOWER_STALL));
	}

	private void pack(ServerLevel level) {
		String sales = this.sales();
		if (this.day == today(level) && sales.chars().anyMatch(sold -> sold >= '1' && sold <= '9')) {
			SOLD.computeIfAbsent(level.getServer(), server -> new ArrayDeque<>()).push(new Sold(this.day, sales));
		}
	}

	private void unpack(ServerLevel level) {
		Deque<Sold> packed = SOLD.getOrDefault(level.getServer(), new ArrayDeque<>());
		packed.removeIf(sold -> sold.day() != today(level));
		if (!packed.isEmpty()) {
			this.stock(level);
			this.takeBack(packed.pop().sales());
		}
	}

	private static BlockPos behind(ServerLevel level, BlockPos stall, Direction facing) {
		for (Direction side : new Direction[] {facing.getOpposite(), facing.getClockWise(), facing.getCounterClockWise(), facing}) {
			for (int up = 0; up >= -1; up--) {
				BlockPos spot = stall.relative(side).above(up);
				if (isFree(level, spot) && isFree(level, spot.above()) && level.getBlockState(spot.below()).isFaceSturdy(level, spot.below(), Direction.UP)) {
					return spot;
				}
			}
		}
		return stall.above();
	}

	private static boolean isFree(Level level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
	}

	private void keepAt(BlockPos spot, Direction facing, BlockPos stall) {
		this.moveIn(spot, facing.toYRot());
		this.stall = stall;
		this.begin(Doing.KEEPING);
	}

	private void keep(ServerLevel level) {
		boolean isHere = level.isLoaded(this.stall);
		if (this.since % 20 == 0) {
			if (this.isHired()) {
				if (isHere && !level.getBlockState(this.stall).is(Content.FLOWER_STALL)) {
					this.leave(level, line("leaves"));
					return;
				}
			} else if (level.getNearestPlayer(this, HALL) != null) {
				this.alone = 0;
			} else if (++this.alone > 10) {
				// Nobody is looking, and there is packing to do.
				this.leave(level, null);
				return;
			}
		}
		if (this.isServing()) {
			this.getNavigation().stop();
			Player customer = this.getTradingPlayer();
			if (customer != null) {
				this.getLookControl().setLookAt(customer, 30, 30);
			}
			return;
		}
		Player near = level.getNearestPlayer(this, 7);
		if (near != null && this.getNavigation().isDone()) {
			this.getLookControl().setLookAt(near, 20, 20);
		}
		if (!this.isHired()) {
			return;
		}
		Vec3 spot = Vec3.atBottomCenterOf(this.home);
		double far = this.position().distanceTo(spot);
		if (far > 12) {
			this.goHome();
		} else if (this.since % 70 == 0) {
			if (this.random.nextInt(3) > 0) {
				if (far > 0.8) {
					this.getNavigation().moveTo(spot.x, spot.y, spot.z, 0.8);
				}
			} else if (near == null || near.distanceTo(this) > 4) {
				BlockPos somewhere = this.home.offset(this.random.nextInt(7) - 3, 0, this.random.nextInt(7) - 3);
				this.getNavigation().moveTo(somewhere.getX() + 0.5, somewhere.getY(), somewhere.getZ() + 0.5, 0.7);
			}
		}
		if (far < 1 && this.getNavigation().isDone() && near == null) {
			this.setYRot(this.homeYaw);
			this.yBodyRot = this.homeYaw;
		}
		if (this.since % 50 == 0 && isHere) {
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.stall.getX() + 0.5, this.stall.getY() + 1.1, this.stall.getZ() + 0.5, 3, 0.4, 0.15, 0.4, 0);
		}
	}

	private void leave(ServerLevel level, @Nullable Component word) {
		if (word != null) {
			Player near = level.getNearestPlayer(this, 12);
			if (near instanceof ServerPlayer player) {
				Game.tell(player, word);
			}
		}
		this.pack(level);
		this.puff(level);
		this.playSound(Noises.PLANT, 1, 0.6F);
		this.discard();
	}

	private static long today(ServerLevel level) {
		return Math.floorDiv(level.getGameTime(), 24000L);
	}

	/** Every morning there is something else, and all of it is fresh. */
	private void stock(ServerLevel level) {
		long today = today(level);
		if (this.day == today && this.onOffer() > 0) {
			return;
		}
		boolean isNew = this.day != today;
		this.day = today;
		this.fill(today);
		if (isNew) {
			this.playSound(Noises.PLANT, 0.6F, 1.2F);
		}
	}

	private static final List<Item> BUNCHES = List.of(Items.POPPY, Items.BLUE_ORCHID, Items.ALLIUM, Items.AZURE_BLUET, Items.RED_TULIP, Items.WHITE_TULIP, Items.CORNFLOWER, Items.LILY_OF_THE_VALLEY, Items.ROSE_BUSH, Items.PEONY, Items.LILAC, Items.SUNFLOWER);

	private void sells(int emeralds, Item what, int count, int stock) {
		this.offer(Items.EMERALD, emeralds, Items.AIR, 0, what, count, stock);
	}

	private void fill(long today) {
		this.clearShelf();
		// What she takes
		this.offer(Items.BONE_MEAL, 20, Items.AIR, 0, Items.EMERALD, 1, 12);
		this.offer(Items.SOUL_SAND, 16, Items.AIR, 0, Items.EMERALD, 1, 12);
		this.offer(Items.WITHER_SKELETON_SKULL, 1, Items.AIR, 0, Items.EMERALD, 6, 4);
		// What she thinks it is worth
		this.offer(Items.NETHERITE_INGOT, 1, Items.AIR, 0, Items.DANDELION, 1, 64);
		for (int i = 0; i < 3; i++) {
			this.sells(1, BUNCHES.get((int) Math.floorMod(today * 5 + i * 4L, (long) BUNCHES.size())), 3, 8);
		}
		this.sells(3, Items.WITHER_ROSE, 1, 12);
		for (Block flower : Content.FLOWERS) {
			this.sells(2, flower.asItem(), 2, 8);
		}
		this.sells(today % 2 == 0 ? 7 : 6, today % 2 == 0 ? Items.TORCHFLOWER : Items.PITCHER_PLANT, 1, 4);
		this.sells(5, Items.SPORE_BLOSSOM, 1, 4);
		this.sells(2, Content.GREENHOUSE_GLASS.asItem(), 8, 12);
		this.sells(9, Content.PRIZE_ROSE.asItem(), 1, 4);
		this.offer(Items.EMERALD, 24, Items.WITHER_ROSE, 8, Content.ROSE_CROWN, 1, 1);
		this.offer(Items.EMERALD, 12, Items.AIR, 0, Content.disc(today % 2 == 0 ? Song.POTPOURRI : Song.DEADHEADING), 1, 1);
	}

	@Override
	protected void sold(Player to, Item what) {
		if (to instanceof ServerPlayer player && what == Items.DANDELION) {
			Game.award(player, "unimpressed");
			this.say(player, "dandelion", 0);
		}
	}

	/** Somebody would like to buy something. */
	public void attend(ServerLevel level, ServerPlayer player) {
		Player customer = this.getTradingPlayer();
		if (customer != null && customer != player) {
			this.say(player, "busy", 0);
			return;
		}
		if (this.isHired() && this.distanceToSqr(player) > ARM * ARM) {
			// Nobody has to shout across the shop.
			this.puff(level);
			this.goHome();
		}
		this.stock(level);
		this.remark(level, player);
		this.serve(player);
	}

	/** Winds up her music box, or lets it run down. */
	public void wind(ServerPlayer player) {
		boolean wound = !this.entityData.get(WOUND);
		this.entityData.set(WOUND, wound);
		this.playSound(Noises.PAGE, 1, 1.4F);
		this.say(player, wound ? "music" : "quiet", 0);
	}

	@Override
	protected boolean isSociable() {
		return true;
	}

	@Override
	protected void met(ServerLevel level, ServerPlayer player, ItemStack held) {
		if (!this.isKeeping()) {
			if (this.isTending() && isFair(player)) {
				this.rouse(level);
			}
			return;
		}
		this.getLookControl().setLookAt(player, 40, 40);
		if (held.is(Content.COMPLAINT)) {
			this.say(player, "complaint", 0);
		} else if (player.isShiftKeyDown()) {
			this.say(player, "talk", 9);
		} else {
			this.attend(level, player);
		}
	}

	private void say(ServerPlayer to, String what, int variants) {
		if (variants > 0) {
			// Not the same thing twice in a row
			int pick = this.random.nextInt(variants);
			if (pick == this.spoke) {
				pick = (pick + 1) % variants;
			}
			this.spoke = pick;
			what += "." + pick;
		}
		Game.tell(to, line(what));
	}

	/** She notices things, and has an opinion on all of them. */
	private void remark(ServerLevel level, ServerPlayer player) {
		int pick = this.random.nextInt(4);
		if (pick == 0 && wears(player, "netherite_") > 0) {
			this.say(player, "netherite", 3);
		} else if (pick == 0 && player.getItemBySlot(EquipmentSlot.HEAD).is(Content.ROSE_CROWN)) {
			this.say(player, "crown", 0);
		} else if (pick == 1 && !level.getEntitiesOfClass(Organist.class, this.getBoundingBox().inflate(16)).isEmpty()) {
			this.say(player, "organist", 2);
		} else if (pick == 2 && level.dimension() == Level.NETHER) {
			this.say(player, "nether", 0);
		} else if (pick == 2 && level.dimension() == Level.END) {
			this.say(player, "end", 0);
		} else if (pick == 2 && level.isRainingAt(this.blockPosition())) {
			this.say(player, "rain", 0);
		} else if (pick == 2 && level.canSeeSky(this.blockPosition()) && Game.isDay(level)) {
			this.say(player, "sun", 0);
		} else {
			this.say(player, "welcome", 5);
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
		this.since = doing == Doing.SNIPPING || doing == Doing.LUNGING || doing == Doing.TWIRLING || doing == Doing.RISING ? this.since + 1 : 0;
		boolean isWide = switch (doing) {
			case SNIPPING -> this.since < SNIPS_AT - 1 || this.since > SNIPS_AT + 2 && this.since < SNIPS_AGAIN_AT - 1;
			case LUNGING -> this.since < LUNGES_FOR - 5;
			case RISING -> this.since % 8 < 4 && this.since > RISES_FOR - 20;
			case TWIRLING -> true;
			default -> false;
		};
		boolean isOut = doing == Doing.SNIPPING || doing == Doing.LUNGING;
		this.open.ease(isWide ? 1 : 0, isWide ? 0.35F : 0.75F);
		this.raise.ease(doing == Doing.PLANTING || doing == Doing.TWIRLING ? 1 : 0, 0.25F);
		this.thrust.ease(isOut ? doing == Doing.LUNGING && this.since < LUNGES_AT ? 0.45F : 1 : 0, 0.35F);
		this.crouch.ease(doing == Doing.REELING || doing == Doing.YIELDING ? 1 : doing == Doing.LUNGING ? 0.35F : 0, 0.2F);
		this.calm.go(doing == Doing.TENDING || doing == Doing.KEEPING ? 1 : 0, 0.06F);
		this.spin.before = this.spin.now;
		if (doing == Doing.TWIRLING && this.since > TWIRLS_AT - 6) {
			this.spin.now += 0.45F;
		} else if (this.spin.now > 0) {
			// Comes to rest the way she was facing.
			float round = Mth.TWO_PI;
			float left = (round - this.spin.now % round) % round;
			if (left < 0.45F) {
				this.spin.now = 0;
				this.spin.before = -left;
			} else {
				this.spin.now += 0.45F;
			}
		}
	}

	@Override
	public void move(Motion motion, float partialTick) {
		motion.a = this.raise.at(partialTick);
		motion.b = this.thrust.at(partialTick);
		motion.c = this.crouch.at(partialTick);
		motion.d = this.open.at(partialTick);
		motion.e = this.calm.at(partialTick);
		motion.f = this.spin.at(partialTick);
		motion.on = this.isKeeping();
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
		Doing doing = this.doing();
		notes.put("Awake", this.isFighting() || doing == Doing.RISING);
		notes.put("Beaten", doing == Doing.KEEPING || doing == Doing.YIELDING);
		notes.put("Yielding", doing == Doing.YIELDING ? this.since : -1);
		notes.put("FedUp", this.isFedUp);
		notes.put("HomeX", this.home.getX());
		notes.put("HomeY", this.home.getY());
		notes.put("HomeZ", this.home.getZ());
		notes.put("HomeYaw", this.homeYaw);
		notes.put("StallX", this.stall.getX());
		notes.put("StallY", this.stall.getY());
		notes.put("StallZ", this.stall.getZ());
		notes.put("Wound", this.entityData.get(WOUND));
		notes.put("Day", (int) this.day);
		notes.put("Sales", this.sales());
	}

	@Override
	protected void read(Notes notes) {
		this.home = new BlockPos(notes.get("HomeX", 0), notes.get("HomeY", 0), notes.get("HomeZ", 0));
		this.homeYaw = notes.get("HomeYaw", 0);
		this.stall = new BlockPos(notes.get("StallX", 0), notes.get("StallY", 0), notes.get("StallZ", 0));
		this.isFedUp = notes.get("FedUp", false);
		this.entityData.set(WOUND, notes.get("Wound", false));
		boolean awake = notes.get("Awake", false);
		int yielding = notes.get("Yielding", -1);
		this.begin(notes.get("Beaten", false) ? yielding >= 0 ? Doing.YIELDING : Doing.KEEPING : awake ? Doing.STALKING : Doing.TENDING);
		this.since = Math.max(0, yielding);
		// If nobody is there any more by now, she does not wait long for them.
		this.alone = awake ? 140 : 0;
		this.bar.setVisible(awake);
		this.day = notes.get("Day", -1);
		if (this.day >= 0 && !this.level().isClientSide()) {
			this.fill(this.day);
			this.takeBack(notes.get("Sales", ""));
		}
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
		return effect.equals("wither");
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return !this.isTending() && !this.isKeeping();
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
		this.playSound(Noises.STEP, 0.4F, 1);
	}

	@Override
	public float getVoicePitch() {
		return 0.85F;
	}

	/** For the potting table: somebody has complained. */
	public static void recall(ServerLevel level, BlockPos pos, ServerPlayer by) {
		float yaw = (float) (Mth.atan2(by.getZ() - pos.getZ() - 0.5, by.getX() - pos.getX() - 0.5) * Mth.RAD_TO_DEG) - 90;
		Florist florist = Game.settle(level, Content.FLORIST, pos, yaw, one -> one.moveIn(pos, yaw));
		if (florist != null) {
			florist.puff(level);
			florist.rouse(level);
		}
	}
}
