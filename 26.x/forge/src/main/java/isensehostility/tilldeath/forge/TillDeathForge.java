package isensehostility.tilldeath.forge;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.TillDeath;
import isensehostility.tilldeath.platform.Game;
import isensehostility.tilldeath.platform.Registrar;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.RegisterEvent;

@Mod(TillDeath.ID)
public class TillDeathForge {
	public TillDeathForge(FMLJavaModLoadingContext context) {
		RegisterEvent.getBus(context.getModBusGroup()).addListener(TillDeathForge::register);
		EntityAttributeCreationEvent.BUS.addListener(event -> Content.attributes((type, attributes) -> event.put(type, attributes.build())));
		TickEvent.LevelTickEvent.Post.BUS.addListener(event -> {
			if (event.level() instanceof ServerLevel level) {
				TillDeath.ticked(level);
			}
		});

		if (FMLEnvironment.dist == Dist.CLIENT) {
			TillDeathForgeClient.start(context.getModBusGroup());
		}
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
		});
	}
}
