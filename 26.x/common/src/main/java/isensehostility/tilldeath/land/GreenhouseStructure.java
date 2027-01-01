package isensehostility.tilldeath.land;

import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** The greenhouse as the game's own structure. Data packs say where it may stand, and how often. */
public class GreenhouseStructure extends Structure {
	public static final MapCodec<GreenhouseStructure> CODEC = simpleCodec(GreenhouseStructure::new);
	public static final StructureType<GreenhouseStructure> TYPE = () -> CODEC;
	/** A little further on it may fit better. */
	private static final int[][] STEPS = {{0, 0}, {20, 6}, {-6, 20}, {-20, -6}, {6, -20}};

	public GreenhouseStructure(Structure.StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
		Map<Long, NoiseColumn> known = new HashMap<>();
		Depths depths = (x, y, z) -> {
			BlockState state = known.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, key -> context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState())).getBlock(y);
			// Rock is what the land is made of until something else takes its place, and has no name yet.
			return state == null ? Depths.ROCK : state.isAir() ? Depths.AIR : state.getFluidState().isEmpty() ? Depths.ROCK : Depths.LAVA;
		};
		// The game looks at this as well, but only after all the work has been done.
		int x = context.chunkPos().getMiddleBlockX();
		int z = context.chunkPos().getMiddleBlockZ();
		if (!context.validBiome().test(context.noiseBiomeResolver().getNoiseBiome(x >> 2, 12, z >> 2))) {
			return Optional.empty();
		}
		for (int[] step : STEPS) {
			Plot plot = Greenhouse.scout(depths, x + step[0], z + step[1], context.random());
			if (plot != null) {
				return Optional.of(new Structure.GenerationStub(plot.at(), builder -> builder.addPiece(new GreenhousePiece(plot))));
			}
		}
		return Optional.empty();
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}
}
