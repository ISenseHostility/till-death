package isensehostility.tilldeath.test;

import isensehostility.tilldeath.land.CathedralPiece;
import isensehostility.tilldeath.land.ClubPiece;
import isensehostility.tilldeath.land.Frame;
import isensehostility.tilldeath.land.GreenhousePiece;
import isensehostility.tilldeath.land.Plot;
import isensehostility.tilldeath.test.stage.Stage;
import isensehostility.tilldeath.test.stage.StageWorld;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Plays through one part of the mod, in a real world: the one that -Ppart names. They are data, fight, court, items,
 * garden, way, club, rival, all (which is all of those), and pictures. pictures-inside and the like take only some of them.
 */
public class DeathTest implements Stage.Script {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final String END = "minecraft:the_end";
	private static final String NETHER = "minecraft:the_nether";
	/** From the front of a cathedral to its middle, as in Cathedral. */
	private static final int MIDDLE = 14;

	Stage stage;
	StageWorld game;
	/** The world that commands are about. */
	private String where = OVERWORLD;
	/** Everything that has been shown above the hotbar, newest last. */
	final List<String> told = new CopyOnWriteArrayList<>();

	@Override
	public void play(Stage stage) {
		this.stage = stage;
		Stage.LISTENERS.add((text, overlay) -> this.told.add(text));
		boolean pictures = Stage.PART.startsWith("pictures");
		stage.runOnClient(client -> {
			client.options.renderDistance().set(pictures ? 9 : 5);
			client.options.simulationDistance().set(5);
			client.options.enableVsync().set(false);
		});
		try (StageWorld world = stage.createWorld("tilldeath")) {
			this.game = world;
			for (String rule : Props.RULES) {
				world.runCommand("gamerule " + rule + " false");
			}
			world.runCommand("time set 3000");
			world.runCommand("weather clear");
			world.runCommand("difficulty normal");
			if (pictures) {
				new Pictures(this).take(Stage.PART.contains("-") ? Stage.PART.substring(Stage.PART.indexOf('-') + 1) : "");
			} else {
				new Checks(this).run(Stage.PART);
			}
		}
		if (!pictures) {
			List<String> complaints = this.complaints();
			check(complaints.isEmpty(), "the game had nothing to complain about: %d times, %s", complaints.size(), complaints.isEmpty() ? "nothing" : complaints.get(0));
		}
		report(failures == 0 ? "ALL GOOD" : failures + " FAILED");
	}

	/** The errors in the game's own log that are about this mod. */
	private List<String> complaints() {
		Path log = this.stage.computeOnClient(client -> client.gameDirectory.toPath().resolve("logs/latest.log"));
		try (Stream<String> lines = Files.lines(log, StandardCharsets.UTF_8)) {
			// Fabric says the one about data fixers of every creature that is not the game's own.
			return lines.filter(line -> (line.contains("/ERROR]") || line.contains("/FATAL]")) && line.contains("tilldeath") || line.contains("at isensehostility.tilldeath"))
					.filter(line -> !line.contains("No data fixer registered")).toList();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	// ---- What every part needs

	private static int failures;

	static void report(String what, Object... values) {
		System.out.println("[test] " + (values.length == 0 ? what : at(what, values)));
	}

	static String at(String what, Object... values) {
		return String.format(Locale.ROOT, what, values);
	}

	static boolean check(boolean good, String what, Object... values) {
		if (!good) {
			failures++;
		}
		System.out.println("[test] " + (good ? "ok    " : "WRONG ") + (values.length == 0 ? what : at(what, values)));
		return good;
	}

	void command(String command, Object... values) {
		this.game.runCommand("execute in " + this.where + " run " + (values.length == 0 ? command : at(command, values)));
	}

	static ServerPlayer player(ServerLevel level) {
		return level.getServer().getPlayerList().getPlayers().get(0);
	}

	/** Asks the world the player is in. */
	<T> T ask(Function<ServerLevel, T> what) {
		return this.game.computeOnServer(server -> what.apply((ServerLevel) server.getPlayerList().getPlayers().get(0).level()));
	}

	<T> T askPlayer(Function<ServerPlayer, T> what) {
		return this.ask(level -> what.apply(player(level)));
	}

	void hold(ItemStack stack) {
		this.askPlayer(player -> {
			player.getInventory().clearContent();
			player.getInventory().setItem(0, stack);
			Props.select(player, 0);
			return null;
		});
		this.stage.waitTicks(3);
	}

	/** Goes somewhere, and waits until the land there has been made. */
	void go(Vec3 to) {
		int x = (int) Math.floor(to.x) >> 4;
		int z = (int) Math.floor(to.z) >> 4;
		boolean isThere = false;
		for (int i = 0; i < 1800 && !isThere; i++) {
			if (i % 200 == 0) {
				// Where there is nothing to stand on, a slow arrival is over before anybody has seen it. Then once more.
				this.command("tp @a %.2f %.2f %.2f", to.x, to.y, to.z);
			}
			this.stage.waitTick();
			isThere = this.stage.computeOnClient(client -> client.player != null && client.level.dimension().equals(this.dimension()) && client.player.position().distanceTo(to) < 4 && client.level.getChunkSource().hasChunk(x, z));
		}
		if (!isThere) {
			throw new AssertionError("Never got to " + to);
		}
		this.waitUntil(level -> level.hasChunk(x, z), 1200);
		this.stage.waitTicks(5);
	}

	/** Which world the player should be in. */
	private ResourceKey<Level> dimension() {
		return this.where.equals(END) ? Level.END : this.where.equals(NETHER) ? Level.NETHER : Level.OVERWORLD;
	}

	void goTo(boolean end, Vec3 to) {
		this.where = end ? END : OVERWORLD;
		this.go(to);
	}

	void goToNether(Vec3 to) {
		this.where = NETHER;
		this.go(to);
	}

	/** How many ticks it took, or -1 if it did not happen. */
	int waitUntil(Predicate<ServerLevel> what, int ticks) {
		for (int i = 0; i < ticks; i++) {
			if (this.ask(what::test)) {
				return i;
			}
			this.stage.waitTick();
		}
		return -1;
	}

	void lookAt(Vec3 at) {
		Vec3 to = at.subtract(this.stage.computeOnClient(client -> client.player.getEyePosition()));
		this.stage.getInput().lookAt((float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) Math.toDegrees(-Math.atan2(to.y, to.horizontalDistance())));
		this.stage.waitTicks(2);
	}

	/** What was shown last, if anything has been since. */
	String heard(Runnable during) {
		int before = this.told.size();
		during.run();
		this.stage.waitTicks(4);
		return this.told.size() > before ? this.told.get(this.told.size() - 1) : "";
	}

	/** Waits until all the land around has reached the player. */
	void waitForLand(BlockPos at, int around) {
		int cx = at.getX() >> 4;
		int cz = at.getZ() >> 4;
		int waited = this.stage.waitFor(client -> {
			for (int i = -around; i <= around; i++) {
				for (int j = -around; j <= around; j++) {
					if (i * i + j * j < (around - 1) * (around - 1) && !client.level.getChunkSource().hasChunk(cx + i, cz + j)) {
						return false;
					}
				}
			}
			return true;
		}, 6000);
		report("the land was there after %d ticks", waited);
	}

	/** Goes to the nearest cathedral, and measures from its front door. Null if there is none. */
	Frame cathedral(int around) {
		return this.cathedral(around, new BlockPos(1600, 64, 300));
	}

	/** Where the nearest one is whose nave runs from north to south. The game draws whatever faces east or west darkest. */
	BlockPos wellLit() {
		this.goTo(true, new Vec3(1600, 110, 300));
		return this.ask(level -> {
			for (int i = 0; i < 24; i++) {
				BlockPos from = new BlockPos((int) (Math.cos(i * 0.9) * (1800 + i * 160)), 64, (int) (Math.sin(i * 0.9) * (1800 + i * 160)));
				BlockPos found = Props.nearest(level, from, 20, "cathedral");
				CathedralPiece piece = found == null ? null : Props.piece(level, found, CathedralPiece.class);
				if (piece != null && ((Plot) peek(piece, "plot")).turn() % 2 == 0) {
					return found;
				}
			}
			return new BlockPos(1600, 64, 300);
		});
	}

	/** The same for a club: whoever is on its stage then has light on their face. */
	BlockPos wellLitClub() {
		this.goTo(false, new Vec3(300, 160, 300));
		return this.ask(level -> {
			for (int i = 0; i < 16; i++) {
				BlockPos from = new BlockPos((int) (Math.cos(i * 0.9) * (600 + i * 400)), 64, (int) (Math.sin(i * 0.9) * (600 + i * 400)));
				BlockPos found = Props.nearest(level, from, 30, "club");
				ClubPiece piece = found == null ? null : Props.piece(level, found, ClubPiece.class);
				if (piece != null && ((Plot) peek(piece, "plot")).turn() % 2 == 0) {
					return found;
				}
			}
			return new BlockPos(300, 64, 300);
		});
	}

	Frame cathedral(int around, BlockPos from) {
		this.goTo(true, new Vec3(1600, 110, 300));
		long start = System.nanoTime();
		BlockPos found = this.ask(level -> Props.nearest(level, from, 40, "cathedral"));
		report("cathedral at %s, found in %.1f s", found == null ? "nowhere" : found.toShortString(), (System.nanoTime() - start) / 1e9);
		if (!check(found != null, "there is a cathedral")) {
			return null;
		}
		this.go(new Vec3(found.getX(), 130, found.getZ()));
		this.waitForLand(found, around);
		CathedralPiece piece = this.ask(level -> Props.piece(level, found, CathedralPiece.class));
		if (!check(piece != null, "and it is where it was said to be")) {
			return null;
		}
		Plot plot = (Plot) peek(piece, "plot");
		report("middle %s, turn %d, box %s", plot.at().toShortString(), plot.turn(), piece.getBoundingBox());
		return new Frame(null, plot.at().getX(), plot.at().getY(), plot.at().getZ(), plot.turn()).at(0, 0, -MIDDLE, 0);
	}

	/** Goes to the nearest greenhouse, and measures from its front door. Null if there is none. */
	Frame greenhouse(int around, BlockPos from) {
		this.goToNether(new Vec3(from.getX(), 140, from.getZ()));
		long start = System.nanoTime();
		BlockPos found = this.ask(level -> Props.nearest(level, from, 60, "greenhouse"));
		report("greenhouse at %s, found in %.1f s", found == null ? "nowhere" : found.toShortString(), (System.nanoTime() - start) / 1e9);
		if (!check(found != null, "there is a greenhouse")) {
			return null;
		}
		this.go(new Vec3(found.getX(), 140, found.getZ()));
		this.waitForLand(found, around);
		GreenhousePiece piece = this.ask(level -> Props.piece(level, found, GreenhousePiece.class));
		if (!check(piece != null, "and it is where it was said to be")) {
			return null;
		}
		Plot plot = (Plot) peek(piece, "plot");
		report("middle %s, turn %d, box %s", plot.at().toShortString(), plot.turn(), piece.getBoundingBox());
		return new Frame(null, plot.at().getX(), plot.at().getY(), plot.at().getZ(), plot.turn()).at(0, 0, -Garden.MIDDLE, 0);
	}

	/** Goes to the nearest club, and measures from the front of the crypt, up from the dance floor. Null if there is none. */
	Frame club(int around, BlockPos from) {
		this.goTo(false, new Vec3(from.getX(), 160, from.getZ()));
		long start = System.nanoTime();
		BlockPos found = this.ask(level -> Props.nearest(level, from, 60, "club"));
		report("club at %s, found in %.1f s", found == null ? "nowhere" : found.toShortString(), (System.nanoTime() - start) / 1e9);
		if (!check(found != null, "there is a club")) {
			return null;
		}
		this.go(new Vec3(found.getX(), 160, found.getZ()));
		this.waitForLand(found, around);
		ClubPiece piece = this.ask(level -> Props.piece(level, found, ClubPiece.class));
		if (!check(piece != null, "and it is where it was said to be")) {
			return null;
		}
		Plot plot = (Plot) peek(piece, "plot");
		report("crypt %s, turn %d, box %s", plot.at().toShortString(), plot.turn(), piece.getBoundingBox());
		return new Frame(null, plot.at().getX(), plot.at().getY(), plot.at().getZ(), plot.turn()).at(0, 0, -Duel.MIDDLE, 0);
	}

	// ---- What our own classes keep to themselves

	private static Field field(Object of, String name) throws NoSuchFieldException {
		Field field = of.getClass().getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}

	static Object peek(Object of, String name) {
		try {
			return field(of, name).get(of);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	static void poke(Object of, String name, Object value) {
		try {
			field(of, name).set(of, value);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	static void call(Object of, String name, Object value) {
		try {
			Method method = of.getClass().getDeclaredMethod(name, value.getClass());
			method.setAccessible(true);
			method.invoke(of, value);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
