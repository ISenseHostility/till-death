package isensehostility.tilldeath.block;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.platform.PlainBlock;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jspecify.annotations.Nullable;

/** Lights up under whoever steps on it, or for good with a redstone signal. In a club it knows where the next kick goes. */
public class DanceFloor extends PlainBlock {
	public enum Light implements StringRepresentable {
		OFF, STEPPED, ON,
		/** Get away from here. Afterwards it goes back to what it was before. */
		FLARE, HOT;

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}

		public boolean isHot() {
			return this == FLARE || this == HOT;
		}
	}

	public static final EnumProperty<Light> LIGHT = EnumProperty.create("light", Light.class);
	/** Violet, pink, cyan, and the one that is only ever there in between. */
	public static final IntegerProperty HUE = IntegerProperty.create("hue", 0, 3);
	private static final int LINGERS = 14;

	public DanceFloor(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(LIGHT, Light.OFF).setValue(HUE, 0));
	}

	public static int glow(BlockState state) {
		Light light = state.getValue(LIGHT);
		return light == Light.OFF ? 0 : light.isHot() ? 15 : 12;
	}

	/** No two of the same next to each other, and always the same ones in the same place. */
	public static int hue(int x, int z) {
		return Math.floorMod(x + 2 * z, 4);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIGHT, HUE);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		return this.defaultBlockState().setValue(HUE, hue(pos.getX(), pos.getZ())).setValue(LIGHT, context.getLevel().hasNeighborSignal(pos) ? Light.ON : Light.OFF);
	}

	private static void set(Level level, BlockPos pos, BlockState state, Light light) {
		if (state.getValue(LIGHT) != light) {
			level.setBlock(pos, state.setValue(LIGHT, light), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity by) {
		if (level instanceof ServerLevel server && state.getValue(LIGHT) == Light.OFF && !by.isSteppingCarefully()) {
			set(server, pos, state, Light.STEPPED);
			server.scheduleTick(pos, this, LINGERS);
		}
	}

	@Override
	protected void signalled(ServerLevel level, BlockPos pos, BlockState state, boolean isOn) {
		if (!state.getValue(LIGHT).isHot()) {
			set(level, pos, state, isOn ? Light.ON : Light.OFF);
		}
	}

	@Override
	protected void due(ServerLevel level, BlockPos pos, BlockState state) {
		switch (state.getValue(LIGHT)) {
			case HOT -> set(level, pos, state, Light.ON);
			case FLARE, STEPPED -> set(level, pos, state, Light.OFF);
			default -> {
			}
		}
	}

	/** Shows that something is about to come down here. Returns whether there is anything to show it with. */
	public static boolean warn(ServerLevel level, BlockPos pos, int ticks) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(Content.DANCE_FLOOR)) {
			return false;
		}
		Light light = state.getValue(LIGHT);
		if (!light.isHot()) {
			set(level, pos, state, light == Light.ON ? Light.HOT : Light.FLARE);
			level.scheduleTick(pos, Content.DANCE_FLOOR, ticks);
		}
		return true;
	}

	/** For whoever has the key to the fuse box. */
	static void turn(ServerLevel level, BlockPos pos, BlockState state, boolean isOn) {
		if (!state.getValue(LIGHT).isHot()) {
			set(level, pos, state, isOn ? Light.ON : Light.OFF);
		}
	}

	/** The middle of the nearest dance floor, one above it. Null if there is none that is worth the name. */
	public static @Nullable BlockPos middle(ServerLevel level, BlockPos around, int within) {
		BlockPos first = null;
		for (BlockPos pos : BlockPos.betweenClosed(around.offset(-within, -4, -within), around.offset(within, 4, within))) {
			if (level.getBlockState(pos).is(Content.DANCE_FLOOR) && (first == null || pos.distSqr(around) < first.distSqr(around)) && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
				first = pos.immutable();
			}
		}
		if (first == null) {
			return null;
		}
		long x = 0;
		long z = 0;
		int count = 0;
		for (BlockPos pos : BlockPos.betweenClosed(first.offset(-16, 0, -16), first.offset(16, 0, 16))) {
			if (level.getBlockState(pos).is(Content.DANCE_FLOOR)) {
				x += pos.getX();
				z += pos.getZ();
				count++;
			}
		}
		BlockPos middle = new BlockPos(Math.round(x / (float) Math.max(1, count)), first.getY(), Math.round(z / (float) Math.max(1, count)));
		return count < 25 ? null : level.getBlockState(middle).is(Content.DANCE_FLOOR) ? middle.above() : first.above();
	}

	@Override
	protected boolean isClickable(BlockState state, Player player) {
		return player.getMainHandItem().isEmpty() && player.getAbilities().mayBuild;
	}

	@Override
	protected void clicked(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
		level.setBlock(pos, state.cycle(HUE), Block.UPDATE_CLIENTS);
	}
}
