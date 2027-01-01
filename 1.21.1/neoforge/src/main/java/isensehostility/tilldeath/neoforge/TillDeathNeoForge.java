package isensehostility.tilldeath.neoforge;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.TillDeath;
import isensehostility.tilldeath.platform.Game;
import isensehostility.tilldeath.platform.Registrar;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(TillDeath.ID)
public class TillDeathNeoForge {
	public TillDeathNeoForge(IEventBus mod) {
		mod.addListener(TillDeathNeoForge::register);
		mod.addListener((EntityAttributeCreationEvent event) -> Content.attributes((type, attributes) -> event.put(type, attributes.build())));
		NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> {
			if (event.getLevel() instanceof ServerLevel level) {
				TillDeath.ticked(level);
			}
		});
	}

	private static void register(RegisterEvent event) {
		Content.register(event.getRegistryKey(), new Registrar() {
			@Override
			public <T> void put(ResourceKey<? extends Registry<T>> registry, String name, T thing) {
				event.register(registry, Game.id(name), () -> thing);
			}

			@Override
			public CreativeModeTab.Builder tab() {
				return CreativeModeTab.builder();
			}

			@Override
			public Block pot(String flowerName, Block flower, BlockBehaviour.Properties properties) {
				FlowerPotBlock empty = (FlowerPotBlock) Blocks.FLOWER_POT;
				FlowerPotBlock pot = new FlowerPotBlock(() -> empty, () -> flower, properties);
				empty.addPlant(Game.id(flowerName), () -> pot);
				return pot;
			}
		});
	}
}
