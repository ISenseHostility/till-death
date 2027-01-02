package isensehostility.tilldeath.test;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Song;
import isensehostility.tilldeath.block.OrganBlock;
import isensehostility.tilldeath.block.PipeBlock;
import isensehostility.tilldeath.creature.Organist;
import isensehostility.tilldeath.creature.Widow;
import isensehostility.tilldeath.item.WeddingBand;
import isensehostility.tilldeath.land.Frame;
import isensehostility.tilldeath.platform.Game;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Plays with everything, and looks whether it does what it should. */
final class Checks {
	private static final int FLOOR = 200;
	/** A cathedral is this far across, give or take. */
	private static final int AROUND = 48;

	private final DeathTest test;
	/** The middle of a flat floor high above the land. */
	private Vec3 heart = Vec3.ZERO;
	/** Where to look for our creatures. */
	private Vec3 stage = Vec3.ZERO;

	Checks(DeathTest test) {
		this.test = test;
	}

	void run(String part) {
		boolean all = part.equals("all");
		if (all || part.equals("data")) {
			this.names();
			this.data();
		}
		if (all || part.equals("court")) {
			this.court();
		}
		if (all || part.equals("items")) {
			this.items();
		}
		if (all || part.equals("fight")) {
			this.fight();
		}
		if (all || part.equals("garden")) {
			new Garden(this.test).run();
		}
		if (all || part.equals("way")) {
			new Garden(this.test).way();
			new Duel(this.test).way();
		}
		if (all || part.equals("club")) {
			new Duel(this.test).visit();
		}
		if (all || part.equals("rival")) {
			new Duel(this.test).home();
		}
	}

	private static boolean check(boolean good, String what, Object... values) {
		return DeathTest.check(good, what, values);
	}

	// ---- Names and data

	private static String key(Component component) {
		return component.getContents() instanceof TranslatableContents words ? words.getKey() : "";
	}

	/** Short, and the same in every version. A star marks our own. */
	private static String name(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().replace("minecraft:", "").replace("tilldeath:", "*");
	}

	private void names() {
		List<String> keys = this.test.ask(level -> {
			List<String> all = new ArrayList<>();
			Props.items().forEach(item -> all.add(item.getDescriptionId()));
			Props.blocks().forEach(block -> all.add(block.getDescriptionId()));
			Props.creatures().forEach(type -> all.add(type.getDescriptionId()));
			Props.titles(level.getServer()).forEach(title -> all.add(key(title)));
			for (Item item : List.of(Content.SCYTHE, Content.PARASOL, Content.WIDOWS_RING, Content.WEDDING_BAND, Content.INVITATION, Content.SHEARS, Content.ROSE_CROWN, Content.COMPLAINT, Content.SICKLE, Content.PLATFORM_BOOTS, Content.PHONE_NUMBER, Content.FLYER)) {
				all.add(item.getDescriptionId() + ".about");
			}
			for (Song song : Song.values()) {
				if (song != Song.SILENCE) {
					all.add("song.tilldeath." + song.id());
				}
			}
			Song.BATTLE.forEach(song -> all.add("song.tilldeath." + song.id() + ".fight"));
			Song.HOME.forEach(song -> all.add("song.tilldeath." + song.id() + ".home"));
			all.addAll(List.of("song.tilldeath.playing", "song.tilldeath.choked", "itemGroup.tilldeath", "item.tilldeath.wedding_band.holds", "item.tilldeath.wedding_band.silent"));
			for (String one : List.of("taken", "empty", "silent")) {
				all.add("block.tilldeath.mourning_altar." + one);
			}
			for (String one : List.of("nowhere", "here", "way")) {
				all.add("item.tilldeath.funeral_invitation." + one);
				all.add("item.tilldeath.letter_of_complaint." + one);
				all.add("item.tilldeath.club_flyer." + one);
			}
			for (String one : List.of("taken", "empty", "bare")) {
				all.add("block.tilldeath.potting_table." + one);
			}
			for (String one : List.of("taken", "bare", "early")) {
				all.add("block.tilldeath.turntable." + one);
			}
			for (String one : List.of("label", "cut")) {
				all.add("block.tilldeath.prize_rose." + one);
			}
			for (int i = 0; i < 11; i++) {
				all.add("block.tilldeath.prize_rose.name." + i);
			}
			for (String one : List.of(
				"rises.bare", "hands_off", "hint", "furious", "opens", "leaves", "dandelion", "busy", "music", "quiet", "complaint", "crown", "nether", "end", "rain", "sun"
			)) {
				all.add("entity.tilldeath.florist." + one);
			}
			Map.of("rises.netherite", 3, "rises.plain", 3, "cut", 4, "beaten", 3, "hit", 2, "talk", 9, "netherite", 3, "organist", 2, "welcome", 5).forEach((what, count) -> {
				for (int i = 0; i < count; i++) {
					all.add("entity.tilldeath.florist." + what + "." + i);
				}
			});
			for (int i = 0; i < 8; i++) {
				all.add("item.tilldeath.funeral_invitation.way." + i);
			}
			for (int i = 0; i < 3; i++) {
				all.add("entity.tilldeath.widow.rises." + i);
			}
			for (String one : List.of(
				"free", "page", "fighting", "bound", "follows", "stays", "here", "again", "too_soon", "already", "yes", "afterwards", "hurt", "rain", "nether", "end", "sun", "hit", "present_1", "present_2", "present_3"
			)) {
				all.add("entity.tilldeath.organist." + one);
			}
			Map.of("taken", 2, "called", 2, "talk", 6, "spoiled", 3, "present", 3, "house", 5, "love", 9).forEach((what, count) -> {
				for (int i = 0; i < count; i++) {
					all.add("entity.tilldeath.organist." + what + "." + i);
				}
			});
			return all;
		});
		List<String> missing = this.test.stage.computeOnClient(client -> keys.stream().filter(key -> !Language.getInstance().has(key)).toList());
		check(missing.isEmpty(), "%d names and lines are written down, missing: %s", keys.size(), missing);
	}

	private void data() {
		this.test.ask(level -> {
			var server = level.getServer();
			int recipes = (int) Props.recipes(server).stream().filter(name -> name.startsWith("tilldeath:")).count();
			check(recipes == Props.recipeFiles(server) && recipes > 5, "%d recipes of %d", recipes, Props.recipeFiles(server));
			check(Props.advancements(server) == Props.advancementFiles(server), "%d advancements of %d", Props.advancements(server), Props.advancementFiles(server));
			for (String name : List.of("uninvited", "choke", "widow", "courting", "married", "vow", "trespassing", "pruned", "florist", "open_for_business", "unimpressed")) {
				check(Props.advancement(server, DeathTest.player(level), "vows/" + name) > 0, "advancement vows/%s exists", name);
			}
			List<String> tables = Props.tables(server);
			for (String name : List.of("entities/widow", "chests/cathedral_crypt", "chests/cathedral_study", "chests/cathedral_vestry", "gameplay/organist_present", "gameplay/florist_yields", "chests/greenhouse_workshop", "chests/greenhouse_desk")) {
				check(tables.contains(name), "loot table %s exists", name);
			}
			for (String table : tables) {
				if (table.startsWith("blocks/") || table.startsWith("entities/")) {
					continue;
				}
				Map<String, Integer> found = new TreeMap<>();
				int empty = 0;
				for (int i = 0; i < 300; i++) {
					List<ItemStack> stacks = Game.roll(level, table, Vec3.ZERO);
					empty += stacks.isEmpty() ? 1 : 0;
					stacks.forEach(stack -> found.merge(name(stack), stack.getCount(), Integer::sum));
				}
				check(!found.isEmpty() && !found.containsKey("air"), "%s: %d of 300 empty, %s", table, empty, found);
			}
			TreeSet<String> without = new TreeSet<>();
			for (Block block : Props.blocks()) {
				List<ItemStack> drops = Props.drops(level, block.defaultBlockState(), BlockPos.ZERO, DeathTest.player(level), new ItemStack(Items.DIAMOND_PICKAXE));
				if (drops.stream().noneMatch(stack -> stack.is(block.asItem()))) {
					without.add(name(new ItemStack(block)));
				}
			}
			// Glass wants silk touch.
			check(without.size() <= 2, "blocks that do not drop themselves: %s", without);
			check(this.likes().size() >= Organist.WON_OVER, "she likes %s", this.likes().stream().map(Checks::name).toList());
			return null;
		});
	}

	private List<ItemStack> likes() {
		return BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(stack -> stack.is(Organist.LIKES)).toList();
	}

	// ---- The floor, and those who come to play on it

	/** Somewhere high above the land, where nothing is in the way. */
	private void floor(boolean end, int x, int z) {
		this.test.command("gamemode spectator @a");
		this.heart = new Vec3(x + 0.5, FLOOR, z + 0.5);
		this.stage = this.heart;
		this.test.goTo(end, this.heart.add(0, 1, 0));
		this.test.waitUntil(level -> level.hasChunk((x >> 4) + 2, (z >> 4) + 2) && level.hasChunk((x >> 4) - 2, (z >> 4) - 2), 600);
		this.clean();
		this.test.command("gamemode survival @a");
		this.stand(0, 0);
	}

	/** An empty floor, daylight, and nobody there. */
	private void clean() {
		int x = (int) Math.floor(this.heart.x);
		int z = (int) Math.floor(this.heart.z);
		this.test.command("fill %d %d %d %d %d %d minecraft:air", x - 20, FLOOR, z - 20, x + 20, FLOOR + 14, z + 20);
		this.test.command("fill %d %d %d %d %d %d minecraft:deepslate_tiles", x - 24, FLOOR - 1, z - 24, x + 24, FLOOR - 1, z + 24);
		this.test.ask(level -> {
			level.getEntitiesOfClass(Entity.class, new AABB(this.heart, this.heart).inflate(90, 60, 90), one -> !(one instanceof ServerPlayer)).forEach(Entity::discard);
			ServerPlayer player = DeathTest.player(level);
			player.removeAllEffects();
			player.setHealth(20);
			player.getFoodData().setFoodLevel(17);
			player.clearFire();
			return null;
		});
		this.test.stage.waitTicks(2);
	}

	/** Puts the player on the floor. */
	private void stand(double x, double z) {
		this.test.command("tp @a %.2f %d %.2f 0 0", this.heart.x + x, FLOOR, this.heart.z + z);
		this.test.stage.waitTicks(4);
	}

	private BlockPos spot(int x, int y, int z) {
		return BlockPos.containing(this.heart.add(x, y, z));
	}

	private <T extends Entity> T one(ServerLevel level, Class<T> type) {
		return level.getEntitiesOfClass(type, new AABB(this.stage, this.stage).inflate(AROUND + 20, 60, AROUND + 20), Entity::isAlive).stream().findFirst().orElse(null);
	}

	private <T extends Entity, R> R of(Class<T> type, Function<T, R> what, R without) {
		return this.test.ask(level -> {
			T one = this.one(level, type);
			return one == null ? without : what.apply(one);
		});
	}

	/** Waits for the Widow. Nobody dies of waiting: she goes on fighting meanwhile. */
	private int until(Predicate<Widow> what, int ticks) {
		return this.test.waitUntil(level -> {
			this.heal(DeathTest.player(level));
			Widow widow = this.one(level, Widow.class);
			return widow != null && what.test(widow);
		}, ticks);
	}

	private int untilShe(Predicate<Organist> what, int ticks) {
		return this.test.waitUntil(level -> {
			Organist organist = this.one(level, Organist.class);
			return organist != null && what.test(organist);
		}, ticks);
	}

	private void use() {
		this.test.askPlayer(player -> player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND));
	}

	private void useOn(BlockPos pos) {
		this.test.askPlayer(player -> player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false)));
	}

	private boolean has(String advancement) {
		return this.test.ask(level -> Props.advancement(level.getServer(), DeathTest.player(level), "vows/" + advancement)) == 2;
	}

	private int lying(Item item) {
		return this.test.ask(level -> level.getEntitiesOfClass(ItemEntity.class, new AABB(this.stage, this.stage).inflate(AROUND), one -> one.getItem().is(item)).stream().mapToInt(one -> one.getItem().getCount()).sum());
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

	/** Whoever has died presses the button. */
	private void comeBack() {
		this.test.stage.waitFor(client -> client.player != null && client.player.isDeadOrDying(), 100);
		this.test.stage.runOnClient(client -> client.player.respawn());
		this.test.stage.waitTicks(2);
		this.test.stage.setScreen(() -> null);
		this.test.stage.waitFor(client -> client.player != null && client.player.isAlive(), 600);
		// Newer versions let nothing at all happen to somebody until their game has shown them the world, or 60 ticks have passed.
		this.test.stage.waitTicks(80);
	}

	// ---- The fight

	/** The lowest blocks of all pipes that glow. */
	private List<BlockPos> sounding() {
		return this.test.ask(level -> {
			List<BlockPos> feet = new ArrayList<>();
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(this.stage).offset(-AROUND, -10, -AROUND), BlockPos.containing(this.stage).offset(AROUND, 20, AROUND))) {
				BlockState state = level.getBlockState(pos);
				if (PipeBlock.isFoot(state) && state.getValue(PipeBlock.SOUNDING)) {
					feet.add(pos.immutable());
				}
			}
			return feet;
		});
	}

	/** Whether every part of the pipe above this does what its foot does, and how long it is. */
	private String pipe(BlockPos foot) {
		return this.test.ask(level -> {
			int length = 0;
			boolean same = true;
			while (level.getBlockState(foot.above(length)).is(Content.ORGAN_PIPE)) {
				same &= level.getBlockState(foot.above(length)).getValue(PipeBlock.SOUNDING) == level.getBlockState(foot).getValue(PipeBlock.SOUNDING);
				length++;
			}
			return length + (same ? "" : " BROKEN");
		});
	}

	private void hurtHer(float damage) {
		this.test.ask(level -> {
			Widow widow = this.one(level, Widow.class);
			if (widow != null) {
				Props.expose(widow);
				Game.hurt(level, widow, level.damageSources().playerAttack(DeathTest.player(level)), damage);
			}
			return null;
		});
	}

	/** Hits her once, and says how much that took. */
	private float loss(float damage) {
		return this.test.ask(level -> {
			Widow widow = this.one(level, Widow.class);
			Props.expose(widow);
			float before = widow.getHealth();
			Game.hurt(level, widow, level.damageSources().playerAttack(DeathTest.player(level)), damage);
			return before - widow.getHealth();
		});
	}

	private void fight() {
		this.test.command("gamemode spectator @a");
		Frame church = this.test.cathedral(5);
		if (church == null) {
			return;
		}
		BlockPos mourns = church.pos(0, 2, 25);
		BlockPos seat = church.pos(0, 3, 32);
		this.stage = Vec3.atBottomCenterOf(mourns);
		// Nobody she would care about
		this.test.go(Vec3.atBottomCenterOf(church.pos(0, 8, 14)));

		check(this.until(widow -> true, 400) >= 0, "the Widow is there");
		check(this.of(Widow.class, Widow::isMourning, false) && this.of(Widow.class, one -> one.blockPosition().distSqr(mourns) <= 1, false), "she mourns before the altar: %s, supposed to be %s", this.of(Widow.class, one -> one.blockPosition().toShortString(), "gone"), mourns.toShortString());
		check(this.of(Organist.class, one -> one.isSeated() && one.isBound() && one.song() == Song.VESPER, false), "the Organist sits and plays: %s", this.of(Organist.class, one -> one.song() + " at " + one.blockPosition().toShortString(), "gone"));
		check(this.of(Organist.class, one -> one.blockPosition().equals(seat) && OrganBlock.isAt(one.level(), seat, one.getYRot()), false), "and has the organ before her, supposed to be at %s", seat.toShortString());
		int[] widows = this.test.ask(level -> new int[] {level.getEntitiesOfClass(Widow.class, new AABB(this.stage, this.stage).inflate(60)).size(), level.getEntitiesOfClass(Organist.class, new AABB(this.stage, this.stage).inflate(60)).size()});
		check(widows[0] == 1 && widows[1] == 1, "there is one of each: %d and %d", widows[0], widows[1]);
		check(this.sounding().isEmpty(), "no pipe glows yet");
		this.reach(church, seat);
		this.test.command("gamemode creative @a");
		this.go(church, 0, 17);
		this.test.stage.waitTicks(25);
		this.hurtHer(20);
		check(this.of(Widow.class, one -> one.isMourning() && one.getHealth() == one.getMaxHealth(), false), "somebody in creative cannot wake her");

		// In through the door
		this.go(church, 0, 2);
		this.test.command("gamemode survival @a");
		this.test.hold(ItemStack.EMPTY);
		this.test.stage.waitTicks(30);
		check(this.of(Widow.class, Widow::isMourning, false), "from the door she does not notice anyone");
		int heard = this.test.told.size();
		this.go(church, 0, 14);
		int waited = this.until(widow -> widow.doing() == Widow.Doing.RISING, 60);
		check(waited >= 0, "closer by she rises, after %d ticks", waited);
		check(this.of(Organist.class, one -> one.song() == Song.SILENCE, false), "and the music stops");
		waited = this.until(widow -> widow.doing() == Widow.Doing.STALKING, 120);
		check(waited >= 0, "then she comes, after %d ticks", waited);
		check(this.of(Widow.class, one -> ((ServerBossEvent) DeathTest.peek(one, "bar")).isVisible() && !((ServerBossEvent) DeathTest.peek(one, "bar")).getPlayers().isEmpty(), false), "her health is shown");
		check(this.has("uninvited"), "advancement: uninvited");
		waited = this.untilShe(one -> Song.BATTLE.contains(one.song()), 40);
		check(waited >= 0, "the Organist plays %s", this.of(Organist.class, one -> one.song().toString(), "?"));
		this.test.stage.waitTicks(3);
		DeathTest.report("shown: %s", this.test.told.subList(heard, this.test.told.size()));

		this.choking(church);
		this.dance(church);
		this.leaving(church, mourns);
		this.lost(church, mourns);
		this.interrupted(church);
		this.ending(church);
	}

	/** How many of the songs of the fight were played. */
	private static long heard(Map<Song, Integer> songs) {
		return songs.keySet().stream().filter(Song.BATTLE::contains).count();
	}

	private void go(Frame church, int across, int deep) {
		int up = deep >= 30 ? 3 : deep >= 25 ? 2 : 1;
		BlockPos to = church.pos(across, up, deep);
		this.test.command("tp @a %.2f %d %.2f", to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
		this.test.stage.waitTicks(2);
	}

	/** Heals the player each tick, so that the fight goes on for as long as it has to. */
	private void survive() {
		this.test.askPlayer(player -> {
			this.heal(player);
			return null;
		});
	}

	private void heal(ServerPlayer player) {
		if (player.isAlive()) {
			player.setHealth(player.getMaxHealth());
			player.getFoodData().setFoodLevel(20);
		}
	}

	private void choking(Frame church) {
		Song before = null;
		long choked = 0;
		for (String way : List.of("a hand", "a fist", "an arrow", "a hand full of pipes")) {
			int waited = -1;
			for (int i = 0; i < 260 && waited < 0; i++) {
				this.survive();
				waited = this.of(Organist.class, one -> Song.BATTLE.contains(one.song()), false) ? i : -1;
				this.test.stage.waitTick();
			}
			long since = this.time() - choked;
			if (before != null) {
				check(since > 140 && since < 175, "the next song comes %d ticks after she was choked", since);
			}
			// Not while she is a cloud of bats, or the numbers do not mean anything.
			this.until(widow -> widow.doing() == Widow.Doing.STALKING, 200);
			this.survive();
			List<BlockPos> feet = this.sounding();
			Song song = this.of(Organist.class, Organist::song, Song.SILENCE);
			if (!check(waited >= 0 && feet.size() == 1, "%s after %d ticks, and %d pipe sounds", song, waited, feet.size()) || feet.isEmpty()) {
				continue;
			}
			check(before != song, "it is not the song from before");
			before = song;
			BlockPos foot = feet.get(0);
			DeathTest.report("the pipe at %s is %s long", foot.toShortString(), this.pipe(foot));
			check(!this.pipe(foot).contains("BROKEN"), "all of it glows");

			float whole = this.loss(20);
			if (way.equals("a hand")) {
				this.useOn(foot);
			} else if (way.equals("a fist")) {
				this.test.askPlayer(player -> {
					player.level().getBlockState(foot).attack(player.level(), foot, player);
					return null;
				});
			} else if (way.equals("an arrow")) {
				this.test.command("summon minecraft:arrow %.2f %d %.2f {Motion:[0.0d,-1.0d,0.0d]}", foot.getX() + 0.5, foot.getY() + Integer.parseInt(this.pipe(foot)) + 1, foot.getZ() + 0.5);
				this.test.waitUntil(level -> !level.getBlockState(foot).getValue(PipeBlock.SOUNDING), 40);
			} else {
				this.test.hold(new ItemStack(Content.ORGAN_PIPE));
				this.useOn(foot);
				check(this.carried(Content.ORGAN_PIPE.asItem()) == 1, "nothing is built onto a pipe that sounds");
				this.test.hold(ItemStack.EMPTY);
			}
			choked = this.time();
			check(this.of(Organist.class, one -> one.song() == Song.SILENCE, false), "%s chokes it", way);
			check(this.of(Widow.class, one -> one.doing() == Widow.Doing.REELING, false), "she reels: %s", this.of(Widow.class, one -> one.doing().toString(), "gone"));
			check(this.sounding().isEmpty(), "no pipe glows any more");
			float more = this.loss(20);
			check(more > whole * 1.4F, "20 damage took %.1f, and %.1f while she reels", whole, more);
			if (way.equals("a hand")) {
				check(this.has("choke"), "advancement: choke");
			}
			int reels = this.until(widow -> widow.doing() != Widow.Doing.REELING, 200);
			DeathTest.report("she reeled for %d ticks", reels);
		}
	}

	private long time() {
		return this.test.ask(level -> level.getGameTime());
	}

	/** Whether somebody can stand here, and with their eyes where. Null if not. */
	private static Vec3 eyes(ServerLevel level, double x, int y, double z) {
		AABB body = new AABB(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3);
		return level.noCollision(body) && !level.noCollision(body.move(0, -0.2, 0)) ? new Vec3(x, y + 1.62, z) : null;
	}

	/** Whether anything of the pipe that stands here can be seen from there, and is no further away than this. */
	private static boolean sees(ServerLevel level, Vec3 eyes, BlockPos foot, double reach) {
		for (int up = 0; level.getBlockState(foot.above(up)).is(Content.ORGAN_PIPE); up++) {
			for (int i = 0; i < 9; i++) {
				Vec3 at = Vec3.atCenterOf(foot.above(up)).add((i % 3 - 1) * 0.28, 0, (i / 3 - 1) * 0.28);
				if (eyes.distanceTo(at) <= reach) {
					BlockPos hit = level.clip(new ClipContext(eyes, at, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, DeathTest.player(level))).getBlockPos();
					if (hit.getX() == foot.getX() && hit.getZ() == foot.getZ() && level.getBlockState(hit).is(Content.ORGAN_PIPE)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/** Any of the pipes may be the one that sounds, so there has to be a way to strike each of them. */
	private void reach(Frame church, BlockPos seat) {
		List<String> far = new ArrayList<>();
		List<String> never = new ArrayList<>();
		int count = this.test.ask(level -> {
			int all = 0;
			for (BlockPos pos : BlockPos.betweenClosed(seat.offset(-40, -5, -40), seat.offset(40, 3, 40))) {
				if (!PipeBlock.isFoot(level.getBlockState(pos))) {
					continue;
				}
				all++;
				BlockPos foot = pos.immutable();
				boolean isNear = false;
				for (int i = 0; i < 21 * 21 * 9 && !isNear; i++) {
					Vec3 eyes = eyes(level, foot.getX() + 0.5 + (i % 21 - 10) * 0.5, foot.getY() + i / 441 - 6, foot.getZ() + 0.5 + (i / 21 % 21 - 10) * 0.5);
					isNear = eyes != null && sees(level, eyes, foot, 4.5);
				}
				if (isNear) {
					continue;
				}
				boolean isSeen = false;
				for (int across = -5; across <= 5 && !isSeen; across++) {
					for (int deep = 2; deep < 33 && !isSeen; deep++) {
						for (int up = 0; up <= 3 && !isSeen; up++) {
							BlockPos stands = church.pos(across, up, deep);
							Vec3 eyes = eyes(level, stands.getX() + 0.5, stands.getY(), stands.getZ() + 0.5);
							isSeen = eyes != null && sees(level, eyes, foot, 60);
						}
					}
				}
				(isSeen ? far : never).add(foot.toShortString());
			}
			return all;
		});
		check(count > 0 && never.isEmpty(), "%d pipes, of which nobody can ever strike %s", count, never);
		check(far.isEmpty(), "only with a bow: %s", far);
	}

	/** Lets her do what she likes for a while, and writes down what that is. */
	private void dance(Frame church) {
		Set<Widow.Doing> seen = EnumSet.noneOf(Widow.Doing.class);
		Map<Song, Integer> songs = new EnumMap<>(Song.class);
		Set<String> effects = new TreeSet<>();
		int[][] spots = {{0, 20}, {4, 14}, {-4, 21}, {3, 18}, {-3, 13}, {0, 15}};
		float worst = 0;
		int untouchable = 0;
		int touched = 0;
		int stuck = 0;
		int lost = 0;
		double furthest = 0;
		float most = 0;
		boolean wasFlying = false;
		Set<Widow.Doing> everything = EnumSet.of(Widow.Doing.STALKING, Widow.Doing.SWEEPING, Widow.Doing.LUNGING, Widow.Doing.CASTING, Widow.Doing.FLYING);
		int ticks = 0;
		// What comes next is up to chance, so a few fights take longer before everything has been seen and heard. And a song
		// that has only just begun gets the time to do something.
		for (int i = 0; i < 2600 || i < 9000 && !(seen.containsAll(everything) && heard(songs) >= 3 && songs.values().stream().allMatch(count -> count > 40)); i++) {
			ticks++;
			if (i % 70 == 0) {
				int[] spot = spots[i / 70 % spots.length];
				this.go(church, spot[0], spot[1]);
			}
			float[] now = this.test.ask(level -> {
				ServerPlayer player = DeathTest.player(level);
				Widow widow = this.one(level, Widow.class);
				Organist organist = this.one(level, Organist.class);
				float lostNow = player.getMaxHealth() - player.getHealth();
				player.setHealth(player.getMaxHealth());
				player.getFoodData().setFoodLevel(20);
				for (String effect : List.of("slowness", "darkness", "wither")) {
					if (Props.has(player, effect)) {
						effects.add(organist.song() + ":" + effect);
					}
				}
				songs.merge(organist.song(), 1, Integer::sum);
				seen.add(widow.doing());
				boolean flies = widow.doing() == Widow.Doing.FLYING;
				float health = widow.getHealth();
				Props.expose(widow);
				boolean hit = flies && Game.hurt(level, widow, level.damageSources().playerAttack(player), 50);
				boolean inWall = !flies && !level.noCollision(widow, widow.getBoundingBox().deflate(0.05));
				double far = Math.sqrt(widow.distanceToSqr(this.stage));
				if (widow.getHealth() < 160) {
					widow.setHealth(200);
				}
				return new float[] {lostNow, flies ? 1 : 0, hit || flies && widow.getHealth() < health ? 1 : 0, inWall ? 1 : 0, (float) far, widow.getY() < this.stage.y - 3 ? 1 : 0};
			});
			worst = Math.max(worst, now[0]);
			untouchable += (int) now[1];
			touched += (int) now[2];
			boolean isFlying = now[1] > 0;
			if (!isFlying) {
				stuck += (int) now[3];
				furthest = Math.max(furthest, now[4]);
			}
			lost += (int) now[5];
			wasFlying |= isFlying;
			this.test.stage.waitTick();
		}
		DeathTest.report("in %d ticks she did %s, songs %s, effects %s", ticks, seen, songs, effects);
		check(seen.containsAll(everything), "she can do everything: %s", seen);
		check(heard(songs) >= 3, "the songs change");
		check(!songs.containsKey(Song.DIRGE) || effects.contains("DIRGE:slowness"), "the dirge weighs down");
		check(!songs.containsKey(Song.NOCTURNE) || effects.contains("NOCTURNE:darkness"), "the nocturne darkens");
		check(worst > 3 && worst < 14, "the most the player lost in one tick: %.1f", worst);
		check(untouchable > 0 && touched == 0, "as bats she was not hurt once in %d ticks", untouchable);
		check(stuck < 10, "she was in a wall for %d ticks", stuck);
		check(furthest < 40 && lost == 0, "she stayed in the church: %.1f blocks away at most, %d ticks far below", furthest, lost);

		// Whatever is thrown at the Organist
		this.test.ask(level -> {
			Organist organist = this.one(level, Organist.class);
			ServerPlayer player = DeathTest.player(level);
			float health = organist.getHealth();
			boolean any = false;
			for (var source : List.of(level.damageSources().playerAttack(player), level.damageSources().magic(), level.damageSources().generic(), level.damageSources().lava(), level.damageSources().mobAttack(this.one(level, Widow.class)))) {
				Props.expose(organist);
				any |= Game.hurt(level, organist, source, 100);
			}
			check(!any && organist.getHealth() == health && organist.isAlive(), "nothing hurts the Organist: %.0f of %.0f", organist.getHealth(), health);
			return null;
		});
		this.until(widow -> widow.doing() != Widow.Doing.FLYING, 200);
		most = this.loss(1000);
		check(most > 5 && most <= 32 * 1.01F, "1000 damage take %.1f at once", most);

		// Below half. She does this once in a fight, and has done it by now: the choking took more than half of her. So it is given
		// back to her, at a moment in which nothing keeps her from it.
		int waited = this.until(widow -> {
			if (widow.doing() != Widow.Doing.STALKING) {
				return false;
			}
			check((boolean) DeathTest.peek(widow, "isRoused"), "she has been below half before");
			DeathTest.poke(widow, "isRoused", false);
			widow.setHealth(100);
			return true;
		}, 300);
		this.test.stage.waitTicks(2);
		check(waited >= 0 && this.of(Widow.class, one -> one.isFurious() && one.doing() == Widow.Doing.FLYING, false), "below half she takes wing at once: %s", this.of(Widow.class, one -> one.doing().toString(), "gone"));
	}

	private void leaving(Frame church, BlockPos mourns) {
		this.test.command("gamemode spectator @a");
		int waited = this.until(Widow::isMourning, 400);
		check(waited >= 0, "with nobody left she goes back, after %d ticks", waited);
		check(this.of(Widow.class, one -> one.getHealth() == one.getMaxHealth() && one.blockPosition().distSqr(mourns) <= 1, false), "in full health, to where she was: %s", this.of(Widow.class, one -> one.getHealth() + " at " + one.blockPosition().toShortString(), "gone"));
		check(this.of(Widow.class, one -> !((ServerBossEvent) DeathTest.peek(one, "bar")).isVisible() && !one.isNoGravity() && !one.noPhysics, false), "her health is no longer shown");
		check(this.of(Organist.class, one -> one.song() == Song.VESPER && one.isSeated() && !one.isFighting(), false), "and the Organist plays vesper again");
		check(this.sounding().isEmpty(), "no pipe is left glowing");
	}

	/** Goes far away from something, and waits until the world has put it away. */
	private boolean abandon(Entity what, Vec3 to) {
		this.test.command("gamemode spectator @a");
		this.test.go(to);
		int waited = -1;
		for (int i = 0; i < 1200 && waited < 0; i++) {
			if (i % 20 == 19) {
				// A server that is always behind never gets round to putting anything away, unless it saves.
				this.test.game.computeOnServer(server -> server.saveAllChunks(true, true, false));
			}
			waited = this.test.ask(level -> what.isRemoved()) ? i : -1;
			this.test.stage.waitTick();
		}
		return check(waited >= 0, "%s is put away after %d ticks", what.getClass().getSimpleName(), waited);
	}

	/** The player loses. Whoever comes to look afterwards finds everything as it was. */
	private void lost(Frame church, BlockPos mourns) {
		this.test.command("gamemode survival @a");
		this.survive();
		this.go(church, 0, 16);
		check(this.untilShe(one -> Song.BATTLE.contains(one.song()), 300) >= 0, "she fights once more");
		this.test.ask(level -> {
			this.one(level, Widow.class).setHealth(180);
			return null;
		});
		this.test.command("kill @a");
		this.comeBack();
		this.test.command("gamemode spectator @a");
		this.test.goTo(true, Vec3.atBottomCenterOf(church.pos(0, 8, 14)));
		int waited = this.until(Widow::isMourning, 400);
		check(waited >= 0 && this.of(Widow.class, one -> one.getHealth() == one.getMaxHealth() && one.blockPosition().distSqr(mourns) <= 1, false), "after the player has died she mourns again in full health, seen after %d ticks", waited);
		check(this.sounding().isEmpty() && this.of(Organist.class, one -> one.song() == Song.VESPER && !one.isFighting(), false), "to vesper");
	}

	/** The world is closed in the middle of the fight, and opened again. */
	private void interrupted(Frame church) {
		this.test.command("gamemode survival @a");
		this.survive();
		this.go(church, 0, 16);
		check(this.untilShe(one -> Song.BATTLE.contains(one.song()), 300) >= 0, "another fight begins");
		this.test.stage.waitTicks(20);
		Widow before = this.of(Widow.class, one -> one, null);
		this.test.ask(level -> {
			// How long it takes the world to do so is not what this is about.
			DeathTest.poke(before, "alone", -100000);
			before.setHealth(200);
			return null;
		});
		this.abandon(before, this.stage.add(4000, 60, 0));
		this.test.command("gamemode survival @a");
		this.test.go(Vec3.atBottomCenterOf(church.pos(0, 1, 16)));
		int waited = this.until(widow -> widow != before, 200);
		check(waited >= 0 && this.of(Widow.class, one -> !one.isMourning() && one.getHealth() < 260, false), "she is back in the middle of it: %s with %.0f health", this.of(Widow.class, one -> one.doing().toString(), "gone"), this.of(Widow.class, one -> one.getHealth(), 0F));
		waited = this.untilShe(one -> one.isFighting() && Song.BATTLE.contains(one.song()), 200);
		check(waited >= 0 && this.sounding().size() == 1, "the Organist plays on after %d ticks, and %d pipe sounds", waited, this.sounding().size());
		waited = this.until(one -> ((ServerBossEvent) DeathTest.peek(one, "bar")).isVisible() && !((ServerBossEvent) DeathTest.peek(one, "bar")).getPlayers().isEmpty(), 60);
		check(waited >= 0, "her health is shown again after %d ticks", waited);
		Set<Widow.Doing> seen = EnumSet.noneOf(Widow.Doing.class);
		int stuck = 0;
		for (int i = 0; i < 300; i++) {
			this.survive();
			seen.add(this.of(Widow.class, Widow::doing, Widow.Doing.MOURNING));
			stuck += this.test.ask(level -> {
				Widow widow = this.one(level, Widow.class);
				return widow.doing() != Widow.Doing.FLYING && !level.noCollision(widow, widow.getBoundingBox().deflate(0.05)) ? 1 : 0;
			});
			this.test.stage.waitTick();
		}
		check(seen.size() > 2 && !seen.contains(Widow.Doing.MOURNING) && stuck < 10, "she goes on: %s, in a wall for %d ticks", seen, stuck);
		// The way to the altar is hers as well.
		this.test.command("gamemode spectator @a");
		check(this.until(Widow::isMourning, 400) >= 0, "and gives up as always");
		check(this.sounding().isEmpty() && this.of(Organist.class, one -> one.song() == Song.VESPER, false), "with nothing left glowing");
	}

	private void ending(Frame church) {
		this.test.command("gamemode survival @a");
		this.survive();
		this.go(church, 0, 16);
		check(this.until(widow -> widow.doing() == Widow.Doing.STALKING, 300) >= 0, "she comes a second time");
		check(this.untilShe(one -> Song.BATTLE.contains(one.song()), 60) >= 0, "to music");
		int hits = 0;
		for (; hits < 400 && this.of(Widow.class, one -> true, false); hits++) {
			this.survive();
			this.hurtHer(40);
			this.test.stage.waitTicks(2);
		}
		check(!this.of(Widow.class, one -> true, false), "she dies after %d blows of 40", hits);
		this.test.stage.waitTicks(3);
		check(this.sounding().isEmpty(), "the organ falls silent");
		check(this.has("widow"), "advancement: widow");
		int waited = this.test.waitUntil(level -> this.lying(Content.WIDOWS_RING) + this.carried(Content.WIDOWS_RING) > 0, 60);
		check(waited >= 0 && this.lying(Content.SCYTHE) + this.carried(Content.SCYTHE) > 0, "she leaves %d ring and %d scythe", this.lying(Content.WIDOWS_RING) + this.carried(Content.WIDOWS_RING), this.lying(Content.SCYTHE) + this.carried(Content.SCYTHE));
		check(this.of(Organist.class, one -> !one.isBound() && one.song() == Song.SILENCE, false), "the Organist is free");
		waited = this.untilShe(one -> !one.isSeated(), 120);
		check(waited >= 0, "she gets up after %d ticks", waited);
		this.test.stage.waitTicks(40);
		DeathTest.report("last words: %s", this.test.told.get(this.test.told.size() - 1));
	}

	// ---- The Organist

	private void click() {
		this.test.askPlayer(player -> {
			Props.click(player, this.one((ServerLevel) player.level(), Organist.class));
			return null;
		});
	}

	private void offer(ItemStack stack) {
		this.test.hold(stack);
		String said = this.test.heard(this::click);
		DeathTest.report("%s -> %s", stack.isEmpty() ? "nothing" : name(stack), said.isEmpty() ? "(silence)" : said);
	}

	private double apart() {
		return this.test.askPlayer(player -> {
			Organist organist = this.one((ServerLevel) player.level(), Organist.class);
			return organist == null ? 9999.0 : (double) organist.distanceTo(player);
		});
	}

	private boolean isFollowing() {
		return this.of(Organist.class, one -> (boolean) DeathTest.peek(one, "isFollowing"), false);
	}

	private void sneakClick() {
		this.test.hold(ItemStack.EMPTY);
		this.test.askPlayer(player -> {
			player.setShiftKeyDown(true);
			Props.click(player, this.one((ServerLevel) player.level(), Organist.class));
			player.setShiftKeyDown(false);
			return null;
		});
		this.test.stage.waitTicks(2);
	}

	private void court() {
		this.floor(false, 500, 500);
		this.test.ask(level -> {
			Game.settle(level, Content.ORGANIST, this.spot(0, 0, 3), 180, organist -> {
			});
			return null;
		});
		this.test.stage.waitTicks(5);
		// The land around has only just been made, and she may take a moment to be seen in it.
		this.test.waitUntil(level -> this.one(level, Organist.class) != null, 100);
		check(this.of(Organist.class, one -> !one.isBound() && !one.isWed() && one.fondness() == 0, false), "an Organist who belongs to nobody");
		this.offer(ItemStack.EMPTY);
		this.offer(new ItemStack(Items.ROTTEN_FLESH));
		check(this.carried(Items.ROTTEN_FLESH) == 1 && this.of(Organist.class, Organist::fondness, -1) == 0, "she does not want just anything");

		// What somebody else has given her does not count.
		this.test.ask(level -> {
			@SuppressWarnings("unchecked")
			Map<String, Set<String>> presents = (Map<String, Set<String>>) DeathTest.peek(this.one(level, Organist.class), "presents");
			presents.put("00000000-0000-0001-0000-000000000001", Set.of("minecraft:poppy", "minecraft:cake", "minecraft:book"));
			return null;
		});
		check(this.of(Organist.class, Organist::fondness, -1) == 3 && this.test.askPlayer(player -> this.one((ServerLevel) player.level(), Organist.class).fondness(player)) == 0, "somebody else has given her presents");
		this.offer(new ItemStack(Content.WIDOWS_RING));
		check(!this.of(Organist.class, Organist::isWed, true) && this.carried(Content.WIDOWS_RING) == 1, "which does not help anyone but them");
		this.test.ask(level -> {
			((Map<?, ?>) DeathTest.peek(this.one(level, Organist.class), "presents")).clear();
			return null;
		});

		// Too soon
		this.offer(new ItemStack(Content.WIDOWS_RING));
		check(!this.of(Organist.class, Organist::isWed, true) && this.carried(Content.WIDOWS_RING) == 1, "a stranger's ring she gives back");

		List<ItemStack> likes = this.test.ask(level -> this.likes());
		DeathTest.report("she likes %s", likes.stream().map(Checks::name).toList());
		if (!check(likes.size() >= Organist.WON_OVER, "there are enough things she likes")) {
			return;
		}
		for (int i = 0; i < Organist.WON_OVER; i++) {
			Item gift = likes.get(i).getItem();
			this.offer(new ItemStack(gift, Math.min(2, likes.get(i).getMaxStackSize())));
			check(this.of(Organist.class, Organist::fondness, -1) == i + 1, "present %d is welcome: %s", i + 1, name(likes.get(i)));
			this.offer(new ItemStack(gift));
			check(this.of(Organist.class, Organist::fondness, -1) == i + 1 && this.carried(gift) == 1, "the same again is not");
		}
		check(this.has("courting"), "advancement: courting");

		this.test.hold(new ItemStack(Content.WEDDING_BAND));
		String said = this.test.heard(this::use);
		check(said.startsWith("Nobody answers"), "nobody comes to somebody who is not married: %s", said);
		this.lay("overworld", 895, 495, "deepslate_tiles");
		this.offer(new ItemStack(Content.WIDOWS_RING));
		check(this.of(Organist.class, Organist::isWed, false) && this.test.askPlayer(player -> this.one((ServerLevel) player.level(), Organist.class).isWedTo(player)), "she says yes");
		check(this.of(Organist.class, one -> one.song() == Song.WEDDING, false), "there is music");
		check(this.carried(Content.WIDOWS_RING) == 0 && this.carried(Content.WEDDING_BAND) == 1, "one ring for another");
		check(this.has("married"), "advancement: married");
		this.hurry();
		int waited = this.untilShe(one -> one.song() == Song.SILENCE, 900);
		check(waited >= 0 && this.isFollowing(), "after %d ticks the wedding is over, and she comes along", waited);

		this.following();
		this.cart();
		this.waits();
		this.called();
		this.left();
		this.home();
		this.band();
	}

	/**
	 * Sends the player to another world the way a typed command does. Those come in while the server waits for its next tick, and
	 * it spends that time on whatever its chunks have left to do. Elsewhere this test lets the next tick begin at once.
	 */
	/** She looks after her place once a second, by her age. Like this it is never time for that. */
	private void youthful() {
		this.test.ask(level -> {
			Organist organist = this.one(level, Organist.class);
			if (organist != null) {
				organist.tickCount = 2;
			}
			return null;
		});
	}

	private void depart(String world, Vec3 to) {
		this.test.game.runOnServer(server -> {
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "execute in minecraft:" + world + " run " + DeathTest.at("tp @a %.2f %.2f %.2f", to.x, to.y, to.z));
			for (int i = 0; i < 50; i++) {
				for (ServerLevel level : server.getAllLevels()) {
					while (level.getChunkSource().pollTask()) {
						Thread.onSpinWait();
					}
				}
				try {
					Thread.sleep(1);
				} catch (InterruptedException e) {
					throw new IllegalStateException(e);
				}
			}
		});
	}

	/** A floor of eleven by eleven to land on. The place is not kept loaded afterwards: nobody may owe it to the test that they are not lost. */
	private void lay(String world, int x, int z, String of) {
		String there = "execute in minecraft:" + world + " run ";
		this.test.game.runCommand(there + DeathTest.at("forceload add %d %d %d %d", x, z, x + 10, z + 10));
		for (int i = 0; i < 1200 && !this.test.game.computeOnServer(server -> {
			ServerLevel level = world.equals("overworld") ? server.overworld() : server.getLevel(Level.END);
			return level.hasChunk(x >> 4, z >> 4) && level.hasChunk(x + 10 >> 4, z >> 4) && level.hasChunk(x >> 4, z + 10 >> 4) && level.hasChunk(x + 10 >> 4, z + 10 >> 4);
		}); i++) {
			this.test.stage.waitTick();
		}
		this.test.stage.waitTicks(10);
		this.test.game.runCommand(there + DeathTest.at("fill %d 200 %d %d 204 %d minecraft:air", x, z, x + 10, z + 10));
		this.test.game.runCommand(there + DeathTest.at("fill %d 199 %d %d 199 %d minecraft:%s", x, z, x + 10, z + 10, of));
		this.test.game.runCommand(there + DeathTest.at("forceload remove %d %d %d %d", x, z, x + 10, z + 10));
	}

	private void following() {
		this.stand(14, 0);
		int waited = this.test.waitUntil(level -> this.apart() < 5, 200);
		check(waited >= 0, "she walks after the player, %d ticks, %.1f blocks apart", waited, this.apart());
		this.sneakClick();
		check(!this.isFollowing(), "asked to stay, she stays");
		this.stand(-14, 0);
		this.test.stage.waitTicks(80);
		check(this.apart() > 15, "even if the player goes: %.1f blocks apart", this.apart());
		this.stand(12, 0);
		this.sneakClick();
		check(this.isFollowing(), "asked again, she comes");

		// Far away
		this.lay("overworld", 895, 495, "deepslate_tiles");
		this.lay("the_end", 1995, -5, "end_stone");
		this.lay("overworld", 495, 495, "deepslate_tiles");
		this.stage = new Vec3(900.5, 200, 500.5);
		this.test.go(this.stage);
		waited = this.test.waitUntil(level -> this.apart() < 6, 200);
		check(waited >= 0, "400 blocks further on she is there again, after %d ticks, %.1f blocks apart", waited, this.apart());

		// Straight on, before she has even looked around. She may not need her once-a-second look for that.
		Vec3 far = this.stage;
		this.stage = this.heart;
		this.test.go(this.heart);
		this.test.waitUntil(level -> this.apart() < 6, 200);
		this.youthful();
		this.stage = far;
		this.test.command("tp @a %.2f %.2f %.2f", this.stage.x, this.stage.y, this.stage.z);
		for (int i = 0; i < 15; i++) {
			this.youthful();
			this.test.stage.waitTick();
		}
		check(this.apart() < 6, "she catches up again, %.1f blocks apart", this.apart());

		// To another world and back. By command, that is between two ticks, and more than once: it is a close thing.
		Vec3 end = new Vec3(2000.5, 200, 0.5);
		for (int i = 0; i < 4; i++) {
			Vec3 from = this.stage;
			this.stage = end;
			this.depart("the_end", end);
			this.test.goTo(true, end);
			waited = this.test.waitUntil(level -> this.apart() < 8, 200);
			boolean isThere = check(waited >= 0 && this.test.askPlayer(player -> player.level().dimension() == Level.END), "she comes to the End as well, after %d ticks", waited);
			check(this.test.askPlayer(player -> {
				Organist organist = this.one((ServerLevel) player.level(), Organist.class);
				return organist != null && organist.isWedTo(player) && organist.fondness() == Organist.WON_OVER;
			}), "and remembers everything");
			this.stage = isThere ? this.heart : from;
			this.depart("overworld", this.stage);
			this.test.goTo(false, this.stage);
			waited = this.test.waitUntil(level -> this.apart() < 8, 200);
			if (isThere) {
				check(waited >= 0, "and back, after %d ticks", waited);
			} else {
				check(false, "she had been left behind, and is %s where she was", waited >= 0 ? "still" : "not even");
			}
			this.stage = this.heart;
			this.test.go(this.heart);
			this.test.waitUntil(level -> this.apart() < 8, 200);
		}
		check(this.everywhere() == 1, "there is still only one of her: %d", this.everywhere());
	}

	/** The player cannot even wait until the music is over. */
	private void hurry() {
		this.stage = new Vec3(900.5, 200, 500.5);
		this.test.go(this.stage);
		int waited = this.test.waitUntil(level -> this.apart() < 8, 200);
		check(waited >= 0 && this.of(Organist.class, one -> one.song() == Song.WEDDING, false), "she leaves her own wedding with the player, after %d ticks, and the music comes along", waited);
		this.stage = this.heart;
		this.test.go(this.heart);
		check(this.test.waitUntil(level -> this.apart() < 8, 200) >= 0, "and comes back to it");
	}

	/** Whether she gets into the cart that stands around, if nobody makes her. */
	private boolean boards() {
		// Nobody gets in again right after they got out.
		this.test.stage.waitTicks(70);
		return this.test.ask(level -> {
			Organist organist = this.one(level, Organist.class);
			Entity cart = level.getEntitiesOfClass(Entity.class, new AABB(this.heart, this.heart).inflate(40), one -> BuiltInRegistries.ENTITY_TYPE.getKey(one.getType()).getPath().equals("minecart")).get(0);
			boolean rides = organist.startRiding(cart);
			organist.stopRiding();
			return rides;
		});
	}

	/** While she waits, nothing takes her away, and nobody does. */
	private void waits() {
		this.stand(0, 0);
		this.test.waitUntil(level -> this.apart() < 5, 200);
		check(this.boards(), "with the player she would get into a cart");
		this.sneakClick();
		check(!this.boards(), "while she waits for them, she does not");

		BlockPos other = this.spot(12, 0, 12);
		Mob husk = this.test.ask(level -> {
			Mob mob = Props.husk(level);
			Props.put(mob, Vec3.atBottomCenterOf(other));
			mob.setPersistenceRequired();
			level.addFreshEntity(mob);
			mob.removeFreeWill();
			level.setBlockAndUpdate(other, Blocks.END_PORTAL.defaultBlockState());
			level.setBlockAndUpdate(this.one(level, Organist.class).blockPosition(), Blocks.END_PORTAL.defaultBlockState());
			return mob;
		});
		int waited = this.test.waitUntil(level -> husk.isRemoved() || husk.level() != level, 200);
		this.test.stage.waitTicks(20);
		check(waited >= 0 && this.of(Organist.class, one -> true, false), "nor does she go through a door that takes others after %d ticks", waited);
		this.test.command("fill %d %d %d %d %d %d minecraft:air replace minecraft:end_portal", this.spot(-15, 0, 0).getX(), FLOOR, this.spot(0, 0, -15).getZ(), this.spot(15, 0, 0).getX(), FLOOR, this.spot(0, 0, 15).getZ());

		// Her player is not there, but somebody else is.
		this.stand(0, 0);
		this.sneakClick();
		String spouse = this.test.ask(level -> {
			Organist one = this.one(level, Organist.class);
			String whose = (String) DeathTest.peek(one, "spouse");
			DeathTest.poke(one, "spouse", "00000000-0000-0001-0000-000000000001");
			return whose;
		});
		check(this.isFollowing() && !this.boards(), "nobody else takes her for a ride");
		this.test.ask(level -> {
			DeathTest.poke(this.one(level, Organist.class), "spouse", spouse);
			return null;
		});
	}

	/** How many of her there are, in all worlds together. */
	private int everywhere() {
		return this.test.game.computeOnServer(server -> {
			int count = 0;
			for (ServerLevel level : server.getAllLevels()) {
				for (Entity entity : level.getAllEntities()) {
					count += entity instanceof Organist && entity.isAlive() ? 1 : 0;
				}
			}
			return count;
		});
	}

	/** Leaves her in a place that the world puts away, and goes to another world. */
	private void forsake(Vec3 end) {
		Organist before = this.of(Organist.class, one -> one, null);
		this.test.command("gamemode spectator @a");
		this.stage = end;
		this.test.goTo(true, end);
		this.abandon(before, end);
		check(this.everywhere() == 0, "and is nowhere at hand");
	}

	/** Where she is, the world does not know by itself. The band does. */
	private void called() {
		Vec3 end = new Vec3(2000.5, 200, 0.5);
		this.test.waitUntil(level -> this.apart() < 5, 200);
		this.sneakClick();
		check(!this.isFollowing(), "she waits");
		this.test.stage.waitTicks(25);
		this.forsake(end);
		this.test.command("gamemode survival @a");
		this.test.hold(new ItemStack(Content.WEDDING_BAND));
		this.use();
		int waited = this.test.waitUntil(level -> this.apart() < 8, 1000);
		check(waited >= 0 && this.isFollowing(), "called with the band, she comes from another world in %d ticks", waited);
		check(this.test.askPlayer(player -> {
			Organist organist = this.one((ServerLevel) player.level(), Organist.class);
			return organist != null && organist.isWedTo(player) && organist.fondness() == Organist.WON_OVER;
		}) && this.everywhere() == 1, "she is the same as ever, and there is one of her: %d", this.everywhere());
		this.test.stage.waitTicks(70);
		String said = this.test.heard(this::use);
		check(said.contains("with you already"), "called once more, she says: %s", said);

		// And if the world should ever lose sight of her while she follows, nobody has to call.
		this.test.command("gamemode spectator @a");
		this.test.stage.waitTicks(25);
		this.test.ask(level -> {
			((Set<?>) DeathTest.peek(this.one(level, Organist.class), "WIVES")).clear();
			return null;
		});
		Organist before = this.of(Organist.class, one -> one, null);
		this.stage = this.heart;
		this.test.goTo(false, this.heart.add(0, 1, 0));
		this.abandon(before, this.heart.add(0, 1, 0));
		this.test.command("gamemode survival @a");
		this.stand(0, 0);
		waited = this.test.waitUntil(level -> this.apart() < 8, 1000);
		check(waited >= 0 && this.everywhere() == 1, "lost on the way, she is looked for and there in %d ticks", waited);
	}

	/** She sits in something, and the player goes. */
	private void cart() {
		this.stand(-18, -18);
		this.test.waitUntil(level -> this.apart() < 5, 200);
		BlockPos at = this.of(Organist.class, Entity::blockPosition, BlockPos.ZERO);
		this.test.command("summon minecraft:minecart %d %d %d", at.getX(), at.getY(), at.getZ());
		this.test.command("ride @e[type=tilldeath:organist,limit=1] mount @e[type=minecraft:minecart,limit=1]");
		check(this.of(Organist.class, Entity::isPassenger, false), "she sits in a cart");
		this.stand(18, 18);
		int waited = this.test.waitUntil(level -> this.apart() < 6, 100);
		check(waited >= 0 && !this.of(Organist.class, Entity::isPassenger, true), "and gets out when the player goes: %d ticks", waited);
	}

	/** The player dies far from where they come back, and takes their time about it. */
	private void left() {
		this.stand(0, 0);
		this.test.waitUntil(level -> this.apart() < 5, 200);
		this.test.command("kill @a");
		for (int i = 0; i < 200; i++) {
			if (i % 20 == 19) {
				this.test.game.computeOnServer(server -> server.saveAllChunks(true, true, false));
			}
			this.test.stage.waitTick();
		}
		this.comeBack();
		this.stage = this.test.askPlayer(player -> player.position());
		double far = this.stage.distanceTo(this.heart);
		int waited = this.test.waitUntil(level -> this.apart() < 8, 200);
		check(far > 200 && waited >= 0, "after the player has died, and come back %.0f blocks away, she is there in %d ticks", far, waited);
		this.stage = this.heart;
		this.test.command("gamemode spectator @a");
		this.test.go(this.heart.add(0, 1, 0));
		this.test.command("gamemode survival @a");
		this.stand(0, 0);
		check(this.test.waitUntil(level -> this.apart() < 8, 200) >= 0, "and comes back with them");
	}

	private void home() {
		// She is asked to stay, and an organ is brought in.
		this.sneakClick();
		check(!this.isFollowing(), "she stays at home");
		BlockPos organ = this.spot(5, 0, 5);
		this.test.ask(level -> level.setBlockAndUpdate(organ, Content.ORGAN.defaultBlockState().setValue(OrganBlock.FACING, Direction.NORTH)));
		int waited = this.untilShe(Organist::isSeated, 600);
		check(waited >= 0, "she finds the organ after %d ticks, and sits at %s", waited, this.of(Organist.class, one -> one.blockPosition().toShortString(), "?"));
		waited = this.untilShe(one -> one.song() == Song.VESPER, 100);
		check(waited >= 0, "she plays");
		this.stand(3, 2);
		check(this.test.waitUntil(level -> Props.has(DeathTest.player(level), "regeneration"), 100) >= 0, "it does the player good");
		Map<Song, String> comforts = Map.of(Song.REQUIEM, "strength", Song.DIRGE, "resistance", Song.TOCCATA, "haste", Song.NOCTURNE, "night_vision", Song.VESPER, "regeneration");
		this.test.hold(ItemStack.EMPTY);
		for (int i = 1; i <= Song.HOME.size(); i++) {
			Song next = Song.HOME.get(i % Song.HOME.size());
			String said = this.test.heard(() -> this.useOn(organ));
			check(this.of(Organist.class, one -> one.song() == next, false), "the page turns to %s: %s", next, said);
			this.test.command("effect clear @a");
			check(this.test.waitUntil(level -> Props.has(DeathTest.player(level), comforts.get(next)), 100) >= 0, "which gives %s", comforts.get(next));
		}
		this.useOn(organ);
		this.test.stage.waitTicks(3);
		Song kept = this.of(Organist.class, Organist::song, Song.SILENCE);

		// Every so often there is something for the player.
		this.test.hold(ItemStack.EMPTY);
		this.test.ask(level -> {
			DeathTest.poke(this.one(level, Organist.class), "nextPresent", 0);
			return null;
		});
		waited = this.test.waitUntil(level -> !DeathTest.player(level).getInventory().isEmpty(), 100);
		check(waited >= 0, "a present after %d ticks: %s", waited, this.test.askPlayer(player -> {
			List<String> all = new ArrayList<>();
			for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
				if (!player.getInventory().getItem(i).isEmpty()) {
					all.add(name(player.getInventory().getItem(i)));
				}
			}
			return all;
		}));
		this.test.hold(ItemStack.EMPTY);
		this.test.stage.waitTicks(100);
		check(this.test.askPlayer(player -> player.getInventory().isEmpty()), "but only one a day");

		// The world is put away, and fetched again.
		Organist before = this.of(Organist.class, one -> one, null);
		this.abandon(before, new Vec3(3000, 200, 3000));
		this.test.go(this.heart.add(3, 1, 2));
		this.test.command("gamemode survival @a");
		check(this.untilShe(one -> one != before, 600) >= 0, "and is there again");
		this.test.stage.waitTicks(50);
		check(this.test.askPlayer(player -> {
			Organist organist = this.one((ServerLevel) player.level(), Organist.class);
			return organist.isWedTo(player) && organist.fondness() == Organist.WON_OVER && organist.isSeated() && organist.song() == kept;
		}), "still married, still at the organ, still playing %s: %s", kept, this.of(Organist.class, one -> one.isWed() + " " + one.fondness() + " " + one.isSeated() + " " + one.song(), "?"));
	}

	/** Hurts the player more than anyone can bear. */
	private void kill() {
		this.test.askPlayer(player -> {
			Props.expose(player);
			Game.hurt((ServerLevel) player.level(), player, player.level().damageSources().magic(), 1000);
			return null;
		});
		this.test.stage.waitTicks(2);
	}

	private void band() {
		this.stand(0, 0);
		this.test.hold(ItemStack.EMPTY);
		this.test.askPlayer(player -> {
			player.getInventory().setItem(20, new ItemStack(Content.WEDDING_BAND));
			player.setHealth(20);
			return null;
		});
		this.kill();
		check(this.test.askPlayer(player -> player.isAlive() && player.getHealth() > 0), "the vow holds: %.0f health left", this.test.<Float>askPlayer(player -> player.getHealth()));
		check(this.has("vow"), "advancement: vow");
		int damage = this.test.askPlayer(player -> player.getInventory().getItem(20).getDamageValue());
		check(damage > WeddingBand.RESTS - 10, "the ring is spent: %d", damage);
		this.test.stage.waitTicks(200);
		int later = this.test.askPlayer(player -> player.getInventory().getItem(20).getDamageValue());
		check(later == damage - 10, "and rests: %d after ten seconds", later);
		this.kill();
		check(!this.test.askPlayer(ServerPlayer::isAlive), "a second time so soon it does not help");
		this.comeBack();

		this.test.askPlayer(player -> {
			player.getInventory().setItem(20, new ItemStack(Content.WEDDING_BAND));
			return null;
		});
		this.test.command("kill @a");
		this.test.stage.waitTicks(3);
		check(!this.test.askPlayer(ServerPlayer::isAlive), "nor does it against /kill");
		this.comeBack();
	}

	// ---- Things

	private void items() {
		this.floor(false, 500, 500);
		this.scythe();
		this.parasol();
		this.pipes();
		this.altar();
		this.rooted();
		this.invitation();
	}

	private void scythe() {
		this.stand(0, 0);
		this.test.hold(new ItemStack(Content.SCYTHE));
		Mob husk = this.test.ask(level -> {
			Mob mob = Props.husk(level);
			Props.put(mob, this.heart.add(0, 0, 2));
			mob.setPersistenceRequired();
			level.addFreshEntity(mob);
			mob.removeFreeWill();
			return mob;
		});
		this.test.stage.waitTicks(40);
		float[] health = this.test.askPlayer(player -> {
			player.setHealth(8);
			player.attack(husk);
			return new float[] {player.getHealth(), husk.getMaxHealth() - husk.getHealth()};
		});
		check(health[0] > 9, "the scythe heals: from 8 to %.1f", health[0]);
		check(health[1] > 8, "and cuts: %.1f damage", health[1]);
		this.test.askPlayer(player -> {
			husk.discard();
			return null;
		});
		// With the real keys
		this.stand(0, -15);
		this.test.stage.getInput().lookAt(0, -10);
		this.test.stage.waitTicks(3);
		this.test.stage.getInput().holdKeyFor((net.minecraft.client.Options options) -> options.keyUse, 2);
		this.test.stage.waitTicks(20);
		double way = this.test.askPlayer(player -> player.getZ()) - (this.heart.z - 15);
		check(way > 4, "it carries off whoever uses it: %.1f blocks", way);
		check(this.test.askPlayer(player -> Props.isResting(player, player.getMainHandItem())), "and then has to rest");
		check(this.test.askPlayer(player -> player.getMainHandItem().getDamageValue() > 0), "and wears: %d", this.test.<Integer>askPlayer(player -> player.getMainHandItem().getDamageValue()));
	}

	private void parasol() {
		for (boolean open : new boolean[] {false, true}) {
			this.test.hold(open ? new ItemStack(Content.PARASOL) : ItemStack.EMPTY);
			this.test.askPlayer(player -> {
				player.removeAllEffects();
				player.setHealth(20);
				return null;
			});
			this.test.command("tp @a %.2f %d %.2f", this.heart.x, FLOOR + 13, this.heart.z);
			float[] deepest = {0};
			int ticks = this.test.waitUntil(level -> {
				ServerPlayer player = DeathTest.player(level);
				deepest[0] = Math.max(deepest[0], (float) player.fallDistance);
				return player.onGround() && player.getY() < FLOOR + 1;
			}, 400);
			this.test.stage.waitTicks(3);
			float health = this.test.askPlayer(player -> player.getHealth());
			if (open) {
				check(ticks > 26 && health == 20, "with the parasol down in %d ticks, %.0f health left, fell %.1f", ticks, health, deepest[0]);
			} else {
				check(ticks < 40 && health < 15, "without it in %d ticks, %.0f health left, fell %.1f", ticks, health, deepest[0]);
			}
			this.test.stage.waitTicks(15);
		}
		check(this.test.askPlayer(player -> !Props.has(player, "slow_falling")), "and nothing of it stays");
	}

	private String parts(BlockPos at, int count) {
		return this.test.ask(level -> {
			StringBuilder parts = new StringBuilder();
			for (int i = 0; i < count; i++) {
				BlockState state = level.getBlockState(at.above(i));
				parts.append(!state.is(Content.ORGAN_PIPE) ? '.' : state.getValue(PipeBlock.FOOT) ? state.getValue(PipeBlock.TOP) ? 'o' : 'F' : state.getValue(PipeBlock.TOP) ? 'T' : 'm');
			}
			return parts.toString();
		});
	}

	private void pipes() {
		BlockPos at = this.spot(-6, 0, -6);
		for (int i = 0; i < 4; i++) {
			// On top of the last one, as a player would
			this.stand(-6, -4);
			this.test.hold(new ItemStack(Content.ORGAN_PIPE));
			this.useOn(at.above(i - 1));
		}
		check(this.parts(at, 5).equals("FmmT."), "four pipes are one: %s", this.parts(at, 5));
		this.test.ask(level -> level.destroyBlock(at.above(2), false));
		check(this.parts(at, 5).equals("FT.o."), "without the third they are two: %s", this.parts(at, 5));
		this.test.hold(ItemStack.EMPTY);
		this.useOn(at);
		check(this.sounding().isEmpty(), "and nothing glows just because it is touched");
	}

	private void altar() {
		this.clean();
		this.stand(0, 0);
		BlockPos altar = this.spot(0, 0, 3);
		this.test.ask(level -> level.setBlockAndUpdate(altar, Content.ALTAR.defaultBlockState()));
		this.test.hold(ItemStack.EMPTY);
		DeathTest.report("the altar: %s", this.test.heard(() -> this.useOn(altar)));
		this.test.hold(new ItemStack(Content.INVITATION, 2));
		String said = this.test.heard(() -> this.useOn(altar));
		check(this.carried(Content.INVITATION) == 2 && !this.of(Widow.class, one -> true, false), "no funeral without music: %s", said);
		this.test.ask(level -> {
			level.setBlockAndUpdate(this.spot(0, 0, 9), Content.ORGAN.defaultBlockState().setValue(OrganBlock.FACING, Direction.NORTH));
			for (int side = -1; side <= 1; side += 2) {
				for (int i = 0; i < 3; i++) {
					level.setBlockAndUpdate(this.spot(side * 5, i, 5), Content.ORGAN_PIPE.defaultBlockState());
				}
			}
			return null;
		});
		this.useOn(altar);
		this.test.stage.waitTicks(2);
		check(this.carried(Content.INVITATION) == 1, "one invitation is enough");
		check(this.of(Widow.class, one -> one.doing() == Widow.Doing.RISING, false), "she is called back: %s at %s, altar %s", this.of(Widow.class, one -> one.doing().toString(), "gone"), this.of(Widow.class, one -> one.blockPosition().toShortString(), "gone"), altar.toShortString());
		check(this.of(Organist.class, one -> one.isSeated() && one.isBound() && one.blockPosition().equals(this.spot(0, 0, 8)), false), "and there is somebody to play, at %s", this.of(Organist.class, one -> one.blockPosition().toShortString(), "nowhere"));
		said = this.test.heard(() -> this.useOn(altar));
		check(this.carried(Content.INVITATION) == 1, "one funeral at a time: %s", said);
		int waited = -1;
		for (int i = 0; i < 160 && waited < 0; i++) {
			this.survive();
			waited = this.of(Organist.class, one -> Song.BATTLE.contains(one.song()), false) ? i : -1;
			this.test.stage.waitTick();
		}
		check(waited >= 0 && this.sounding().size() == 1, "home-made pipes will do: %d of them sound", this.sounding().size());
		this.test.command("gamemode spectator @a");
		this.clean();
	}

	/** The Widow belongs where she belongs. */
	private void rooted() {
		this.test.command("gamemode spectator @a");
		this.clean();
		BlockPos home = this.spot(0, 0, 4);
		BlockPos other = this.spot(6, 0, 4);
		Mob husk = this.test.ask(level -> {
			Game.settle(level, Content.WIDOW, home, 180, widow -> widow.moveIn(home, 180));
			Mob mob = Props.husk(level);
			Props.put(mob, Vec3.atBottomCenterOf(other));
			mob.setPersistenceRequired();
			level.addFreshEntity(mob);
			return mob;
		});
		this.test.stage.waitTicks(5);
		this.test.command("summon minecraft:minecart %d %d %d", home.getX(), home.getY(), home.getZ() + 2);
		this.test.stage.waitTicks(3);
		// Not by command: that asks nobody.
		boolean[] rides = this.test.ask(level -> {
			Entity cart = level.getEntitiesOfClass(Entity.class, new AABB(home).inflate(6), one -> BuiltInRegistries.ENTITY_TYPE.getKey(one.getType()).getPath().equals("minecart")).get(0);
			return new boolean[] {this.one(level, Widow.class).startRiding(cart), husk.startRiding(cart)};
		});
		check(!rides[0] && !this.of(Widow.class, Entity::isPassenger, true), "the Widow does not get into a cart");
		check(rides[1], "though others do");
		this.test.ask(level -> {
			husk.stopRiding();
			Props.put(husk, Vec3.atBottomCenterOf(other));
			level.setBlockAndUpdate(home, Blocks.END_PORTAL.defaultBlockState());
			level.setBlockAndUpdate(other, Blocks.END_PORTAL.defaultBlockState());
			return null;
		});
		int waited = this.test.waitUntil(level -> husk.isRemoved() || husk.level() != level, 200);
		this.test.stage.waitTicks(20);
		check(waited >= 0 && this.of(Widow.class, one -> one.blockPosition().equals(home), false), "nor does she use the door that takes others after %d ticks", waited);
		this.test.ask(level -> level.setBlockAndUpdate(home, Blocks.AIR.defaultBlockState()));
		this.test.command("tp @e[type=tilldeath:widow,limit=1] %d -150 %d", home.getX(), home.getZ());
		waited = this.until(widow -> widow.blockPosition().equals(home), 200);
		check(waited >= 0, "out of the void she comes back after %d ticks", waited);
		this.clean();
	}

	private void invitation() {
		this.test.command("gamemode creative @a");
		this.test.hold(new ItemStack(Content.INVITATION));
		String said = this.test.heard(this::use);
		check(!said.isEmpty(), "in the overworld it says: %s", said);
		this.test.command("gamemode spectator @a");
		this.test.goTo(true, new Vec3(1600, 110, 300));
		this.test.hold(new ItemStack(Content.INVITATION));
		this.test.stage.waitTicks(70);
		BlockPos there = this.test.ask(level -> Props.nearest(level, DeathTest.player(level).blockPosition(), 60, "cathedral"));
		this.test.command("gamemode creative @a");
		said = this.test.heard(this::use);
		this.test.command("gamemode spectator @a");
		if (check(there != null, "there is a cathedral to go to")) {
			int far = (int) this.test.askPlayer(player -> Math.hypot(there.getX() + 0.5 - player.getX(), there.getZ() + 0.5 - player.getZ())).doubleValue();
			check(said.replace(",", "").replace(".", "").contains(String.valueOf(far)), "it is %d blocks away at %s: %s", far, there.toShortString(), said);
			check(this.carried(Content.INVITATION) == 1, "reading does not use it up");
		}
	}
}
