package isensehostility.tilldeath.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** What our blocks are built on. It hides what this version of the game does in its own way. */
public abstract class PlainBlock extends Block {
	protected PlainBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	/** What it becomes when something next to it has changed. */
	protected BlockState reshape(BlockState state, Direction from, BlockState neighbor) {
		return state;
	}

	/** Whether using it does anything at all for this player. */
	protected boolean isClickable(BlockState state, Player player) {
		return false;
	}

	protected void clicked(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction from, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		return this.reshape(state, from, neighbor);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!this.isClickable(state, player)) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server && player instanceof ServerPlayer there) {
			this.clicked(server, pos, state, there);
		}
		return InteractionResult.SUCCESS;
	}
}
