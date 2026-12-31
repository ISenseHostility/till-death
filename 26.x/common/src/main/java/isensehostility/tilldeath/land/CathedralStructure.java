package isensehostility.tilldeath.land;

import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** The cathedral as the game's own structure. Data packs say where it may stand, and how often. */
public class CathedralStructure extends Structure {
	public static final MapCodec<CathedralStructure> CODEC = simpleCodec(CathedralStructure::new);
	public static final StructureType<CathedralStructure> TYPE = () -> CODEC;
	/** A little further on it may fit better. */
	private static final int[][] STEPS = {{0, 0}, {24, 8}, {-8, 24}, {-24, -8}, {8, -24}};

	public CathedralStructure(Structure.StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
		Map<Long, Integer> known = new HashMap<>();
		Ground ground = (x, z) -> known.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, key -> context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState()));
		for (int[] step : STEPS) {
			Plot plot = Cathedral.scout(ground, context.chunkPos().getMiddleBlockX() + step[0], context.chunkPos().getMiddleBlockZ() + step[1], context.random());
			if (plot != null) {
				return Optional.of(new Structure.GenerationStub(plot.at(), builder -> builder.addPiece(new CathedralPiece(plot))));
			}
		}
		return Optional.empty();
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}
}
