package isensehostility.tilldeath.creature;

import isensehostility.tilldeath.platform.Game;
import isensehostility.tilldeath.platform.Ledger;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Of marriages: who is married to whom, and where she was seen last. The world forgets those it has put away, so without this
 * nobody could call her from far off. She is fetched by keeping her place loaded until she is there.
 */
final class Register {
	/** For how many seconds her place is kept loaded before it is clear that she is not there. */
	private static final int PATIENCE = 60;
	/** Those who have been called, and are not there yet. */
	private static final Set<String> CALLED = new HashSet<>();
	/** How many seconds somebody has been looked for. */
	private static final Map<String, Integer> SOUGHT = new HashMap<>();

	private record Entry(UUID spouse, String world, BlockPos pos, boolean isFollowing) {
		private static @Nullable Entry of(@Nullable String line) {
			String[] parts = line == null ? new String[0] : line.split(" ");
			try {
				return parts.length != 6 ? null : new Entry(UUID.fromString(parts[0]), parts[1], new BlockPos(Integer.parseInt(parts[2]), Integer.parseInt(parts[3]), Integer.parseInt(parts[4])), Boolean.parseBoolean(parts[5]));
			} catch (IllegalArgumentException e) {
				return null;
			}
		}

		@Override
		public String toString() {
			return String.join(" ", this.spouse.toString(), this.world, String.valueOf(this.pos.getX()), String.valueOf(this.pos.getY()), String.valueOf(this.pos.getZ()), String.valueOf(this.isFollowing));
		}
	}

	private Register() {
	}

	static void note(MinecraftServer server, Organist one) {
		Ledger.of(server).put(one.getStringUUID(), new Entry(UUID.fromString(one.spouse()), Game.world(one.level()), one.blockPosition(), one.isFollowing()).toString());
	}

	/** She is not at hand any more. Either the world has put her away, or there is no such person now. */
	static void leaves(MinecraftServer server, Organist one) {
		if (one.level().getServer() != server || one.getRemovalReason() == null) {
			return;
		}
		if (one.getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK) {
			note(server, one);
		} else if (one.getRemovalReason().shouldDestroy()) {
			Ledger.of(server).remove(one.getStringUUID());
		}
	}

	static void call(ServerPlayer player, Collection<Organist> present) {
		MinecraftServer server = player.level().getServer();
		Set<String> found = new HashSet<>();
		for (Organist one : present) {
			if (one.isWedTo(player) && !one.isRemoved()) {
				found.add(one.getStringUUID());
				one.called(player);
			}
		}
		boolean isAny = !found.isEmpty();
		Ledger ledger = Ledger.of(server);
		for (String name : ledger.names()) {
			Entry entry = Entry.of(ledger.get(name));
			if (entry != null && entry.spouse.equals(player.getUUID()) && !found.contains(name)) {
				isAny = true;
				CALLED.add(name);
				SOUGHT.remove(name);
			}
		}
		if (!isAny) {
			silence(player);
		}
	}

	private static void silence(ServerPlayer player) {
		Game.tell(player, Component.translatable("item.tilldeath.wedding_band.silent"));
	}

	/** Once a second. Whoever should be with somebody, and is not at hand, is looked for where she was seen last. */
	static void fetch(MinecraftServer server, Collection<Organist> present) {
		if (server.getTickCount() <= 20) {
			// Another world, perhaps
			SOUGHT.clear();
			CALLED.clear();
		}
		Map<String, Organist> there = new HashMap<>();
		present.forEach(one -> there.put(one.getStringUUID(), one));
		Ledger ledger = Ledger.of(server);
		for (String name : ledger.names()) {
			Entry entry = Entry.of(ledger.get(name));
			ServerPlayer player = entry == null ? null : server.getPlayerList().getPlayer(entry.spouse);
			if (player == null) {
				SOUGHT.remove(name);
				CALLED.remove(name);
				continue;
			}
			if (!player.isAlive() || player.isSpectator()) {
				continue;
			}
			Organist one = there.get(name);
			if (one != null) {
				SOUGHT.remove(name);
				if (CALLED.remove(name)) {
					one.called(player);
				}
			} else if (entry.isFollowing || CALLED.contains(name)) {
				int seconds = SOUGHT.merge(name, 1, Integer::sum);
				ServerLevel level = Game.world(server, entry.world);
				if (level != null && seconds <= PATIENCE) {
					Game.stay(level, entry.pos);
				} else if (CALLED.remove(name)) {
					silence(player);
				}
			}
		}
	}
}
