package isensehostility.tilldeath.land;

import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** The club as the game's own structure. Data packs say where it may stand, and how often. */
public class ClubStructure extends Structure {
	public static final MapCodec<ClubStructure> CODEC = simpleCodec(ClubStructure::new);
	public static final StructureType<ClubStructure> TYPE = () -> CODEC;
	/** A little further on it may fit better. */
	private static final int[][] STEPS = {{0, 0}, {12, 5}, {-5, 12}, {-12, -5}, {5, -12}};

	public ClubStructure(Structure.StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
		Map<Long, Integer> known = new HashMap<>();
		Ground ground = (x, z) -> known.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, key -> context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState()));
		Ground water = (x, z) -> context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
		for (int[] step : STEPS) {
			int x = context.chunkPos().getMiddleBlockX() + step[0];
			int z = context.chunkPos().getMiddleBlockZ() + step[1];
			// Measuring the ground takes its time. Asking what grows there does not, and the answer is nearly always no.
			if (!context.validBiome().test(context.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(100), QuartPos.fromBlock(z), context.randomState().sampler()))) {
				continue;
			}
			Plot plot = Club.scout(ground, water, x, z, context.random());
			if (plot != null) {
				return Optional.of(new Structure.GenerationStub(plot.at(), builder -> builder.addPiece(new ClubPiece(plot))));
			}
		}
		return Optional.empty();
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}
}
