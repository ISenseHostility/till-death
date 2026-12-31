package isensehostility.tilldeath.block;

import isensehostility.tilldeath.platform.PlainBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Five candles that never burn down. */
public class CandelabraBlock extends PlainBlock {
	private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 15, 12);
	/** Where the wicks are, and how high. */
	private static final double[][] WICKS = {{8, 17, 8}, {2.5, 15, 8}, {13.5, 15, 8}, {8, 15, 2.5}, {8, 15, 13.5}};

	public CandelabraBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		for (double[] wick : WICKS) {
			if (random.nextInt(3) == 0) {
				level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + wick[0] / 16, pos.getY() + wick[1] / 16, pos.getZ() + wick[2] / 16, 0, 0, 0);
			}
		}
	}
}
