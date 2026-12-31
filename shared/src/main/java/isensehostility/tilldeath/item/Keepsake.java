package isensehostility.tilldeath.item;

import isensehostility.tilldeath.platform.Gadget;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Something that is worth more than it does. */
public class Keepsake extends Gadget {
	public Keepsake(Item.Properties properties) {
		super(properties);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}
}
