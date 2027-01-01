package isensehostility.tilldeath.item;

import isensehostility.tilldeath.platform.Finery;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

/** Whoever wears wither roses has nothing more to fear from them, nor from anything else that withers. */
public class RoseCrown extends Finery {
	public RoseCrown(Item.Properties properties) {
		super(properties);
	}

	@Override
	protected void worn(ServerLevel level, LivingEntity by) {
		Game.cure(by, "wither");
	}
}
