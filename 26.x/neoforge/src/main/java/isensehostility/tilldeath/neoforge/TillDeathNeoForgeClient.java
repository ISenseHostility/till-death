package isensehostility.tilldeath.neoforge;

import isensehostility.tilldeath.TillDeath;
import isensehostility.tilldeath.client.TillDeathClient;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(value = TillDeath.ID, dist = Dist.CLIENT)
public class TillDeathNeoForgeClient {
	public TillDeathNeoForgeClient(IEventBus mod) {
		mod.addListener(TillDeathNeoForgeClient::register);
		mod.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> TillDeathClient.layers(event::registerLayerDefinition));
	}

	/** Renderers go by the names of what they draw. */
	private static void register(RegisterEvent event) {
		if (event.getRegistryKey().equals(ClientRegistries.ENTITY_RENDERER)) {
			TillDeathClient.renderers(new TillDeathClient.Renderers() {
				@Override
				public <T extends Entity> void add(EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
					event.register(ClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(type), () -> renderer);
				}
			});
		}
	}
}
