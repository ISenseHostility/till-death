package isensehostility.tilldeath.block;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.creature.Organist;
import isensehostility.tilldeath.creature.Widow;
import isensehostility.tilldeath.platform.Game;
import isensehostility.tilldeath.platform.PlainBlock;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Where the Widow mourns. With an invitation in hand, and an organ close by, she can be asked to come back. */
public class AltarBlock extends PlainBlock {
	private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 12, 15), Block.box(0, 12, 0, 16, 15, 16));

	public AltarBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean isClickable(BlockState state, Player player) {
		return true;
	}

	private static void tell(ServerPlayer player, String what) {
		Game.tell(player, Component.translatable("block.tilldeath.mourning_altar." + what));
	}

	@Override
	protected void clicked(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
		ItemStack held = player.getMainHandItem();
		if (!level.getEntitiesOfClass(Widow.class, new AABB(pos).inflate(40)).isEmpty()) {
			tell(player, "taken");
			return;
		}
		if (!held.is(Content.INVITATION)) {
			tell(player, "empty");
			return;
		}
		BlockPos seat = Organist.seatNear(level, pos);
		if (seat == null) {
			tell(player, "silent");
			return;
		}
		// She stands on the side where the guests are.
		int x = pos.getX() - seat.getX();
		int z = pos.getZ() - seat.getZ();
		Direction out = Math.abs(x) > Math.abs(z) ? x > 0 ? Direction.EAST : Direction.WEST : z > 0 ? Direction.SOUTH : Direction.NORTH;
		BlockPos spot = pos.relative(out, 2);
		if (!level.getBlockState(spot).getCollisionShape(level, spot).isEmpty() || !level.getBlockState(spot.above()).getCollisionShape(level, spot.above()).isEmpty()) {
			spot = pos.above();
		}
		Game.use(held, 1, player);
		level.playSound(null, pos, Noises.ALTAR, SoundSource.BLOCKS, 1.5F, 0.6F);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 40, 0.6, 0.3, 0.6, 0.05);
		Organist.hire(level, pos);
		Widow.recall(level, spot, out.getOpposite().toYRot());
	}
}
