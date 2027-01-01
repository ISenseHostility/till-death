package isensehostility.tilldeath.client;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.creature.Motion;
import isensehostility.tilldeath.platform.Beast;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

/**
 * Everything there is to know about how a creature looks.
 *
 * @param skins its textures. {@link Motion#look} says which one it wears
 * @param glows for each of them the texture of what shines in the dark, or an empty text
 */
public record Look<T extends Beast & Motion.Maker>(
	Supplier<EntityType<T>> type, String name, Supplier<LayerDefinition> shape, Function<ModelPart, Consumer<Motion>> pose, List<String> skins, List<String> glows, float shadow
) {
	public static final List<Look<?>> ALL = List.of(
		new Look<>(() -> Content.WIDOW, "widow", Shapes::widow, Poses::widow, List.of("widow"), List.of("widow_eyes"), 0.6F),
		new Look<>(() -> Content.ORGANIST, "organist", Shapes::organist, Poses::organist, List.of("organist", "organist_wed"), List.of("", ""), 0.45F),
		new Look<>(() -> Content.FLORIST, "florist", Shapes::florist, Poses::florist, List.of("florist"), List.of("florist_eyes"), 0.5F),
		new Look<>(() -> Content.NIGHTSHADE, "nightshade", Shapes::nightshade, Poses::nightshade, List.of("nightshade", "nightshade"), List.of("nightshade_eyes", "nightshade_flash_eyes"), 0.5F)
	);

	/** Blocks one can see through in places. New versions of the game notice this by themselves. */
	public static List<Block> withHoles() {
		List<Block> all = new ArrayList<>(List.of(Content.CANDELABRA, Content.ORGAN, Content.ORGAN_PIPE, Content.ALTAR, Content.GREENHOUSE_GLASS, Content.PRIZE_ROSE, Content.CREEPING_ROSE, Content.POTTING_TABLE, Content.FLOWER_STALL,
				Content.NEON_TUBE, Content.NEON_SIGN, Content.VELVET_CURTAIN, Content.TURNTABLE));
		all.addAll(Content.FLOWERS);
		all.addAll(Content.POTS);
		return all;
	}

	/** Blocks that color whatever is behind them. */
	public static List<Block> translucent() {
		return List.of(Content.ROSE_GLASS, Content.VESPER_GLASS);
	}
}
