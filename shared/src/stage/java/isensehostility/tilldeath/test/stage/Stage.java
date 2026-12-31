package isensehostility.tilldeath.test.stage;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Plays the game by itself, on any mod loader. The script has a thread of its own and gets its turn between two
 * ticks: until it waits for something, the game stands still. A singleplayer server ticks in step with the game.
 */
public final class Stage {
	/** The part to play, given with -Dtilldeath.part. Nothing happens without it. */
	public static final String PART = System.getProperty("tilldeath.part", "");
	/** Told every line the game shows, above the hotbar (true) or in the chat (false). */
	public static final List<Line> LISTENERS = new CopyOnWriteArrayList<>();

	private static final Object LOCK = new Object();
	private static final Queue<Runnable> FOR_CLIENT = new ArrayDeque<>();
	private static boolean scriptsTurn;
	private static boolean onClient;
	private static Thread script;
	private static volatile boolean over;
	private static int picture;
	/** Set while the script waits for something to be drawn. */
	static volatile boolean drawAll;

	private final Input input = new Input(this);

	public interface Line {
		void shown(String text, boolean overlay);
	}

	/** What to play. */
	public interface Script {
		void play(Stage stage);
	}

	private Stage() {
	}

	public static boolean isUp() {
		return !PART.isEmpty();
	}

	// ---- The game's side

	/** One picture for every few ticks is enough to notice when something cannot be drawn, and much faster without a real graphics card. */
	public static boolean draws() {
		if (!isUp() || script == null || drawAll || picture >= 4) {
			picture = 0;
			return true;
		}
		try {
			Thread.sleep(1);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
		return false;
	}

	/** At the end of each of the game's ticks. */
	public static void ticked(Minecraft client) {
		if (!isUp() || over) {
			return;
		}
		if (onClient) {
			// The game ticks by itself while it loads a world.
			picture = 4;
			StageWorld.serversTurn();
			return;
		}
		picture++;
		if (script == null) {
			if (!Rig.isReady(client)) {
				return;
			}
			script = new Thread(Stage::play, "Script");
			script.setDaemon(true);
			script.start();
		}

		StageWorld.awaitServer();
		synchronized (LOCK) {
			scriptsTurn = true;
			LOCK.notifyAll();
			while (scriptsTurn) {
				Runnable task = FOR_CLIENT.poll();
				if (task != null) {
					onClient = true;
					task.run();
					onClient = false;
					LOCK.notifyAll();
				} else {
					pause();
				}
			}
		}
		StageWorld.serversTurn();
	}

	private static void play() {
		synchronized (LOCK) {
			while (!scriptsTurn) {
				pause();
			}
		}
		int code = 0;
		try {
			Rig.script().play(new Stage());
			System.out.println("[stage] played to the end");
		} catch (Throwable failure) {
			System.out.println("[stage] broke off");
			failure.printStackTrace(System.out);
			code = 1;
		}
		over = true;
		StageWorld.serversTurn();
		System.out.flush();
		Runtime.getRuntime().halt(code);
	}

	private static void pause() {
		try {
			LOCK.wait(1000);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	// ---- The script's side

	public Input getInput() {
		return this.input;
	}

	public void waitTick() {
		synchronized (LOCK) {
			scriptsTurn = false;
			LOCK.notifyAll();
			while (!scriptsTurn) {
				pause();
			}
		}
	}

	public void waitTicks(int ticks) {
		for (int i = 0; i < ticks; i++) {
			this.waitTick();
		}
	}

	public int waitFor(Predicate<Minecraft> what) {
		return this.waitFor(what, 200);
	}

	public int waitFor(Predicate<Minecraft> what, int ticks) {
		for (int i = 0; i < ticks; i++) {
			if (this.computeOnClient(what::test)) {
				return i;
			}
			this.waitTick();
		}
		throw new AssertionError("Waited " + ticks + " ticks in vain");
	}

	public void runOnClient(Consumer<Minecraft> what) {
		this.computeOnClient(client -> {
			what.accept(client);
			return null;
		});
	}

	public <T> T computeOnClient(Function<Minecraft, T> what) {
		if (Minecraft.getInstance().isSameThread()) {
			return what.apply(Minecraft.getInstance());
		}
		Job<T> job = new Job<>(() -> what.apply(Minecraft.getInstance()));
		synchronized (LOCK) {
			FOR_CLIENT.add(job);
			LOCK.notifyAll();
			while (!job.done) {
				pause();
			}
		}
		return job.get();
	}

	public void setScreen(Supplier<Screen> screen) {
		this.runOnClient(client -> Rig.setScreen(client, screen.get()));
	}

	/** Hides everything but the world itself, or shows it again. */
	public void toggleGui() {
		this.runOnClient(Rig::toggleGui);
	}

	/** Photographs the game at full size, however small its window. */
	public Path takeScreenshot(String name) {
		return this.takeScreenshot(name, 1280, 720);
	}

	public Path takeScreenshot(String name, int width, int height) {
		return this.computeOnClient(client -> Rig.photograph(client, name, width, height));
	}

	public StageWorld createWorld(String seed) {
		return StageWorld.create(this, seed);
	}

	static final class Job<T> implements Runnable {
		private final Supplier<T> what;
		volatile boolean done;
		private T result;
		private Throwable failure;

		Job(Supplier<T> what) {
			this.what = what;
		}

		@Override
		public void run() {
			try {
				this.result = this.what.get();
			} catch (Throwable e) {
				this.failure = e;
			}
			this.done = true;
		}

		T get() {
			if (this.failure != null) {
				throw new AssertionError("Failed in the game: " + this.failure, this.failure);
			}
			return this.result;
		}
	}
}
