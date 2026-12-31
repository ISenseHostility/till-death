package isensehostility.tilldeath.land;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A corner to build from. Across runs from left to right, deep runs away from whoever stands before it, and up is
 * measured from its floor. Things that face north face whoever stands there.
 */
public final class Frame {
	private final Brush brush;
	private final int x;
	private final int y;
	private final int z;
	private final int turn;

	public Frame(Brush brush, int x, int y, int z, int turn) {
		this.brush = brush;
		this.x = x;
		this.y = y;
		this.z = z;
		this.turn = turn & 3;
	}

	public Frame at(int across, int up, int deep, int turn) {
		return new Frame(this.brush, this.x(across, deep), this.y + up, this.z(across, deep), this.turn + turn);
	}

	public Brush brush() {
		return this.brush;
	}

	public int x(int across, int deep) {
		return switch (this.turn) {
			case 0 -> this.x + across;
			case 1 -> this.x - deep;
			case 2 -> this.x - across;
			default -> this.x + deep;
		};
	}

	public int z(int across, int deep) {
		return switch (this.turn) {
			case 0 -> this.z + deep;
			case 1 -> this.z + across;
			case 2 -> this.z - deep;
			default -> this.z - across;
		};
	}

	public int y(int up) {
		return this.y + up;
	}

	/** Which way something looks, in degrees, if it looks at whoever stands before this. */
	public float yaw() {
		return 180 + this.turn * 90;
	}

	public BlockPos pos(int across, int up, int deep) {
		return new BlockPos(this.x(across, deep), this.y + up, this.z(across, deep));
	}

	public boolean holds(int across, int up, int deep) {
		return this.brush.holds(this.x(across, deep), this.y + up, this.z(across, deep));
	}

	public void set(int across, int up, int deep, BlockState state) {
		int x = this.x(across, deep);
		int z = this.z(across, deep);
		if (this.brush.holds(x, this.y + up, z)) {
			this.brush.set(x, this.y + up, z, state.rotate(Rotation.values()[this.turn]));
		}
	}

	public void clear(int across, int up, int deep) {
		this.brush.clear(this.x(across, deep), this.y + up, this.z(across, deep));
	}

	public BlockState get(int across, int up, int deep) {
		return this.brush.get(this.x(across, deep), this.y + up, this.z(across, deep));
	}

	public void fill(int a0, int u0, int d0, int a1, int u1, int d1, BlockState state) {
		for (int up = u0; up <= u1; up++) {
			for (int a = a0; a <= a1; a++) {
				for (int d = d0; d <= d1; d++) {
					this.set(a, up, d, state);
				}
			}
		}
	}

	public void hollow(int a0, int u0, int d0, int a1, int u1, int d1) {
		for (int up = u0; up <= u1; up++) {
			for (int a = a0; a <= a1; a++) {
				for (int d = d0; d <= d1; d++) {
					this.clear(a, up, d);
				}
			}
		}
	}
}
