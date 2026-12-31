package isensehostility.tilldeath.block;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.creature.Organist;
import isensehostility.tilldeath.platform.PlainBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** An organ pipe. Stacked ones are a single, longer pipe. The longer it is, the deeper it sounds. */
public class PipeBlock extends PlainBlock {
	/** Nothing of the same pipe is below it. */
	public static final BooleanProperty FOOT = BooleanProperty.create("foot");
	/** Nothing of the same pipe is above it. */
	public static final BooleanProperty TOP = BooleanProperty.create("top");
	/** It is what the Organist is playing on right now. */
	public static final BooleanProperty SOUNDING = BooleanProperty.create("sounding");
	private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);

	public PipeBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FOOT, true).setValue(TOP, true).setValue(SOUNDING, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FOOT, TOP, SOUNDING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		return this.defaultBlockState().setValue(FOOT, !context.getLevel().getBlockState(pos.below()).is(this)).setValue(TOP, !context.getLevel().getBlockState(pos.above()).is(this));
	}

	@Override
	protected BlockState reshape(BlockState state, Direction from, BlockState neighbor) {
		return switch (from) {
			case DOWN -> state.setValue(FOOT, !neighbor.is(this));
			case UP -> state.setValue(TOP, !neighbor.is(this));
			default -> state;
		};
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	public static boolean isFoot(BlockState state) {
		return state.is(Content.ORGAN_PIPE) && state.getValue(FOOT);
	}

	private static BlockPos foot(Level level, BlockPos pos) {
		BlockPos.MutableBlockPos foot = pos.mutable();
		while (level.getBlockState(foot.below()).is(Content.ORGAN_PIPE)) {
			foot.move(Direction.DOWN);
		}
		return foot.immutable();
	}

	private static int length(Level level, BlockPos foot) {
		int length = 0;
		while (level.getBlockState(foot.above(length)).is(Content.ORGAN_PIPE)) {
			length++;
		}
		return length;
	}

	/** Has the whole pipe that stands here glow, or stop glowing. */
	public static void sound(Level level, BlockPos foot, boolean on) {
		for (int i = length(level, foot) - 1; i >= 0; i--) {
			BlockPos pos = foot.above(i);
			level.setBlock(pos, level.getBlockState(pos).setValue(SOUNDING, on), Block.UPDATE_CLIENTS);
		}
	}

	/** What comes out of its mouth while it sounds. */
	public static void sing(ServerLevel level, BlockPos foot) {
		double top = foot.getY() + length(level, foot);
		level.sendParticles(ParticleTypes.END_ROD, foot.getX() + 0.5, top + 0.3, foot.getZ() + 0.5, 3, 0.15, 0.4, 0.15, 0.03);
		level.sendParticles(ParticleTypes.NOTE, foot.getX() + 0.5, top + 0.4, foot.getZ() + 0.5, 1, 0.4, 0.2, 0.4, 1);
	}

	private static void struck(ServerLevel level, BlockPos pos, BlockState state, @Nullable Player by) {
		BlockPos foot = foot(level, pos);
		if (!state.getValue(SOUNDING)) {
			// Two blocks make an A. Every further one takes it down a bit.
			float pitch = (float) Math.pow(2, (2 - length(level, foot)) / 6.0);
			level.playSound(null, pos, Noises.KEY, SoundSource.RECORDS, 1, Math.max(0.5F, Math.min(2, pitch)));
			return;
		}
		sound(level, foot, false);
		level.playSound(null, pos, Noises.CHOKE, SoundSource.RECORDS, 3, 1);
		level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, 0.4, 0.8, 0.4, 0.08);
		for (Organist organist : level.getEntitiesOfClass(Organist.class, new AABB(pos).inflate(56))) {
			organist.choke(level, by);
		}
	}

	@Override
	protected boolean isClickable(BlockState state, Player player) {
		// Whoever holds more of them wants to build, not to play.
		return state.getValue(SOUNDING) || !player.getMainHandItem().is(this.asItem()) && !player.getOffhandItem().is(this.asItem());
	}

	@Override
	protected void clicked(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
		struck(level, pos, state, player);
	}

	@Override
	public void attack(BlockState state, Level level, BlockPos pos, Player player) {
		if (level instanceof ServerLevel server) {
			struck(server, pos, state, player);
		}
	}

	@Override
	public void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
		if (level instanceof ServerLevel server) {
			struck(server, hit.getBlockPos(), state, projectile.getOwner() instanceof Player player ? player : null);
		}
	}
}
