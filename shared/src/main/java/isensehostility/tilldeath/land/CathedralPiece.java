package isensehostility.tilldeath.land;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** The cathedral as the world keeps it: only what it was planned from, never its blocks. */
public final class CathedralPiece extends StructurePiece {
	private final Plot plot;

	public CathedralPiece(Plot plot) {
		super(Content.CATHEDRAL_PIECE, 0, Cathedral.box(plot));
		this.plot = plot;
	}

	public CathedralPiece(CompoundTag tag) {
		super(Content.CATHEDRAL_PIECE, tag);
		this.plot = new Plot(new BlockPos(Game.number(tag, "X"), Game.number(tag, "Y"), Game.number(tag, "Z")), Game.number(tag, "Turn"), Game.big(tag, "Seed"));
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putInt("X", this.plot.at().getX());
		tag.putInt("Y", this.plot.at().getY());
		tag.putInt("Z", this.plot.at().getZ());
		tag.putInt("Turn", this.plot.turn());
		tag.putLong("Seed", this.plot.seed());
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
		new Cathedral(this.plot, new Brush(level, chunk)).build();
	}
}
