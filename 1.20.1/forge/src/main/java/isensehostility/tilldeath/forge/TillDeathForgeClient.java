package isensehostility.tilldeath.forge;

import isensehostility.tilldeath.client.TillDeathClient;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** The player's side. Never touched on a server. */
final class TillDeathForgeClient {
	private TillDeathForgeClient() {
	}

	static void start(IEventBus mod) {
		mod.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> TillDeathClient.layers(event::registerLayerDefinition));
		mod.addListener(TillDeathForgeClient::renderers);
		mod.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> TillDeathClient.seeThrough(ItemBlockRenderTypes::setRenderLayer)));
	}

	private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		TillDeathClient.renderers(new TillDeathClient.Renderers() {
			@Override
			public <T extends Entity> void add(EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
				event.registerEntityRenderer(type, renderer);
			}
		});
	}
}
