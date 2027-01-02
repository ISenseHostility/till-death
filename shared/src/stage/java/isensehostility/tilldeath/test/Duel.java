package isensehostility.tilldeath.test;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Song;
import isensehostility.tilldeath.block.DanceFloor;
import isensehostility.tilldeath.block.Neon;
import isensehostility.tilldeath.block.NeonSign;
import isensehostility.tilldeath.block.Speaker;
import isensehostility.tilldeath.block.VelvetCurtain;
import isensehostility.tilldeath.creature.Nightshade;
import isensehostility.tilldeath.creature.Widow;
import isensehostility.tilldeath.land.Frame;
import isensehostility.tilldeath.platform.Game;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Gets past the bouncer, waits for nobody's turn, learns to, and makes a friend. */
final class Duel {
	/** From the front of the crypt to its middle, as in Club. */
	static final int MIDDLE = 5;
	/** The middle of the dance floor, and where the decks are. */
	private static final int DANCES = 41;
	private static final int DECKS = 55;
	private static final int FLOOR = 200;

	private final DeathTest test;
	private Frame club;
	/** Where to look for her. */
	private Vec3 stage = Vec3.ZERO;

	Duel(DeathTest test) {
		this.test = test;
	}

	private static boolean check(boolean good, String what, Object... values) {
		return DeathTest.check(good, what, values);
	}

	/** One of the things she only tells those who draw her. */
	@SuppressWarnings("unchecked")
	static void set(Nightshade one, String what, boolean value) {
		one.getEntityData().set((EntityDataAccessor<Boolean>) DeathTest.peek(one, what), value);
	}

	// ---- What every part needs

	private List<Nightshade> all(ServerLevel level) {
		return level.getEntitiesOfClass(Nightshade.class, new AABB(this.stage, this.stage).inflate(70), Entity::isAlive);
	}

	private Nightshade her(ServerLevel level) {
		return this.all(level).stream().findFirst().orElse(null);
	}

	private <R> R of(Function<Nightshade, R> what, R without) {
		return this.test.ask(level -> {
			Nightshade one = this.her(level);
			return one == null ? without : what.apply(one);
		});
	}

	private int until(Predicate<Nightshade> what, int ticks) {
		return this.test.waitUntil(level -> {
			this.heal(DeathTest.player(level));
			Nightshade one = this.her(level);
			return one != null && what.test(one);
		}, ticks);
	}

	private int until(Nightshade.Doing doing, int ticks) {
		return this.until(one -> one.doing() == doing, ticks);
	}

	private void heal(ServerPlayer player) {
		if (player.isAlive()) {
			player.setHealth(player.getMaxHealth());
			player.getFoodData().setFoodLevel(20);
		}
	}

	private void heal() {
		this.test.askPlayer(player -> {
			this.heal(player);
			player.removeAllEffects();
			return null;
		});
	}

	private void start(Nightshade.Doing doing) {
		this.test.ask(level -> {
			DeathTest.call(this.her(level), "start", doing);
			return null;
		});
	}

	/** She has forgotten everybody who has struck at her. */
	private void calm() {
		this.test.ask(level -> {
			DeathTest.poke(this.her(level), "heat", 0F);
			((Map<?, ?>) DeathTest.peek(this.her(level), "swings")).clear();
			return null;
		});
	}

	private void go(int across, int deep) {
		BlockPos to = this.club.pos(across, 1, deep);
		this.test.command("tp @a %.2f %d %.2f", to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
		this.test.stage.waitTicks(2);
	}

	/** Puts her somewhere, as if she had walked there. */
	private void put(int across, int deep) {
		BlockPos to = this.club.pos(across, 1, deep);
		this.test.ask(level -> {
			this.her(level).teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
			this.her(level).setDeltaMovement(Vec3.ZERO);
			return null;
		});
	}

	/** Strikes her once, and says how much that took. */
	private float strike(float damage) {
		return this.test.ask(level -> {
			Nightshade one = this.her(level);
			Props.expose(one);
			float before = one.getHealth();
			Game.hurt(level, one, level.damageSources().playerAttack(DeathTest.player(level)), damage);
			return before - one.getHealth();
		});
	}

	private boolean has(String advancement) {
		return this.test.ask(level -> Props.advancement(level.getServer(), DeathTest.player(level), "vows/" + advancement)) == 2;
	}

	private int carried(Item item) {
		return this.test.askPlayer(player -> {
			int count = 0;
			for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
				ItemStack stack = player.getInventory().getItem(i);
				count += stack.is(item) ? stack.getCount() : 0;
			}
			return count;
		});
	}

	private int lying(Item item) {
		return this.test.ask(level -> level.getEntitiesOfClass(ItemEntity.class, new AABB(this.stage, this.stage).inflate(40), one -> one.getItem().is(item)).stream().mapToInt(one -> one.getItem().getCount()).sum());
	}

	private String last() {
		return this.test.told.isEmpty() ? "nothing" : this.test.told.get(this.test.told.size() - 1);
	}

	private void use() {
		this.test.askPlayer(player -> player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND));
	}

	private void useOn(BlockPos pos) {
		this.test.askPlayer(player -> player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false)));
	}

	private void sneak(boolean isSneaking) {
		this.test.askPlayer(player -> {
			player.setShiftKeyDown(isSneaking);
			return null;
		});
	}

	/** The game needs a moment to notice that it has got dark. */
	private void time(int time) {
		this.test.command("time set %d", time);
		this.test.stage.waitTicks(3);
	}

	private BlockState at(BlockPos pos) {
		return this.test.ask(level -> level.getBlockState(pos));
	}

	/** How far people have to walk, and how long the game thinks about it. */
	void way() {
		this.test.command("gamemode spectator @a");
		this.test.goTo(false, new Vec3(8, 160, 8));
		List<Integer> far = new ArrayList<>();
		double worst = 0;
		for (int i = 0; i < 24; i++) {
			BlockPos from = new BlockPos((i % 6 - 3) * 2900 + 300, 64, (i / 6 - 2) * 3300 + 100);
			long before = System.nanoTime();
			BlockPos there = this.test.ask(level -> Props.nearest(level, from, 60, "club"));
			worst = Math.max(worst, (System.nanoTime() - before) / 1e9);
			far.add(there == null ? 9999 : (int) Math.sqrt(from.distToLowCornerSqr(there.getX(), from.getY(), there.getZ())));
		}
		far.sort(null);
		check(far.get(11) < 2000 && far.get(22) < 5000, "clubs are this far away: %s", far);
		check(worst < 4, "and nobody waits longer than %.2f s for an answer", worst);
	}

	// ---- Her club

	void visit() {
		this.test.command("gamemode spectator @a");
		this.club = this.test.club(5, new BlockPos(300, 64, 300));
		if (this.club == null) {
			return;
		}
		this.stage = Vec3.atBottomCenterOf(this.club.pos(0, 1, DANCES));
		this.test.go(Vec3.atBottomCenterOf(this.club.pos(0, 6, DANCES)));
		check(this.until(one -> true, 400) >= 0, "Nightshade is there");
		check(this.test.ask(level -> this.all(level).size()) == 1, "there is only one of her");
		this.test.stage.waitTicks(60);
		check(this.of(one -> one.isLeaning() && one.isHost() && !one.isOpen() && one.song() == Song.SILENCE, false), "by day the club is closed, and quiet");
		check(this.lit() == 0, "nothing is lit: %d", this.lit());
		this.soundness();

		// Somebody has not read the sign.
		this.test.command("gamemode survival @a");
		this.test.hold(ItemStack.EMPTY);
		this.go(0, DANCES);
		this.test.stage.waitTicks(25);
		check(this.of(Nightshade::isLeaning, false), "she does not dance before sunset");
		String said = this.test.heard(() -> this.strike(20));
		check(this.of(one -> one.isLeaning() && one.getHealth() == one.getMaxHealth(), false) && !said.isEmpty(), "no matter what one does: %s", said);
		said = this.test.heard(() -> this.test.ask(level -> {
			Props.click(DeathTest.player(level), this.her(level));
			return null;
		}));
		check(!said.isEmpty() && this.of(Nightshade::isLeaning, false), "or says: %s", said);

		// Night
		this.go(0, 25);
		this.time(18000);
		int waited = this.until(one -> one.isOpen() && one.song() == Song.BELLADONNA, 40);
		check(waited >= 0, "when it gets dark she opens, after %d ticks", waited);
		this.test.stage.waitTicks(100);
		int lit = this.lit();
		check(lit > 330, "and %d lights are on", lit);
		check(this.test.ask(level -> level.getBlockState(this.club.pos(0, DOWN + 3, 9)).getValue(Neon.LIT)), "even those outside");
		check(!this.has("past_the_bouncer"), "nobody has got past the bouncer yet");
		this.test.command("gamemode creative @a");
		this.go(0, DANCES);
		this.test.stage.waitTicks(25);
		check(this.of(Nightshade::isLeaning, false), "whoever is in creative is only there to look");
		check(this.has("past_the_bouncer"), "advancement: past_the_bouncer");
		this.test.command("gamemode survival @a");
		int heard = this.test.told.size();
		waited = this.until(Nightshade.Doing.RISING, 30);
		check(waited >= 0, "whoever steps onto the floor has asked for it, after %d ticks", waited);
		waited = this.until(Nightshade.Doing.CIRCLING, 120);
		check(waited >= 0 && this.of(one -> one.song() == Song.CURFEW && one.round() == 1, false), "the bell rings after %d ticks, and something else plays", waited);
		check(this.of(one -> ((ServerBossEvent) DeathTest.peek(one, "bar")).isVisible() && !((ServerBossEvent) DeathTest.peek(one, "bar")).getPlayers().isEmpty(), false), "her health is shown");
		DeathTest.report("shown: %s", this.test.told.subList(heard, this.test.told.size()));

		this.manners();
		this.arrows();
		this.rounds();
		this.leaving();
		this.reloaded();
		this.winning();
		this.afterwards();
	}

	private static final int DOWN = 17;

	/** Everything in the club that is switched on right now */
	private int lit() {
		return this.test.ask(level -> {
			int count = 0;
			for (BlockPos pos : BlockPos.betweenClosed(this.club.pos(-15, 0, -1), this.club.pos(15, DOWN + 6, 60))) {
				BlockState state = level.getBlockState(pos);
				count += state.getBlock() instanceof Neon && state.getValue(Neon.LIT) || state.is(Content.DANCE_FLOOR) && state.getValue(DanceFloor.LIGHT) != DanceFloor.Light.OFF ? 1 : 0;
			}
			return count;
		});
	}

	private int hot() {
		return this.test.ask(level -> {
			int count = 0;
			for (BlockPos pos : BlockPos.betweenClosed(this.club.pos(-7, 0, DANCES - 7), this.club.pos(7, 0, DANCES + 7))) {
				BlockState state = level.getBlockState(pos);
				count += state.is(Content.DANCE_FLOOR) && state.getValue(DanceFloor.LIGHT).isHot() ? 1 : 0;
			}
			return count;
		});
	}

	/** Whether all of it is there, whether one can get in, and whether anything else has got in. */
	private void soundness() {
		Map<String, Integer> blocks = this.test.ask(level -> {
			Map<String, Integer> found = new TreeMap<>();
			for (int a = -13; a <= 13; a++) {
				for (int d = 29; d <= 58; d++) {
					for (int u = 0; u <= 9; u++) {
						found.merge(BuiltInRegistries.BLOCK.getKey(level.getBlockState(this.club.pos(a, u, d)).getBlock()).getPath(), 1, Integer::sum);
					}
				}
			}
			return found;
		});
		DeathTest.report("in the hall: %s", blocks);
		check(blocks.getOrDefault("dance_floor", 0) == 225 && blocks.getOrDefault("turntable", 0) == 3 && blocks.getOrDefault("chest", 0) == 2 && blocks.getOrDefault("speaker", 0) >= 12, "a floor, three decks, two chests and %d speakers", blocks.getOrDefault("speaker", 0));
		check(blocks.getOrDefault("neon_tube", 0) > 80 && blocks.getOrDefault("velvet_curtain", 0) > 100 && blocks.getOrDefault("neon_sign", 0) >= 8, "neon and velvet");
		for (String wrong : List.of("stone", "dirt", "gravel", "deepslate", "water", "lava", "tuff", "granite", "andesite", "diorite", "coal_ore", "cave_air", "rail", "glow_lichen")) {
			check(!blocks.containsKey(wrong), "no %s in the hall: %d", wrong, blocks.getOrDefault(wrong, 0));
		}
		// The whole way, from outside
		int[] walked = this.test.ask(level -> {
			BlockPos start = null;
			for (int u = DOWN + 5; u > DOWN - 6 && start == null; u--) {
				BlockPos pos = this.club.pos(0, u, -4);
				start = isRoom(level, pos) && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty() ? pos : null;
			}
			Set<BlockPos> known = new HashSet<>();
			ArrayDeque<BlockPos> next = new ArrayDeque<>();
			if (start != null) {
				next.add(start);
			}
			while (!next.isEmpty() && known.size() < 30000) {
				BlockPos pos = next.poll();
				if (!known.add(pos)) {
					continue;
				}
				for (Direction side : Direction.Plane.HORIZONTAL) {
					BlockPos to = pos.relative(side);
					if (!isRoom(level, to) && isRoom(level, to.above())) {
						to = to.above();
					}
					for (int i = 0; i < 3 && isRoom(level, to) && isRoom(level, to.below()); i++) {
						to = to.below();
					}
					if (isRoom(level, to) && !isRoom(level, to.below()) && Math.abs(to.getX() - start.getX()) < 75 && Math.abs(to.getZ() - start.getZ()) < 75) {
						next.add(to);
					}
				}
			}
			return new int[] {start == null ? 0 : 1, known.contains(this.club.pos(0, 1, DANCES)) ? 1 : 0, known.contains(this.club.pos(0, 2, DECKS)) ? 1 : 0, known.contains(this.club.pos(12, 2, 56)) ? 1 : 0, known.contains(this.club.pos(-12, 1, 40)) ? 1 : 0, known.size()};
		});
		check(walked[0] == 1 && walked[1] == 1 && walked[2] == 1 && walked[3] == 1 && walked[4] == 1, "one can walk down, and to the decks, the office and the bar: %d %d %d %d %d, %d steps", walked[0], walked[1], walked[2], walked[3], walked[4], walked[5]);
		for (int[] chest : new int[][] {{3, DOWN + 1, 9}, {-13, 2, 44}, {13, 2, 58}}) {
			BlockPos pos = this.club.pos(chest[0], chest[1], chest[2]);
			check(this.test.ask(level -> level.getBlockState(pos).is(Blocks.CHEST) && level.getBlockEntity(pos) != null), "a chest where it belongs: %s", pos.toShortString());
		}
	}

	private static boolean isRoom(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty() && level.getFluidState(pos).isEmpty();
	}

	// ---- The duel

	/** Face to face, two steps apart. */
	private void face() {
		this.until(Nightshade.Doing.CIRCLING, 300);
		this.go(0, DANCES);
		this.put(0, DANCES + 2);
		this.calm();
		this.heal();
		this.test.ask(level -> {
			DeathTest.poke(this.her(level), "rests", 200);
			Props.expose(DeathTest.player(level));
			return null;
		});
	}

	private float health() {
		return this.test.<Float>askPlayer(player -> player.getHealth());
	}

	private int struck(float below, int ticks) {
		return this.test.waitUntil(level -> DeathTest.player(level).getHealth() < below, ticks);
	}

	private void manners() {
		this.face();
		float guarded = this.strike(20);
		check(guarded > 4 && guarded < 8, "she sees most of it coming: 20 are %.1f", guarded);

		// One blow after the other, without waiting for anything
		this.face();
		int blows = 0;
		while (blows < 8 && this.of(Nightshade::doing, null) != Nightshade.Doing.RETURNING) {
			this.strike(4);
			this.test.stage.waitTicks(6);
			blows++;
		}
		check(blows == 3, "the third blow in a row is caught: %d", blows);
		int waited = this.struck(12, 30);
		check(waited >= 0, "and comes back: %.1f health left after %d ticks. %s", this.health(), waited, this.last());

		// In good time
		this.face();
		this.test.stage.waitTicks(20);
		this.strike(4);
		this.test.stage.waitTicks(30);
		this.strike(4);
		check(this.of(Nightshade::doing, null) == Nightshade.Doing.CIRCLING, "whoever takes their time is not");

		// A blow that nobody does anything about
		this.face();
		this.start(Nightshade.Doing.SLASHING);
		waited = this.struck(14, 60);
		check(waited >= 15, "a slash hits after %d ticks: %.1f health left", waited, this.health());

		// And one that somebody does
		this.face();
		this.start(Nightshade.Doing.SLASHING);
		waited = this.until(Nightshade::isFlashing, 40);
		check(waited >= 8, "her blade flashes after %d ticks", waited);
		this.test.stage.waitTicks(3);
		this.strike(4);
		check(this.of(Nightshade::doing, null) == Nightshade.Doing.REELING && !this.of(Nightshade::isFlashing, true), "a blow at that moment throws her off her feet");
		check(this.has("your_turn"), "advancement: your_turn");
		this.test.stage.waitTicks(20);
		check(this.health() == 20, "and nobody is hurt: %.1f", this.health());
		float open = this.strike(10);
		check(open > guarded, "10 are %.1f now", open);

		// Hammering away does not count.
		this.face();
		this.start(Nightshade.Doing.SLASHING);
		this.test.stage.waitTicks(9);
		this.strike(1);
		this.until(Nightshade::isFlashing, 40);
		this.strike(1);
		check(this.of(Nightshade::doing, null) != Nightshade.Doing.REELING, "hitting all the time is not the same as hitting at the right time");

		// A shield is not the way out either.
		this.calm();
		DeathTest.report("she said: %s", this.last());
	}

	private void arrows() {
		this.face();
		this.go(0, DANCES - 5);
		float before = this.of(Nightshade::getHealth, 0F);
		BlockPos from = this.club.pos(0, 2, DANCES - 4);
		BlockPos to = this.club.pos(0, 2, DANCES + 2);
		this.test.command("summon minecraft:arrow %.2f %.2f %.2f {Motion:[%.2fd,0.05d,%.2fd],damage:2.0d}", from.getX() + 0.5, from.getY() + 0.2, from.getZ() + 0.5, (to.getX() - from.getX()) * 0.25, (to.getZ() - from.getZ()) * 0.25);
		this.test.ask(level -> {
			level.getEntitiesOfClass(Projectile.class, new AABB(this.stage, this.stage).inflate(20)).forEach(one -> one.setOwner(DeathTest.player(level)));
			return null;
		});
		int waited = this.struck(20, 60);
		check(waited >= 0, "an arrow comes back after %d ticks: %.1f health left", waited, this.health());
		check(this.of(Nightshade::getHealth, 0F) == before, "and does nothing to her");
		check(this.has("no_returns"), "advancement: no_returns. %s", this.last());
		this.test.command("kill @e[type=minecraft:arrow]");
	}

	/** Lets her do what she likes for a while, and writes down what that is. */
	private void dance(int ticks, Set<Nightshade.Doing> everything) {
		Set<Nightshade.Doing> seen = EnumSet.noneOf(Nightshade.Doing.class);
		int[][] spots = {{0, 37}, {4, 41}, {-3, 46}, {-6, 38}, {5, 45}, {1, 42}};
		double furthest = 0;
		int most = 0;
		int landings = 0;
		int hits = 0;
		double high = 0;
		int floating = 0;
		int outside = 0;
		// From wall to wall, with the stage
		AABB hall = new AABB(Vec3.atCenterOf(this.club.pos(-13, 1, 29)), Vec3.atCenterOf(this.club.pos(13, 8, 58))).inflate(0.5);
		boolean isOnBeat = true;
		int i = 0;
		for (; i < ticks || i < ticks * 4 && !seen.containsAll(everything); i++) {
			if (i % 70 == 0) {
				int[] spot = spots[i / 70 % spots.length];
				this.go(spot[0], spot[1]);
				if (i / 70 % 4 == 3 && everything.contains(Nightshade.Doing.STOMPING)) {
					// Up on the stage, where there is no dance floor to warn anybody
					BlockPos up = this.club.pos(4, 2, DECKS - 2);
					this.test.command("tp @a %.2f %d %.2f", up.getX() + 0.5, up.getY(), up.getZ() + 0.5);
				}
			}
			double[] now = this.test.ask(level -> {
				Nightshade one = this.her(level);
				ServerPlayer player = DeathTest.player(level);
				boolean isHit = player.getHealth() < 20;
				this.heal(player);
				if (one == null) {
					return null;
				}
				one.setHealth(one.getMaxHealth() * (4 - one.round()) / 3);
				int since = (int) DeathTest.peek(one, "since");
				boolean isLanding = one.doing() == Nightshade.Doing.STOMPING && since > 0 && since % 20 == 0;
				return new double[] {
					one.doing().ordinal(), Math.sqrt(one.distanceToSqr(this.stage)), isLanding ? 1 : 0, ((int) DeathTest.peek(one, "sung") - since) % 20, isLanding ? one.getY() - this.stage.y : 0, isHit ? 1 : 0, isLanding && level.noCollision(one, one.getBoundingBox().move(0, -0.6, 0)) ? 1 : 0, hall.contains(one.position()) ? 0 : 1
				};
			});
			if (now == null) {
				check(false, "she is gone");
				return;
			}
			Nightshade.Doing doing = Nightshade.Doing.values()[(int) now[0]];
			seen.add(doing);
			furthest = Math.max(furthest, now[1]);
			outside += (int) now[7];
			landings += (int) now[2];
			if (doing == Nightshade.Doing.STOMPING) {
				isOnBeat &= now[3] == 0;
				high = Math.max(high, now[4]);
				floating += (int) now[6];
				most = Math.max(most, this.hot());
			}
			hits += (int) now[5];
			this.test.stage.waitTick();
		}
		check(seen.containsAll(everything), "in %d ticks she did %s, and hit %d times", i, seen, hits);
		check(hits > 0, "whoever does nothing gets hit");
		check(outside == 0, "she never leaves the hall, and got %.1f away from the middle", furthest);
		if (everything.contains(Nightshade.Doing.STOMPING)) {
			check(landings > 3 && isOnBeat, "%d landings, all of them on the beat", landings);
			check(floating == 0, "%d of them in thin air, and the highest %.2f above the dance floor", floating, high);
			check(most > 8 && most < 50, "%d tiles at once say where", most);
		}
	}

	/** So many blows, each when she has forgotten the last one, until the bell rings. */
	private int wear() {
		int round = this.of(Nightshade::round, 0);
		int blows = 0;
		while (blows < 60 && this.of(one -> one.round() == round && one.doing() != Nightshade.Doing.YIELDING && one.doing() != Nightshade.Doing.SPLITTING, false)) {
			this.calm();
			this.strike(500);
			this.heal();
			this.test.stage.waitTick();
			blows++;
		}
		return blows;
	}

	private void rounds() {
		this.dance(500, EnumSet.of(Nightshade.Doing.CIRCLING, Nightshade.Doing.SLASHING, Nightshade.Doing.HOOKING));
		int blows = this.wear();
		check(blows >= 3 && blows < 30, "the first round takes at least %d of the hardest blows", blows);
		check(this.of(one -> one.doing() == Nightshade.Doing.SPLITTING && one.song() == Song.SILENCE && one.round() == 2, false), "then the music stops: %s", this.last());
		check(this.strike(500) == 0, "nobody strikes before the bell");
		int waited = this.until(Nightshade.Doing.CIRCLING, 100);
		check(waited >= 30 && this.of(one -> one.song() == Song.CURFEW && Math.abs(one.getHealth() - one.getMaxHealth() * 2 / 3) < 1, false), "after %d ticks it goes on, with two sickles and two thirds of her health", waited);
		this.dance(500, EnumSet.of(Nightshade.Doing.CIRCLING, Nightshade.Doing.FLURRYING));
		this.wear();
		check(this.of(Nightshade::round, 0) == 3, "the last round: %s", this.last());
		this.until(Nightshade.Doing.CIRCLING, 100);
		this.dance(900, EnumSet.of(Nightshade.Doing.CIRCLING, Nightshade.Doing.FLURRYING, Nightshade.Doing.STOMPING));
	}

	private void leaving() {
		this.test.command("gamemode spectator @a");
		this.test.go(Vec3.atBottomCenterOf(this.club.pos(0, 6, DANCES)));
		int waited = this.until(Nightshade::isLeaning, 400);
		check(waited >= 0, "with nobody left she goes back to her decks, after %d ticks", waited);
		check(this.of(one -> one.getHealth() == one.getMaxHealth() && one.blockPosition().equals(this.club.pos(0, 2, DECKS)) && one.song() == Song.BELLADONNA, false), "in full health, and plays what she played before: %s", this.of(one -> one.getHealth() + " at " + one.blockPosition().toShortString(), "gone"));
		check(this.of(one -> !((ServerBossEvent) DeathTest.peek(one, "bar")).isVisible(), false), "her health is no longer shown");
		this.test.stage.waitTicks(30);
		check(this.hot() == 0, "nothing glows red any more: %d", this.hot());
	}

	/** Goes far away, and waits until the world has put everything here away. */
	private void away(Vec3 to) {
		Nightshade one = this.test.ask(this::her);
		this.test.command("gamemode spectator @a");
		this.test.go(to);
		int waited = -1;
		for (int i = 0; i < 1200 && waited < 0; i++) {
			if (i % 20 == 19) {
				this.test.game.computeOnServer(server -> server.saveAllChunks(true, true, false));
			}
			waited = this.test.ask(level -> one.isRemoved()) ? i : -1;
			this.test.stage.waitTick();
		}
		check(waited >= 0, "she is put away after %d ticks", waited);
	}

	private void reloaded() {
		this.test.command("gamemode survival @a");
		this.go(0, DANCES);
		this.until(Nightshade.Doing.CIRCLING, 200);
		this.strike(20);
		this.away(this.stage.add(900, 120, 0));
		this.test.go(Vec3.atBottomCenterOf(this.club.pos(0, 6, DANCES)));
		int waited = this.until(Nightshade::isLeaning, 700);
		check(waited >= 0 && this.of(one -> one.getHealth() == one.getMaxHealth() && one.isHost(), false), "whoever comes back later finds her at her decks, after %d ticks", waited);
	}

	private void winning() {
		this.test.command("gamemode survival @a");
		this.test.hold(ItemStack.EMPTY);
		this.go(0, DANCES);
		for (int round = 1; round <= 3; round++) {
			this.until(Nightshade.Doing.CIRCLING, 200);
			this.wear();
		}
		int waited = this.until(Nightshade.Doing.YIELDING, 10);
		check(waited >= 0, "after three rounds she gives in, and does not die of it: %s", this.last());
		this.test.stage.waitTicks(4);
		check(this.lying(Content.SICKLE) + this.carried(Content.SICKLE) == 2 && this.lying(Content.PLATFORM_BOOTS) + this.carried(Content.PLATFORM_BOOTS) == 1, "two sickles and a pair of boots");
		check(this.has("nightshade"), "advancement: nightshade");
		this.test.command("gamemode spectator @a");
		this.test.ask(level -> {
			DeathTest.poke(this.her(level), "since", 140);
			return null;
		});
		this.test.stage.waitTicks(40);
		check(this.of(one -> one.doing() == Nightshade.Doing.YIELDING, false) && this.carried(Content.PHONE_NUMBER) == 0, "with nobody there to take her number, she waits");
		this.test.command("gamemode survival @a");
		waited = this.until(Nightshade::isHosting, 200);
		this.test.stage.waitTicks(3);
		check(waited >= 0 && this.carried(Content.PHONE_NUMBER) == 1, "then she writes it down, after %d ticks: %s", waited, this.last());
		check(this.of(one -> one.getHealth() == one.getMaxHealth() && one.song() == Song.BELLADONNA && one.blockPosition().equals(this.club.pos(0, 2, DECKS)), false), "and goes back to work");
	}

	private void afterwards() {
		this.go(0, DANCES);
		this.test.stage.waitTicks(40);
		check(this.of(Nightshade::isHosting, false), "from now on people may dance");
		String said = this.test.heard(() -> this.strike(20));
		check(this.of(one -> one.isHosting() && one.getHealth() == one.getMaxHealth(), false), "she has nothing left to prove: %s", said);
		this.go(0, DECKS - 4);
		said = this.test.heard(() -> this.test.ask(level -> {
			Props.click(DeathTest.player(level), this.her(level));
			return null;
		}));
		check(!said.isEmpty() && this.of(Nightshade::isHosting, false), "she likes to talk: %s", said);
		this.test.hold(new ItemStack(Content.PHONE_NUMBER));
		said = this.test.heard(this::use);
		check(this.carried(Content.PHONE_NUMBER) == 1, "nobody has to call her who is standing right there: %s", said);
		this.test.hold(new ItemStack(Content.FLYER, 2));
		this.test.ask(level -> {
			Props.click(DeathTest.player(level), this.her(level));
			return null;
		});
		this.test.stage.waitTicks(3);
		check(this.carried(Content.FLYER) == 1 && this.of(Nightshade::doing, null) == Nightshade.Doing.RISING, "a flyer gets one a rematch: %s", this.last());

		// Morning
		this.test.command("gamemode spectator @a");
		this.until(Nightshade::isLeaning, 400);
		this.time(3000);
		this.test.stage.waitTicks(100);
		check(this.of(one -> !one.isOpen() && one.song() == Song.SILENCE, false) && this.lit() == 0, "in the morning she closes: %d lights", this.lit());
		this.test.command("kill @e[type=tilldeath:nightshade]");
		check(this.test.waitUntil(level -> this.her(level) == null, 60) >= 0, "even she cannot argue with /kill");
	}

	// ---- At home

	private BlockPos spot(int x, int y, int z) {
		return BlockPos.containing(this.stage.add(x, y, z));
	}

	private void stand(double x, double z) {
		this.test.command("tp @a %.2f %d %.2f 0 0", this.stage.x + x, FLOOR, this.stage.z + z);
		this.test.stage.waitTicks(4);
	}

	private void clean() {
		int x = (int) Math.floor(this.stage.x);
		int z = (int) Math.floor(this.stage.z);
		this.test.command("fill %d %d %d %d %d %d minecraft:air", x - 20, FLOOR, z - 20, x + 20, FLOOR + 8, z + 20);
		this.test.command("fill %d %d %d %d %d %d minecraft:deepslate_tiles", x - 24, FLOOR - 1, z - 24, x + 24, FLOOR - 1, z + 24);
		this.test.ask(level -> {
			level.getEntitiesOfClass(Entity.class, new AABB(this.stage, this.stage).inflate(90, 60, 90), one -> !(one instanceof ServerPlayer)).forEach(Entity::discard);
			ServerPlayer player = DeathTest.player(level);
			player.removeAllEffects();
			this.heal(player);
			return null;
		});
		this.test.stage.waitTicks(2);
	}

	void home() {
		this.test.command("gamemode spectator @a");
		this.time(3000);
		this.stage = new Vec3(900.5, FLOOR, 900.5);
		this.test.goTo(false, this.stage.add(0, 1, 0));
		int waited = this.test.waitUntil(level -> level.hasChunk(58, 58) && level.hasChunk(54, 54) && level.isPositionEntityTicking(this.spot(-9, 0, -9)) && level.isPositionEntityTicking(this.spot(20, 0, 20)), 1200);
		check(waited >= 0, "the game looks after this place, after %d ticks", waited);
		this.clean();
		this.test.command("gamemode survival @a");
		this.fittings();
		this.decks();
		this.boots();
		this.sickles();
		this.night();
		this.rematch();
		this.flyer();
	}

	private Mob husk(double x, double z) {
		return this.test.ask(level -> {
			Mob mob = Props.husk(level);
			Props.put(mob, this.stage.add(x, 0, z));
			mob.setPersistenceRequired();
			level.addFreshEntity(mob);
			mob.removeFreeWill();
			return mob;
		});
	}

	/** What a club is made of. */
	private void fittings() {
		BlockPos tile = this.spot(0, -1, 3);
		this.test.ask(level -> level.setBlockAndUpdate(tile, Content.DANCE_FLOOR.defaultBlockState()));
		this.test.hold(ItemStack.EMPTY);
		this.stand(0, 0);
		int hue = this.at(tile).getValue(DanceFloor.HUE);
		this.useOn(tile);
		check(this.at(tile).getValue(DanceFloor.HUE) == (hue + 1) % 4, "a click changes the color of a tile");
		this.stand(0, 3);
		check(this.at(tile).getValue(DanceFloor.LIGHT) == DanceFloor.Light.STEPPED, "it lights up under whoever stands on it");
		this.stand(0, 0);
		int waited = this.test.waitUntil(level -> level.getBlockState(tile).getValue(DanceFloor.LIGHT) == DanceFloor.Light.OFF, 40);
		check(waited >= 0, "and goes out again after %d ticks", waited);
		this.test.ask(level -> level.setBlockAndUpdate(tile.below(), Blocks.REDSTONE_BLOCK.defaultBlockState()));
		this.test.stage.waitTicks(3);
		check(this.at(tile).getValue(DanceFloor.LIGHT) == DanceFloor.Light.ON, "with redstone it stays on");
		this.test.ask(level -> level.setBlockAndUpdate(tile.below(), Blocks.STONE.defaultBlockState()));
		this.test.stage.waitTicks(3);
		check(this.at(tile).getValue(DanceFloor.LIGHT) == DanceFloor.Light.OFF, "until that is gone");

		BlockPos tube = this.spot(2, 0, 3);
		BlockPos sign = this.spot(-2, 0, 3);
		this.test.ask(level -> {
			level.setBlockAndUpdate(tube, Content.NEON_TUBE.defaultBlockState());
			level.setBlockAndUpdate(sign.south(), Blocks.STONE.defaultBlockState());
			return level.setBlockAndUpdate(sign, Content.NEON_SIGN.defaultBlockState());
		});
		this.useOn(tube);
		check(!this.at(tube).getValue(Neon.LIT), "a tube has a switch");
		this.useOn(sign);
		check(this.at(sign).getValue(NeonSign.MOTIF) == NeonSign.Motif.HEART && this.at(sign).getValue(Neon.LIT), "a sign has more than one picture");
		this.sneak(true);
		this.useOn(sign);
		this.sneak(false);
		check(!this.at(sign).getValue(Neon.LIT), "and a switch as well");

		// Three wide and three high, hung from below
		this.test.hold(new ItemStack(Content.VELVET_CURTAIN, 9));
		this.test.ask(level -> {
			for (int x = 0; x < 9; x++) {
				level.setBlockAndUpdate(this.spot(5 + x % 3, x / 3, 5), Content.VELVET_CURTAIN.defaultBlockState());
			}
			return null;
		});
		this.test.stage.waitTicks(3);
		check(this.at(this.spot(6, 2, 5)).getValue(VelvetCurtain.TOP) && !this.at(this.spot(6, 1, 5)).getValue(VelvetCurtain.TOP) && !this.at(this.spot(6, 0, 5)).getValue(VelvetCurtain.TOP), "only the highest part of a curtain has the rail");
		this.test.hold(ItemStack.EMPTY);
		this.useOn(this.spot(5, 0, 5));
		check(this.test.ask(level -> {
			boolean isOpen = true;
			for (int x = 0; x < 9; x++) {
				isOpen &= level.getBlockState(this.spot(5 + x % 3, x / 3, 5)).getValue(VelvetCurtain.OPEN);
			}
			return isOpen;
		}), "all of it is drawn at once");

		BlockPos speaker = this.spot(-6, 0, 6);
		Mob husk = this.husk(-6, 4);
		this.test.ask(level -> level.setBlockAndUpdate(speaker, Content.SPEAKER.defaultBlockState().setValue(Speaker.FACING, Direction.NORTH)));
		this.test.stage.waitTicks(20);
		double before = husk.getZ();
		this.test.ask(level -> level.setBlockAndUpdate(speaker.above(), Blocks.REDSTONE_BLOCK.defaultBlockState()));
		check(this.at(speaker).getValue(Speaker.POWERED), "a speaker thumps when it is told to");
		this.test.stage.waitTicks(10);
		check(before - husk.getZ() > 0.3, "and whoever stands in front of it moves %.1f blocks", before - husk.getZ());
		this.clean();
	}

	private void fill(int x0, int z0, int x1, int z1, String what) {
		BlockPos one = this.spot(x0, -1, z0);
		BlockPos other = this.spot(x1, -1, z1);
		this.test.command("fill %d %d %d %d %d %d %s", one.getX(), one.getY(), one.getZ(), other.getX(), other.getY(), other.getZ(), what);
	}

	/** A club of one's own */
	private void decks() {
		BlockPos decks = this.spot(0, 0, 8);
		this.test.ask(level -> level.setBlockAndUpdate(decks, Content.TURNTABLE.defaultBlockState()));
		this.stand(0, 4);
		this.test.hold(new ItemStack(Content.FLYER, 2));
		String said = this.test.heard(() -> this.useOn(decks));
		check(this.carried(Content.FLYER) == 2 && !said.isEmpty() && this.test.ask(this::her) == null, "by day nobody comes: %s", said);
		this.time(18000);
		said = this.test.heard(() -> this.useOn(decks));
		check(this.carried(Content.FLYER) == 2 && said.contains("dance") && this.test.ask(this::her) == null, "and not without a floor: %s", said);
		this.fill(-4, -6, 4, 2, "tilldeath:dance_floor");
		this.useOn(decks);
		this.test.stage.waitTicks(3);
		check(this.carried(Content.FLYER) == 1 && this.of(one -> one.isHost() && one.doing() == Nightshade.Doing.RISING && one.isOpen(), false), "a floor and a flyer are enough: %s", this.last());
		check(this.of(one -> one.distanceToSqr(Vec3.atBottomCenterOf(this.spot(0, 0, -2))) < 4, false), "she stands in the middle of it: %s", this.of(one -> one.blockPosition().toShortString(), "nowhere"));
		said = this.test.heard(() -> this.useOn(decks));
		check(this.carried(Content.FLYER) == 1, "one of her is enough: %s", said);
		this.test.command("gamemode spectator @a");
		int waited = this.until(Nightshade::isLeaning, 400);
		check(waited >= 0 && this.of(Nightshade::song, null) == Song.BELLADONNA, "with nobody to fight she puts on a record, after %d ticks", waited);
		this.time(3000);
		waited = this.test.waitUntil(level -> this.her(level) == null, 60);
		this.test.stage.waitTicks(3);
		check(waited >= 0, "and she does not stay for breakfast: %s", this.last());
		this.test.command("gamemode survival @a");
		this.stand(0, 0);
		this.clean();
	}

	/** People move on their own computer, so that is where it counts. */
	private float step() {
		return this.test.stage.<Float>computeOnClient(client -> client.player.maxUpStep());
	}

	private void boots() {
		this.test.hold(new ItemStack(Content.PLATFORM_BOOTS));
		float bare = this.step();
		this.use();
		this.test.stage.waitTicks(3);
		check(this.test.askPlayer(player -> player.getItemBySlot(EquipmentSlot.FEET).is(Content.PLATFORM_BOOTS)), "the boots go on with one click");
		float step = this.step();
		this.test.stage.runOnClient(client -> client.options.keyShift.setDown(true));
		this.test.stage.waitTicks(4);
		float careful = this.step();
		this.test.stage.runOnClient(client -> client.options.keyShift.setDown(false));
		this.test.stage.waitTicks(4);
		check(bare < 1 && step >= 1 && careful < 1, "a step is %.1f blocks high now, %.1f before, and %.1f for those who watch where they go", step, bare, careful);

		Mob husk = this.husk(0, 3);
		this.test.stage.waitTicks(20);
		this.heal();
		this.test.command("tp @a %.2f %d %.2f", this.stage.x, FLOOR + 9, this.stage.z + 3);
		int waited = this.test.waitUntil(level -> husk.getHealth() < husk.getMaxHealth(), 60);
		check(waited >= 0, "whoever is landed on loses %.1f, after %d ticks", husk.getMaxHealth() - husk.getHealth(), waited);
		this.test.waitUntil(level -> DeathTest.player(level).onGround(), 60);
		this.test.stage.waitTicks(5);
		check(this.health() > 18, "and breaks the fall: %.1f health left", this.health());
		check(this.has("made_for_walking"), "advancement: made_for_walking");
		this.test.askPlayer(player -> {
			player.getInventory().clearContent();
			return null;
		});
		this.clean();
	}

	/** Somebody strikes, and something may be in the way of that. */
	private float blow(Mob by, float damage) {
		return this.test.ask(level -> {
			ServerPlayer player = DeathTest.player(level);
			Props.expose(player);
			this.heal(player);
			Game.hurt(level, player, level.damageSources().mobAttack(by), damage);
			return 20 - player.getHealth();
		});
	}

	private void sickles() {
		this.stand(0, 0);
		Mob husk = this.husk(0, 2);
		this.test.hold(new ItemStack(Content.SICKLE));
		this.test.stage.waitTicks(20);
		check(this.blow(husk, 6) > 3, "a sickle does nothing by itself");
		this.use();
		this.test.stage.waitTicks(2);
		float lost = this.blow(husk, 6);
		check(lost == 0 && this.test.ask(level -> husk.getActiveEffects().stream().anyMatch(effect -> effect.getDescriptionId().equals("effect.minecraft.slowness"))), "raised just in time it catches the blow, and whoever struck it staggers: %.1f", lost);
		this.test.stage.waitTicks(30);
		check(this.test.askPlayer(player -> !Props.isResting(player, player.getMainHandItem())), "then it can be raised again");
		this.use();
		this.test.stage.waitTicks(14);
		lost = this.blow(husk, 6);
		check(lost > 3, "but not for long: %.1f", lost);
		this.test.stage.waitTicks(20);
		this.stand(0, 0);
		this.test.ask(level -> {
			Props.put(husk, this.stage.add(0, 0, -2));
			return null;
		});
		this.use();
		this.test.stage.waitTicks(2);
		lost = this.blow(husk, 6);
		check(lost > 3, "nor against anybody behind: %.1f", lost);
		this.stand(0, 0);
		this.test.ask(level -> {
			DeathTest.player(level).setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Content.SICKLE));
			Props.put(husk, this.stage.add(0, 0, 2));
			return null;
		});
		this.test.stage.waitTicks(30);
		this.use();
		this.test.stage.waitTicks(12);
		lost = this.blow(husk, 6);
		check(lost == 0, "two of them last longer: %.1f", lost);
		check(this.test.askPlayer(player -> player.getMainHandItem().getDamageValue()) > 0, "and wear down");
		this.test.askPlayer(player -> {
			player.getInventory().clearContent();
			return null;
		});
		this.clean();
	}

	/** One night, as agreed */
	private void night() {
		this.stand(0, 0);
		this.test.hold(new ItemStack(Content.PHONE_NUMBER, 3));
		this.time(3000);
		String said = this.test.heard(this::use);
		check(this.carried(Content.PHONE_NUMBER) == 3 && this.test.ask(this::her) == null, "by day nobody answers: %s", said);
		this.time(18000);
		this.test.stage.waitTicks(45);
		this.use();
		this.test.stage.waitTicks(3);
		check(this.carried(Content.PHONE_NUMBER) == 2 && this.of(one -> one.isSiding() && !one.isHost(), false), "by night she comes: %s", this.last());
		check(this.has("speed_dial"), "advancement: speed_dial");
		this.test.stage.waitTicks(45);
		said = this.test.heard(this::use);
		check(this.carried(Content.PHONE_NUMBER) == 2 && this.test.ask(level -> this.all(level).size()) == 1, "once: %s", said);
		said = this.test.heard(() -> this.strike(20));
		check(this.of(one -> one.isSiding() && one.getHealth() == one.getMaxHealth(), false), "friends do not count: %s", said);

		// Somebody else
		Mob husk = this.husk(3, 7);
		int waited = this.test.waitUntil(level -> {
			// Her blows carry it off. One with a will of its own would walk back.
			if (husk.isAlive() && husk.distanceTo(DeathTest.player(level)) > 12) {
				Props.put(husk, this.stage.add(3, 0, 7));
			}
			return !husk.isAlive();
		}, 400);
		check(waited >= 0, "whoever bothers her friends does not live long: %d ticks", waited);
		this.test.ask(level -> {
			Widow widow = Game.settle(level, Content.WIDOW, this.spot(-4, 0, 9), 180, one -> {
			});
			DeathTest.call(widow, "begin", Widow.Doing.STALKING);
			return null;
		});
		// The Widow feeds on whoever stands around like this, so what counts is what is taken from her, not what she has left.
		float[] widows = {0, 0};
		waited = this.test.waitUntil(level -> {
			this.heal(DeathTest.player(level));
			level.getEntitiesOfClass(Widow.class, new AABB(this.stage, this.stage).inflate(40)).forEach(widow -> {
				widows[1] += Math.max(0, widows[0] - widow.getHealth());
				widows[0] = widow.getHealth();
			});
			return widows[1] > 20;
		}, 900);
		check(waited >= 0, "not even the Widow frightens her, who has lost %.0f after %d ticks: %s", widows[1], waited, this.test.told.stream().filter(one -> one.contains("Countess")).findFirst().orElse("nothing"));
		this.test.command("kill @e[type=tilldeath:widow]");
		this.test.command("kill @e[type=minecraft:item]");

		// She keeps up, here and elsewhere.
		this.stand(60, 0);
		this.test.command("gamemode creative @a");
		this.test.command("fill %d %d %d %d %d %d minecraft:stone", (int) this.stage.x + 50, FLOOR - 1, (int) this.stage.z - 9, (int) this.stage.x + 70, FLOOR - 1, (int) this.stage.z + 9);
		this.stand(60, 0);
		waited = this.test.waitUntil(level -> level.getEntitiesOfClass(Nightshade.class, DeathTest.player(level).getBoundingBox().inflate(10)).size() == 1, 200);
		check(waited >= 0, "she keeps up with whoever is in a hurry: %d ticks", waited);
		this.test.goToNether(new Vec3(112, 200, 112));
		this.test.command("fill 104 198 104 120 198 120 minecraft:obsidian");
		this.test.goToNether(new Vec3(112, 199, 112));
		waited = this.test.waitUntil(level -> level.dimension() == Level.NETHER && level.getEntitiesOfClass(Nightshade.class, DeathTest.player(level).getBoundingBox().inflate(10)).size() == 1, 400);
		check(waited >= 0, "even into another world: %d ticks", waited);
		this.test.goTo(false, this.stage.add(0, 0.1, 0));
		waited = this.test.waitUntil(level -> level.dimension() == Level.OVERWORLD && this.all(level).size() == 1, 400);
		check(waited >= 0, "and back: %d ticks", waited);
		this.test.command("gamemode survival @a");
		this.stand(0, 0);

		// The night is over.
		this.test.ask(level -> {
			DeathTest.poke(this.her(level), "left", 1202);
			return null;
		});
		this.test.stage.waitTicks(8);
		DeathTest.report("she said: %s", this.last());
		this.test.ask(level -> {
			DeathTest.poke(this.her(level), "left", 20);
			return null;
		});
		waited = this.test.waitUntil(level -> this.her(level) == null, 60);
		this.test.stage.waitTicks(3);
		check(waited >= 0, "after that she leaves: %s", this.last());
		this.clean();
	}

	private void rematch() {
		this.test.hold(ItemStack.EMPTY);
		this.stand(0, 0);
		this.test.command("spawnpoint @a %d %d %d", (int) this.stage.x, FLOOR, (int) this.stage.z);
		check(this.test.askPlayer(player -> Game.bed(player)) != null, "she knows where people sleep");
		check(this.test.ask(level -> Nightshade.drop(level, DeathTest.player(level))), "one evening she is outside: %s", this.last());
		check(!this.test.ask(level -> Nightshade.drop(level, DeathTest.player(level))), "but not twice at the same time");
		int waited = this.until(one -> (boolean) DeathTest.peek(one, "hasAsked"), 400);
		this.test.stage.waitTicks(3);
		check(waited >= 0, "she comes closer, after %d ticks: %s", waited, this.last());
		this.test.stage.waitTicks(60);
		check(this.of(one -> one.doing() == Nightshade.Doing.VISITING && one.song() == Song.SILENCE, false), "and does nothing to anybody who does not want to");
		this.strike(1);
		check(this.of(one -> one.doing() == Nightshade.Doing.RISING && !one.isHost(), false), "whoever strikes first has agreed");
		for (int round = 1; round <= 3; round++) {
			this.until(Nightshade.Doing.CIRCLING, 200);
			this.wear();
		}
		waited = this.until(Nightshade.Doing.YIELDING, 10);
		this.test.stage.waitTicks(3);
		check(waited >= 0 && this.lying(Content.SICKLE) + this.carried(Content.SICKLE) == 0 && this.has("rematch"), "this time she keeps her sickles. advancement: rematch");
		waited = this.test.waitUntil(level -> this.her(level) == null, 400);
		this.test.stage.waitTicks(3);
		check(waited >= 0 && this.carried(Content.PHONE_NUMBER) == 1, "but not her number, and then she leaves: %s", this.last());
		this.clean();

		// Somebody runs away from it.
		this.test.ask(level -> Nightshade.drop(level, DeathTest.player(level)));
		this.strike(1);
		this.until(Nightshade.Doing.CIRCLING, 200);
		this.test.command("gamemode spectator @a");
		waited = this.test.waitUntil(level -> this.her(level) == null, 400);
		this.test.stage.waitTicks(3);
		check(waited >= 0, "whoever gives up has lost: %s", this.last());
		this.test.command("gamemode survival @a");
		this.stand(0, 0);
		this.test.ask(level -> Nightshade.drop(level, DeathTest.player(level)));
		this.time(3000);
		waited = this.test.waitUntil(level -> this.her(level) == null, 60);
		this.test.stage.waitTicks(3);
		check(waited >= 0, "and in the morning she is gone: %s", this.last());
		this.clean();
	}

	private void flyer() {
		this.test.command("gamemode creative @a");
		this.test.hold(new ItemStack(Content.FLYER));
		this.test.stage.waitTicks(70);
		BlockPos there = this.test.ask(level -> Props.nearest(level, DeathTest.player(level).blockPosition(), 60, "club"));
		String said = this.test.heard(this::use);
		if (check(there != null, "there is a club to go to")) {
			int far = (int) this.test.askPlayer(player -> Math.hypot(there.getX() + 0.5 - player.getX(), there.getZ() + 0.5 - player.getZ())).doubleValue();
			check(said.replace(",", "").replace(".", "").contains(String.valueOf(far)), "it is %d blocks away: %s", far, said);
		}
		this.test.command("gamemode spectator @a");
	}
}
