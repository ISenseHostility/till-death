package isensehostility.tilldeath.client;

import isensehostility.tilldeath.creature.Motion;
import isensehostility.tilldeath.creature.Musician;
import isensehostility.tilldeath.platform.Beast;
import isensehostility.tilldeath.platform.Game;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/** The player's side of the mod. */
public final class TillDeathClient {
	/** Each mod loader has its own way to hand over what draws a creature. */
	public interface Renderers {
		<T extends Entity> void add(EntityType<? extends T> type, EntityRendererProvider<T> renderer);
	}

	private TillDeathClient() {
	}

	static ModelLayerLocation layer(Look<?> look) {
		return new ModelLayerLocation(Game.id(look.name()), "main");
	}

	public static void layers(BiConsumer<ModelLayerLocation, Supplier<LayerDefinition>> to) {
		Look.ALL.forEach(look -> to.accept(layer(look), look.shape()));
	}

	public static void renderers(Renderers to) {
		Musician.Audience.listener = HouseMusic::hear;
		Look.ALL.forEach(look -> add(to, look));
	}

	private static <T extends Beast & Motion.Maker> void add(Renderers to, Look<T> look) {
		to.<T>add(look.type().get(), context -> new BeastRenderer<>(context, look));
	}
}
