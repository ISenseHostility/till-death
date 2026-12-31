package isensehostility.tilldeath.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** What the two of them are made of. tools/make_creatures.py reads the boxes from this file, so that the paint always fits. */
final class Shapes {
	static final int BATS = 8;

	private Shapes() {
	}

	/** A box: where its paint starts on the texture, one of its corners, and its size. */
	private record Box(int u, int v, float x, float y, float z, float wide, float high, float deep, boolean mirrored) {
	}

	private static Box box(int u, int v, double x, double y, double z, double wide, double high, double deep) {
		return new Box(u, v, (float) x, (float) y, (float) z, (float) wide, (float) high, (float) deep, false);
	}

	private static Box mirror(int u, int v, double x, double y, double z, double wide, double high, double deep) {
		return new Box(u, v, (float) x, (float) y, (float) z, (float) wide, (float) high, (float) deep, true);
	}

	private static PartDefinition part(PartDefinition on, String name, double x, double y, double z, Box... boxes) {
		CubeListBuilder cubes = CubeListBuilder.create();
		for (Box box : boxes) {
			cubes.texOffs(box.u, box.v).mirror(box.mirrored).addBox(box.x, box.y, box.z, box.wide, box.high, box.deep);
		}
		return on.addOrReplaceChild(name, cubes, PartPose.offset((float) x, (float) y, (float) z));
	}

	static LayerDefinition widow() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = part(root, "body", 0, 7, 0, box(4, 19, -4, -9, -2, 8, 5, 4), box(60, 60, -3, -4, -1.5, 6, 5, 3), box(14, 28, -1, -10.5, -1, 2, 2, 2));
		part(body, "bust", 0, -8.3, -1.7, box(34, 68, -3.5, 0, -0.5, 7, 4, 3));

		PartDefinition head = part(body, "head", 0, -10, 0, box(94, 0, -4, -8, -4, 8, 8, 8), box(28, 0, -4.5, -8.5, -4.5, 9, 9, 9));
		part(head, "crown", 0, -7, 0, box(0, 34, -5, -5, -5, 10, 5, 10), box(4, 28, 4.2, -2.6, -4.4, 2, 3, 3));
		part(head, "back_hair", 0, -3, 4, box(4, 0, -5, 0, -0.6, 10, 17, 2));
		part(head, "right_lock", -4, -6, -4.3, box(122, 16, -1, 0, -0.5, 2, 11, 1));
		part(head, "left_lock", 4, -6, -4.3, mirror(122, 16, -1, 0, -0.5, 2, 11, 1));
		PartDefinition veil = part(head, "veil", 0, -8.9, 0.8, box(28, 18, -5.5, 0, -1, 11, 9, 7));
		part(veil, "drape", 0, 8.4, 5.95, box(64, 0, -5.52, 0, -4, 11, 13, 4));

		PartDefinition rightArm = part(body, "right_arm", -4.9, -7.4, 0, box(114, 33, -1.5, -1.4, -1.5, 3, 6, 3), box(112, 59, -2.3, -2.1, -2.1, 4, 4, 4));
		PartDefinition rightHand = part(rightArm, "right_forearm", 0, 4.6, 1.5, box(40, 34, -1.52, 0, -3, 3, 6, 3), box(112, 67, -2, 1.5, -3.5, 4, 3, 4));
		part(rightHand, "scythe", 0, 5.2, -1.5, box(0, 0, -0.5, -20, -0.5, 1, 32, 1), box(0, 59, -16, -21, 0, 17, 10, 0));
		PartDefinition leftArm = part(body, "left_arm", 4.9, -7.4, 0, mirror(114, 33, -1.5, -1.4, -1.5, 3, 6, 3), mirror(112, 59, -1.7, -2.1, -2.1, 4, 4, 4));
		part(leftArm, "left_forearm", 0, 4.6, 1.5, mirror(40, 34, -1.48, 0, -3, 3, 6, 3), mirror(112, 67, -2, 1.5, -3.5, 4, 3, 4));

		PartDefinition skirt = part(root, "skirt", 0, 7, 0, box(34, 60, -4, -1.2, -2.5, 8, 3, 5), box(82, 59, -4.5, 1.7, -3, 9, 3, 6));
		PartDefinition second = part(skirt, "skirt2", 0, 4.4, 0, box(0, 49, -5.5, 0, -3.5, 11, 3, 7), box(40, 48, -6, 2.9, -4.5, 12, 3, 9));
		PartDefinition hem = part(second, "hem", 0, 5.7, 0, box(64, 33, -7, 0, -5.5, 14, 4, 11), box(64, 17, -8, 3.9, -6.5, 16, 3, 13));
		part(hem, "train", 0, 5.8, 6, box(82, 48, -6.5, 0, 0, 13, 1, 10));

		PartDefinition bats = part(root, "bats", 0, 6, 0);
		for (int i = 0; i < BATS; i++) {
			PartDefinition bat = part(bats, "bat" + i, 0, 0, 0, box(52, 34, -1.5, -2, -1.5, 3, 4, 3), box(22, 28, -1.5, -4, -0.5, 3, 2, 0));
			part(bat, "right_wing", -1.5, -1, 0, box(54, 68, -7, -2, 0, 7, 7, 0));
			part(bat, "left_wing", 1.5, -1, 0, mirror(54, 68, 0, -2, 0, 7, 7, 0));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	static LayerDefinition organist() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = part(root, "body", 0, 11, 0, box(74, 41, -3.5, -9, -2, 7, 4, 4), box(110, 35, -3, -5, -1.5, 6, 5, 3), box(106, 12, -1, -10.5, -1, 2, 2, 2));
		part(body, "bust", 0, -8.4, -1.7, box(56, 43, -3.02, 0, -0.5, 6, 4, 3));

		PartDefinition head = part(body, "head", 0, -10, 0, box(68, 16, -4, -8, -4, 8, 8, 8), box(0, 0, -4.5, -8.5, -4.5, 9, 9, 9));
		PartDefinition back = part(head, "back_hair", 0, -3, 3.5, box(42, 17, -5, 0, -0.6, 10, 8, 2));
		part(back, "ends", 0, 7.4, 0, box(100, 16, -5.5, 0, -1.1, 11, 7, 3));
		part(head, "right_lock", -4, -5, -4.2, box(106, 0, -1, 0, -0.6, 2, 10, 2));
		part(head, "left_lock", 4, -5, -4.2, mirror(106, 0, -1, 0, -0.6, 2, 10, 2));
		part(head, "hat", 2.6, -8.2, -1.6, box(32, 43, -3, -0.7, -3, 6, 1, 6), box(0, 42, -2, -4.6, -2, 4, 4, 4), box(42, 27, -3, -2.6, -2.8, 3, 3, 1));
		PartDefinition veil = part(head, "veil", 0, -8.9, 0.8, box(68, 0, -6, 0, -1, 12, 9, 7), box(0, 30, -5, 0.7, -5.8, 10, 2, 10));
		part(veil, "drape", 0, 8.4, 5.95, box(36, 0, -6.02, 0, -4, 12, 13, 4));

		PartDefinition rightArm = part(body, "right_arm", -4.4, -7.4, 0, box(114, 0, -1.5, -1.4, -1.5, 3, 6, 3), box(16, 42, -2.3, -2.1, -2.1, 4, 4, 4));
		part(rightArm, "right_forearm", 0, 4.6, 1.5, box(74, 32, -1.52, 0, -3, 3, 6, 3), box(110, 43, -2, 2.5, -3.5, 4, 2, 4));
		PartDefinition leftArm = part(body, "left_arm", 4.4, -7.4, 0, mirror(114, 0, -1.5, -1.4, -1.5, 3, 6, 3), mirror(16, 42, -1.7, -2.1, -2.1, 4, 4, 4));
		part(leftArm, "left_forearm", 0, 4.6, 1.5, mirror(74, 32, -1.48, 0, -3, 3, 6, 3), mirror(110, 43, -2, 2.5, -3.5, 4, 2, 4));

		PartDefinition skirt = part(root, "skirt", 0, 11, 0, box(100, 26, -4, -1.5, -2.5, 8, 4, 5), box(114, 9, -3, -0.4, 2.4, 6, 4, 1));
		PartDefinition second = part(skirt, "skirt2", 0, 1.8, 0, box(40, 32, -5, 0, -3.5, 10, 4, 7));
		part(second, "hem", 0, 3.3, 0, box(0, 18, -6, 0, -4.5, 12, 3, 9));

		PartDefinition rightLeg = part(root, "right_leg", -1.7, 12, 0, box(86, 32, -1.5, 0, -1.5, 3, 6, 3));
		part(rightLeg, "right_shin", 0, 6, -1.5, box(98, 35, -1.52, 0, 0.03, 3, 6, 3), box(50, 27, -1.5, 4, -1, 3, 2, 1));
		PartDefinition leftLeg = part(root, "left_leg", 1.7, 12, 0, mirror(86, 32, -1.5, 0, -1.5, 3, 6, 3));
		part(leftLeg, "left_shin", 0, 6, -1.5, mirror(98, 35, -1.48, 0, 0.03, 3, 6, 3), mirror(50, 27, -1.5, 4, -1, 3, 2, 1));
		return LayerDefinition.create(mesh, 128, 128);
	}
}
