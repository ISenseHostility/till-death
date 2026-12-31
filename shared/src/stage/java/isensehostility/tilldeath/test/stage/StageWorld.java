package isensehostility.tilldeath.test.stage;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

/** The world being played in, and the server that runs it. */
public final class StageWorld implements AutoCloseable {
	private static final Semaphore MAY_TICK = new Semaphore(0);
	private static final Semaphore HAS_TICKED = new Semaphore(0);
	private static final Queue<Runnable> FOR_SERVER = new ConcurrentLinkedQueue<>();
	private static volatile boolean up;
	/** Once they are leaving, the server has to be let go, or neither ever stops. */
	private static volatile boolean leaving;
	private static boolean owed;

	private final Stage stage;

	private StageWorld(Stage stage) {
		this.stage = stage;
	}

	static StageWorld create(Stage stage, String seed) {
		leaving = false;
		stage.runOnClient(client -> Rig.createWorld(client, seed));
		stage.waitFor(Rig::isPlaying, 2400);
		stage.waitTicks(20);
		return new StageWorld(stage);
	}

	// ---- Keeping step

	/** At the end of each of the server's ticks: waits until the game has had one too. */
	public static void ticked(MinecraftServer server) {
		// The game does not go on before the server's first tick is over.
		if (!Stage.isUp() || !server.isReady()) {
			return;
		}
		up = true;
		HAS_TICKED.release();
		try {
			while (server.isRunning() && !leaving && !MAY_TICK.tryAcquire(2, TimeUnit.MILLISECONDS)) {
				work();
			}
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
		work();
		up = server.isRunning();
	}

	private static void work() {
		for (Runnable task = FOR_SERVER.poll(); task != null; task = FOR_SERVER.poll()) {
			task.run();
		}
	}

	static void serversTurn() {
		if (up && MAY_TICK.availablePermits() == 0) {
			HAS_TICKED.drainPermits();
			MAY_TICK.release();
			owed = true;
		}
	}

	static void awaitServer() {
		if (up && owed) {
			try {
				HAS_TICKED.tryAcquire(10, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				throw new IllegalStateException(e);
			}
			owed = false;
		}
	}

	// ---- For the script

	public StageWorld getServer() {
		return this;
	}

	public void runOnServer(Consumer<MinecraftServer> what) {
		this.computeOnServer(server -> {
			what.accept(server);
			return null;
		});
	}

	public <T> T computeOnServer(Function<MinecraftServer, T> what) {
		MinecraftServer here = Minecraft.getInstance().getSingleplayerServer();
		if (here.isSameThread()) {
			return what.apply(here);
		}
		Stage.Job<T> job = new Stage.Job<>(() -> what.apply(Minecraft.getInstance().getSingleplayerServer()));
		FOR_SERVER.add(job);
		while (!job.done) {
			try {
				Thread.sleep(1);
			} catch (InterruptedException e) {
				throw new IllegalStateException(e);
			}
		}
		return job.get();
	}

	public void runCommand(String command) {
		this.runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
	}

	/** Until everything in sight has been drawn, or for as many pictures. */
	public void waitForChunksRender(int pictures) {
		Stage.drawAll = true;
		for (int i = 0; i < pictures && (i < 3 || !this.stage.computeOnClient(Rig::hasDrawnAll)); i++) {
			this.stage.waitTick();
		}
		Stage.drawAll = false;
	}

	@Override
	public void close() {
		leaving = true;
		this.stage.runOnClient(Rig::leaveWorld);
		up = false;
	}
}
