package isensehostility.tilldeath.block;

import isensehostility.tilldeath.Noises;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A picture in neon, flat against a wall. Using it shows the next one, and sneaking while doing so finds the switch. */
public class NeonSign extends Facing implements Neon {
	public enum Motif implements StringRepresentable {
		MOON, HEART, BAT, BOOT;

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	public static final EnumProperty<Motif> MOTIF = EnumProperty.create("motif", Motif.class);
	private static final VoxelShape NORTH = Block.box(0, 0, 14, 16, 16, 16);
	private static final VoxelShape SOUTH = Block.box(0, 0, 0, 16, 16, 2);
	private static final VoxelShape WEST = Block.box(14, 0, 0, 16, 16, 16);
	private static final VoxelShape EAST = Block.box(0, 0, 0, 2, 16, 16);

	public NeonSign(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MOTIF, Motif.MOON).setValue(LIT, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, MOTIF, LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction face = context.getClickedFace();
		return face.getAxis().isHorizontal() ? this.defaultBlockState().setValue(FACING, face) : super.getStateForPlacement(context);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case SOUTH -> SOUTH;
			case WEST -> WEST;
			case EAST -> EAST;
			default -> NORTH;
		};
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected boolean isClickable(BlockState state, Player player) {
		return player.getMainHandItem().isEmpty() && player.getAbilities().mayBuild;
	}

	@Override
	protected void clicked(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
		if (player.isShiftKeyDown()) {
			Neon.flip(level, pos, state);
		} else {
			level.setBlock(pos, state.cycle(MOTIF), Block.UPDATE_CLIENTS);
			level.playSound(null, pos, Noises.NEON, SoundSource.BLOCKS, 0.3F, 1.2F);
		}
	}
}
