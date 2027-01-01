package isensehostility.tilldeath.block;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.creature.Florist;
import isensehostility.tilldeath.item.RoseCrown;
import isensehostility.tilldeath.platform.Game;
import isensehostility.tilldeath.platform.PlainBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wither rose that comes up wherever somebody wants it to, on any floor at all. It sprouts first, which hurts nobody and
 * gives everybody a moment to step aside. Then it blooms, and after a while it is gone by itself.
 */
public class CreepingRose extends PlainBlock {
	public static final EnumProperty<Age> AGE = EnumProperty.create("age", Age.class);
	/** Whoever grew it is fond of people. It only minds everything else. */
	public static final BooleanProperty TAME = BooleanProperty.create("tame");
	/** How much longer it blooms, in {@link #WHILE}s. The game does not take back an appointment, so they are short ones. */
	public static final IntegerProperty LEFT = IntegerProperty.create("left", 0, 5);
	private static final VoxelShape SPROUT = Block.box(3, 0, 3, 13, 5, 13);
	private static final VoxelShape BLOOM = Block.box(2, 0, 2, 14, 13, 14);

	public static final int SPROUTS_FOR = 20;
	private static final int WHILE = 36;
	private static final int WILTS_FOR = 24;

	public enum Age implements StringRepresentable {
		SPROUT, BLOOM, WILTED;

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public CreepingRose(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(AGE, Age.SPROUT).setValue(TAME, false).setValue(LEFT, 5));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AGE, TAME, LEFT);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(AGE) == Age.SPROUT ? SPROUT : BLOOM;
	}

	/** Grows one on the floor nearest to a spot, if there is one and nothing is in the way. Returns whether it did. */
	public static boolean sow(ServerLevel level, Vec3 spot, boolean isTame) {
		BlockPos pos = BlockPos.containing(spot.x, spot.y + 0.6, spot.z);
		for (int i = 0; i < 5; i++, pos = pos.below()) {
			if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir()) {
				return false;
			}
			if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
				level.setBlock(pos, Content.CREEPING_ROSE.defaultBlockState().setValue(TAME, isTame), Block.UPDATE_CLIENTS);
				level.scheduleTick(pos, Content.CREEPING_ROSE, SPROUTS_FOR);
				level.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 2, 0.2, 0.05, 0.2, 0.01);
				return true;
			}
		}
		return false;
	}

	/** Has all of them around a place wilt, in whatever state they are. */
	public static void wilt(ServerLevel level, BlockPos around, int within) {
		for (BlockPos pos : BlockPos.betweenClosed(around.offset(-within, -5, -within), around.offset(within, 6, within))) {
			if (level.isLoaded(pos)) {
				BlockState state = level.getBlockState(pos);
				if (state.is(Content.CREEPING_ROSE) && !state.getValue(TAME) && state.getValue(AGE) != Age.WILTED) {
					level.setBlock(pos, state.setValue(AGE, Age.WILTED), Block.UPDATE_CLIENTS);
				}
			}
		}
	}

	@Override
	protected void due(ServerLevel level, BlockPos pos, BlockState state) {
		switch (state.getValue(AGE)) {
			case SPROUT -> {
				level.setBlock(pos, state.setValue(AGE, Age.BLOOM), Block.UPDATE_CLIENTS);
				level.scheduleTick(pos, this, WHILE + level.getRandom().nextInt(8));
				level.playSound(null, pos, Noises.BLOOM, SoundSource.BLOCKS, 0.5F, 0.7F + level.getRandom().nextFloat() * 0.4F);
			}
			case BLOOM -> {
				if (state.getValue(LEFT) > 0) {
					level.setBlock(pos, state.setValue(LEFT, state.getValue(LEFT) - 1), Block.UPDATE_NONE);
					level.scheduleTick(pos, this, WHILE + level.getRandom().nextInt(8));
					return;
				}
				level.setBlock(pos, state.setValue(AGE, Age.WILTED), Block.UPDATE_CLIENTS);
				level.scheduleTick(pos, this, WILTS_FOR);
			}
			case WILTED -> level.removeBlock(pos, false);
		}
	}

	@Override
	protected BlockState reshape(BlockState state, Direction from, BlockState neighbor) {
		return from == Direction.DOWN && neighbor.isAir() ? Blocks.AIR.defaultBlockState() : state;
	}

	private static boolean isSafe(BlockState state, Entity who) {
		return who instanceof Florist || RoseCrown.isWornBy(who) || state.getValue(TAME) && (who instanceof Player || who instanceof TamableAnimal pet && pet.isTame());
	}

	@Override
	protected void touched(ServerLevel level, BlockPos pos, BlockState state, Entity by) {
		if (state.getValue(AGE) == Age.BLOOM && by instanceof LivingEntity living && !isSafe(state, by) && Game.hurt(level, living, level.damageSources().wither(), 2)) {
			// Armour is no help at all.
			Game.give(living, "wither", 50, 1);
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(AGE) == Age.BLOOM && random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 0.5 + random.nextDouble() * 0.3, pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0, 0);
		}
	}
}
