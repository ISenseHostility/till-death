package isensehostility.tilldeath.platform;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jspecify.annotations.Nullable;

/** Lines of text, each under a name, that are saved with the world. */
public final class Ledger extends SavedData {
	private final Map<String, String> lines = new LinkedHashMap<>();

	public static Ledger of(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(Ledger::read, Ledger::new, "tilldeath_register");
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

	private static Ledger read(CompoundTag tag) {
		Ledger ledger = new Ledger();
		tag.getAllKeys().forEach(name -> ledger.lines.put(name, tag.getString(name)));
		return ledger;
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		this.lines.forEach(tag::putString);
		return tag;
	}
}
