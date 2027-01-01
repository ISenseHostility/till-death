package isensehostility.tilldeath.land;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.block.DanceFloor;
import isensehostility.tilldeath.block.Facing;
import isensehostility.tilldeath.block.Neon;
import isensehostility.tilldeath.block.NeonSign;
import isensehostility.tilldeath.block.NeonTube;
import isensehostility.tilldeath.block.VelvetCurtain;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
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
 * A crypt that has fallen in, somewhere in a dark forest. There are stairs in it, and light at the bottom of them: a hall
 * with a dance floor, a bar and more speakers than it needs.
 * <p>
 * Across is measured from the middle, deep from the front of the crypt, and up from the dance floor.
 */
public final class Club {
	/** From the front to the middle of the crypt, which is where the letter leads. */
	static final int MIDDLE = 5;
	/** How far below the crypt the dance floor is. */
	private static final int DOWN = 17;
	private static final int CRYPT = 10;
	/** Where the stairs begin. */
	private static final int STAIRS = 5;
	/** And where they end. */
	private static final int LOBBY = STAIRS + DOWN;
	private static final int HALL = LOBBY + 6;
	private static final int STAGE = HALL + 24;
	private static final int BACK = STAGE + 7;
	private static final int WIDE = 14;
	private static final int HIGH = 9;
	/** The middle of the dance floor, and how far it goes from there. */
	private static final int FLOOR = HALL + 13;
	private static final int TILES = 7;
	private static final Direction OUT = Direction.NORTH;
	private static final Direction IN = Direction.SOUTH;

	private final Plot plot;
	private final Frame f;

	Club(Plot plot, Brush brush) {
		this.plot = plot;
		this.f = new Frame(brush, plot.at().getX(), plot.at().getY(), plot.at().getZ(), plot.turn()).at(0, 0, -MIDDLE, 0);
	}

	static BoundingBox box(Plot plot) {
		Frame frame = new Frame(null, plot.at().getX(), plot.at().getY(), plot.at().getZ(), plot.turn()).at(0, 0, -MIDDLE, 0);
		BlockPos one = frame.pos(-WIDE - 1, -3, -6);
		BlockPos other = frame.pos(WIDE + 1, DOWN + 9, BACK + 1);
		return new BoundingBox(
			Math.min(one.getX(), other.getX()), one.getY(), Math.min(one.getZ(), other.getZ()), Math.max(one.getX(), other.getX()), other.getY(), Math.max(one.getZ(), other.getZ())
		);
	}

	/** Looks for somewhere dry where a crypt can stand, with enough ground behind it to hide a hall in. */
	static @Nullable Plot scout(Ground ground, Ground water, int x, int z, RandomSource random) {
		int first = random.nextInt(4);
		long seed = random.nextLong();
		int top = ground.height(x, z);
		if (top < 62 || top > 130) {
			return null;
		}
		for (int i = 0; i < 4; i++) {
			int turn = first + i & 3;
			Frame frame = new Frame(null, x, 0, z, turn).at(0, 0, -MIDDLE, 0);
			if (isLevel(ground, water, frame, top) && isDeep(ground, frame, top)) {
				return new Plot(new BlockPos(x, top - DOWN, z), turn, seed);
			}
		}
		return null;
	}

	private static boolean isLevel(Ground ground, Ground water, Frame frame, int top) {
		for (int deep = -4; deep <= CRYPT; deep += 7) {
			for (int across = -4; across <= 4; across += 4) {
				int x = frame.x(across, deep);
				int z = frame.z(across, deep);
				int height = ground.height(x, z);
				if (Math.abs(height - top) > 2 || water.height(x, z) != height) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean isDeep(Ground ground, Frame frame, int top) {
		for (int deep = CRYPT + 4; deep <= BACK + 2; deep += 8) {
			for (int across = deep < HALL ? 0 : -WIDE; across <= WIDE; across += WIDE) {
				if (ground.height(frame.x(across, deep), frame.z(across, deep)) < top - (deep < HALL ? 3 : 4)) {
					return false;
				}
			}
		}
		return true;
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

	/** She turns them on herself. */
	private static BlockState tube(Direction.Axis along) {
		return of(Content.NEON_TUBE).setValue(NeonTube.AXIS, along).setValue(Neon.LIT, false);
	}

	private static BlockState sign(NeonSign.Motif motif, Direction facing) {
		return of(Content.NEON_SIGN).setValue(Facing.FACING, facing).setValue(NeonSign.MOTIF, motif).setValue(Neon.LIT, false);
	}

	private void lantern(int across, int up, int deep, boolean hangs) {
		this.f.set(across, up, deep, of(Blocks.SOUL_LANTERN).setValue(LanternBlock.HANGING, hangs));
	}

	private void candles(int across, int up, int deep, String color, int count) {
		this.f.set(across, up, deep, of(Game.block(color + "_candle")).setValue(CandleBlock.CANDLES, count).setValue(CandleBlock.LIT, true));
	}

	private void chest(int across, int up, int deep, Direction facing, String table) {
		if (this.f.holds(across, up, deep)) {
			this.f.set(across, up, deep, of(Blocks.CHEST).setValue(ChestBlock.FACING, facing));
			Game.stock(this.f.brush().level(), this.f.pos(across, up, deep), "chests/" + table, this.plot.seed() ^ across * 31L ^ deep);
		}
	}

	/** From one curtain rail to the next. */
	private void curtain(int a0, int a1, int d, int top, boolean isOpen) {
		for (int a = a0; a <= a1; a++) {
			for (int u = 1; u <= top; u++) {
				this.f.set(a, u, d, of(Content.VELVET_CURTAIN).setValue(Facing.FACING, OUT).setValue(VelvetCurtain.OPEN, isOpen).setValue(VelvetCurtain.TOP, u == top));
			}
		}
	}

	void build() {
		this.crypt();
		this.graves();
		this.stairs();
		this.lobby();
		this.hall();
		this.floor();
		this.stage();
		this.bar();
		this.booths();
		this.office();
		this.settle();
	}

	// ---- What can be seen of it

	/** Old, and nobody has looked after it. At least that is what it is supposed to look like. */
	private BlockState old(int a, int u, int d) {
		float chance = this.chance(a, u, d);
		return of(chance < 0.34F ? Blocks.MOSSY_STONE_BRICKS : chance < 0.56F ? Blocks.STONE_BRICKS : chance < 0.72F ? Blocks.CRACKED_STONE_BRICKS : chance < 0.9F ? Blocks.MOSSY_COBBLESTONE : Content.CRACKED_BRICKS);
	}

	/** Down to where the land begins. */
	private void ground(int a, int d) {
		if (!this.f.brush().holds(this.f.x(a, d), this.f.z(a, d))) {
			// Not even a look: the land there may not be finished.
			return;
		}
		for (int u = DOWN - 1; u > DOWN - 9; u--) {
			BlockState there = this.f.get(a, u, d);
			if (!there.isAir() && there.getFluidState().isEmpty() && !there.canBeReplaced()) {
				return;
			}
			this.f.set(a, u, d, this.old(a, u, d));
		}
	}

	private void crypt() {
		for (int a = -5; a <= 5; a++) {
			for (int d = -4; d <= CRYPT + 1; d++) {
				boolean isOutside = Math.abs(a) == 5 || d < 0 || d > CRYPT;
				if (isOutside && (d > CRYPT || Math.abs(a) > 2 && this.chance(a, 3, d) < 0.45F)) {
					// What is left of a path
					continue;
				}
				this.f.set(a, DOWN, d, isOutside ? of(this.chance(a, 1, d) < 0.5F ? Blocks.GRAVEL : Blocks.MOSSY_COBBLESTONE) : this.old(a, DOWN, d));
				this.ground(a, d);
				for (int u = DOWN + 1; u <= DOWN + 6; u++) {
					this.f.clear(a, u, d);
				}
			}
		}
		for (int a = -4; a <= 4; a++) {
			for (int d = 0; d <= CRYPT; d++) {
				boolean isSide = Math.abs(a) == 4;
				boolean isEnd = d == 0 || d == CRYPT;
				if (!isSide && !isEnd) {
					continue;
				}
				// The further to the front, the less is left.
				int high = isSide && isEnd ? 5 : 3 + (int) (this.chance(a, 2, d) * 1.6F + d * 0.18F);
				for (int u = 1; u <= high; u++) {
					this.f.set(a, DOWN + u, d, this.old(a, DOWN + u, d));
				}
				if (isSide && (d == 3 || d == 7)) {
					this.f.set(a, DOWN + 2, d, of(Blocks.IRON_BARS));
				} else if (high < 5 && this.chance(a, 4, d) < 0.35F) {
					this.f.set(a, DOWN + high + 1, d, of(this.chance(a, 5, d) < 0.5F ? Blocks.MOSSY_STONE_BRICK_SLAB : Blocks.STONE_BRICK_SLAB));
				}
			}
		}
		// The door has been gone for a while.
		for (int a = -1; a <= 1; a++) {
			for (int u = 1; u <= 3; u++) {
				this.f.clear(a, DOWN + u, 0);
			}
			this.f.set(a, DOWN + 4, 0, a == 0 ? of(Content.CHISELED_BRICKS) : stairs(Blocks.MOSSY_STONE_BRICK_STAIRS, a < 0 ? Direction.WEST : Direction.EAST, true));
		}
		for (int side = -1; side <= 1; side += 2) {
			this.f.set(side * 2, DOWN + 4, 0, this.old(side * 2, DOWN + 4, 0));
			this.f.set(side, DOWN + 5, 0, of(Blocks.MOSSY_STONE_BRICK_SLAB));
			this.f.set(side * 4, DOWN + 6, 0, of(Blocks.MOSSY_COBBLESTONE_WALL));
			this.f.set(side * 4, DOWN + 6, CRYPT, of(Blocks.MOSSY_COBBLESTONE_WALL));
		}
		this.f.set(0, DOWN + 5, 0, of(Blocks.STONE_BRICKS));
		this.f.set(0, DOWN + 6, 0, of(Blocks.MOSSY_COBBLESTONE_WALL));
		// The back half still has a roof. It keeps the neon dry.
		for (int a = -4; a <= 4; a++) {
			for (int d = 6; d <= CRYPT; d++) {
				if (d > 6 || this.chance(a, 6, d) < 0.5F) {
					int up = DOWN + 7 - Math.abs(a) / 2;
					this.f.set(a, up, d, a == 0 ? of(Blocks.STONE_BRICKS) : Math.abs(a) % 2 == 1 ? stairs(this.chance(a, 7, d) < 0.5F ? Blocks.MOSSY_STONE_BRICK_STAIRS : Blocks.STONE_BRICK_STAIRS, a < 0 ? Direction.EAST : Direction.WEST, false) : this.old(a, up, d));
				}
			}
			for (int u = DOWN + 4; u < DOWN + 7 - Math.abs(a) / 2; u++) {
				this.f.set(a, u, CRYPT, this.old(a, u, CRYPT));
			}
		}
		// Two who have paid for some peace and quiet
		for (int side = -1; side <= 1; side += 2) {
			for (int d = 2; d <= 4; d++) {
				this.f.set(side * 3, DOWN + 1, d, of(d == 3 ? Content.CHISELED_BRICKS : Content.BRICKS));
				this.f.set(side * 3, DOWN + 2, d, of(Content.BRICK_SLAB));
			}
			this.candles(side * 3, DOWN + 3, 3, "purple", side < 0 ? 3 : 2);
			this.f.set(side * 3, DOWN + 4, CRYPT - 1, of(Blocks.COBWEB));
		}
		this.chest(3, DOWN + 1, CRYPT - 1, Direction.WEST, "club_crypt");
		// By day nobody gives this a second look.
		this.f.set(0, DOWN + 3, CRYPT - 1, sign(NeonSign.Motif.BOOT, OUT));
		for (int side = -1; side <= 1; side += 2) {
			this.f.set(side, DOWN + 3, CRYPT - 1, sign(NeonSign.Motif.MOON, OUT));
			for (int u = 1; u <= 3; u++) {
				this.f.set(side * 2, DOWN + u, STAIRS, tube(Direction.Axis.Y));
				this.f.set(side * 2, DOWN + u, CRYPT - 1, tube(Direction.Axis.Y));
			}
		}
	}

	private void graves() {
		for (int side = -1; side <= 1; side += 2) {
			for (int d = -4; d <= 8; d += 4) {
				int a = side * 8;
				if (!this.f.brush().holds(this.f.x(a, d), this.f.z(a, d)) || this.chance(a, 8, d) < 0.25F) {
					continue;
				}
				int up = this.f.brush().ground(this.f.x(a, d), this.f.z(a, d)) - this.f.y(0);
				if (Math.abs(up - DOWN) > 3 || !this.f.get(a, up, d).getFluidState().isEmpty()) {
					continue;
				}
				this.f.set(a, up + 1, d, of(this.chance(a, 9, d) < 0.5F ? Blocks.MOSSY_STONE_BRICK_WALL : Blocks.STONE_BRICK_WALL));
				if (this.chance(a, 10, d) < 0.6F) {
					this.f.set(a, up + 2, d, of(Blocks.MOSSY_STONE_BRICK_SLAB));
				}
			}
		}
	}

	// ---- The way down

	private void stairs() {
		for (int d = STAIRS; d < LOBBY; d++) {
			int floor = DOWN - (d - STAIRS) - 1;
			for (int a = -3; a <= 3; a++) {
				boolean isWall = Math.abs(a) >= 2;
				for (int u = floor - 1; u <= floor + 6; u++) {
					if (u > DOWN || u == DOWN && isWall && Math.abs(a) == 3) {
						continue;
					}
					if (isWall) {
						if (Math.abs(a) == 2 || d > CRYPT) {
							this.f.set(a, u, d, this.lining(a, u, d));
						}
					} else if (u < floor || u == floor + 6) {
						this.f.set(a, u, d, this.lining(a, u, d));
					} else if (u == floor) {
						this.f.set(a, u, d, stairs(Content.BRICK_STAIRS, OUT, false));
					} else {
						this.f.clear(a, u, d);
					}
				}
			}
			if (d > STAIRS + 1 && floor + 4 < DOWN) {
				// Set into the walls, all the way down
				for (int side = -1; side <= 1; side += 2) {
					if (d % 3 == 0) {
						this.f.set(side * 2, floor + 3, d, tube(Direction.Axis.Y));
						this.f.set(side * 2, floor + 2, d, tube(Direction.Axis.Y));
						this.f.set(side * 3, floor + 2, d, of(Content.BRICKS));
						this.f.set(side * 3, floor + 3, d, of(Content.BRICKS));
					}
				}
			}
			if (d == STAIRS + 8) {
				this.lantern(0, floor + 5, d, true);
			}
		}
	}

	private BlockState lining(int a, int u, int d) {
		// Old above, and the further down the newer
		float chance = this.chance(a, u, d);
		if (u > DOWN - 5 && chance < 0.6F) {
			return this.old(a, u, d);
		}
		return of(chance < 0.12F ? Content.CRACKED_BRICKS : Content.BRICKS);
	}

	/** Where the coats stay. */
	private void lobby() {
		for (int a = -6; a <= 6; a++) {
			for (int d = LOBBY; d <= HALL; d++) {
				for (int u = -1; u <= 6; u++) {
					boolean isWall = Math.abs(a) == 6 || u == 6 || u <= 0 || d == LOBBY && (Math.abs(a) > 1 || u > 5);
					if (isWall) {
						this.f.set(a, u, d, u == 0 ? of(Content.TILES) : this.lining(a, u, d));
					} else {
						this.f.clear(a, u, d);
					}
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			this.f.set(side * 5, 5, LOBBY + 3, of(Content.BRICKS));
			this.lantern(side * 5, 4, LOBBY + 3, true);
			this.f.set(side * 2, 4, LOBBY + 1, tube(Direction.Axis.X));
			this.f.set(side * 3, 4, LOBBY + 1, tube(Direction.Axis.X));
			this.f.set(side * 4, 4, LOBBY + 1, tube(Direction.Axis.X));
		}
		// The counter, and one of everything that nobody has come back for
		for (int d = LOBBY + 2; d <= LOBBY + 4; d++) {
			this.f.set(-4, 1, d, of(Blocks.DARK_OAK_PLANKS));
			this.f.set(5, 1, d, stairs(Blocks.DARK_OAK_STAIRS, Direction.EAST, false));
		}
		this.candles(-4, 2, LOBBY + 2, "black", 3);
		this.f.set(-5, 1, LOBBY + 2, of(Blocks.BARREL).setValue(BarrelBlock.FACING, Direction.UP));
		this.f.set(-5, 1, LOBBY + 4, of(Game.block("black_wool")));
		this.f.set(-5, 2, LOBBY + 4, of(Game.block("purple_carpet")));
	}

	// ---- The hall

	private void hall() {
		for (int a = -WIDE; a <= WIDE; a++) {
			for (int d = HALL; d <= BACK; d++) {
				boolean isSide = Math.abs(a) == WIDE || d == HALL || d == BACK;
				for (int u = -1; u <= HIGH + 2; u++) {
					if (u == -1 || u == HIGH + 2) {
						this.f.set(a, u, d, of(Content.BRICKS));
					} else if (u == 0) {
						this.f.set(a, u, d, of((a + d & 1) == 0 && !isSide ? Content.TILES : Content.BRICKS));
					} else if (isSide) {
						this.f.set(a, u, d, this.wall(a, u, d));
					} else if (u == HIGH + 1) {
						// Beams, and the dark between them
						this.f.set(a, u, d, of(a % 7 == 0 || (d - FLOOR) % 7 == 0 ? Content.WROUGHT_IRON : Game.block("black_concrete")));
					} else {
						this.f.clear(a, u, d);
					}
				}
			}
		}
		// In from the lobby
		for (int a = -2; a <= 2; a++) {
			for (int u = 1; u <= 4; u++) {
				this.f.clear(a, u, HALL);
			}
		}
		this.curtain(-2, 2, HALL, 4, false);
		for (int side = -1; side <= 1; side += 2) {
			for (int u = 1; u <= 5; u++) {
				this.f.set(side * 3, u, HALL, of(Content.PILLAR));
			}
			this.f.set(side * 5, 3, HALL + 1, sign(NeonSign.Motif.BAT, IN));
			this.f.set(side * 7, 3, HALL + 1, sign(NeonSign.Motif.HEART, IN));
			// A line of light all the way round
			for (int d = HALL + 2; d < STAGE; d++) {
				this.f.set(side * (WIDE - 1), 7, d, tube(Direction.Axis.Z));
			}
		}
		for (int a = -WIDE + 1; a < WIDE; a++) {
			this.f.set(a, 7, HALL + 1, tube(Direction.Axis.X));
		}
		for (int side = -1; side <= 1; side += 2) {
			for (int end = -1; end <= 1; end += 2) {
				int a = side * (TILES + 2);
				int d = FLOOR + end * (TILES + 2);
				for (int u = 1; u <= HIGH; u++) {
					this.f.set(a, u, d, u == 1 || u == HIGH ? of(Content.CHISELED_BRICKS) : of(Content.PILLAR));
				}
				// Towards the dance floor
				for (int u = 2; u <= 6; u++) {
					this.f.set(a - side, u, d, tube(Direction.Axis.Y));
				}
				this.f.set(a, HIGH - 1, d - end, of(Content.WROUGHT_IRON));
				this.lantern(a, HIGH - 2, d - end, true);
			}
		}
	}

	private BlockState wall(int a, int u, int d) {
		if (u == 1 || u == HIGH) {
			return of(Content.WROUGHT_IRON);
		}
		int along = Math.abs(a) == WIDE ? d - FLOOR : a;
		return Math.floorMod(along, 6) == 0 ? of(Content.PILLAR) : this.lining(a, u - DOWN, d);
	}

	private void floor() {
		for (int a = -TILES; a <= TILES; a++) {
			for (int d = FLOOR - TILES; d <= FLOOR + TILES; d++) {
				this.f.set(a, 0, d, of(Content.DANCE_FLOOR).setValue(DanceFloor.HUE, DanceFloor.hue(this.f.x(a, d), this.f.z(a, d))));
			}
		}
		for (int i = -TILES - 1; i <= TILES + 1; i++) {
			for (int side = -1; side <= 1; side += 2) {
				this.f.set(i, 0, FLOOR + side * (TILES + 1), of(Content.WROUGHT_IRON));
				this.f.set(side * (TILES + 1), 0, FLOOR + i, of(Content.WROUGHT_IRON));
			}
		}
		// Nobody knows how she got that up there.
		this.f.set(0, HIGH, FLOOR, of(Game.chain()));
		for (int a = -1; a <= 1; a++) {
			for (int d = -1; d <= 1; d++) {
				this.f.set(a, HIGH - 1, FLOOR + d, a * a + d * d == 2 ? stairs(Content.WROUGHT_IRON_STAIRS, a < 0 ? Direction.EAST : Direction.WEST, true) : of(Content.VESPER_GLASS));
			}
		}
		this.f.set(0, HIGH - 2, FLOOR, of(Content.VESPER_GLASS));
		for (Direction side : Direction.Plane.HORIZONTAL) {
			for (int i = 2; i <= 5; i++) {
				this.f.set(side.getStepX() * i, HIGH, FLOOR + side.getStepZ() * i, tube(side.getAxis()));
			}
		}
	}

	private void stage() {
		for (int a = -WIDE + 1; a < WIDE; a++) {
			for (int d = STAGE; d < BACK; d++) {
				this.f.set(a, 1, d, of(d == STAGE ? Content.WROUGHT_IRON : Blocks.DARK_OAK_PLANKS));
			}
			if (Math.abs(a) < 9) {
				for (int u = 2; u <= HIGH; u++) {
					this.f.set(a, u, BACK - 1, of(Content.VELVET_CURTAIN).setValue(Facing.FACING, OUT).setValue(VelvetCurtain.OPEN, false).setValue(VelvetCurtain.TOP, u == HIGH));
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			this.f.set(side, 1, STAGE - 1, stairs(Content.WROUGHT_IRON_STAIRS, IN, false));
			for (int i = 0; i < 2; i++) {
				for (int u = 2; u <= 4 + i; u++) {
					this.f.set(side * (6 + i), u, STAGE + 2, of(Content.SPEAKER).setValue(Facing.FACING, OUT));
				}
			}
			this.f.set(side * 5, 2, STAGE + 2, of(Content.SPEAKER).setValue(Facing.FACING, OUT));
			this.f.set(side * 2, 2, STAGE + 2, of(Content.BRICKS));
			this.f.set(side * 2, 3, STAGE + 2, of(side < 0 ? Content.POTS.get(1) : Blocks.POTTED_WITHER_ROSE));
			this.f.set(side * 3, 7, BACK - 2, sign(NeonSign.Motif.HEART, OUT));
			for (int u = 2; u <= 6; u++) {
				this.f.set(side * 8, u, BACK - 2, tube(Direction.Axis.Y));
			}
			for (int i = 2; i <= 4; i++) {
				this.f.set(side * i, 5, BACK - 2, tube(Direction.Axis.X));
			}
		}
		this.f.set(0, 1, STAGE - 1, stairs(Content.WROUGHT_IRON_STAIRS, IN, false));
		this.f.set(-1, 2, STAGE + 2, of(Content.TURNTABLE).setValue(Facing.FACING, OUT));
		this.f.set(0, 2, STAGE + 2, of(Content.TURNTABLE).setValue(Facing.FACING, OUT));
		this.f.set(1, 2, STAGE + 2, of(Content.TURNTABLE).setValue(Facing.FACING, OUT));
		this.f.set(0, 7, BACK - 2, sign(NeonSign.Motif.BOOT, OUT));
	}

	/** Nobody has ever ordered anything but the purple one. */
	private void bar() {
		int from = FLOOR - 6;
		int to = FLOOR + 5;
		for (int d = from; d <= to; d++) {
			this.f.set(-WIDE + 4, 1, d, of(d % 3 == 0 ? Content.CHISELED_BRICKS : Blocks.DARK_OAK_PLANKS));
			this.f.set(-WIDE + 4, 2, d, of(Content.BRICK_SLAB));
			this.f.set(-WIDE + 1, 1, d, of(Blocks.BARREL).setValue(BarrelBlock.FACING, Direction.EAST));
			this.f.set(-WIDE + 1, 3, d, shelf(Content.WROUGHT_IRON_SLAB));
			float chance = this.chance(-WIDE, 4, d);
			if (chance < 0.35F) {
				this.candles(-WIDE + 1, 4, d, chance < 0.17F ? "purple" : "magenta", 1 + (int) (chance * 1000) % 4);
			} else if (chance < 0.5F) {
				this.f.set(-WIDE + 1, 4, d, of(Content.POTS.get((int) (chance * 1000) % 4)));
			} else if (chance < 0.6F) {
				this.f.set(-WIDE + 1, 4, d, of(Blocks.POTTED_WITHER_ROSE));
			}
			this.f.set(-WIDE + 1, 5, d, tube(Direction.Axis.Z));
			if (d % 2 == 0) {
				this.f.set(-WIDE + 5, 1, d, of(Blocks.POLISHED_BLACKSTONE_BRICK_WALL));
				this.f.set(-WIDE + 5, 2, d, of(Game.block("purple_carpet")));
			}
		}
		this.f.set(-WIDE + 4, 2, from + 2, of(Blocks.BREWING_STAND));
		this.f.set(-WIDE + 1, 2, from + 1, of(Blocks.CAULDRON));
		this.chest(-WIDE + 1, 2, to - 2, Direction.EAST, "club_bar");
	}

	/** For those who would rather watch. */
	private void booths() {
		for (int i = 0; i < 3; i++) {
			int d = FLOOR - 5 + i * 5;
			for (int end = -1; end <= 1; end++) {
				this.f.set(WIDE - 1, 1, d + end, stairs(Blocks.DARK_OAK_STAIRS, Direction.EAST, false));
			}
			this.f.set(WIDE - 2, 1, d + 1, stairs(Blocks.DARK_OAK_STAIRS, IN, false));
			this.f.set(WIDE - 2, 1, d - 1, stairs(Blocks.DARK_OAK_STAIRS, OUT, false));
			this.f.set(WIDE - 2, 1, d, of(Blocks.POLISHED_BLACKSTONE_BRICK_WALL));
			this.f.set(WIDE - 2, 2, d, of(Blocks.POLISHED_BLACKSTONE_PRESSURE_PLATE));
			for (int u = 1; u <= 3; u++) {
				this.f.set(WIDE - 1, u, d + 2, of(Content.PILLAR));
				this.f.set(WIDE - 2, u, d + 2, u == 3 ? of(Content.BRICKS) : of(Content.BRICK_WALL));
			}
			this.f.set(WIDE - 1, 4, d + 2, of(Content.CHISELED_BRICKS));
			this.f.set(WIDE - 1, 4, d, sign(i == 1 ? NeonSign.Motif.HEART : NeonSign.Motif.MOON, Direction.WEST));
		}
	}

	/** Behind the stage, where the money is counted */
	private void office() {
		for (int d = STAGE; d < BACK; d++) {
			for (int u = 2; u <= 5; u++) {
				this.f.set(9, u, d, this.lining(9, u - DOWN, d));
			}
		}
		for (int a = 9; a < WIDE; a++) {
			for (int u = 2; u <= 5; u++) {
				this.f.set(a, u, STAGE, this.lining(a, u - DOWN, STAGE));
			}
			for (int d = STAGE; d < BACK; d++) {
				this.f.set(a, 6, d, of(Content.BRICKS));
			}
		}
		for (int u = 2; u <= 3; u++) {
			this.f.set(9, u, BACK - 3, of(Content.VELVET_CURTAIN).setValue(Facing.FACING, Direction.WEST).setValue(VelvetCurtain.TOP, u == 3));
		}
		this.chest(WIDE - 1, 2, BACK - 1, Direction.WEST, "club_office");
		this.f.set(WIDE - 1, 2, STAGE + 1, of(Blocks.BARREL).setValue(BarrelBlock.FACING, Direction.WEST));
		this.f.set(WIDE - 1, 3, STAGE + 1, of(Blocks.BARREL).setValue(BarrelBlock.FACING, Direction.WEST));
		this.f.set(WIDE - 1, 2, STAGE + 3, shelf(Blocks.DARK_OAK_SLAB));
		this.f.set(WIDE - 1, 2, STAGE + 4, shelf(Blocks.DARK_OAK_SLAB));
		this.candles(WIDE - 1, 3, STAGE + 3, "black", 2);
		this.f.set(WIDE - 2, 2, STAGE + 3, stairs(Blocks.DARK_OAK_STAIRS, Direction.WEST, false));
		this.lantern(WIDE - 3, 5, STAGE + 3, true);
	}

	private void settle() {
		if (this.f.holds(0, 2, STAGE + 3)) {
			BlockPos pos = this.f.pos(0, 2, STAGE + 3);
			float yaw = this.f.yaw();
			Game.settle(this.f.brush().level(), Content.NIGHTSHADE, pos, yaw, nightshade -> nightshade.moveIn(pos, yaw, STAGE + 3 - CRYPT + 2));
		}
	}
}
