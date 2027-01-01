package isensehostility.tilldeath.block;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.creature.Nightshade;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Two decks on a stand. Anybody can scratch on it. A flyer next to a proper dance floor makes it a club, and she runs it. */
public class Turntable extends Facing {
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);
	/** As far as the cables go. */
	public static final int CABLES = 20;

	public Turntable(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean isClickable(BlockState state, Player player) {
		return true;
	}

	private static void note(ServerPlayer player, String what) {
		Game.tell(player, Component.translatable("block.tilldeath.turntable." + what));
	}

	@Override
	protected void clicked(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
		ItemStack held = player.getMainHandItem();
		if (!held.is(Content.FLYER)) {
			level.playSound(null, pos, Noises.SCRATCH, SoundSource.RECORDS, 1, 0.9F + level.getRandom().nextFloat() * 0.25F);
			level.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 1, 0.3, 0.1, 0.3, 1);
			return;
		}
		if (!level.getEntitiesOfClass(Nightshade.class, new AABB(pos).inflate(48), Nightshade::isHost).isEmpty()) {
			note(player, "taken");
			return;
		}
		if (level.dimension() == Level.OVERWORLD && Game.isDay(level)) {
			note(player, "early");
			return;
		}
		BlockPos middle = DanceFloor.middle(level, pos, CABLES);
		if (middle == null) {
			note(player, "bare");
			return;
		}
		Game.use(held, 1, player);
		level.playSound(null, pos, Noises.SCRATCH, SoundSource.RECORDS, 1.5F, 0.7F);
		level.sendParticles(ParticleTypes.WITCH, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 30, 0.5, 0.3, 0.5, 0.05);
		Nightshade.open(level, middle, player);
	}
}
