package isensehostility.tilldeath.client;

import isensehostility.tilldeath.creature.Motion;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** One creature at one moment, on its way to being drawn. */
public class BeastState extends LivingEntityRenderState {
	public final Motion motion = new Motion();
}
