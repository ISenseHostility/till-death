package isensehostility.tilldeath.fabric;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.TillDeath;
import isensehostility.tilldeath.platform.Game;
import isensehostility.tilldeath.platform.Registrar;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class TillDeathFabric implements ModInitializer, Registrar {
	@Override
	public void onInitialize() {
		Content.REGISTRIES.forEach(registry -> Content.register(registry, this));
		Content.attributes(FabricDefaultAttributeRegistry::register);
		ServerTickEvents.END_LEVEL_TICK.register(TillDeath::ticked);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T> void put(ResourceKey<? extends Registry<T>> registry, String name, T thing) {
		Registry.register((Registry<T>) BuiltInRegistries.REGISTRY.getValueOrThrow((ResourceKey) registry), Game.id(name), thing);
	}

	@Override
	public CreativeModeTab.Builder tab() {
		return FabricCreativeModeTab.builder();
	}

	@Override
	public Block pot(String flowerName, Block flower, BlockBehaviour.Properties properties) {
		return new FlowerPotBlock(flower, properties);
	}
}
