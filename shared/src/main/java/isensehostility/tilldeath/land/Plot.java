package isensehostility.tilldeath.land;

import net.minecraft.core.BlockPos;

/**
 * Where a cathedral stands.
 *
 * @param at the middle of it, level with its floor
 * @param turn which way it faces, in quarters of a circle
 */
public record Plot(BlockPos at, int turn, long seed) {
	public boolean isTurned() {
		return this.turn % 2 == 1;
	}
}
