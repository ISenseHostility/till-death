package isensehostility.tilldeath.creature;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.Song;
import isensehostility.tilldeath.block.OrganBlock;
import isensehostility.tilldeath.block.PipeBlock;
import isensehostility.tilldeath.platform.Beast;
import isensehostility.tilldeath.platform.Facts;
import isensehostility.tilldeath.platform.Game;
import isensehostility.tilldeath.platform.Notes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Has played for the Widow for two hundred and eleven years, and never once because she wanted to. She does not fight. She
 * only plays, and it makes all the difference. Once the Widow is gone she can go wherever she likes, and it may be that
 * she likes somebody.
 */
public class Organist extends Beast implements Motion.Maker, Musician {
	private static final EntityDataAccessor<Integer> SONG = SynchedEntityData.defineId(Organist.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> SEATED = SynchedEntityData.defineId(Organist.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> WED = SynchedEntityData.defineId(Organist.class, EntityDataSerializers.BOOLEAN);

	public static final TagKey<Item> LIKES = TagKey.create(Registries.ITEM, Game.id("organist_likes"));
	/** How many different presents it takes before a ring is not a strange thing to come up with. */
	public static final int WON_OVER = 3;
	private static final int DAY = 1200;
	private static final double CHURCH = 40;
	/** Those who are married, as far as the world has them at hand. */
	private static final Set<Organist> WIVES = new LinkedHashSet<>();

	// How she came to be here
	private BlockPos seat = BlockPos.ZERO;
	private int seatYaw;
	private boolean isBound;

	// The fight
	private boolean isFighting;
	private int bars;
	private int hush;
	private Song last = Song.SILENCE;
	private BlockPos sounding = BlockPos.ZERO;
	private int widowless;

	// Afterwards
	/** Who has given her what. Nobody gets anywhere with the presents of another. */
	private final Map<String, Set<String>> presents = new LinkedHashMap<>();
	private String spouse = "";
	private boolean isFollowing;
	private int nextPresent;
	private Song favourite = Song.VESPER;
	private int wedding;
	private int spoke = -1;

	public Organist(EntityType<? extends Organist> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 32);
	}

	@Override
	protected void facts(Facts facts) {
		facts.define(SONG, Song.SILENCE.ordinal());
		facts.define(SEATED, false);
		facts.define(WED, false);
	}

	@Override
	public Song song() {
		return Song.of(this.entityData.get(SONG));
	}

	public boolean isSeated() {
		return this.entityData.get(SEATED);
	}

	public boolean isWed() {
		return this.entityData.get(WED);
	}

	public boolean isBound() {
		return this.isBound;
	}

	public boolean isFighting() {
		return this.isFighting;
	}

	public boolean isWedTo(Player player) {
		return this.isWed() && player.getUUID().toString().equals(this.spouse);
	}

	/** How far the one who has got furthest with her has got. */
	public int fondness() {
		return this.presents.values().stream().mapToInt(Set::size).max().orElse(0);
	}

	public int fondness(Player of) {
		return this.presents.getOrDefault(of.getUUID().toString(), Set.of()).size();
	}

	private void sing(Song song) {
		if (song != this.song()) {
			this.entityData.set(SONG, song.ordinal());
		}
	}

	// ---- For the Widow

	/** She belongs to this church, and sits here. */
	public void moveIn(BlockPos seat, float yaw) {
		this.seat = seat;
		this.seatYaw = Math.round(yaw);
		this.isBound = true;
		this.sitDown();
		this.sing(Song.VESPER);
	}

	private void sitDown() {
		this.getNavigation().stop();
		this.setDeltaMovement(Vec3.ZERO);
		this.teleportTo(this.seat.getX() + 0.5, this.seat.getY(), this.seat.getZ() + 0.5);
		this.face(this.seatYaw);
		this.entityData.set(SEATED, true);
	}

	private void standUp() {
		this.entityData.set(SEATED, false);
	}

	private void face(float yaw) {
		this.setYRot(yaw);
		this.yBodyRot = yaw;
		this.yHeadRot = yaw;
	}

	/** The Widow stirs. Whatever she was playing stops in the middle of a bar. */
	public void summon() {
		if (this.level() instanceof ServerLevel level && !this.isBound) {
			// She thought she was rid of her.
			Organ organ = organ(level, this.blockPosition(), 32);
			if (organ != null) {
				this.seat = organ.seat;
				this.seatYaw = organ.yaw;
			} else if (this.seat.equals(BlockPos.ZERO)) {
				this.seat = this.blockPosition();
				this.seatYaw = Math.round(this.getYRot());
			}
			this.isBound = true;
			this.isFollowing = false;
		}
		this.sitDown();
		this.sing(Song.SILENCE);
	}

	/** The fight is on. */
	public void accompany() {
		this.isFighting = true;
		this.hush = 0;
		this.bars = 0;
		this.last = Song.SILENCE;
	}

	/** Nobody is left to play against. */
	public void rest() {
		if (this.level() instanceof ServerLevel level) {
			this.quiet(level);
		}
		this.isFighting = false;
		this.sing(Song.VESPER);
	}

	/** The Widow is dead, and this time it seems to be true. */
	public void release(ServerLevel level) {
		if (!this.isBound) {
			return;
		}
		this.quiet(level);
		this.isBound = false;
		this.isFighting = false;
		this.sing(Song.SILENCE);
		this.hush = 90;
		this.spoke = -1;
	}

	private void quiet(ServerLevel level) {
		if (!this.sounding.equals(BlockPos.ZERO)) {
			PipeBlock.sound(level, this.sounding, false);
			this.sounding = BlockPos.ZERO;
		}
	}

	/** Somebody has struck the pipe that was sounding. */
	public void choke(ServerLevel level, @Nullable Player by) {
		if (!this.isFighting || this.song() == Song.SILENCE) {
			return;
		}
		this.quiet(level);
		this.sing(Song.SILENCE);
		this.hush = 150;
		// The rest of it is not played. After that comes the next one.
		this.bars = 0;
		for (Widow widow : level.getEntitiesOfClass(Widow.class, this.getBoundingBox().inflate(CHURCH))) {
			widow.reel(level);
		}
		for (ServerPlayer guest : this.guests(level)) {
			Game.tell(guest, Component.translatable("song.tilldeath.choked"));
		}
		if (by instanceof ServerPlayer player) {
			Game.award(player, "choke");
		}
	}

	private List<ServerPlayer> guests(ServerLevel level) {
		return level.getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(CHURCH + 8));
	}

	/** One tick of the fight. All she does is decide what is played. */
	private void perform(ServerLevel level) {
		if (this.hush > 0) {
			this.hush--;
			return;
		}
		if (this.bars-- <= 0) {
			this.quiet(level);
			List<Song> others = Song.BATTLE.stream().filter(song -> song != this.last).toList();
			Song next = others.get(this.random.nextInt(others.size()));
			this.last = next;
			this.sing(next);
			boolean isFast = level.getEntitiesOfClass(Widow.class, this.getBoundingBox().inflate(CHURCH)).stream().anyMatch(Widow::isFurious);
			this.bars = isFast ? 320 : 440;
			this.sound(level);
			for (ServerPlayer guest : this.guests(level)) {
				Game.tell(guest, next.warning());
			}
		}
		if (this.bars % 8 == 0 && !this.sounding.equals(BlockPos.ZERO)) {
			PipeBlock.sing(level, this.sounding);
		}
		if (this.bars % 40 == 0) {
			String effect = this.song() == Song.DIRGE ? "slowness" : this.song() == Song.NOCTURNE ? "darkness" : "";
			for (ServerPlayer guest : effect.isEmpty() ? List.<ServerPlayer>of() : this.guests(level)) {
				if (!guest.isCreative() && !guest.isSpectator()) {
					Game.give(guest, effect, 60, effect.equals("slowness") ? 1 : 0);
				}
			}
		}
	}

	/** Has one of the pipes that can be reached from the floor give the note. */
	private void sound(ServerLevel level) {
		List<BlockPos> feet = new ArrayList<>();
		int wide = (int) CHURCH;
		for (BlockPos pos : BlockPos.betweenClosed(this.seat.offset(-wide, -5, -wide), this.seat.offset(wide, 3, wide))) {
			if (level.isLoaded(pos) && PipeBlock.isFoot(level.getBlockState(pos))) {
				feet.add(pos.immutable());
			}
		}
		if (!feet.isEmpty()) {
			this.sounding = feet.get(this.random.nextInt(feet.size()));
			PipeBlock.sound(level, this.sounding, true);
		}
	}

	// ---- One tick at a time

	@Override
	protected void live(ServerLevel level) {
		if (this.isBound) {
			this.obey(level);
			return;
		}
		if (this.hush > 0) {
			this.awake(level);
			return;
		}
		if (this.wedding > 0) {
			this.celebrate(level);
			return;
		}
		if (this.isFollowing) {
			this.follow(level);
		} else {
			this.linger(level);
		}
		if (this.isWed()) {
			this.care(level);
		}
	}

	private void obey(ServerLevel level) {
		this.setDeltaMovement(0, Math.min(0, this.getDeltaMovement().y), 0);
		this.face(this.seatYaw);
		if (this.isFighting) {
			this.perform(level);
		}
		if (this.tickCount % 20 == 0) {
			// In case the Widow has gone in a way nobody told her about. Only counts with somebody here: from far away it may
			// just be that the Widow's part of the church has not been loaded yet.
			boolean isAlone = level.getNearestPlayer(this, 24) != null && level.getEntitiesOfClass(Widow.class, this.getBoundingBox().inflate(CHURCH + 8)).isEmpty();
			this.widowless = isAlone ? this.widowless + 1 : 0;
			if (this.widowless > 5) {
				this.release(level);
			}
		}
	}

	/** It takes her a moment. */
	private void awake(ServerLevel level) {
		this.hush--;
		if (this.hush == 45) {
			this.standUp();
		}
		Player near = level.getNearestPlayer(this, 24);
		if (this.hush < 45 && near != null) {
			this.getLookControl().setLookAt(near, 20, 20);
		}
		if (this.hush == 20) {
			for (ServerPlayer guest : this.guests(level)) {
				this.say(guest, "free", 0);
			}
		}
	}

	private void linger(ServerLevel level) {
		if (this.isSeated()) {
			this.setDeltaMovement(0, Math.min(0, this.getDeltaMovement().y), 0);
			this.face(this.seatYaw);
			if (this.tickCount % 40 == 0) {
				if (OrganBlock.isAt(level, this.seat, this.seatYaw)) {
					this.sing(this.favourite);
					this.console(level);
				} else {
					this.standUp();
					this.sing(Song.SILENCE);
				}
			}
			return;
		}
		Player near = level.getNearestPlayer(this, 7);
		if (near != null && this.getNavigation().isDone()) {
			this.getLookControl().setLookAt(near, 20, 20);
		}
		if (this.tickCount % 60 == 0) {
			Organ organ = this.isWed() ? organ(level, this.blockPosition(), 12) : null;
			if (organ != null) {
				Vec3 at = Vec3.atBottomCenterOf(organ.seat);
				if (this.position().distanceTo(at) < 1.8) {
					this.seat = organ.seat;
					this.seatYaw = organ.yaw;
					this.sitDown();
				} else {
					this.getNavigation().moveTo(at.x, at.y, at.z, 1);
				}
			} else if (this.random.nextInt(4) == 0 && (near == null || near.distanceTo(this) > 4) && !this.seat.equals(BlockPos.ZERO)) {
				BlockPos somewhere = this.seat.offset(this.random.nextInt(11) - 5, 0, this.random.nextInt(11) - 5);
				this.getNavigation().moveTo(somewhere.getX() + 0.5, somewhere.getY(), somewhere.getZ() + 0.5, 0.8);
			}
		}
	}

	/** What she plays at home does those good who listen. */
	private void console(ServerLevel level) {
		String effect = switch (this.song()) {
			case VESPER -> "regeneration";
			case REQUIEM -> "strength";
			case DIRGE -> "resistance";
			case TOCCATA -> "haste";
			case NOCTURNE -> "night_vision";
			default -> "";
		};
		if (!effect.isEmpty()) {
			for (Player player : level.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(16))) {
				Game.give(player, effect, effect.equals("night_vision") ? 260 : 110, 0);
			}
		}
	}

	private void follow(ServerLevel level) {
		ServerPlayer beloved = this.beloved(level.getServer());
		if (beloved == null || beloved.level() != level) {
			this.getNavigation().stop();
			if (beloved == null) {
				// Nobody else takes her for a ride.
				this.stopRiding();
			}
			return;
		}
		this.getLookControl().setLookAt(beloved, 20, 20);
		double far = this.distanceTo(beloved);
		if (this.tickCount % 8 == 0) {
			if (far > 3.5) {
				this.getNavigation().moveTo(beloved, far > 9 ? 1.55 : 1.2);
			} else {
				this.getNavigation().stop();
			}
		}
	}

	private void care(ServerLevel level) {
		if (this.tickCount % 40 != 0) {
			return;
		}
		ServerPlayer beloved = this.beloved(level.getServer());
		if (beloved == null || beloved.level() != level || this.distanceTo(beloved) > 7) {
			return;
		}
		int now = (int) (level.getGameTime() / 20);
		if (now >= this.nextPresent) {
			this.nextPresent = now + DAY;
			for (ItemStack stack : Game.roll(level, "gameplay/organist_present", this.position())) {
				Game.hand(beloved, stack);
			}
			this.playSound(Noises.GIFT, 0.6F, 1);
			this.hearts(level, 4);
			this.say(beloved, "present", 3);
		}
	}

	private @Nullable ServerPlayer beloved(MinecraftServer server) {
		return this.spouse.isEmpty() ? null : server.getPlayerList().getPlayer(UUID.fromString(this.spouse));
	}

	/** Called once a tick, for all worlds. Those who follow somebody are not left behind, wherever that may be. */
	public static void keepUp(MinecraftServer server) {
		for (Organist one : List.copyOf(WIVES)) {
			if (one.isRemoved() || !one.isWed() || !(one.level() instanceof ServerLevel here) || here.getServer() != server) {
				WIVES.remove(one);
				Register.leaves(server, one);
				continue;
			}
			if (one.tickCount % 20 == 0) {
				Register.note(server, one);
			}
			if (one.isFollowing && !one.isBound) {
				one.keepUp(server, here);
			}
		}
		if (server.getTickCount() % 20 == 0) {
			Register.fetch(server, WIVES);
		}
	}

	private void keepUp(MinecraftServer server, ServerLevel here) {
		ServerPlayer beloved = this.beloved(server);
		if (beloved == null) {
			return;
		}
		if (this.tickCount % 20 < 2 || !beloved.isAlive() || beloved.isSpectator()) {
			// Whoever leaves takes along what keeps this place loaded, at times before anyone has looked after her here. So she
			// keeps it loaded herself.
			Game.stay(here, this.blockPosition());
		}
		if (!beloved.isAlive() || beloved.isSpectator()) {
			// Dead, watching the credits, or a ghost: she waits.
			return;
		}
		ServerLevel there = (ServerLevel) beloved.level();
		boolean isElsewhere = there != here;
		if (isElsewhere || this.distanceToSqr(beloved) > 20 * 20 && (beloved.onGround() || this.distanceToSqr(beloved) > 48 * 48)) {
			Vec3 spot = beside(this, there, beloved);
			// They may be gone again before she has looked after her new place herself.
			Game.stay(there, beloved.blockPosition());
			this.getNavigation().stop();
			this.stopRiding();
			if (isElsewhere) {
				Game.carry(this, there, spot);
			} else {
				this.teleportTo(spot.x, spot.y, spot.z);
			}
		}
	}

	String spouse() {
		return this.spouse;
	}

	boolean isFollowing() {
		return this.isFollowing;
	}

	/** Her band has been rubbed, wherever she was told to wait. */
	void called(ServerPlayer by) {
		if (this.isFollowing) {
			this.say(by, "here", 0);
		} else if (!this.isBound) {
			this.setFollowing(true);
			this.say(by, "called", 2);
		}
	}

	/** Whoever wears the band asks for her. */
	public static void call(ServerPlayer player) {
		Register.call(player, WIVES);
	}

	/** Somewhere next to somebody, if there is room. */
	static Vec3 beside(Beast one, ServerLevel level, Player player) {
		for (int i = 0; i < 16; i++) {
			double angle = one.getRandom().nextDouble() * Math.PI * 2;
			Vec3 spot = new Vec3(player.getX() + Math.cos(angle) * 2, player.getY(), player.getZ() + Math.sin(angle) * 2);
			AABB room = one.getDimensions(one.getPose()).makeBoundingBox(spot);
			if (level.noCollision(room) && !level.noCollision(room.move(0, -1.1, 0))) {
				return spot;
			}
		}
		return player.position();
	}

	// ---- An organ to play on

	private record Organ(BlockPos seat, int yaw) {
	}

	private static @Nullable Organ organ(ServerLevel level, BlockPos from, int within) {
		Organ nearest = null;
		double least = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(from.offset(-within, -5, -within), from.offset(within, 5, within))) {
			BlockState state = level.isLoaded(pos) ? level.getBlockState(pos) : null;
			if (state != null && state.is(Content.ORGAN)) {
				Direction front = state.getValue(OrganBlock.FACING);
				BlockPos seat = pos.relative(front).immutable();
				double far = seat.distSqr(from);
				if (far < least && level.getBlockState(seat).getCollisionShape(level, seat).isEmpty()) {
					least = far;
					nearest = new Organ(seat, Math.round(front.getOpposite().toYRot()));
				}
			}
		}
		return nearest;
	}

	/** Where whoever plays the nearest organ would sit. */
	public static @Nullable BlockPos seatNear(ServerLevel level, BlockPos from) {
		Organ organ = organ(level, from, 24);
		return organ == null ? null : organ.seat;
	}

	/** Somebody turns the page for her. */
	public boolean turnPage(ServerPlayer player) {
		if (this.isBound || !this.isSeated()) {
			return false;
		}
		if (!this.isWedTo(player)) {
			this.say(player, "page", 0);
			return true;
		}
		this.favourite = Song.HOME.get((Song.HOME.indexOf(this.favourite) + 1) % Song.HOME.size());
		this.sing(this.favourite);
		this.playSound(Noises.PAGE, 1, 1);
		Game.tell(player, this.favourite.comfort());
		return true;
	}

	// ---- Talking to her

	private void say(ServerPlayer to, String what, int variants) {
		String key = "entity.tilldeath.organist." + what;
		if (variants > 0) {
			// Not the same thing twice in a row
			int pick = this.random.nextInt(variants);
			if (pick == this.spoke) {
				pick = (pick + 1) % variants;
			}
			this.spoke = pick;
			key += "." + pick;
		}
		Game.tell(to, Component.translatable(key));
	}

	private void hearts(ServerLevel level, int count) {
		level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.9, this.getZ(), count, 0.4, 0.3, 0.4, 0);
	}

	@Override
	protected boolean isSociable() {
		return true;
	}

	@Override
	protected void met(ServerLevel level, ServerPlayer player, ItemStack held) {
		if (this.isBound) {
			this.say(player, this.isFighting ? "fighting" : "bound", 0);
			return;
		}
		if (this.hush > 0 || this.wedding > 0) {
			return;
		}
		this.getLookControl().setLookAt(player, 40, 40);
		if (held.is(Content.WIDOWS_RING)) {
			this.askedToMarry(level, player, held);
		} else if (held.is(LIKES)) {
			this.receive(level, player, held);
		} else if (this.isWedTo(player)) {
			if (player.isShiftKeyDown()) {
				this.setFollowing(!this.isFollowing);
				this.say(player, this.isFollowing ? "follows" : "stays", 0);
			} else {
				this.hearts(level, 1);
				this.chat(level, player);
			}
		} else if (this.isWed()) {
			this.say(player, "taken", 2);
		} else {
			this.say(player, "talk", 6);
		}
	}

	private void setFollowing(boolean following) {
		this.isFollowing = following;
		if (following) {
			this.standUp();
			this.sing(Song.SILENCE);
		} else {
			this.getNavigation().stop();
			this.seat = this.blockPosition();
		}
	}

	private void receive(ServerLevel level, ServerPlayer player, ItemStack held) {
		String name = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
		if (this.isWed() && !this.isWedTo(player)) {
			this.say(player, "taken", 2);
			return;
		}
		Set<String> given = this.presents.computeIfAbsent(player.getUUID().toString(), one -> new LinkedHashSet<>());
		if (!this.isWed() && given.contains(name)) {
			this.say(player, "again", 0);
			return;
		}
		Game.use(held, 1, player);
		this.playSound(Noises.GIFT, 0.6F, 1.2F);
		if (this.isWed()) {
			this.hearts(level, 5);
			this.say(player, "spoiled", 3);
			return;
		}
		given.add(name);
		this.hearts(level, Math.min(6, given.size() * 2));
		this.say(player, "present_" + Math.min(WON_OVER, given.size()), 0);
		Game.award(player, "courting");
	}

	private void askedToMarry(ServerLevel level, ServerPlayer player, ItemStack held) {
		if (this.isWed()) {
			this.say(player, this.isWedTo(player) ? "already" : "taken.0", 0);
			return;
		}
		if (this.fondness(player) < WON_OVER) {
			// She has had enough of people who simply decide such things.
			this.say(player, "too_soon", 0);
			return;
		}
		Game.use(held, 1, player);
		this.spouse = player.getUUID().toString();
		this.entityData.set(WED, true);
		this.wedding = 800;
		// From now on, and not only once the music is over: nobody leaves her behind at her own wedding.
		this.isFollowing = true;
		WIVES.add(this);
		this.nextPresent = (int) (level.getGameTime() / 20) + DAY;
		this.sing(Song.WEDDING);
		Game.hand(player, new ItemStack(Content.WEDDING_BAND));
		this.hearts(level, 12);
		this.say(player, "yes", 0);
		Game.award(player, "married");
	}

	/** Neither of them has anywhere else to be. */
	private void celebrate(ServerLevel level) {
		this.wedding--;
		ServerPlayer beloved = this.beloved(level.getServer());
		if (beloved != null && beloved.level() == level) {
			this.getLookControl().setLookAt(beloved, 30, 30);
			if (this.wedding % 10 == 0) {
				if (this.distanceTo(beloved) > 3) {
					this.getNavigation().moveTo(beloved, 1.1);
				} else {
					this.getNavigation().stop();
				}
			}
			if (this.wedding % 14 == 0) {
				this.hearts(level, 1);
				level.sendParticles(ParticleTypes.HEART, beloved.getX(), beloved.getY() + 2, beloved.getZ(), 1, 0.4, 0.2, 0.4, 0);
			}
		}
		if (this.wedding % 5 == 0) {
			level.sendParticles(ParticleTypes.CHERRY_LEAVES, this.getX(), this.getY() + 4.5, this.getZ(), 3, 2.5, 0.4, 2.5, 0);
		}
		if (this.wedding == 0) {
			this.setFollowing(true);
			this.sing(Song.SILENCE);
			if (beloved != null) {
				this.say(beloved, "afterwards", 0);
			}
		}
	}

	/** She notices things. */
	private void chat(ServerLevel level, ServerPlayer player) {
		int pick = this.random.nextInt(3);
		if (player.getHealth() < player.getMaxHealth() * 0.4F) {
			this.say(player, "hurt", 0);
		} else if (pick == 0 && level.isRainingAt(this.blockPosition())) {
			this.say(player, "rain", 0);
		} else if (pick == 0 && level.dimension() == Level.NETHER) {
			this.say(player, "nether", 0);
		} else if (pick == 0 && level.dimension() == Level.END) {
			this.say(player, "end", 0);
		} else if (pick == 1 && level.canSeeSky(this.blockPosition()) && Game.isDay(level)) {
			this.say(player, "sun", 0);
		} else if (pick == 1 && !level.canSeeSky(this.blockPosition())) {
			this.say(player, "house", 5);
		} else {
			this.say(player, "love", 9);
		}
	}

	// ---- What is done to her

	/** Only whoever she is with may take her somewhere. Waiting at home, she would never find the way back from wherever a portal leads. */
	@Override
	protected boolean isRooted() {
		return this.level() instanceof ServerLevel level && (!this.isFollowing || this.beloved(level.getServer()) == null);
	}

	@Override
	protected boolean struck(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
			// The End has many edges. She does not hold it against anyone.
			ServerPlayer beloved = this.beloved(level.getServer());
			if (beloved != null && beloved.level() == level && beloved.onGround()) {
				Vec3 spot = beside(this, level, beloved);
				this.teleportTo(spot.x, spot.y, spot.z);
			} else if (!this.seat.equals(BlockPos.ZERO)) {
				this.teleportTo(this.seat.getX() + 0.5, this.seat.getY(), this.seat.getZ() + 0.5);
			}
			this.setDeltaMovement(Vec3.ZERO);
			this.fallDistance = 0;
			return false;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return this.suffer(level, source, damage);
		}
		if (source.getEntity() instanceof ServerPlayer player) {
			this.say(player, this.isBound ? "bound" : "hit", 0);
		}
		return false;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (this.level().isClientSide()) {
			Audience.listener.accept(this);
			if (this.isSeated() && this.song() != Song.SILENCE && this.random.nextInt(this.song() == Song.VESPER ? 9 : 4) == 0) {
				this.level().addParticle(ParticleTypes.NOTE, this.getRandomX(1.2), this.getY() + 2 + this.random.nextFloat() * 0.6, this.getRandomZ(1.2), this.random.nextInt(25) / 24.0, 0, 0);
			}
		}
	}

	@Override
	public void move(Motion motion, float partialTick) {
		motion.seated = this.isSeated();
		motion.on = this.isSeated() && this.song() != Song.SILENCE;
		motion.a = this.song() == Song.TOCCATA ? 1.7F : this.song() == Song.DIRGE || this.song() == Song.VESPER ? 0.6F : 1;
		motion.look = this.isWed() ? 1 : 0;
	}

	@Override
	protected void write(Notes notes) {
		notes.put("SeatX", this.seat.getX());
		notes.put("SeatY", this.seat.getY());
		notes.put("SeatZ", this.seat.getZ());
		notes.put("SeatYaw", this.seatYaw);
		notes.put("Seated", this.isSeated());
		notes.put("Bound", this.isBound);
		notes.put("Fighting", this.isFighting);
		notes.put("Song", this.song().ordinal());
		notes.put("SoundingX", this.sounding.getX());
		notes.put("SoundingY", this.sounding.getY());
		notes.put("SoundingZ", this.sounding.getZ());
		notes.put("Presents", this.presents.entrySet().stream().flatMap(one -> one.getValue().stream().map(name -> one.getKey() + "=" + name)).collect(Collectors.joining(" ")));
		notes.put("Spouse", this.spouse);
		notes.put("Following", this.isFollowing);
		notes.put("NextPresent", this.nextPresent);
		notes.put("Favourite", this.favourite.ordinal());
		notes.put("Wedding", this.wedding);
	}

	@Override
	protected void read(Notes notes) {
		this.seat = new BlockPos(notes.get("SeatX", 0), notes.get("SeatY", 0), notes.get("SeatZ", 0));
		this.seatYaw = notes.get("SeatYaw", 0);
		this.entityData.set(SEATED, notes.get("Seated", false));
		this.isBound = notes.get("Bound", false);
		this.isFighting = notes.get("Fighting", false);
		this.sing(Song.of(notes.get("Song", Song.SILENCE.ordinal())));
		this.sounding = new BlockPos(notes.get("SoundingX", 0), notes.get("SoundingY", 0), notes.get("SoundingZ", 0));
		this.presents.clear();
		Arrays.stream(notes.get("Presents", "").split(" ")).map(one -> one.split("=", 2)).filter(one -> one.length == 2).forEach(one -> this.presents.computeIfAbsent(one[0], who -> new LinkedHashSet<>()).add(one[1]));
		this.spouse = notes.get("Spouse", "");
		this.entityData.set(WED, !this.spouse.isEmpty());
		this.nextPresent = notes.get("NextPresent", 0);
		this.favourite = Song.of(notes.get("Favourite", Song.VESPER.ordinal()));
		this.wedding = notes.get("Wedding", 0);
		this.isFollowing = notes.get("Following", false) || this.wedding > 0;
		if (this.isWed() && !this.level().isClientSide()) {
			WIVES.add(this);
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
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return !this.isSeated();
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		this.playSound(Noises.STEP, 0.5F, 1);
	}

	/** For the altar: somebody has to play. Whoever is still here will do. */
	public static void hire(ServerLevel level, BlockPos altar) {
		Organ organ = organ(level, altar, 24);
		if (organ != null && level.getEntitiesOfClass(Organist.class, new AABB(altar).inflate(CHURCH)).stream().allMatch(Organist::isWed)) {
			Game.settle(level, Content.ORGANIST, organ.seat, organ.yaw, organist -> organist.moveIn(organ.seat, organ.yaw));
		}
	}
}
