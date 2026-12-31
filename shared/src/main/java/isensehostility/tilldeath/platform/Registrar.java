package isensehostility.tilldeath.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;

/** Takes the mod's content into the game. Each mod loader has its own way and its own moment for that. */
public interface Registrar {
	<T> void put(ResourceKey<? extends Registry<T>> registry, String name, T thing);

	/** An empty page for the creative inventory. */
	CreativeModeTab.Builder tab();
}
