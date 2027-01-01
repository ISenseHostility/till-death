package isensehostility.tilldeath.item;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.platform.Finery;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

/** Whoever wears wither roses has nothing more to fear from them, nor from anything else that withers. */
public class RoseCrown extends Finery {
	public RoseCrown(Item.Properties properties) {
		super(properties);
	}

	public static boolean isWornBy(Entity who) {
		return who instanceof LivingEntity living && living.getItemBySlot(EquipmentSlot.HEAD).is(Content.ROSE_CROWN);
	}

	/** What was there before it was put on. Everything after that is refused, see {@code CrownMixin}. */
	@Override
	protected void worn(ServerLevel level, LivingEntity by) {
		Game.cure(by, "wither");
	}
}
