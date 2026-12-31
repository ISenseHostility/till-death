package isensehostility.tilldeath.neoforge;

import isensehostility.tilldeath.TillDeath;
import isensehostility.tilldeath.client.TillDeathClient;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@Mod(value = TillDeath.ID, dist = Dist.CLIENT)
public class TillDeathNeoForgeClient {
	public TillDeathNeoForgeClient(IEventBus mod) {
		mod.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> TillDeathClient.layers(event::registerLayerDefinition));
		mod.addListener(TillDeathNeoForgeClient::renderers);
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
