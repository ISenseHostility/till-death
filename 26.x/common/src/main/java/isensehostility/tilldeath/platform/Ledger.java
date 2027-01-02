package isensehostility.tilldeath.platform;

import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** Lines of text, each under a name, that are saved with the world. */
public final class Ledger extends SavedData {
	private static final Codec<Ledger> CODEC = Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("lines").codec().xmap(Ledger::new, ledger -> ledger.lines);
	// This kind of data is the plainest, and nobody has ever had to fix it.
	private static final SavedDataType<Ledger> KIND = new SavedDataType<>(Game.id("register"), Ledger::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Map<String, String> lines = new LinkedHashMap<>();

	private Ledger() {
	}

	private Ledger(Map<String, String> lines) {
		this.lines.putAll(lines);
	}

	public static Ledger of(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(KIND);
	}

	public Set<String> names() {
		return Set.copyOf(this.lines.keySet());
	}

	public @Nullable String get(String name) {
		return this.lines.get(name);
	}

	public void put(String name, String line) {
		if (!line.equals(this.lines.put(name, line))) {
			this.setDirty();
		}
	}

	public void remove(String name) {
		if (this.lines.remove(name) != null) {
			this.setDirty();
		}
	}
}
