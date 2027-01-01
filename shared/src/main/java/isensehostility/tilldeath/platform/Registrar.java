package isensehostility.tilldeath.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Takes the mod's content into the game. Each mod loader has its own way and its own moment for that. */
public interface Registrar {
	<T> void put(ResourceKey<? extends Registry<T>> registry, String name, T thing);

	/** An empty page for the creative inventory. */
	CreativeModeTab.Builder tab();

	/** A flower pot with one of our flowers in it, which has not been registered yet. */
	Block pot(String flowerName, Block flower, BlockBehaviour.Properties properties);
}
