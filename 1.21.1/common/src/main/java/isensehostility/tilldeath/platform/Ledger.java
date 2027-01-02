package isensehostility.tilldeath.platform;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import org.jspecify.annotations.Nullable;

/** Lines of text, each under a name, that are saved with the world. */
public final class Ledger extends SavedData {
	// Not every loader gets along without a kind of data here. This one is the plainest, and nobody has ever had to fix it.
	private static final Factory<Ledger> KIND = new Factory<>(Ledger::new, Ledger::read, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Map<String, String> lines = new LinkedHashMap<>();

	public static Ledger of(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(KIND, "tilldeath_register");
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

	private static Ledger read(CompoundTag tag, HolderLookup.Provider lookup) {
		Ledger ledger = new Ledger();
		tag.getAllKeys().forEach(name -> ledger.lines.put(name, tag.getString(name)));
		return ledger;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
		this.lines.forEach(tag::putString);
		return tag;
	}
}
