package isensehostility.tilldeath.block;

import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;

/** Gives a single thump for every redstone signal, and it is best not to stand right in front of it. */
public class Speaker extends Facing {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	private static final int REACH = 4;

	public Speaker(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWERED);
	}

	@Override
	protected void signalled(ServerLevel level, BlockPos pos, BlockState state, boolean isOn) {
		if (state.getValue(POWERED) == isOn) {
			return;
		}
		level.setBlock(pos, state.setValue(POWERED, isOn), Block.UPDATE_CLIENTS);
		if (isOn) {
			thump(level, pos, state.getValue(FACING));
			Direction way = state.getValue(FACING);
			AABB ahead = new AABB(pos.relative(way)).expandTowards(way.getStepX() * (REACH - 1), 0.5, way.getStepZ() * (REACH - 1));
			for (Entity near : level.getEntitiesOfClass(Entity.class, ahead, one -> one.isPushable() && !one.isSpectator())) {
				double much = 1.1 - 0.2 * Math.sqrt(near.distanceToSqr(pos.getX() + 0.5, near.getY(), pos.getZ() + 0.5));
				if (much > 0) {
					near.push(way.getStepX() * much, 0.15, way.getStepZ() * much);
					Game.nudge(near);
				}
			}
		}
	}

	/** What it sounds and looks like. */
	public static void thump(ServerLevel level, BlockPos pos, Direction way) {
		level.playSound(null, pos, Noises.THUMP, SoundSource.RECORDS, 1.5F, 1);
		level.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5 + way.getStepX() * 0.7, pos.getY() + 0.6, pos.getZ() + 0.5 + way.getStepZ() * 0.7, 1, 0.1, 0.1, 0.1, 1);
	}
}
