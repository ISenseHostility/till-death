package isensehostility.tilldeath.fabric;

import isensehostility.tilldeath.client.TillDeathClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

public class TillDeathFabricClient implements ClientModInitializer, TillDeathClient.Renderers {
	@Override
	public void onInitializeClient() {
		TillDeathClient.layers((layer, shape) -> EntityModelLayerRegistry.registerModelLayer(layer, shape::get));
		TillDeathClient.renderers(this);
		TillDeathClient.seeThrough(BlockRenderLayerMap.INSTANCE::putBlock);
	}

	@Override
	public <T extends Entity> void add(EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
		EntityRendererRegistry.register(type, renderer);
	}
}
