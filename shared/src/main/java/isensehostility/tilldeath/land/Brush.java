package isensehostility.tilldeath.land;

import isensehostility.tilldeath.platform.Game;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Changes the world one chunk at a time: whatever lies outside of it is quietly left out, and drawn with its own chunk. */
public final class Brush {
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private final WorldGenLevel level;
	private final BoundingBox box;
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

	public Brush(WorldGenLevel level, BoundingBox box) {
		this.level = level;
		this.box = box;
	}

	public WorldGenLevel level() {
		return this.level;
	}

	/** Whether a column has anything to do with this chunk. */
	public boolean holds(int x, int z) {
		return x >= this.box.minX() && x <= this.box.maxX() && z >= this.box.minZ() && z <= this.box.maxZ();
	}

	public boolean holds(int x, int y, int z) {
		return this.holds(x, z) && y >= this.box.minY() && y <= this.box.maxY();
	}

	public BlockState get(int x, int y, int z) {
		return this.level.getBlockState(this.pos.set(x, y, z));
	}

	public void set(int x, int y, int z, BlockState state) {
		if (!this.holds(x, y, z)) {
			return;
		}
		this.pos.set(x, y, z);
		this.level.setBlock(this.pos, state, Block.UPDATE_CLIENTS);
		if (state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof StairBlock || state.getBlock() instanceof WallBlock) {
			// Joins up with its neighbours once those are all there.
			Game.joinLater(this.level, this.pos);
		}
	}

	public void clear(int x, int y, int z) {
		if (this.holds(x, y, z) && !this.get(x, y, z).isAir()) {
			this.set(x, y, z, AIR);
		}
	}

	/** The highest block of the land as it was before anything was built. */
	public int ground(int x, int z) {
		return this.level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
	}
}
