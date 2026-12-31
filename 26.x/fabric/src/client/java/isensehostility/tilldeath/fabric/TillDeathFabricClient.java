package isensehostility.tilldeath.fabric;

import isensehostility.tilldeath.client.TillDeathClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.core.WritableRegistry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

public class TillDeathFabricClient implements ClientModInitializer, TillDeathClient.Renderers {
	@Override
	public void onInitializeClient() {
		TillDeathClient.layers((layer, shape) -> ModelLayerRegistry.registerModelLayer(layer, shape::get));
		TillDeathClient.renderers(this);
	}

	@Override
	public <T extends Entity> void add(EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
		EntityRenderers.register((WritableRegistry<EntityRendererProvider<?>>) BuiltInClientRegistries.ENTITY_RENDERER, type, renderer);
	}
}
