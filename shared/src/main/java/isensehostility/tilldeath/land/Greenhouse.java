package isensehostility.tilldeath.land;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.block.PottingTable;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BigDripleafBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.CaveVinesBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * A dome of glass and black iron with a long house before it and another one behind. In the first one grows what has no
 * business in the Nether, under the dome what nobody else would want to grow, and in the last one is where the work is done.
 * <p>
 * Across is measured from the middle, deep from the front, and up from the floor.
 */
public final class Greenhouse {
	/** From the front to the middle of the dome. */
	private static final int MIDDLE = 21;
	private static final int BACK = 42;
	private static final int WING = 6;
	private static final double DOME = 11.4;
	/** Where the walls end, and the roofs begin. */
	private static final int EAVES = 5;
	private static final int DRUM = 6;
	private static final int TOP = 16;
	/** How high the ring hangs that is in the middle of it all. */
	private static final int RING = 9;
	/** How far from the middle her favourites stand, both ways. */
	private static final int FAVOURITES = 5;
	/** Even down here, plants have to believe that there is a sun. */
	private static final Block LAMP = Blocks.SHROOMLIGHT;
	private static final Direction OUT = Direction.NORTH;
	private static final Direction IN = Direction.SOUTH;

	private static final int LOWEST = 34;
	private static final int HIGHEST = 92;
	/** So much room there has to be above the floor. */
	private static final int ROOM = 15;

	private final Plot plot;
	private final Frame f;

	Greenhouse(Plot plot, Brush brush) {
		this.plot = plot;
		this.f = new Frame(brush, plot.at().getX(), plot.at().getY(), plot.at().getZ(), plot.turn()).at(0, 0, -MIDDLE, 0);
	}

	/** The ground adjusts itself to this, so its bottom is the floor. */
	static BoundingBox box(Plot plot) {
		BlockPos at = plot.at();
		int x = plot.isTurned() ? 29 : 14;
		int z = plot.isTurned() ? 14 : 29;
		return new BoundingBox(at.getX() - x, at.getY(), at.getZ() - z, at.getX() + x, at.getY() + 22, at.getZ() + z);
	}

	/** Looks for a floor that is more or less level, with enough room above it. */
	static @Nullable Plot scout(Depths depths, int x, int z, RandomSource random) {
		int first = random.nextInt(4);
		long seed = random.nextLong();
		for (int y = LOWEST; y <= HIGHEST; y++) {
			if (depths.at(x, y - 1, z) != Depths.ROCK || !isOpen(depths, x, y, z, ROOM)) {
				continue;
			}
			for (int i = 0; i < 2; i++) {
				int turn = first + i & 3;
				int sum = 0;
				int solid = 0;
				int open = 0;
				for (int deep = -22; deep <= 22; deep += 11) {
					for (int across = -10; across <= 10; across += 10) {
						boolean isTurned = turn % 2 == 1;
						int floor = floor(depths, x + (isTurned ? deep : across), y, z + (isTurned ? across : deep));
						if (floor > 0) {
							solid++;
							sum += floor;
						}
						if (floor > 0 && isOpen(depths, x + (isTurned ? deep : across), Math.max(y + 4, floor), z + (isTurned ? across : deep), across == 0 ? 9 : 6)) {
							open++;
						}
					}
				}
				if (solid >= 12 && open >= 11) {
					return new Plot(new BlockPos(x, Math.max(LOWEST, Math.round(sum / (float) solid)), z), turn, seed);
				}
			}
			y += 4;
		}
		return null;
	}

	private static boolean isOpen(Depths depths, int x, int y, int z, int high) {
		for (int up = 0; up < high; up += 2) {
			if (depths.at(x, y + up, z) != Depths.AIR) {
				return false;
			}
		}
		return true;
	}

	/** The first free spot above the ground, not too far above or below another one. 0 if there is none. */
	private static int floor(Depths depths, int x, int near, int z) {
		for (int y = near + 6; y >= near - 6; y--) {
			int what = depths.at(x, y - 1, z);
			if (what == Depths.LAVA) {
				return 0;
			}
			if (what == Depths.ROCK) {
				return y < near + 6 ? y : 0;
			}
		}
		return 0;
	}

	// ---- Its shape

	private static double middle(int across, int deep) {
		return Math.sqrt(across * across + (deep - MIDDLE) * (deep - MIDDLE));
	}

	/** How far something is from the outside: 0 in the wall, more in the house, less than nothing before it. */
	private static double within(int across, int deep) {
		return Math.max(Math.min(WING - Math.abs(across), Math.min(deep, BACK - deep)), DOME - middle(across, deep) - 0.9);
	}

	/** The top of the roof there. Nothing stands where this is below the floor. */
	private static int roof(int across, int deep) {
		int roof = -1;
		if (Math.abs(across) <= WING && deep >= 0 && deep <= BACK) {
			roof = EAVES + (int) Math.round(Math.sqrt((WING + 0.4) * (WING + 0.4) - across * across) - 0.4);
		}
		double middle = middle(across, deep);
		if (middle <= DOME) {
			roof = Math.max(roof, DRUM + (int) Math.round((TOP - DRUM) * Math.sqrt(1 - middle * middle / (DOME * DOME) * 0.97)));
		}
		return roof;
	}

	private static boolean isPart(int across, int up, int deep) {
		return up <= roof(across, deep);
	}

	/** Chance, but always the same in the same spot. */
	private float chance(int across, int up, int deep) {
		long mixed = this.plot.seed() ^ across * 341873128712L ^ up * 132897987541L ^ deep * 42317861L;
		mixed = (mixed ^ mixed >>> 30) * 0xBF58476D1CE4E5B9L;
		mixed = (mixed ^ mixed >>> 27) * 0x94D049BB133111EBL;
		return ((mixed ^ mixed >>> 31) >>> 40) / (float) (1 << 24);
	}

	private static BlockState of(Block block) {
		return block.defaultBlockState();
	}

	private static BlockState stairs(Block block, Direction up, boolean flipped) {
		return of(block).setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, flipped ? Half.TOP : Half.BOTTOM);
	}

	private static BlockState shelf(Block slab) {
		return of(slab).setValue(SlabBlock.TYPE, SlabType.TOP);
	}

	private void lantern(int across, int up, int deep, boolean hangs) {
		this.f.set(across, up, deep, of(Blocks.SOUL_LANTERN).setValue(LanternBlock.HANGING, hangs));
	}

	private void chest(int across, int up, int deep, Direction facing, String table) {
		if (this.f.holds(across, up, deep)) {
			this.f.set(across, up, deep, of(Blocks.CHEST).setValue(ChestBlock.FACING, facing));
			Game.stock(this.f.brush().level(), this.f.pos(across, up, deep), "chests/" + table, this.plot.seed() ^ across * 31L ^ deep);
		}
	}

	void build() {
		for (int a = -15; a <= 15; a++) {
			for (int d = -9; d <= BACK + 4; d++) {
				if (this.f.brush().holds(this.f.x(a, d), this.f.z(a, d))) {
					this.column(a, d);
				}
			}
		}
		this.front();
		this.collection();
		this.dome();
		this.workshop();
		this.settle();
	}

	// ---- The house

	private void column(int a, int d) {
		double within = within(a, d);
		int roof = roof(a, d);
		if (roof < 0) {
			if (within > -3.5) {
				// Nothing leans against the glass.
				for (int u = 0; u <= TOP + 3 + 2 * (int) within; u++) {
					this.f.clear(a, u, d);
				}
			}
			if (within > -1.6) {
				this.f.set(a, -1, d, this.paving(a, d));
				this.ground(a, d, true);
			}
			return;
		}
		for (int u = 0; u <= roof; u++) {
			boolean isOutside = !isPart(a - 1, u, d) || !isPart(a + 1, u, d) || !isPart(a, u, d - 1) || !isPart(a, u, d + 1) || u == roof;
			if (isOutside) {
				this.f.set(a, u, d, this.skin(a, u, d));
			} else if (u == 0) {
				this.f.set(a, u, d, this.floor(a, d));
			} else {
				this.f.clear(a, u, d);
			}
		}
		for (int u = roof + 1; u <= roof + 3; u++) {
			this.f.clear(a, u, d);
		}
		this.ground(a, d, within < 1);
	}

	/** Down to where the land begins. */
	private void ground(int a, int d, boolean isSeen) {
		if (!this.f.brush().holds(this.f.x(a, d), this.f.z(a, d))) {
			// Not even a look: the land there may not be finished.
			return;
		}
		for (int u = within(a, d) < 0 ? -2 : -1; u > -24; u--) {
			BlockState there = this.f.get(a, u, d);
			if (!there.isAir() && there.getFluidState().isEmpty() && !there.canBeReplaced()) {
				return;
			}
			this.f.set(a, u, d, isSeen ? of(Blocks.POLISHED_BLACKSTONE_BRICKS) : of(Blocks.BLACKSTONE));
		}
	}

	private BlockState paving(int a, int d) {
		return of(this.chance(a, -1, d) < 0.2F ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS);
	}

	/** Iron wherever something has to be held up, and glass everywhere else. */
	private BlockState skin(int a, int u, int d) {
		if (u <= 1) {
			return u == 1 ? of(Content.WROUGHT_IRON) : this.paving(a, d);
		}
		int deep = d - MIDDLE;
		boolean isDome = middle(a, d) <= DOME && u > EAVES + (int) Math.round(Math.sqrt(Math.max(0, 41 - a * a)) - 0.4) || Math.abs(a) > WING;
		boolean isIron;
		if (isDome) {
			isIron = u == DRUM || u >= TOP || a == 0 || deep == 0 || Math.abs(a) == Math.abs(deep) || u < DRUM && (Math.abs(a) == 4 && Math.abs(deep) > 9 || Math.abs(deep) == 4 && Math.abs(a) > 9);
		} else if (d == 0 || d == BACK) {
			// The fan above the door
			int roof = roof(a, d);
			isIron = u == roof || Math.abs(a) == WING || u == EAVES || a == 0 && u > EAVES || Math.abs(a) == u - EAVES || Math.abs(a) == 2 && u < EAVES;
		} else {
			isIron = d % 5 == 0 && d != 20 || u == EAVES || a == 0;
		}
		if (isDome && u == DRUM && (Math.abs(a) == 2 && Math.abs(deep) > 9 || Math.abs(deep) == 2 && Math.abs(a) > 9 || Math.abs(a) == 6 || Math.abs(deep) == 6)) {
			return of(LAMP);
		}
		return of(isIron ? Content.WROUGHT_IRON : Content.GREENHOUSE_GLASS);
	}

	private BlockState floor(int a, int d) {
		double middle = middle(a, d);
		if (middle < DOME) {
			int deep = d - MIDDLE;
			if (middle > 9 && Math.abs(a) > 3 && Math.abs(deep) > 2) {
				return of(Blocks.SOUL_SAND);
			}
			if (middle < 1.5 || middle > 4.5 && middle < 5.5 || middle >= 1.5 && middle < 4.5 && (a == 0 || deep == 0 || Math.abs(a) == Math.abs(deep))) {
				return of(Content.WROUGHT_IRON);
			}
			return this.paving(a, d);
		}
		if (d < MIDDLE && Math.abs(a) >= 3) {
			return of(Blocks.MOSS_BLOCK);
		}
		return Math.abs(a) == 2 ? of(Content.WROUGHT_IRON) : this.paving(a, d);
	}

	private void front() {
		// Nobody has ever been asked to shut the door behind them. Few came back out.
		for (int a = -1; a <= 1; a++) {
			this.f.clear(a, 1, 0);
			this.f.clear(a, 2, 0);
			this.f.clear(a, 3, 0);
			this.f.set(a, 0, -1, stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, IN, false));
			this.f.set(a, 4, 0, a == 0 ? of(Content.GREENHOUSE_GLASS) : stairs(Content.WROUGHT_IRON_STAIRS, a < 0 ? Direction.WEST : Direction.EAST, true));
			for (int d = -8; d <= -1; d++) {
				this.f.set(a, -1, d, this.paving(a, d));
				this.ground(a, d, true);
				for (int u = 0; u < 4; u++) {
					if (d < -1) {
						this.f.clear(a, u, d);
					}
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			for (int d = -7; d <= -2; d += 5) {
				this.f.set(side * 3, -1, d, of(Content.WROUGHT_IRON));
				this.ground(side * 3, d, true);
				this.f.set(side * 3, 0, d, of(Blocks.POLISHED_BLACKSTONE_BRICK_WALL));
				this.f.set(side * 3, 1, d, of(Blocks.POLISHED_BLACKSTONE_BRICK_WALL));
				this.lantern(side * 3, 2, d, false);
			}
			// Whoever sees these should have been warned.
			this.f.set(side * 4, -1, -2, of(Blocks.SOUL_SAND));
			this.f.set(side * 5, -1, -2, of(Blocks.SOUL_SAND));
			this.ground(side * 4, -2, true);
			this.ground(side * 5, -2, true);
			this.f.set(side * 4, 0, -2, of(Blocks.WITHER_ROSE));
			this.f.set(side * 5, 0, -2, of(Blocks.WITHER_ROSE));
		}
		// On top of it all
		this.f.set(0, TOP + 1, MIDDLE, of(Content.WROUGHT_IRON));
		for (Direction side : Direction.Plane.HORIZONTAL) {
			this.f.set(side.getStepX(), TOP + 1, MIDDLE + side.getStepZ(), stairs(Content.WROUGHT_IRON_STAIRS, side.getOpposite(), false));
		}
		this.f.set(0, TOP + 2, MIDDLE, of(Blocks.POLISHED_BLACKSTONE_BRICK_WALL));
		this.f.set(0, TOP + 3, MIDDLE, of(Blocks.POLISHED_BLACKSTONE_BRICK_WALL));
		this.lantern(0, TOP + 4, MIDDLE, false);
	}

	// ---- What grows in it

	/** Brought here from the other side, at some expense, and kept alive out of spite. */
	private void collection() {
		for (int side = -1; side <= 1; side += 2) {
			for (int d = 1; d <= 10; d++) {
				for (int i = 3; i <= 5; i++) {
					if (middle(i, d) < DOME) {
						continue;
					}
					int a = side * i;
					float chance = this.chance(a, 1, d);
					if (chance < 0.16F) {
						this.f.set(a, 1, d, of(Blocks.FLOWERING_AZALEA));
					} else if (chance < 0.3F) {
						this.f.set(a, 1, d, of(Blocks.AZALEA));
					} else if (chance < 0.5F) {
						this.f.set(a, 1, d, of(Blocks.FERN));
					} else if (chance < 0.6F && i < 5) {
						this.f.set(a, 1, d, of(Blocks.BIG_DRIPLEAF_STEM).setValue(BigDripleafBlock.FACING, side < 0 ? Direction.EAST : Direction.WEST));
						this.f.set(a, 2, d, of(Blocks.BIG_DRIPLEAF).setValue(BigDripleafBlock.FACING, side < 0 ? Direction.EAST : Direction.WEST));
					} else if (chance < 0.7F) {
						this.f.set(a, 1, d, of(Blocks.PINK_TULIP));
					} else if (chance < 0.78F) {
						this.f.set(a, 1, d, of(Blocks.LILY_OF_THE_VALLEY));
					} else if (chance < 0.9F) {
						this.f.set(a, 1, d, of(Blocks.MOSS_CARPET));
					}
				}
			}
			for (int d = 5; d <= 10; d += 5) {
				this.vine(side * 3, roof(side * 3, d) - 1, d, 2 + (int) (this.chance(side, 7, d) * 3));
				this.lantern(side * 5, EAVES - 1, d, true);
				this.f.set(side * 5, EAVES, d, of(Content.WROUGHT_IRON));
			}
		}
	}

	/** Hangs from the ridge, where the plants look up to it. */
	private void lamp(int d) {
		int top = roof(0, d) - 1;
		this.f.set(0, top, d, of(Game.chain()));
		this.f.set(0, top - 1, d, of(LAMP));
		this.f.set(0, top - 2, d, of(Content.WROUGHT_IRON_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
	}

	/** Something that hangs down, and glows a little. */
	private void vine(int a, int top, int d, int length) {
		for (int i = 0; i < length; i++) {
			boolean isTip = i == length - 1;
			boolean hasBerries = this.chance(a, top - i, d) < 0.6F;
			this.f.set(a, top - i, d, isTip ? of(Blocks.CAVE_VINES).setValue(CaveVines.BERRIES, hasBerries).setValue(CaveVinesBlock.AGE, 25) : of(Blocks.CAVE_VINES_PLANT).setValue(CaveVines.BERRIES, hasBerries));
		}
	}

	private void dome() {
		for (int d : new int[] {3, 7, 34, 38}) {
			this.lamp(d);
		}
		for (int a = -11; a <= 11; a++) {
			for (int d = MIDDLE - 11; d <= MIDDLE + 11; d++) {
				double middle = middle(a, d);
				int deep = d - MIDDLE;
				if (within(a, d) < 1 || middle <= 9 || middle >= DOME || Math.abs(a) <= 3 || Math.abs(deep) <= 2) {
					continue;
				}
				float chance = this.chance(a, 2, d);
				if (chance < 0.94F) {
					// Each corner has its own, and a few that have got in from elsewhere.
					int corner = (a < 0 ? 0 : 1) + (deep < 0 ? 0 : 2);
					int kind = chance < 0.5F ? corner : (int) (chance * 1000) % 4;
					this.f.set(a, 1, d, chance > 0.76F ? of(Blocks.WITHER_ROSE) : of(Content.FLOWERS.get(kind)));
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			for (int end = -1; end <= 1; end += 2) {
				int a = side * FAVOURITES;
				int d = MIDDLE + end * FAVOURITES;
				this.f.set(a, 0, d, of(Content.WROUGHT_IRON));
				this.f.set(a, 1, d, of(Content.PRIZE_ROSE));
			}
			// Somewhere to sit and look at them, on either side
			this.f.set(side * 10, 1, MIDDLE, stairs(Blocks.DARK_OAK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, false));
			for (int end = -1; end <= 1; end += 2) {
				this.f.set(side * 10, 1, MIDDLE + end, stairs(Blocks.DARK_OAK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, false));
				this.f.set(side * 10, 1, MIDDLE + end * 2, of(Blocks.POLISHED_BLACKSTONE_BRICK_WALL));
				this.lantern(side * 10, 2, MIDDLE + end * 2, false);
			}
		}

		// What hangs in the middle of it: a ring of iron, with the one flower that grows downwards
		for (int u = TOP - 1; u > RING; u--) {
			this.f.set(0, u, MIDDLE, of(Game.chain()));
		}
		this.f.set(0, RING, MIDDLE, of(LAMP));
		this.f.set(0, RING - 1, MIDDLE, of(Blocks.SPORE_BLOSSOM));
		for (Direction side : Direction.Plane.HORIZONTAL) {
			int a = side.getStepX();
			int d = side.getStepZ();
			this.f.set(a, RING, MIDDLE + d, of(Blocks.IRON_BARS));
			this.f.set(a * 2, RING, MIDDLE + d * 2, of(Content.WROUGHT_IRON));
			this.lantern(a * 2, RING - 1, MIDDLE + d * 2, true);
			this.f.set(a * 2, RING + 1, MIDDLE + d * 2, of(Content.POTS.get(side.get2DDataValue())));
		}
		for (int side = -1; side <= 1; side += 2) {
			for (int end = -1; end <= 1; end += 2) {
				int a = side * 5;
				int d = MIDDLE + end * 5;
				this.vine(a, roof(a, d) - 1, d, 3 + (int) (this.chance(a, 9, d) * 3));
			}
		}
	}

	// ---- Where the work is done

	private void workshop() {
		this.f.set(0, 1, BACK - 2, of(Content.POTTING_TABLE).setValue(PottingTable.FACING, OUT));
		for (int side = -1; side <= 1; side += 2) {
			this.f.set(side, 1, BACK - 2, shelf(Content.WROUGHT_IRON_SLAB));
			this.f.set(side * 2, 1, BACK - 2, shelf(Content.WROUGHT_IRON_SLAB));
			this.f.set(side, 2, BACK - 2, side < 0 ? of(Blocks.POTTED_WITHER_ROSE) : of(Content.POTS.get(0)));
			this.lantern(side * 2, 2, BACK - 2, false);
			for (int d = 35; d <= 39; d++) {
				// Shelves along both walls, and on them what is not sold yet
				this.f.set(side * 5, 2, d, shelf(Content.WROUGHT_IRON_SLAB));
				float chance = this.chance(side, 3, d);
				if (chance < 0.8F) {
					this.f.set(side * 5, 3, d, chance < 0.2F ? of(Blocks.POTTED_WITHER_ROSE) : chance < 0.3F ? of(Blocks.FLOWER_POT) : of(Content.POTS.get((int) (chance * 1000) % 4)));
				}
			}
			this.lantern(side * 5, EAVES - 1, 35, true);
			this.f.set(side * 5, EAVES, 35, of(Content.WROUGHT_IRON));
			this.lantern(side * 5, EAVES - 1, 40, true);
			this.f.set(side * 5, EAVES, 40, of(Content.WROUGHT_IRON));
		}
		this.chest(-5, 1, 36, Direction.EAST, "greenhouse_workshop");
		this.chest(5, 1, 38, Direction.WEST, "greenhouse_desk");
		this.f.set(-5, 1, 35, of(Blocks.COMPOSTER));
		this.f.set(-5, 1, 38, of(Blocks.SOUL_SAND));
		this.f.set(-5, 1, 39, of(Blocks.BONE_BLOCK));
		this.f.set(5, 1, 35, of(Blocks.CAULDRON));
		this.f.set(5, 1, 36, of(Blocks.GRINDSTONE));
		this.f.set(5, 1, 39, of(Blocks.BOOKSHELF));
		// Tea is at four.
		this.f.set(4, 1, 33, stairs(Blocks.DARK_OAK_STAIRS, IN, false));
		this.f.set(4, 1, 32, shelf(Content.WROUGHT_IRON_SLAB));
		this.f.set(4, 2, 32, of(Game.block("black_candle")).setValue(CandleBlock.CANDLES, 2).setValue(CandleBlock.LIT, true));
	}

	private void settle() {
		if (this.f.holds(FAVOURITES - 2, 1, MIDDLE + FAVOURITES - 2)) {
			BlockPos pos = this.f.pos(FAVOURITES - 2, 1, MIDDLE + FAVOURITES - 2);
			BlockPos rose = this.f.pos(FAVOURITES, 1, MIDDLE + FAVOURITES);
			float yaw = (float) (Mth.atan2(rose.getZ() - pos.getZ(), rose.getX() - pos.getX()) * Mth.RAD_TO_DEG) - 90;
			Game.settle(this.f.brush().level(), Content.FLORIST, pos, yaw, florist -> florist.moveIn(pos, yaw));
		}
	}
}
