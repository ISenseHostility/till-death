package isensehostility.tilldeath.test.stage;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerLevel;

/** The world being played in, and the server that runs it. */
public final class StageWorld implements AutoCloseable {
	/** How long a world may take to close, in milliseconds. */
	private static final long PATIENCE = 90_000;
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
		MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
		this.finishLand();
		Thread watch = new Thread(() -> watch(server), "Watch");
		watch.setDaemon(true);
		leaving = true;
		watch.start();
		this.stage.runOnClient(Rig::leaveWorld);
		watch.interrupt();
		up = false;
	}

	/**
	 * Since 1.21 the game never stops if it is closed while land is still being made: it goes through what it has to put away
	 * again and again, and never gets to what that land is waiting for. Nobody's mod can help that, so it is made first.
	 */
	private void finishLand() {
		int waited = 0;
		while (waited < 6000 && this.computeOnServer(StageWorld::isMakingLand)) {
			this.stage.waitTick();
			waited++;
		}
		System.out.println("[stage] no land is being made any more after " + waited + " ticks");
	}

	private static boolean isMakingLand(MinecraftServer server) {
		try {
			Field field = ChunkMap.class.getDeclaredField("visibleChunkMap");
			field.setAccessible(true);
			for (ServerLevel level : server.getAllLevels()) {
				for (Object holder : ((Map<?, ?>) field.get(level.getChunkSource().chunkMap)).values()) {
					if ((int) holder.getClass().getMethod("getGenerationRefCount").invoke(holder) > 0) {
						return true;
					}
				}
			}
		} catch (NoSuchMethodException e) {
			// An older version, which does not have this problem
			return false;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return false;
	}

	/** A world that never closes looks like one that takes its time. After a while, this tells what everybody is waiting for, and gives up. */
	private static void watch(MinecraftServer server) {
		try {
			Thread.sleep(PATIENCE);
		} catch (InterruptedException e) {
			return;
		}
		System.out.println("[test] WRONG the world does not close");
		for (ServerLevel level : server.getAllLevels()) {
			System.out.println("[stage] " + level.dimension() + ", " + level.getChunkSource().gatherStats());
			tell(level.getChunkSource().chunkMap, ChunkMap.class);
		}
		Thread.getAllStackTraces().forEach((thread, trace) -> {
			System.out.println("[stage] " + thread.getName() + " is " + thread.getState());
			for (StackTraceElement at : trace) {
				System.out.println("[stage]     " + at);
			}
		});
		System.out.flush();
		Runtime.getRuntime().halt(1);
	}

	/** Everything in there that can be counted, and how much of it there is. */
	private static void tell(Object what, Class<?> as) {
		for (Field field : as.getDeclaredFields()) {
			try {
				field.setAccessible(true);
				Object value = field.get(what);
				if (value instanceof DistanceManager) {
					tell(value, DistanceManager.class);
				} else if (value instanceof Collection<?> || value instanceof Map<?, ?>) {
					String all = String.valueOf(value);
					System.out.println("[stage]   " + field.getName() + ": " + (value instanceof Map<?, ?> map ? map.size() : ((Collection<?>) value).size()) + " " + all.substring(0, Math.min(1500, all.length())));
				}
			} catch (ReflectiveOperationException | RuntimeException e) {
				System.out.println("[stage]   " + field.getName() + ": " + e);
			}
		}
	}
}
