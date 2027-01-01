package isensehostility.tilldeath.block;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** What everything that glows in a club has in common. */
public interface Neon {
	BooleanProperty LIT = BlockStateProperties.LIT;

	/** Somebody has found the switch. */
	static void flip(ServerLevel level, BlockPos pos, BlockState state) {
		boolean isLit = !state.getValue(LIT);
		level.setBlock(pos, state.setValue(LIT, isLit), Block.UPDATE_CLIENTS);
		if (isLit) {
			level.playSound(null, pos, Noises.NEON, SoundSource.BLOCKS, 0.5F, 0.95F + level.getRandom().nextFloat() * 0.1F);
		}
	}

	/** Turns whatever is there on or off, if it is anything that can be. Returns whether that changed anything. */
	static boolean turn(ServerLevel level, BlockPos pos, boolean isOn) {
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof Neon) {
			if (state.getValue(LIT) == isOn) {
				return false;
			}
			level.setBlock(pos, state.setValue(LIT, isOn), Block.UPDATE_CLIENTS);
			return true;
		}
		if (state.is(Content.DANCE_FLOOR)) {
			DanceFloor.turn(level, pos, state, isOn || level.hasNeighborSignal(pos));
		}
		return false;
	}
}
