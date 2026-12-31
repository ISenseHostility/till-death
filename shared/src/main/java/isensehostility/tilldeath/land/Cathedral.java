package isensehostility.tilldeath.land;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.block.OrganBlock;
import isensehostility.tilldeath.block.PipeBlock;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Two towers, a nave, an apse with the organ in it, and a crypt underneath for the eleven who came before.
 * <p>
 * Across is measured from the middle of the aisle, deep from the front, and up from the floor. The whole church follows
 * from one number: how far a spot is from the outside, see {@link #within}.
 */
public final class Cathedral {
	/** From the front to the middle. */
	private static final int MIDDLE = 14;
	private static final int WALL = 15;
	private static final int DEEPEST = 28;
	private static final int[] PILLARS = {4, 10, 16, 22, 28};
	private static final int[] BAYS = {7, 13, 19, 25, 31};
	private static final int TOWER = 10;
	private static final int EAVES = 26;
	/** The Widow stands here, with her back to whoever comes in. */
	private static final int MOURNS_AT = 25;
	private static final int ALTAR = 27;
	private static final int SEAT = 32;
	/** How long the pipes behind the organ are, from the middle outwards. */
	private static final int[] PIPES = {5, 6, 8, 9, 7};

	private final Plot plot;
	private final Frame f;

	Cathedral(Plot plot, Brush brush) {
		this.plot = plot;
		this.f = new Frame(brush, plot.at().getX(), plot.at().getY(), plot.at().getZ(), plot.turn()).at(0, 0, -MIDDLE, 0);
	}

	static BoundingBox box(Plot plot) {
		BlockPos at = plot.at();
		int x = plot.isTurned() ? 38 : 16;
		int z = plot.isTurned() ? 16 : 38;
		return new BoundingBox(at.getX() - x, at.getY() - 34, at.getZ() - z, at.getX() + x, at.getY() + 46, at.getZ() + z);
	}

	/** Looks whether it fits here, and which way round. It wants an island that is big, and more or less flat. */
	static @Nullable Plot scout(Ground ground, int x, int z, RandomSource random) {
		if (ground.height(x, z) < 45) {
			return null;
		}
		int first = random.nextInt(4);
		for (int i = 0; i < 4; i++) {
			int turn = first + i & 3;
			int least = Integer.MAX_VALUE;
			int most = 0;
			int sum = 0;
			int solid = 0;
			for (int deep = -22; deep <= 22; deep += 11) {
				for (int across = -11; across <= 11; across += 11) {
					int height = switch (turn) {
						case 0 -> ground.height(x + across, z + deep);
						case 1 -> ground.height(x - deep, z + across);
						case 2 -> ground.height(x - across, z - deep);
						default -> ground.height(x + deep, z - across);
					};
					if (height > 40) {
						solid++;
						sum += height;
						least = Math.min(least, height);
						most = Math.max(most, height);
					}
				}
			}
			if (solid >= 13 && most - least <= 13) {
				return new Plot(new BlockPos(x, Math.round((sum / (float) solid + most) / 2) + 1, z), turn, random.nextLong());
			}
		}
		return null;
	}

	/** How far something is from the outside: 0 under the eaves, 1 in the wall, 2 and more in the church. */
	private static double within(int across, int deep) {
		int a = Math.abs(across);
		return Math.min(Math.min(8 - a, 37 - deep), (40.5 - a - deep) / 1.41);
	}

	private static boolean isInside(int across, int deep) {
		return deep >= 1 && within(across, deep) >= 2;
	}

	/** The top of the roof. */
	private static int roof(double within) {
		return WALL - 1 + (int) Math.floor(within * 1.5);
	}

	/** The underside of the vault: two arcs that meet in the middle. */
	private static int vault(double within) {
		double out = Math.max(0, 8 - within) + 3;
		return 11 + (int) Math.round(Math.sqrt(100 - Math.min(81, out * out)));
	}

	private static boolean isOneOf(int[] these, int deep) {
		for (int one : these) {
			if (one == deep) {
				return true;
			}
		}
		return false;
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

	private static final Direction IN = Direction.SOUTH;
	private static final Direction OUT = Direction.NORTH;

	/** Up towards the middle of the church. */
	private static Direction inward(int across) {
		return across < 0 ? Direction.EAST : Direction.WEST;
	}

	private void brick(int across, int up, int deep) {
		this.f.set(across, up, deep, of(this.chance(across, up, deep) < 0.09F ? Content.CRACKED_BRICKS : Content.BRICKS));
	}

	private void bricks(int a0, int u0, int d0, int a1, int u1, int d1) {
		for (int a = a0; a <= a1; a++) {
			for (int d = d0; d <= d1; d++) {
				for (int u = u0; u <= u1; u++) {
					this.brick(a, u, d);
				}
			}
		}
	}

	private void lantern(int across, int up, int deep, boolean hanging) {
		this.f.set(across, up, deep, of(Blocks.SOUL_LANTERN).setValue(LanternBlock.HANGING, hanging));
	}

	/** A pipe that stands by itself. */
	private void pipe(int across, int up, int deep, int length) {
		for (int i = 0; i < length; i++) {
			this.f.set(across, up + i, deep, of(Content.ORGAN_PIPE).setValue(PipeBlock.FOOT, i == 0).setValue(PipeBlock.TOP, i == length - 1));
		}
	}

	private void chest(int across, int up, int deep, Direction facing, String table) {
		if (this.f.holds(across, up, deep)) {
			this.f.set(across, up, deep, of(Blocks.CHEST).setValue(ChestBlock.FACING, facing));
			Game.stock(this.f.brush().level(), this.f.pos(across, up, deep), "chests/" + table, this.plot.seed() ^ across * 31L ^ deep);
		}
	}

	void build() {
		this.ground();
		this.crypt();
		this.church();
		this.front();
		this.tower(-TOWER);
		this.tower(TOWER);
		this.furnish();
		this.settle();
	}

	// ---- What it stands on

	private static boolean isTower(int across, int deep) {
		return Math.abs(Math.abs(across) - TOWER) <= 3 && Math.abs(deep - 1) <= 3;
	}

	/** 0 for whatever is not built upon, more for what is nearer to the middle. */
	private static double footing(int across, int deep) {
		double church = deep < 0 ? 0 : Math.max(0, within(across, deep));
		if (deep >= 0 && isOneOf(PILLARS, deep) && Math.abs(across) <= 10) {
			church = Math.max(church, 1);
		}
		double yard = deep >= -9 && deep < 0 && Math.abs(across) <= 5 ? 1.5 : 0;
		return Math.max(Math.max(church, yard), isTower(across, deep) ? 3 : 0);
	}

	private void ground() {
		Brush brush = this.f.brush();
		for (int a = -14; a <= 14; a++) {
			for (int d = -10; d <= 38; d++) {
				int x = this.f.x(a, d);
				int z = this.f.z(a, d);
				double footing = footing(a, d);
				if (footing <= 0 || !brush.holds(x, z)) {
					continue;
				}
				int land = brush.ground(x, z) - this.f.y(0);
				// Over the edge it hangs in the air, and gets thinner towards the outside.
				boolean isLand = land > -DEEPEST;
				int bottom = isLand ? Math.min(land - 1, -1) : -4 - (int) (footing * 1.6 + this.chance(a, 0, d) * 3);
				for (int u = -1; u >= bottom; u--) {
					this.brick(a, u, d);
				}
				for (int u = 0; u <= Math.max(land, 0) + 1; u++) {
					this.f.clear(a, u, d);
				}
				if (d < 0 && !isTower(a, d)) {
					boolean isPath = Math.abs(a) <= 2;
					this.f.set(a, 0, d, isPath ? of(Content.TILES) : of(this.chance(a, 1, d) < 0.4F ? Content.CRACKED_BRICKS : Content.BRICKS));
				}
			}
		}
		// Steps down to wherever the land is.
		for (int i = 0; i < 12; i++) {
			for (int a = -2; a <= 2; a++) {
				int d = -10 - i;
				int x = this.f.x(a, d);
				int z = this.f.z(a, d);
				if (!brush.holds(x, z)) {
					continue;
				}
				int land = brush.ground(x, z) - this.f.y(0);
				if (land >= -i) {
					for (int u = -i + 1; u <= land; u++) {
						this.f.clear(a, u, d);
					}
				} else {
					this.f.set(a, -i, d, stairs(Content.BRICK_STAIRS, IN, false));
					for (int u = -i - 1; u > Math.max(land, -i - 5); u--) {
						this.brick(a, u, d);
					}
				}
			}
		}
	}

	// ---- The crypt

	private void crypt() {
		// First everything's walls, then what is between them.
		this.bricks(-6, -7, 8, 6, -2, 27);
		this.bricks(-13, -7, -2, -7, -2, 4);
		this.bricks(-10, -7, 4, -7, -3, 11);
		this.f.hollow(-5, -6, 9, 5, -3, 26);
		this.f.hollow(-12, -6, -1, -8, -2, 3);
		this.f.hollow(-9, -6, 4, -8, -4, 10);
		this.f.hollow(-7, -6, 9, -6, -4, 10);
		this.f.fill(-5, -7, 9, 5, -7, 26, of(Content.TILES));
		this.f.fill(-12, -7, -1, -8, -7, 3, of(Content.TILES));

		for (int d = 9; d <= 26; d += 1) {
			boolean isRib = d % 3 == 0;
			for (int side = -1; side <= 1; side += 2) {
				if (isRib && !(side < 0 && d == 9)) {
					this.f.fill(side * 5, -6, d, side * 5, -4, d, of(Content.PILLAR));
				}
				if (!(side < 0 && d <= 10)) {
					this.f.set(side * 5, -3, d, stairs(Content.BRICK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, true));
				}
			}
		}
		// Ten of them have been here for a while.
		for (int i = 0; i < 5; i++) {
			int d = 11 + i * 3;
			for (int side = -1; side <= 1; side += 2) {
				for (int a = 2; a <= 4; a++) {
					this.f.set(side * a, -6, d, of(a == 2 ? Content.CHISELED_BRICKS : Content.BRICKS));
					this.f.set(side * a, -5, d, of(Content.BRICK_SLAB));
				}
				if (this.chance(side, 7, d) < 0.45F) {
					this.f.set(side * 5, -6, d, of(this.chance(side, 8, d) < 0.5F ? Content.CANDELABRA : Blocks.POTTED_WITHER_ROSE));
				}
				if (this.chance(side, 9, d) < 0.4F) {
					this.f.set(side * 4, -3, d, of(Blocks.COBWEB));
				}
			}
		}
		// The eleventh is still open.
		this.f.set(-1, -6, 25, stairs(Content.BRICK_STAIRS, Direction.WEST, false));
		this.f.set(1, -6, 25, stairs(Content.BRICK_STAIRS, Direction.EAST, false));
		this.chest(0, -6, 25, OUT, "cathedral_crypt");
		this.f.set(-2, -6, 26, of(Content.CANDELABRA));
		this.f.set(2, -6, 26, of(Content.CANDELABRA));
		for (int d = 13; d <= 22; d += 9) {
			this.f.set(0, -3, d, of(Content.CHISELED_BRICKS));
			this.lantern(0, -4, d, true);
		}
	}

	// ---- The nave and the apse

	private void church() {
		for (int a = -8; a <= 8; a++) {
			for (int d = 0; d <= 37; d++) {
				double within = within(a, d);
				if (within < 0) {
					continue;
				}
				boolean isRib = isOneOf(PILLARS, d);
				if (isInside(a, d)) {
					this.f.hollow(a, 1, d, a, vault(within) - 1, d);
					this.f.set(a, 0, d, this.floor(a, d));
					int top = Math.max(vault(within), vault(Math.min(8, within + 1)) - 1);
					for (int u = vault(within); u <= top; u++) {
						if (isRib) {
							this.brick(a, u, d);
						} else {
							this.f.set(a, u, d, of(Content.TILES));
						}
					}
					if (isRib && Math.abs(a) < 6) {
						this.brick(a, vault(within) - 1, d);
					}
				} else if (within >= 1 && d > 0) {
					for (int u = 0; u < WALL; u++) {
						if (u == 3 || u == 12) {
							this.f.set(a, u, d, of(Content.CHISELED_BRICKS));
						} else {
							this.brick(a, u, d);
						}
					}
				}
				if (d > 0) {
					this.roof(a, d, within);
				}
			}
		}
		for (int d = 6; d <= 32; d += 2) {
			this.f.set(0, roof(8) + 1, d, of(d % 4 == 0 ? Content.BRICK_WALL : Content.BRICK_SLAB));
		}
		for (int side = -1; side <= 1; side += 2) {
			for (int d : PILLARS) {
				this.f.fill(side * 6, 1, d, side * 6, 14, d, of(Content.PILLAR));
				this.f.set(side * 6, 1, d, of(Content.CHISELED_BRICKS));
				this.f.set(side * 6, 12, d, of(Content.CHISELED_BRICKS));
				if (d > 4) {
					this.buttress(side, d);
				}
			}
			for (int d : BAYS) {
				this.window(side * 7, d);
			}
			// Around the organ, where the wall goes askew
			for (int u = 5; u <= 11; u++) {
				BlockState glass = of(u == 11 || u == 8 ? Content.ROSE_GLASS : Content.VESPER_GLASS);
				this.f.set(side * 5, u, 34, glass);
				this.f.set(side * 4, u, 35, glass);
				this.f.set(side * 5, u, 33, glass);
				this.f.set(side * 4, u, 34, glass);
			}
		}
		for (int u = 9; u <= 14; u++) {
			for (int a = -1; a <= 1; a++) {
				if (u < 14 || a == 0) {
					this.f.set(a, u, 36, of(a == 0 ? Content.ROSE_GLASS : Content.VESPER_GLASS));
				}
			}
		}
	}

	private BlockState floor(int across, int deep) {
		return of((across + deep & 1) == 0 ? Content.TILES : this.chance(across, 2, deep) < 0.1F ? Content.CRACKED_BRICKS : Content.BRICKS);
	}

	private void roof(int a, int d, double within) {
		int top = roof(within);
		int bottom = within < 1 ? top : Math.min(top, roof(within - 1) + 1);
		for (int u = bottom; u < top; u++) {
			this.f.set(a, u, d, of(Blocks.DEEPSLATE_TILES));
		}
		boolean isHip = 37 - d < 8 - Math.abs(a);
		if (within >= 8) {
			this.f.set(a, top, d, of(Blocks.DEEPSLATE_TILES));
		} else {
			this.f.set(a, top, d, stairs(Blocks.DEEPSLATE_TILE_STAIRS, isHip ? OUT : inward(a), false));
		}
	}

	private void buttress(int side, int d) {
		for (int a = 8; a <= 10; a++) {
			int top = a == 8 ? 13 : a == 9 ? 10 : 5;
			for (int u = 0; u < top; u++) {
				this.brick(side * a, u, d);
			}
			if (a == 9) {
				this.f.set(side * a, 10, d, of(Content.CHISELED_BRICKS));
				this.f.set(side * a, 11, d, of(Content.BRICK_WALL));
				this.lantern(side * a, 12, d, false);
			} else if (a == 10) {
				this.f.set(side * a, top, d, stairs(Content.BRICK_STAIRS, inward(side), false));
			} else {
				this.brick(side * a, top, d);
			}
		}
	}

	/** A tall window in the side of the nave, with a point at the top. */
	private void window(int across, int middle) {
		for (int u = 4; u <= 11; u++) {
			for (int i = -1; i <= 1; i++) {
				if (u == 11 && i != 0) {
					this.f.set(across, u, middle + i, stairs(Content.BRICK_STAIRS, i < 0 ? OUT : IN, true));
				} else {
					boolean isRose = u == 11 || i == 0 && (u == 6 || u == 9);
					this.f.set(across, u, middle + i, of(isRose ? Content.ROSE_GLASS : Content.VESPER_GLASS));
				}
			}
		}
	}

	// ---- The front

	private void front() {
		for (int a = -6; a <= 6; a++) {
			int top = roof(within(a, 5)) + 1;
			for (int u = 0; u <= top; u++) {
				this.brick(a, u, 0);
			}
			this.f.set(a, top + 1, 0, a == 0 ? of(Content.CHISELED_BRICKS) : stairs(Content.BRICK_STAIRS, inward(a), false));
		}
		this.f.set(0, 28, 0, of(Content.CHISELED_BRICKS));
		this.f.set(0, 29, 0, of(Content.BRICK_WALL));
		this.f.set(0, 30, 0, of(Content.BRICK_WALL));

		// The rose
		for (int a = -5; a <= 5; a++) {
			for (int u = 10; u <= 20; u++) {
				double r = Math.sqrt(a * a + (u - 15) * (u - 15));
				if (r > 5.2) {
					continue;
				}
				// One ring around the other, held together by a bit of stone.
				boolean isStone = r > 4.3 || Math.abs(a) == 2 && Math.abs(u - 15) == 2;
				boolean isRose = r < 0.5 || r > 1.5 && r < 2.3 || r > 3.3;
				Block block = isStone ? r > 4.3 ? Content.CHISELED_BRICKS : Content.BRICKS : isRose ? Content.ROSE_GLASS : Content.VESPER_GLASS;
				this.f.set(a, u, 0, of(block));
			}
		}

		// The door, which nobody has ever closed
		for (int u = 1; u <= 7; u++) {
			int wide = u <= 5 ? 2 : 7 - u;
			for (int a = -wide; a <= wide; a++) {
				this.f.clear(a, u, 0);
			}
		}
		this.f.fill(-2, 0, 0, 2, 0, 0, of(Content.TILES));
		for (int side = -1; side <= 1; side += 2) {
			this.f.set(side * 2, 6, 0, stairs(Content.BRICK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, true));
			this.f.set(side, 7, 0, stairs(Content.BRICK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, true));
			this.f.fill(side * 3, 1, -1, side * 3, 5, -1, of(Content.PILLAR));
			this.f.set(side * 3, 6, -1, of(Content.CHISELED_BRICKS));
			this.f.set(side * 3, 7, -1, stairs(Content.BRICK_STAIRS, inward(side), false));
			this.f.set(side * 2, 7, -1, of(Content.BRICKS));
			this.f.set(side * 2, 8, -1, stairs(Content.BRICK_STAIRS, inward(side), false));
			this.f.set(side, 8, -1, of(Content.BRICKS));
			this.f.set(side, 9, -1, stairs(Content.BRICK_STAIRS, inward(side), false));
			this.f.set(side * 5, 1, -1, of(Content.CANDELABRA));
			for (int d = -9; d <= -3; d += 3) {
				this.f.set(side * 5, 1, d, of(Content.BRICK_WALL));
				this.f.set(side * 5, 2, d, of(Content.BRICK_WALL));
				this.lantern(side * 5, 3, d, false);
			}
			for (int d = -8; d <= -4; d++) {
				if (d != -6) {
					this.f.set(side * 5, 1, d, of(Content.BRICK_WALL));
				}
			}
		}
		this.f.set(0, 9, -1, of(Content.CHISELED_BRICKS));
		this.f.set(0, 8, -1, of(Content.CHISELED_BRICKS));
		this.f.set(0, 10, -1, of(Content.BRICK_WALL));
	}

	private void tower(int middle) {
		int out = middle < 0 ? -1 : 1;
		for (int i = -3; i <= 3; i++) {
			for (int j = -3; j <= 3; j++) {
				int a = middle + i;
				int d = 1 + j;
				boolean isWall = Math.abs(i) == 3 || Math.abs(j) == 3;
				boolean isCorner = Math.abs(i) == 3 && Math.abs(j) == 3;
				for (int u = 0; u <= EAVES; u++) {
					boolean isFloor = u == 0 || u == 13 || u == 18 || u == EAVES - 1;
					if (isWall || isFloor) {
						boolean isBand = isWall && (u == 3 || u == 13 || u == 18 || u == EAVES);
						if (isCorner && !isBand) {
							this.f.set(a, u, d, of(Content.PILLAR));
						} else if (isBand) {
							this.f.set(a, u, d, of(Content.CHISELED_BRICKS));
						} else if (isFloor && !isWall) {
							this.f.set(a, u, d, this.floor(a, d));
						} else {
							this.brick(a, u, d);
						}
					} else if (u > 0 && u < EAVES) {
						this.f.clear(a, u, d);
					}
				}
				if (isCorner) {
					this.f.set(a, EAVES + 1, d, of(Content.CHISELED_BRICKS));
					this.f.set(a, EAVES + 2, d, of(Content.BRICK_WALL));
					this.lantern(a, EAVES + 3, d, false);
				}
				// The spire
				double far = Math.max(Math.abs(i), Math.abs(j)) + 0.4 * Math.min(Math.abs(i), Math.abs(j));
				for (int u = 0; u < 15; u++) {
					if (far <= 3.3 * (1 - u / 15.0)) {
						this.f.set(a, EAVES + 1 + u, d, of(Blocks.DEEPSLATE_TILES));
					}
				}
			}
		}
		this.f.set(middle, EAVES + 16, 1, of(Content.BRICK_WALL));
		this.f.set(middle, EAVES + 17, 1, of(Content.BRICK_WALL));
		this.f.set(middle, EAVES + 18, 1, of(Content.CHISELED_BRICKS));

		// Windows to the front and to the side, and openings for the bells
		for (int u = 5; u <= 17; u++) {
			if (u == 10 || u > 10 && u < 14) {
				continue;
			}
			this.f.set(middle, u, -2, of(u == 9 || u == 17 ? Content.ROSE_GLASS : Content.VESPER_GLASS));
			this.f.set(middle + out * 3, u, 1, of(u == 9 || u == 17 ? Content.ROSE_GLASS : Content.VESPER_GLASS));
		}
		for (int u = 20; u <= 23; u++) {
			for (int i = -1; i <= 1; i++) {
				BlockState bars = u == 23 && i != 0 ? null : of(Blocks.IRON_BARS);
				if (bars != null) {
					this.f.set(middle + i, u, -2, bars);
					this.f.set(middle + i, u, 4, bars);
					this.f.set(middle - 3, u, 1 + i, bars);
					this.f.set(middle + 3, u, 1 + i, bars);
				}
			}
		}
		this.f.set(middle, 23, 1, of(Blocks.BELL).setValue(BellBlock.FACING, OUT).setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING));
		this.f.set(middle, 24, 1, of(Content.BRICKS));

		// In from the nave, and up. One of them goes down as well.
		int door = middle - out * 3;
		this.f.hollow(door, 1, 2, door, 2, 2);
		this.f.set(door, 3, 2, of(Content.CHISELED_BRICKS));
		for (int u = middle < 0 ? -6 : 1; u <= 18; u++) {
			this.f.set(middle, u, 3, of(Blocks.LADDER).setValue(LadderBlock.FACING, OUT));
		}
		this.f.set(middle + out * 2, 1, -1, of(Content.CANDELABRA));
		this.f.set(middle - out * 2, 14, -1, of(Content.CANDELABRA));
		if (middle < 0) {
			// Where the Organist writes, on days when nobody dies
			this.f.fill(middle - 2, 14, 0, middle - 2, 15, 3, of(Blocks.BOOKSHELF));
			this.f.set(middle - 2, 15, 3, of(Blocks.COBWEB));
			this.f.set(middle - 2, 16, 1, of(Blocks.POTTED_WITHER_ROSE));
			this.f.set(middle + 2, 14, 1, stairs(Blocks.DARK_OAK_STAIRS, Direction.EAST, false));
			this.chest(middle + 2, 14, 3, Direction.WEST, "cathedral_study");
		} else {
			this.f.set(middle + 2, 14, 3, of(Blocks.COBWEB));
			this.chest(middle + 2, 14, 1, Direction.WEST, "cathedral_vestry");
		}
	}

	// ---- What is in it

	private void furnish() {
		BlockState carpet = of(Game.block("red_carpet"));
		for (int d = 1; d <= 23; d++) {
			this.f.set(0, 1, d, carpet);
		}
		for (int d = 6; d <= 12; d += 2) {
			for (int a = 2; a <= 5; a++) {
				// Not every one of them is still in one piece.
				if (d != 10 || a < 5) {
					for (int side = -1; side <= 1; side += 2) {
						if (this.chance(side * a, 3, d) > 0.12F) {
							this.f.set(side * a, 1, d, stairs(Blocks.DARK_OAK_STAIRS, OUT, false));
						}
					}
				}
			}
		}

		// The altar stands one step up, the organ two more.
		for (int a = -6; a <= 6; a++) {
			this.step(a, 1, 24);
			for (int d = 25; d <= 35; d++) {
				if (isInside(a, d)) {
					this.f.set(a, 1, d, this.floor(a, d));
				}
			}
			this.step(a, 2, 29);
			for (int d = 30; d <= 35; d++) {
				if (isInside(a, d)) {
					this.f.set(a, 2, d, this.floor(a, d));
				}
			}
		}
		for (int d = 25; d <= 26; d++) {
			this.f.set(0, 2, d, carpet);
		}
		for (int a = -1; a <= 1; a++) {
			this.f.set(a, 2, ALTAR, of(Content.ALTAR));
		}
		this.f.set(-1, 3, ALTAR, of(Content.CANDELABRA));
		this.f.set(1, 3, ALTAR, of(Content.CANDELABRA));
		this.f.set(0, 3, ALTAR, of(Blocks.POTTED_WITHER_ROSE));
		for (int side = -1; side <= 1; side += 2) {
			this.f.set(side * 4, 2, 25, of(Content.CANDELABRA));
			this.f.set(side * 5, 2, 27, of(Blocks.POTTED_WITHER_ROSE));
			this.f.set(side * 3, 3, 30, of(Content.CANDELABRA));
			for (int d : new int[] {16, 22}) {
				// Pipes for whoever is quick enough to find the one that sounds
				int length = 3 + (d == 22 ? 2 : 0) + (side > 0 ? 1 : 0);
				this.pipe(side * 6, 1, d - 1, length);
				this.pipe(side * 6, 1, d + 1, length + 1);
				this.f.set(side * 5, 1, d, of(Content.CANDELABRA));
			}
			this.f.set(side * 5, 1, 4, of(Content.CANDELABRA));
			for (int d = 13; d <= 25; d += 12) {
				if (this.chance(side, 5, d) < 0.6F) {
					this.f.set(side * 6, 14, d, of(Blocks.COBWEB));
				}
			}
		}

		// The organ, and behind it everything that makes it loud
		this.f.set(0, 3, SEAT + 1, of(Content.ORGAN).setValue(OrganBlock.FACING, OUT));
		for (int a = -4; a <= 4; a++) {
			int far = Math.abs(a);
			int d = far >= 4 ? 33 : 34;
			if (isInside(a, d)) {
				if (far > 0) {
					this.pipe(a, 3, d, PIPES[far] + 2);
				} else {
					this.f.set(a, 3, d, of(Content.CHISELED_BRICKS));
					this.pipe(a, 4, d, PIPES[far]);
				}
			}
		}
		for (int a = -2; a <= 2; a++) {
			if (isInside(a, 35)) {
				this.f.fill(a, 3, 35, a, 5, 35, of(Content.CHISELED_BRICKS));
				this.pipe(a, 6, 35, 4 + (a & 1));
			}
		}

		// Lights that hang from the ribs
		for (int d = 10; d <= 28; d += 6) {
			int top = vault(8) - 2;
			for (int u = top; u >= 13; u--) {
				this.f.set(0, u, d, of(Game.chain()));
			}
			this.f.set(0, 12, d, of(Content.CHISELED_BRICKS));
			for (int side = -1; side <= 1; side += 2) {
				this.f.set(side, 12, d, of(Content.BRICK_WALL));
				this.f.set(0, 12, d + side, of(Content.BRICK_WALL));
				this.f.set(side, 13, d, of(Content.CANDELABRA));
				this.f.set(0, 13, d + side, of(Content.CANDELABRA));
			}
			this.lantern(0, 11, d, true);
		}
	}

	private void step(int across, int up, int deep) {
		if (isInside(across, deep)) {
			this.f.set(across, up, deep, stairs(Content.BRICK_STAIRS, IN, false));
			if (up > 1) {
				this.f.set(across, up - 1, deep, of(Content.BRICKS));
			}
		}
	}

	private void settle() {
		float yaw = this.f.yaw() + 180;
		if (this.f.holds(0, 2, MOURNS_AT)) {
			BlockPos pos = this.f.pos(0, 2, MOURNS_AT);
			Game.settle(this.f.brush().level(), Content.WIDOW, pos, yaw, widow -> widow.moveIn(pos, yaw));
		}
		if (this.f.holds(0, 3, SEAT)) {
			BlockPos seat = this.f.pos(0, 3, SEAT);
			Game.settle(this.f.brush().level(), Content.ORGANIST, seat, yaw, organist -> organist.moveIn(seat, yaw));
		}
	}
}
