package isensehostility.tilldeath;

import isensehostility.tilldeath.creature.Nightshade;
import isensehostility.tilldeath.creature.Organist;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public final class TillDeath {
	public static final String ID = "tilldeath";

	private TillDeath() {
	}

	/** After each tick of each world. */
	public static void ticked(ServerLevel level) {
		// Once for all worlds together: whoever follows someone may have to go from one to another.
		if (level.dimension() == Level.OVERWORLD) {
			Organist.keepUp(level.getServer());
			Nightshade.keepUp(level.getServer());
			Nightshade.goOut(level.getServer());
		}
	}
}
