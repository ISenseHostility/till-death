package isensehostility.tilldeath.block;

import isensehostility.tilldeath.Noises;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Heavy cloth that hides what is behind it, and that anybody can walk through. All of it is drawn at once. */
public class VelvetCurtain extends Facing {
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	/** Nothing of the same curtain is above it: here is the rail. */
	public static final BooleanProperty TOP = BooleanProperty.create("top");
	private static final VoxelShape ACROSS = Block.box(0, 0, 6, 16, 16, 10);
	private static final VoxelShape ALONG = Block.box(6, 0, 0, 10, 16, 16);
	private static final int WIDEST = 200;

	public VelvetCurtain(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(TOP, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, OPEN, TOP);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState above = context.getLevel().getBlockState(context.getClickedPos().above());
		BlockState state = above.is(this) ? above : super.getStateForPlacement(context);
		return state.setValue(TOP, !above.is(this));
	}

	@Override
	protected BlockState reshape(BlockState state, Direction from, BlockState neighbor) {
		return from == Direction.UP ? state.setValue(TOP, !neighbor.is(this)) : state;
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ACROSS : ALONG;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected boolean isClickable(BlockState state, Player player) {
		return !player.getMainHandItem().is(this.asItem());
	}

	@Override
	protected void clicked(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
		boolean isOpen = !state.getValue(OPEN);
		Direction.Axis facing = state.getValue(FACING).getAxis();
		Direction side = facing == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH;
		Direction[] ways = {Direction.UP, Direction.DOWN, side, side.getOpposite()};
		Set<BlockPos> seen = new HashSet<>(Set.of(pos));
		Deque<BlockPos> next = new ArrayDeque<>(seen);
		while (!next.isEmpty()) {
			BlockPos at = next.poll();
			level.setBlock(at, level.getBlockState(at).setValue(OPEN, isOpen), Block.UPDATE_CLIENTS);
			for (Direction way : ways) {
				BlockPos other = at.relative(way);
				BlockState there = level.getBlockState(other);
				if (seen.size() < WIDEST && there.is(this) && there.getValue(FACING).getAxis() == facing && seen.add(other)) {
					next.add(other);
				}
			}
		}
		level.playSound(null, pos, Noises.DRAPE, SoundSource.BLOCKS, 1, isOpen ? 0.7F : 0.6F);
	}
}
