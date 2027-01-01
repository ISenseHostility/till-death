package isensehostility.tilldeath.block;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.creature.Florist;
import isensehostility.tilldeath.platform.Game;
import isensehostility.tilldeath.platform.PlainBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** One of the Florist's favourites, in a planter of its own. Every one of them has a name, and she knows them all. */
public class PrizeRose extends PlainBlock {
	/** Nothing is left of it but the stems, for now. */
	public static final BooleanProperty CUT = BooleanProperty.create("cut");
	/** As many as the Widow had husbands. Roses that stand in the corners of a square all have different ones. */
	public static final int NAMES = 11;
	private static final VoxelShape PLANTER = Block.box(1, 0, 1, 15, 10, 15);
	private static final VoxelShape SHAPE = Shapes.or(PLANTER, Block.box(3, 10, 3, 13, 16, 13));

	public PrizeRose(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(CUT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CUT);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(CUT) ? PLANTER : SHAPE;
	}

	public static boolean isIntact(BlockState state) {
		return state.is(Content.PRIZE_ROSE) && !state.getValue(CUT);
	}

	public static Component name(BlockPos pos) {
		return Component.translatable("block.tilldeath.prize_rose.name." + Math.floorMod(pos.getX() * 7 + pos.getY() * 3 + pos.getZ() * 13, NAMES));
	}

	public static List<BlockPos> around(Level level, BlockPos middle, int within) {
		List<BlockPos> found = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-within, -4, -within), middle.offset(within, 5, within))) {
			if (level.isLoaded(pos) && level.getBlockState(pos).is(Content.PRIZE_ROSE)) {
				found.add(pos.immutable());
			}
		}
		return found;
	}

	/** Somewhere to stand in the middle of them. Nothing if there are none. */
	public static @Nullable BlockPos middle(Level level, BlockPos near, int within) {
		BlockPos middle = near;
		for (int i = 0; i < 2; i++) {
			// Some of them may be too far from here, but not from the others.
			List<BlockPos> roses = around(level, middle, within);
			if (roses.isEmpty()) {
				return null;
			}
			int x = 0;
			int z = 0;
			for (BlockPos rose : roses) {
				x += rose.getX();
				z += rose.getZ();
			}
			middle = new BlockPos(Math.round(x / (float) roses.size()), roses.get(0).getY(), Math.round(z / (float) roses.size()));
		}
		BlockPos best = null;
		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-4, -2, -4), middle.offset(4, 2, 4))) {
			if ((best == null || pos.distSqr(middle) < best.distSqr(middle)) && level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
				best = pos.immutable();
			}
		}
		return best;
	}

	public static void cut(ServerLevel level, BlockPos pos) {
		level.setBlock(pos, level.getBlockState(pos).setValue(CUT, true), Block.UPDATE_ALL);
		level.playSound(null, pos, Noises.SNIP, SoundSource.BLOCKS, 2, 0.7F);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, 20, 0.3, 0.4, 0.3, 0.02);
		level.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, 12, 0.3, 0.4, 0.3, 0.05);
	}

	public static void regrow(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.is(Content.PRIZE_ROSE) && state.getValue(CUT)) {
			level.setBlock(pos, state.setValue(CUT, false), Block.UPDATE_ALL);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0);
		}
	}

	@Override
	protected boolean isClickable(BlockState state, Player player) {
		return true;
	}

	@Override
	protected void clicked(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
		ItemStack held = player.getMainHandItem();
		if (state.getValue(CUT) && held.is(Items.BONE_MEAL)) {
			Game.use(held, 1, player);
			regrow(level, pos);
			return;
		}
		Game.tell(player, Component.translatable("block.tilldeath.prize_rose." + (state.getValue(CUT) ? "cut" : "label"), name(pos)));
	}

	/** They can look after themselves, as long as she is there to see it. */
	@Override
	public void attack(BlockState state, Level level, BlockPos pos, Player player) {
		if (level instanceof ServerLevel server && player instanceof ServerPlayer there && !state.getValue(CUT) && Florist.minds(server, pos, there)) {
			Game.hurt(server, player, level.damageSources().cactus(), 4);
			Game.give(player, "wither", 60, 0);
			level.playSound(null, pos, Noises.THORNS, SoundSource.BLOCKS, 1, 1.2F);
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(CUT) && random.nextInt(4) == 0) {
			level.addParticle(ParticleTypes.SOUL, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1.1 + random.nextDouble() * 0.6, pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.02, 0);
		}
	}
}
