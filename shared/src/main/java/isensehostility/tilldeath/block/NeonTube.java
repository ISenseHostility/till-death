package isensehostility.tilldeath.block;

import isensehostility.tilldeath.platform.PlainBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A tube of light. It can hang, stand or lie, and has a switch. */
public class NeonTube extends PlainBlock implements Neon {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
	private static final VoxelShape ALONG_X = Block.box(0, 6, 6, 16, 10, 10);
	private static final VoxelShape ALONG_Y = Block.box(6, 0, 6, 10, 16, 10);
	private static final VoxelShape ALONG_Z = Block.box(6, 6, 0, 10, 10, 16);

	public NeonTube(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.Y).setValue(LIT, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return this.defaultBlockState().setValue(AXIS, context.getClickedFace().getAxis());
	}

	@Override
	public BlockState rotate(BlockState state, Rotation rotation) {
		boolean isQuarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
		return switch (state.getValue(AXIS)) {
			case X -> isQuarter ? state.setValue(AXIS, Direction.Axis.Z) : state;
			case Z -> isQuarter ? state.setValue(AXIS, Direction.Axis.X) : state;
			default -> state;
		};
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(AXIS)) {
			case X -> ALONG_X;
			case Z -> ALONG_Z;
			default -> ALONG_Y;
		};
	}

	@Override
	protected boolean isClickable(BlockState state, Player player) {
		return player.getMainHandItem().isEmpty() && player.getAbilities().mayBuild;
	}

	@Override
	protected void clicked(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
		Neon.flip(level, pos, state);
	}
}
