package isensehostility.tilldeath.client;

import isensehostility.tilldeath.creature.Motion;
import isensehostility.tilldeath.platform.Beast;
import java.util.function.Consumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;

/** The model of any of our creatures. */
public class BeastModel<T extends Beast & Motion.Maker> extends HierarchicalModel<T> {
	private final ModelPart root;
	final Motion motion = new Motion();
	private final Consumer<Motion> pose;

	BeastModel(ModelPart root, Look<?> look) {
		this.root = root;
		this.pose = look.pose().apply(root);
	}

	@Override
	public ModelPart root() {
		return this.root;
	}

	@Override
	public void setupAnim(T beast, float walk, float stride, float age, float headYaw, float headPitch) {
		this.motion.age = age;
		this.motion.walk = walk;
		this.motion.stride = stride;
		this.motion.headYaw = headYaw;
		this.motion.headPitch = headPitch;
		beast.move(this.motion, age - beast.tickCount);
		this.pose.accept(this.motion);
	}
}
