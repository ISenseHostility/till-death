package isensehostility.tilldeath.test;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Song;
import isensehostility.tilldeath.block.CreepingRose;
import isensehostility.tilldeath.block.FlowerStall;
import isensehostility.tilldeath.block.PrizeRose;
import isensehostility.tilldeath.creature.Florist;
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
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Tramples on the Florist's flower beds, loses an argument, wins one, and goes shopping. */
final class Garden {
	/** From the front door to the middle of the dome, as in Greenhouse. */
	static final int MIDDLE = 21;
	private static final int FLOOR = 200;

	private final DeathTest test;
	private Frame house;
	/** Where to look for her. */
	private Vec3 stage = Vec3.ZERO;

	Garden(DeathTest test) {
		this.test = test;
	}

	private static boolean check(boolean good, String what, Object... values) {
		return DeathTest.check(good, what, values);
	}

	// ---- What every part needs

	private Florist her(ServerLevel level) {
		return level.getEntitiesOfClass(Florist.class, new AABB(this.stage, this.stage).inflate(60), Entity::isAlive).stream().findFirst().orElse(null);
	}

	private <R> R of(Function<Florist, R> what, R without) {
		return this.test.ask(level -> {
			Florist florist = this.her(level);
			return florist == null ? without : what.apply(florist);
		});
	}

	private int until(Predicate<Florist> what, int ticks) {
		return this.test.waitUntil(level -> {
			this.heal(DeathTest.player(level));
			Florist florist = this.her(level);
			return florist != null && what.test(florist);
		}, ticks);
	}

	private void heal(ServerPlayer player) {
		if (player.isAlive()) {
			player.setHealth(player.getMaxHealth());
			player.getFoodData().setFoodLevel(20);
		}
	}

	private void begin(Florist.Doing doing) {
		this.test.ask(level -> {
			DeathTest.call(this.her(level), "begin", doing);
			return null;
		});
	}

	private void go(int across, int deep) {
		BlockPos to = this.house.pos(across, 1, deep);
		this.test.command("tp @a %.2f %d %.2f", to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
		this.test.stage.waitTicks(2);
	}

	/** Puts her somewhere, as if she had walked there. */
	private void put(int across, int deep) {
		BlockPos to = this.house.pos(across, 1, deep);
		this.test.ask(level -> {
			this.her(level).teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
			return null;
		});
	}

	/** Hits her once, and says how much that took. */
	private float loss(float damage) {
		return this.test.ask(level -> {
			Florist florist = this.her(level);
			Props.expose(florist);
			float before = florist.getHealth();
			Game.hurt(level, florist, level.damageSources().playerAttack(DeathTest.player(level)), damage);
			return before - florist.getHealth();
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

	private List<BlockPos> roses() {
		return this.test.ask(level -> {
			List<BlockPos> found = new ArrayList<>();
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(this.stage).offset(-26, -4, -26), BlockPos.containing(this.stage).offset(26, 6, 26))) {
				if (level.getBlockState(pos).is(Content.CREEPING_ROSE)) {
					found.add(pos.immutable());
				}
			}
			return found;
		});
	}

	private String ages() {
		return this.test.ask(level -> {
			Map<String, Integer> ages = new TreeMap<>();
			for (BlockPos pos : this.roses()) {
				BlockState state = level.getBlockState(pos);
				if (state.is(Content.CREEPING_ROSE)) {
					ages.merge(state.getValue(CreepingRose.AGE).getSerializedName(), 1, Integer::sum);
				}
			}
			return ages.toString();
		});
	}

	private void use() {
		this.test.askPlayer(player -> player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND));
	}

	private void useOn(BlockPos pos) {
		this.test.askPlayer(player -> player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false)));
	}

	void run() {
		this.visit();
		this.home();
	}

	/** How far people have to walk, and how long the game thinks about it. */
	void way() {
		this.test.command("gamemode spectator @a");
		this.test.goToNether(new Vec3(8, 140, 8));
		List<Integer> far = new ArrayList<>();
		double worst = 0;
		for (int i = 0; i < 24; i++) {
			BlockPos from = new BlockPos((i % 6 - 3) * 1900 + 300, 64, (i / 6 - 2) * 2300 + 100);
			long before = System.nanoTime();
			BlockPos there = this.test.ask(level -> Props.nearest(level, from, 60, "greenhouse"));
			worst = Math.max(worst, (System.nanoTime() - before) / 1e9);
			far.add(there == null ? 9999 : (int) Math.sqrt(from.distToLowCornerSqr(there.getX(), from.getY(), there.getZ())));
		}
		far.sort(null);
		check(far.get(11) < 700 && far.get(22) < 1500, "greenhouses are this far away: %s", far);
		check(worst < 4, "and nobody waits longer than %.2f s for an answer", worst);
	}

	// ---- Her greenhouse

	private void visit() {
		this.test.command("gamemode spectator @a");
		this.house = this.test.greenhouse(5, new BlockPos(300, 64, 300));
		if (this.house == null) {
			return;
		}
		this.stage = Vec3.atBottomCenterOf(this.house.pos(0, 1, MIDDLE));
		this.test.go(Vec3.atBottomCenterOf(this.house.pos(0, 8, MIDDLE)));
		check(this.until(florist -> true, 400) >= 0, "the Florist is there");
		check(this.of(Florist::isTending, false) && this.of(Florist::song, Song.SILENCE) == Song.POTPOURRI, "she tends her roses, and something plays: %s", this.of(Florist::song, Song.SILENCE));
		check(this.test.ask(level -> level.getEntitiesOfClass(Florist.class, new AABB(this.stage, this.stage).inflate(80)).size()) == 1, "there is only one of her");
		this.soundness();

		// In through the door
		this.test.command("gamemode creative @a");
		this.go(0, 18);
		this.test.stage.waitTicks(25);
		this.loss(20);
		check(this.of(one -> one.isTending() && one.getHealth() == one.getMaxHealth(), false), "nobody in creative can annoy her");
		this.go(0, 2);
		this.test.command("gamemode survival @a");
		this.test.hold(ItemStack.EMPTY);
		this.test.stage.waitTicks(30);
		check(this.of(Florist::isTending, false), "from the door she does not notice anyone");
		int heard = this.test.told.size();
		this.go(0, 17);
		int waited = this.until(one -> one.doing() == Florist.Doing.RISING, 60);
		check(waited >= 0, "closer by she does, after %d ticks", waited);
		check(this.of(Florist::song, Song.POTPOURRI) == Song.SILENCE, "and the music stops");
		waited = this.until(one -> one.doing() == Florist.Doing.STALKING, 120);
		check(waited >= 0, "then she comes, after %d ticks", waited);
		check(this.of(Florist::song, Song.SILENCE) == Song.DEADHEADING, "to other music");
		check(this.of(one -> ((ServerBossEvent) DeathTest.peek(one, "bar")).isVisible() && !((ServerBossEvent) DeathTest.peek(one, "bar")).getPlayers().isEmpty(), false), "her health is shown");
		check(this.has("trespassing"), "advancement: trespassing");
		DeathTest.report("shown: %s", this.test.told.subList(heard, this.test.told.size()));

		this.favourites();
		this.soil();
		this.dance();
		this.leaving();
		this.reloaded();
		this.beating();
		this.shopping();
	}

	/** Whether all of it is there, whether one can get in, and whether anything else has got in. */
	private void soundness() {
		Map<String, Integer> blocks = this.test.ask(level -> {
			Map<String, Integer> found = new TreeMap<>();
			for (int a = -11; a <= 11; a++) {
				for (int d = 0; d <= 42; d++) {
					for (int u = 0; u <= 20; u++) {
						BlockState state = level.getBlockState(this.house.pos(a, u, d));
						boolean isInside = u > 0 && u < 9 && (Math.abs(a) < 6 && d > 0 && d < 42 && u < 5 || a * a + (d - MIDDLE) * (d - MIDDLE) < 80);
						String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
						if (state.getBlock() == Content.GREENHOUSE_GLASS || state.getBlock() == Content.WROUGHT_IRON || state.getBlock() == Content.PRIZE_ROSE || state.getBlock() == Content.POTTING_TABLE || name.equals("chest")) {
							found.merge("*" + name, 1, Integer::sum);
						} else if (isInside) {
							found.merge(name, 1, Integer::sum);
						}
					}
				}
			}
			return found;
		});
		DeathTest.report("in the greenhouse: %s", blocks);
		check(blocks.getOrDefault("*prize_rose", 0) == 4 && blocks.getOrDefault("*potting_table", 0) == 1 && blocks.getOrDefault("*chest", 0) == 2, "four roses, a table and two chests");
		check(blocks.getOrDefault("*greenhouse_glass", 0) > 900 && blocks.getOrDefault("*wrought_iron", 0) > 400, "glass and iron");
		for (String wrong : List.of("netherrack", "basalt", "soul_soil", "gravel", "lava", "fire", "soul_fire", "glowstone", "bone_block_wild", "magma_block")) {
			check(!blocks.containsKey(wrong), "no %s in the house: %d", wrong, blocks.getOrDefault(wrong, 0));
		}

		// On foot, from outside
		int[] walked = this.test.ask(level -> {
			BlockPos start = null;
			for (int u = 2; u > -14 && start == null; u--) {
				BlockPos pos = this.house.pos(0, u, -8);
				start = isRoom(level, pos) && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty() ? pos : null;
			}
			Set<BlockPos> known = new HashSet<>();
			ArrayDeque<BlockPos> next = new ArrayDeque<>();
			if (start != null) {
				next.add(start);
			}
			while (!next.isEmpty() && known.size() < 20000) {
				BlockPos pos = next.poll();
				if (!known.add(pos)) {
					continue;
				}
				for (Direction side : Direction.Plane.HORIZONTAL) {
					BlockPos to = pos.relative(side);
					if (!isRoom(level, to) && isRoom(level, to.above())) {
						to = to.above();
					}
					for (int i = 0; i < 4 && isRoom(level, to) && isRoom(level, to.below()); i++) {
						to = to.below();
					}
					if (isRoom(level, to) && !isRoom(level, to.below()) && Math.abs(to.getX() - start.getX()) < 60 && Math.abs(to.getZ() - start.getZ()) < 60) {
						next.add(to);
					}
				}
			}
			boolean toHer = known.contains(this.house.pos(0, 1, MIDDLE));
			boolean toWork = known.contains(this.house.pos(0, 1, 39));
			return new int[] {start == null ? 0 : 1, toHer ? 1 : 0, toWork ? 1 : 0, known.size()};
		});
		check(walked[0] == 1 && walked[1] == 1 && walked[2] == 1, "one can walk in, and to the table: %d %d %d, %d steps", walked[0], walked[1], walked[2], walked[3]);
		check(this.test.ask(level -> level.getBlockState(this.house.pos(-5, 1, 36)).is(Blocks.CHEST) && level.getBlockEntity(this.house.pos(-5, 1, 36)) != null), "the chests are where they belong");
	}

	private static boolean isRoom(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty() && level.getFluidState(pos).isEmpty();
	}

	// ---- The argument

	private void favourites() {
		this.go(0, 17);
		float four = this.loss(20);
		check(four > 8 && four < 10.5, "with all of her roses around her, 20 hearts of damage are only %.1f", four);

		// Where she runs, one of them stands.
		this.test.hold(ItemStack.EMPTY);
		this.go(7, MIDDLE + 7);
		this.put(1, MIDDLE + 1);
		this.test.stage.waitTicks(2);
		float before = this.of(Florist::getHealth, 0F);
		this.begin(Florist.Doing.LUNGING);
		int waited = this.until(one -> one.doing() == Florist.Doing.REELING, 60);
		BlockPos rose = this.house.pos(5, 1, MIDDLE + 5);
		check(waited >= 0, "she lunges into her own rose after %d ticks", waited);
		check(this.test.ask(level -> level.getBlockState(rose).is(Content.PRIZE_ROSE) && !PrizeRose.isIntact(level.getBlockState(rose))), "which is cut down to its stems");
		check(Math.abs(before - this.of(Florist::getHealth, 0F) - 20) < 0.5, "it costs her %.1f", before - this.of(Florist::getHealth, 0F));
		check(this.has("pruned"), "advancement: pruned");
		float reeling = this.loss(20);
		check(reeling > four * 1.8, "and while she mourns her, 20 are %.1f", reeling);
		DeathTest.report("she said: %s", this.test.told.get(this.test.told.size() - 1));
		this.test.hold(new ItemStack(Items.BONE_MEAL, 2));
		this.useOn(rose);
		check(this.test.ask(level -> PrizeRose.isIntact(level.getBlockState(rose))) && this.carried(Items.BONE_MEAL) == 1, "bone meal brings it back");
	}

	/** Roses come up under whoever does not move, and no armour helps. */
	private void soil() {
		this.test.hold(ItemStack.EMPTY);
		this.test.askPlayer(player -> {
			player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
			player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
			player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
			player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
			player.removeAllEffects();
			return null;
		});
		this.go(0, 15);
		this.put(3, MIDDLE + 4);
		this.begin(Florist.Doing.PLANTING);
		int grown = -1;
		for (int i = 0; i < 60 && grown < 0; i++) {
			this.test.stage.waitTick();
			grown = this.roses().isEmpty() ? -1 : i;
		}
		check(grown >= 0, "something sprouts after %d ticks: %s", grown, this.ages());
		check(this.test.askPlayer(player -> !Props.has(player, "wither")), "which does nothing yet");
		int hurt = this.test.waitUntil(level -> Props.has(DeathTest.player(level), "wither"), 80);
		float health = this.test.askPlayer(player -> player.getHealth());
		check(hurt >= 10, "%d ticks later it does, netherite or not: %.1f health left", hurt, health);
		this.test.askPlayer(player -> {
			this.heal(player);
			player.removeAllEffects();
			return null;
		});

		// The shears as well
		this.until(one -> one.doing() == Florist.Doing.STALKING, 400);
		this.go(0, 15);
		float[] cut = this.test.ask(level -> {
			ServerPlayer player = DeathTest.player(level);
			Props.expose(player);
			player.removeAllEffects();
			player.setHealth(20);
			Florist florist = this.her(level);
			florist.teleportTo(player.getX() + 1.5, player.getY(), player.getZ());
			DeathTest.call(florist, "begin", Florist.Doing.SNIPPING);
			return new float[] {player.getHealth()};
		});
		int struck = this.test.waitUntil(level -> DeathTest.player(level).getHealth() < 16, 40);
		check(struck >= 0, "a cut through netherite after %d ticks: %.1f of %.1f left", struck, this.test.<Float>askPlayer(player -> player.getHealth()), cut[0]);
		this.test.askPlayer(player -> {
			this.heal(player);
			player.getInventory().clearContent();
			return null;
		});
	}

	/** Lets her do what she likes for a while, and writes down what that is. */
	private void dance() {
		Set<Florist.Doing> seen = EnumSet.noneOf(Florist.Doing.class);
		Set<Florist.Doing> everything = EnumSet.of(Florist.Doing.STALKING, Florist.Doing.SNIPPING, Florist.Doing.LUNGING, Florist.Doing.PLANTING, Florist.Doing.TWIRLING);
		int[][] spots = {{0, 15}, {5, 20}, {-4, 27}, {3, 13}, {-6, 19}, {1, 24}};
		double furthest = 0;
		int most = 0;
		int ticks = 0;
		int cuts = 0;
		boolean wasReeling = false;
		for (int i = 0; i < 1600 || i < 6000 && !seen.containsAll(everything); i++) {
			ticks = i;
			if (i % 45 == 0) {
				int[] spot = spots[i / 45 % spots.length];
				this.go(spot[0], spot[1]);
			}
			if (i == 700) {
				this.test.ask(level -> {
					this.her(level).setHealth(100);
					return null;
				});
			}
			this.test.askPlayer(player -> {
				this.heal(player);
				return null;
			});
			Florist.Doing doing = this.of(Florist::doing, null);
			if (doing == null) {
				break;
			}
			seen.add(doing);
			cuts += doing == Florist.Doing.REELING && !wasReeling ? 1 : 0;
			wasReeling = doing == Florist.Doing.REELING;
			if (i % 20 == 0) {
				most = Math.max(most, this.roses().size());
				furthest = Math.max(furthest, this.of(one -> Math.sqrt(one.distanceToSqr(this.stage)), 0.0));
			}
			if (i > 700 && i % 200 == 0) {
				this.test.ask(level -> {
					this.her(level).setHealth(100);
					return null;
				});
			}
			this.test.stage.waitTick();
		}
		check(seen.containsAll(everything), "in %d ticks she did %s", ticks, seen);
		check(most > 5 && most < 260, "at most %d roses at once", most);
		check(furthest < 24, "she never got further from the middle than %.1f", furthest);
		DeathTest.report("she cut %d of her own roses meanwhile", cuts);
	}

	private void leaving() {
		this.test.command("gamemode spectator @a");
		this.test.go(Vec3.atBottomCenterOf(this.house.pos(0, 8, MIDDLE)));
		int waited = this.until(Florist::isTending, 400);
		check(waited >= 0, "with nobody left she goes back to her roses, after %d ticks", waited);
		check(this.of(one -> one.getHealth() == one.getMaxHealth() && one.blockPosition().equals(this.house.pos(3, 1, MIDDLE + 3)), false), "in full health, to where she was: %s", this.of(one -> one.getHealth() + " at " + one.blockPosition().toShortString(), "gone"));
		check(this.of(one -> !((ServerBossEvent) DeathTest.peek(one, "bar")).isVisible(), false), "her health is no longer shown");
		check(this.intact() == 4, "and all of them bloom again: %d", this.intact());
		this.test.stage.waitTicks(60);
		check(this.roses().isEmpty(), "nothing is left between the tiles: %s", this.ages());
	}

	private int intact() {
		return this.test.ask(level -> {
			int count = 0;
			for (int side = -1; side <= 1; side += 2) {
				for (int end = -1; end <= 1; end += 2) {
					count += PrizeRose.isIntact(level.getBlockState(this.house.pos(side * 5, 1, MIDDLE + end * 5))) ? 1 : 0;
				}
			}
			return count;
		});
	}

	/** Goes far away, and waits until the world has put everything here away. */
	private void away(Vec3 to) {
		Florist florist = this.test.ask(this::her);
		this.test.command("gamemode spectator @a");
		this.test.go(to);
		int waited = -1;
		for (int i = 0; i < 1200 && waited < 0; i++) {
			if (i % 20 == 19) {
				this.test.game.computeOnServer(server -> server.saveAllChunks(true, true, false));
			}
			waited = this.test.ask(level -> florist.isRemoved()) ? i : -1;
			this.test.stage.waitTick();
		}
		check(waited >= 0, "she is put away after %d ticks", waited);
	}

	/** Somebody leaves in the middle of it, and comes back later. */
	private void reloaded() {
		this.test.command("gamemode survival @a");
		this.go(0, 17);
		this.until(one -> one.doing() == Florist.Doing.STALKING, 200);
		this.loss(20);
		this.away(this.stage.add(900, 90, 0));
		this.test.go(Vec3.atBottomCenterOf(this.house.pos(0, 8, MIDDLE)));
		int waited = this.until(Florist::isTending, 600);
		check(waited >= 0 && this.of(one -> one.getHealth() == one.getMaxHealth(), false), "whoever comes back later finds her at work, after %d ticks", waited);
	}

	private void beating() {
		this.test.command("gamemode survival @a");
		this.test.hold(ItemStack.EMPTY);
		this.go(0, 17);
		this.until(one -> one.doing() == Florist.Doing.STALKING, 200);
		int blows = 0;
		while (blows < 60 && this.of(one -> one.getHealth() > 1, false)) {
			this.loss(500);
			this.test.askPlayer(player -> {
				this.heal(player);
				return null;
			});
			blows++;
		}
		check(blows >= 8 && blows < 30, "not even the hardest blows do it in less than %d", blows);
		int waited = this.until(one -> one.doing() == Florist.Doing.YIELDING, 10);
		check(waited >= 0, "she gives in, and does not die of it");
		this.test.stage.waitTicks(4);
		check(this.lying(Content.SHEARS) + this.carried(Content.SHEARS) == 1, "and lays down her shears");
		check(this.has("florist"), "advancement: florist");
		this.test.command("gamemode spectator @a");
		this.test.ask(level -> {
			DeathTest.poke(this.her(level), "since", 120);
			return null;
		});
		this.test.stage.waitTicks(40);
		check(this.of(one -> one.doing() == Florist.Doing.YIELDING, false) && this.carried(Content.FLOWER_STALL.asItem()) == 0, "with nobody there to take her stall, she waits");
		this.test.command("gamemode survival @a");
		waited = this.until(Florist::isKeeping, 200);
		check(waited >= 0, "then she thinks about it for %d ticks", waited);
		this.test.stage.waitTicks(3);
		check(this.carried(Content.FLOWER_STALL.asItem()) == 1, "and hands over her stall");
		check(this.intact() == 4 && this.of(one -> one.getHealth() == one.getMaxHealth(), false), "everything blooms again");
		float hurt = this.loss(20);
		check(hurt == 0 && this.of(Florist::isKeeping, false), "she does not fight customers");
		DeathTest.report("she said: %s", this.test.told.subList(Math.max(0, this.test.told.size() - 4), this.test.told.size()));
	}

	private void open() {
		this.test.stage.waitFor(client -> Props.screen(client) instanceof MerchantScreen, 40);
		check(this.test.stage.computeOnClient(client -> Props.screen(client) instanceof MerchantScreen), "her shop opens");
	}

	private void close() {
		this.test.askPlayer(player -> {
			player.closeContainer();
			return null;
		});
		this.test.stage.waitTicks(4);
		check(!this.of(Florist::isServing, true), "and closes again");
	}

	/** Buys one of something, if it is there. Returns what came out. */
	private ItemStack buy(Predicate<MerchantOffer> what) {
		return this.test.askPlayer(player -> {
			if (!(player.containerMenu instanceof MerchantMenu menu)) {
				return ItemStack.EMPTY;
			}
			for (int i = 0; i < menu.getOffers().size(); i++) {
				if (what.test(menu.getOffers().get(i))) {
					menu.setSelectionHint(i);
					menu.tryMoveItems(i);
					ItemStack out = menu.getSlot(2).getItem().copy();
					Props.take(menu, 2, player);
					return out;
				}
			}
			return ItemStack.EMPTY;
		});
	}

	private void shopping() {
		this.test.hold(new ItemStack(Items.NETHERITE_INGOT, 2));
		this.test.ask(level -> {
			DeathTest.player(level).getInventory().setItem(5, new ItemStack(Items.EMERALD, 64));
			this.her(level).teleportTo(this.stage.x, this.stage.y, this.stage.z);
			return null;
		});
		this.go(0, MIDDLE - 2);
		String said = this.test.heard(() -> this.test.ask(level -> {
			Props.click(DeathTest.player(level), this.her(level));
			return null;
		}));
		this.open();
		DeathTest.report("she said: %s", said);
		List<String> offers = this.test.askPlayer(player -> ((MerchantMenu) player.containerMenu).getOffers().stream().map(offer -> offer.getCostA().getCount() + " " + name(offer.getCostA()) + (offer.getCostB().isEmpty() ? "" : " + " + offer.getCostB().getCount() + " " + name(offer.getCostB())) + " -> " + offer.getResult().getCount() + " " + name(offer.getResult())).toList());
		check(offers.size() > 15 && offers.stream().noneMatch(offer -> offer.contains("air")), "she has %s", offers);
		ItemStack got = this.buy(offer -> offer.getCostA().is(Items.NETHERITE_INGOT));
		check(got.is(Items.DANDELION) && this.carried(Items.DANDELION) == 1 && this.carried(Items.NETHERITE_INGOT) == 1, "a netherite ingot is worth a %s", name(got));
		check(this.has("unimpressed"), "advancement: unimpressed");
		got = this.buy(offer -> offer.getResult().is(Content.GREENHOUSE_GLASS.asItem()));
		check(got.getCount() == 8 && this.carried(Items.EMERALD) == 62, "and two emeralds are worth %d %s", got.getCount(), name(got));
		this.close();

		// She does not stay where nobody is.
		this.test.command("gamemode spectator @a");
		this.test.go(this.stage.add(0, 50, 0));
		int waited = this.test.waitUntil(level -> this.her(level) == null, 500);
		check(waited > 100, "once everybody has left she packs her things, after %d ticks", waited);

		// A letter brings her back.
		this.test.command("gamemode survival @a");
		BlockPos table = this.house.pos(0, 1, 40);
		this.test.hold(ItemStack.EMPTY);
		this.go(0, 38);
		DeathTest.report("the table: %s", this.test.heard(() -> this.useOn(table)));
		this.test.hold(new ItemStack(Content.COMPLAINT, 2));
		this.useOn(table);
		this.test.stage.waitTicks(3);
		check(this.carried(Content.COMPLAINT) == 1 && this.of(one -> one.doing() == Florist.Doing.RISING, false), "a complaint brings her back: %s", this.of(one -> one.doing() + " at " + one.blockPosition().toShortString(), "nobody"));
		check(this.of(one -> one.distanceToSqr(this.stage) < 9, false), "to the middle of her roses");
		said = this.test.heard(() -> this.useOn(table));
		check(this.carried(Content.COMPLAINT) == 1, "one at a time: %s", said);

		// Nobody argues with this.
		this.test.command("gamemode spectator @a");
		this.test.command("kill @e[type=tilldeath:florist]");
		check(this.test.waitUntil(level -> this.her(level) == null, 60) >= 0, "but even she cannot argue with /kill");
	}

	private static String name(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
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

	private void home() {
		this.test.command("gamemode spectator @a");
		this.stage = new Vec3(900.5, FLOOR, 900.5);
		this.test.goTo(false, this.stage.add(0, 1, 0));
		int waited = this.test.waitUntil(level -> level.hasChunk(58, 58) && level.hasChunk(54, 54) && level.isPositionEntityTicking(this.spot(-9, 0, -9)) && level.isPositionEntityTicking(this.spot(20, 0, 20)), 1200);
		check(waited >= 0, "the game looks after this place, after %d ticks", waited);
		this.clean();
		this.test.command("gamemode survival @a");
		this.stall();
		this.things();
		this.letter();
	}

	private void stall() {
		this.stand(0, 0);
		this.test.hold(new ItemStack(Content.FLOWER_STALL));
		BlockPos stall = this.spot(0, 0, 3);
		String said = this.test.heard(() -> this.useOn(stall.below()));
		check(this.test.ask(level -> level.getBlockState(stall).is(Content.FLOWER_STALL) && level.getBlockState(stall).getValue(FlowerStall.FACING) == Direction.NORTH), "the stall is up, and faces whoever put it there");
		check(this.of(one -> one.isKeeping() && one.isHired() && one.blockPosition().equals(stall.south()), false), "and she stands behind it: %s, %s", this.of(one -> one.blockPosition().toShortString(), "nowhere"), said);
		check(this.has("open_for_business"), "advancement: open_for_business");
		check(this.of(Florist::song, null) == Song.SILENCE, "it is quiet");

		this.test.hold(new ItemStack(Items.EMERALD, 64));
		this.useOn(stall);
		this.open();
		ItemStack got = this.buy(offer -> offer.getResult().is(Content.ROSE_CROWN));
		check(got.isEmpty(), "no crown without roses");
		this.test.askPlayer(player -> {
			player.getInventory().setItem(4, new ItemStack(Items.WITHER_ROSE, 16));
			return null;
		});
		got = this.buy(offer -> offer.getResult().is(Content.ROSE_CROWN));
		check(got.is(Content.ROSE_CROWN) && this.carried(Items.WITHER_ROSE) == 8 && this.carried(Items.EMERALD) == 40, "one with them");
		this.test.stage.waitTicks(2);
		check(this.test.askPlayer(player -> ((MerchantMenu) player.containerMenu).getOffers().stream().anyMatch(offer -> offer.getResult().is(Content.ROSE_CROWN) && offer.isOutOfStock())), "and then there is none left for today");
		this.close();

		this.test.hold(ItemStack.EMPTY);
		this.test.askPlayer(player -> {
			player.setShiftKeyDown(true);
			return null;
		});
		said = this.test.heard(() -> this.useOn(stall));
		check(this.of(Florist::song, null) == Song.POTPOURRI, "crouching winds up her music box: %s", said);
		said = this.test.heard(() -> this.test.ask(level -> {
			DeathTest.player(level).setShiftKeyDown(true);
			Props.click(DeathTest.player(level), this.her(level));
			return null;
		}));
		check(!said.isEmpty() && !this.of(Florist::isServing, true), "and she likes to talk: %s", said);
		this.test.askPlayer(player -> {
			player.setShiftKeyDown(false);
			return null;
		});

		this.test.hold(new ItemStack(Items.LEAD));
		this.test.ask(level -> {
			Props.click(DeathTest.player(level), this.her(level));
			return null;
		});
		this.test.stage.waitTicks(3);
		check(!this.of(Mob::isLeashed, true) && this.carried(Items.LEAD) == 1, "nobody leads her anywhere");
		this.close();
		this.second(stall);

		// The world is put away, and comes back.
		this.away(new Vec3(2400, 220, 900));
		this.test.go(this.stage.add(0, 1, 0));
		int waited = this.until(Florist::isKeeping, 400);
		check(waited >= 0 && this.of(one -> one.isHired() && one.song() == Song.POTPOURRI, false), "later she is still there, and so is the music");
		this.test.command("gamemode survival @a");
		this.stand(0, 0);
		this.useOn(stall);
		this.open();
		check(this.test.askPlayer(player -> player.containerMenu instanceof MerchantMenu menu && menu.getOffers().stream().anyMatch(offer -> offer.getResult().is(Content.ROSE_CROWN) && offer.isOutOfStock())), "the crown is still sold out");
		this.close();
		this.test.ask(level -> {
			DeathTest.poke(this.her(level), "day", -5L);
			return null;
		});
		this.useOn(stall);
		this.open();
		check(this.test.askPlayer(player -> player.containerMenu instanceof MerchantMenu menu && menu.getOffers().stream().noneMatch(MerchantOffer::isOutOfStock)), "the next day there is another one");
		this.close();

		double furthest = 0;
		for (int i = 0; i < 400; i++) {
			furthest = Math.max(furthest, this.of(one -> Math.sqrt(one.distanceToSqr(this.stage.add(0, 0, 4))), 99.0));
			this.test.stage.waitTick();
		}
		check(furthest < 7, "she does not stray further than %.1f blocks", furthest);

		// She gets lost, and the stall knows where to find her.
		this.test.ask(level -> {
			this.her(level).discard();
			return null;
		});
		this.useOn(stall);
		check(this.of(one -> one.isHired(), false), "whoever knocks finds her back behind it");
		this.test.stage.waitTicks(3);
		this.close();

		// Packing up does not fill the shelf again.
		this.test.hold(new ItemStack(Items.EMERALD, 64));
		this.useOn(stall);
		this.open();
		got = this.buy(Garden::isRecord);
		check(isRecord(got), "she sells records, too: %s", got);
		this.close();
		BlockState put = this.test.ask(level -> level.getBlockState(stall));
		this.test.ask(level -> level.destroyBlock(stall, false));
		this.test.waitUntil(level -> this.her(level) == null, 60);
		this.test.ask(level -> level.setBlockAndUpdate(stall, put));
		this.useOn(stall);
		this.open();
		check(this.test.askPlayer(player -> player.containerMenu instanceof MerchantMenu menu && menu.getOffers().stream().anyMatch(offer -> isRecord(offer.getResult()) && offer.isOutOfStock())), "and putting the stall up again does not get anybody a second one");
		this.close();

		this.stand(0, -12);
		this.test.ask(level -> {
			level.explode(null, stall.getX() + 0.5, stall.getY() + 0.5, stall.getZ() - 1.5, 3, Level.ExplosionInteraction.MOB);
			return null;
		});
		this.test.stage.waitTicks(3);
		check(this.test.ask(level -> level.getBlockState(stall).is(Content.FLOWER_STALL)) && this.of(Florist::isHired, false), "a creeper does not put her out of business");
		int before = this.lying(Content.FLOWER_STALL.asItem());
		this.test.ask(level -> level.destroyBlock(stall, true));
		waited = this.test.waitUntil(level -> this.her(level) == null, 60);
		check(waited >= 0 && this.lying(Content.FLOWER_STALL.asItem()) + this.carried(Content.FLOWER_STALL.asItem()) == before + 1, "without it she leaves after %d ticks, and it can be put up elsewhere", waited);
		this.clean();
	}

	private static boolean isRecord(MerchantOffer offer) {
		return isRecord(offer.getResult());
	}

	private static boolean isRecord(ItemStack stack) {
		return stack.is(Content.disc(Song.POTPOURRI)) || stack.is(Content.disc(Song.DEADHEADING));
	}

	private List<Florist> all(ServerLevel level) {
		return level.getEntitiesOfClass(Florist.class, new AABB(this.stage, this.stage).inflate(60), Entity::isAlive);
	}

	/** Two people who live together may both have beaten her. */
	private void second(BlockPos first) {
		BlockPos second = this.spot(13, 0, 3);
		this.test.hold(new ItemStack(Content.FLOWER_STALL));
		this.stand(13, 0);
		this.useOn(second.below());
		check(this.test.ask(level -> this.all(level).size() == 2 && this.all(level).stream().allMatch(Florist::isHired)), "a second stall gets somebody, too");
		this.test.hold(ItemStack.EMPTY);
		this.useOn(second);
		this.open();
		this.test.stage.waitTicks(10);
		check(this.test.askPlayer(player -> player.containerMenu instanceof MerchantMenu), "who does not send anybody away");
		this.test.askPlayer(player -> {
			player.closeContainer();
			return null;
		});
		this.test.ask(level -> level.destroyBlock(second, false));
		int waited = this.test.waitUntil(level -> this.all(level).size() == 1, 60);
		check(waited >= 0 && this.test.ask(level -> level.getBlockState(first).is(Content.FLOWER_STALL)), "only the one without a stall leaves, after %d ticks", waited);
		this.stand(0, 0);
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

	private void things() {
		// Her shears
		this.stand(0, 0);
		this.test.hold(new ItemStack(Content.SHEARS));
		Mob husk = this.husk(0, 2);
		this.test.stage.waitTicks(40);
		float health = this.test.askPlayer(player -> {
			player.attack(husk);
			return husk.getMaxHealth() - husk.getHealth();
		});
		check(health > 5 && this.test.ask(level -> husk.getActiveEffects().stream().anyMatch(effect -> effect.getDescriptionId().equals("effect.minecraft.wither"))), "what her shears cut, withers: %.1f damage", health);
		this.test.ask(level -> {
			husk.removeAllEffects();
			husk.setHealth(20);
			// The blow still carries it off otherwise, right over the ring.
			husk.setDeltaMovement(Vec3.ZERO);
			Props.put(husk, this.stage.add(0, 0, 3));
			return null;
		});
		this.use();
		this.test.stage.waitTicks(3);
		int planted = this.roses().size();
		check(planted == 16, "they plant %d roses around whoever holds them", planted);
		check(this.test.askPlayer(player -> Props.isResting(player, player.getMainHandItem())), "and then have to rest");
		int withers = this.test.waitUntil(level -> husk.getActiveEffects().stream().anyMatch(effect -> effect.getDescriptionId().equals("effect.minecraft.wither")), 80);
		Vec3 stood = this.test.ask(level -> husk.position().subtract(this.stage));
		check(withers >= 10, "which others do not like, after %d ticks, %.1f blocks away", withers, stood.length());
		this.test.ask(level -> {
			husk.discard();
			this.heal(DeathTest.player(level));
			return null;
		});
		this.stand(0, 3);
		this.test.stage.waitTicks(20);
		check(this.test.askPlayer(player -> !Props.has(player, "wither") && player.getHealth() == 20), "but they know their friends");
		int gone = this.test.waitUntil(level -> this.roses().isEmpty(), 500);
		check(gone > 60, "after %d ticks they are gone", gone);

		// The crown
		this.stand(0, 0);
		this.test.hold(new ItemStack(Content.ROSE_CROWN));
		this.use();
		this.test.stage.waitTicks(2);
		check(this.test.askPlayer(player -> player.getItemBySlot(EquipmentSlot.HEAD).is(Content.ROSE_CROWN)), "the crown goes on with one click");
		this.test.command("effect give @a minecraft:wither 20 1");
		this.test.stage.waitTicks(30);
		check(this.test.askPlayer(player -> !Props.has(player, "wither") && player.getHealth() == 20), "and nothing withers whoever wears it");
		this.test.ask(level -> {
			level.setBlockAndUpdate(this.spot(4, -1, 0), Blocks.SOUL_SAND.defaultBlockState());
			level.setBlockAndUpdate(this.spot(4, 0, 0), Blocks.WITHER_ROSE.defaultBlockState());
			return level.setBlockAndUpdate(this.spot(8, 0, 0), Content.CREEPING_ROSE.defaultBlockState().setValue(CreepingRose.AGE, CreepingRose.Age.BLOOM));
		});
		check(this.lost(4) == 0 && this.lost(8) == 0, "not even a wither rose, or one of hers");
		this.test.askPlayer(player -> {
			player.getInventory().clearContent();
			return null;
		});
		float rose = this.lost(4);
		float hers = this.lost(8);
		check(rose > 0 && hers > 0, "as they do everybody else: %.1f and %.1f", rose, hers);
		this.clean();

		// Flowers, in the ground and in a pot
		for (int i = 0; i < Content.FLOWERS.size(); i++) {
			Block flower = Content.FLOWERS.get(i);
			BlockPos pot = this.spot(i * 2 - 3, 0, 3);
			BlockPos soil = this.spot(i * 2 - 3, 0, 5);
			this.test.ask(level -> {
				level.setBlockAndUpdate(pot, Blocks.FLOWER_POT.defaultBlockState());
				return level.setBlockAndUpdate(soil, Blocks.SOUL_SAND.defaultBlockState());
			});
			this.test.hold(new ItemStack(flower, 2));
			this.stand(i * 2 - 3, 1.5);
			this.useOn(pot);
			this.useOn(soil);
			this.test.stage.waitTicks(2);
			Block potted = Content.POTS.get(i);
			check(this.test.ask(level -> level.getBlockState(pot).is(potted) && level.getBlockState(soil.above()).is(flower)), "%s grows in a pot and on soul sand: %s, %s", name(new ItemStack(flower)), this.test.ask(level -> level.getBlockState(pot).toString()), this.test.ask(level -> level.getBlockState(soil.above()).toString()));
			List<ItemStack> drops = this.test.ask(level -> Props.drops(level, potted.defaultBlockState(), pot, DeathTest.player(level), ItemStack.EMPTY));
			check(drops.size() == 2 && drops.stream().anyMatch(stack -> stack.is(flower.asItem())), "and comes out again: %s", drops);
			String effect = List.of("glowing", "night_vision", "regeneration", "poison").get(i);
			check(this.test.askPlayer(player -> {
				Item[] soup = {Items.BOWL, Items.RED_MUSHROOM, Items.BROWN_MUSHROOM, flower.asItem()};
				for (int slot = 0; slot < soup.length; slot++) {
					player.inventoryMenu.getSlot(slot + 1).set(new ItemStack(soup[slot]));
				}
				ItemStack stew = player.inventoryMenu.getSlot(0).getItem().copy();
				for (int slot = 0; slot < soup.length; slot++) {
					player.inventoryMenu.getSlot(slot + 1).set(ItemStack.EMPTY);
				}
				stew.finishUsingItem(player.level(), player);
				return Props.has(player, effect);
			}), "it makes a stew with %s", effect);
		}
		this.clean();
	}

	/** What it costs to stand somewhere for a while. */
	private float lost(double x) {
		this.test.ask(level -> {
			DeathTest.player(level).removeAllEffects();
			this.heal(DeathTest.player(level));
			return null;
		});
		this.stand(x, 0);
		float least = 20;
		for (int i = 0; i < 50; i++) {
			least = Math.min(least, this.test.askPlayer(ServerPlayer::getHealth));
			this.test.stage.waitTick();
		}
		this.stand(0, 0);
		return 20 - least;
	}

	private void letter() {
		// Her roses do not need a greenhouse. A table and one of them will do.
		BlockPos table = this.spot(0, 0, 4);
		this.test.ask(level -> level.setBlockAndUpdate(table, Content.POTTING_TABLE.defaultBlockState()));
		this.stand(0, 0);
		this.test.hold(new ItemStack(Content.COMPLAINT));
		String said = this.test.heard(() -> this.useOn(table));
		check(this.carried(Content.COMPLAINT) == 1 && this.test.ask(this::her) == null, "without a prize rose she does not come: %s", said);
		this.test.ask(level -> level.setBlockAndUpdate(this.spot(5, 0, 5), Content.PRIZE_ROSE.defaultBlockState()));
		said = this.test.heard(() -> this.useOn(this.spot(5, 0, 5)));
		check(!said.isEmpty(), "the plate says: %s", said);
		this.useOn(table);
		this.test.stage.waitTicks(3);
		check(this.carried(Content.COMPLAINT) == 0 && this.of(one -> one.doing() == Florist.Doing.RISING, false), "one is enough");
		this.clean();

		// The one who keeps a shop next door has nothing to do with it.
		this.test.ask(level -> {
			level.setBlockAndUpdate(this.spot(-9, 0, 4), Content.FLOWER_STALL.defaultBlockState());
			Florist.hire(level, this.spot(-9, 0, 4), Direction.NORTH, null);
			level.setBlockAndUpdate(table, Content.POTTING_TABLE.defaultBlockState());
			return level.setBlockAndUpdate(this.spot(5, 0, 5), Content.PRIZE_ROSE.defaultBlockState());
		});
		this.test.hold(new ItemStack(Content.COMPLAINT));
		this.useOn(table);
		this.test.stage.waitTicks(3);
		check(this.test.ask(level -> this.all(level).size() == 2 && this.all(level).stream().filter(Florist::isHired).count() == 1 && this.all(level).stream().anyMatch(one -> one.doing() == Florist.Doing.RISING)), "a shop next door does not keep anybody from complaining");
		this.test.command("gamemode spectator @a");
		this.clean();

		this.test.goToNether(new Vec3(300, 140, 300));
		this.test.hold(new ItemStack(Content.COMPLAINT));
		this.test.stage.waitTicks(70);
		BlockPos there = this.test.ask(level -> Props.nearest(level, DeathTest.player(level).blockPosition(), 60, "greenhouse"));
		this.test.command("gamemode creative @a");
		said = this.test.heard(this::use);
		this.test.command("gamemode spectator @a");
		if (check(there != null, "there is a greenhouse to complain about")) {
			int far = (int) this.test.askPlayer(player -> Math.hypot(there.getX() + 0.5 - player.getX(), there.getZ() + 0.5 - player.getZ())).doubleValue();
			check(said.replace(",", "").replace(".", "").contains(String.valueOf(far)), "it is %d blocks away: %s", far, said);
		}
	}
}
