package isensehostility.tilldeath.client;

import isensehostility.tilldeath.creature.Motion;
import java.util.function.Consumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;

/** The model of any of our creatures. */
public class BeastModel extends EntityModel<BeastState> {
	private final Consumer<Motion> pose;

	BeastModel(ModelPart root, Look<?> look) {
		super(root);
		this.pose = look.pose().apply(root);
	}

	@Override
	public void setupAnim(BeastState state) {
		super.setupAnim(state);
		this.pose.accept(state.motion);
	}
}
