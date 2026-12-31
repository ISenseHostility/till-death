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

	/** Cloth that falls at a slant: xRot leans it to the front or to the back, zRot to one side. */
	private static void panel(PartDefinition on, String name, double x, double y, double z, double xRot, double zRot, Box box) {
		CubeListBuilder cube = CubeListBuilder.create().texOffs(box.u, box.v).mirror(box.mirrored).addBox(box.x, box.y, box.z, box.wide, box.high, box.deep);
		on.addOrReplaceChild(name, cube, PartPose.offsetAndRotation((float) x, (float) y, (float) z, (float) xRot, 0, (float) zRot));
	}

	static LayerDefinition widow() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = part(root, "body", 0, 7, 0, box(92, 48, -4, -9, -2, 8, 4, 4), box(110, 63, -3, -5, -1.5, 6, 2, 3), box(42, 63, -2.5, -3, -1.5, 5, 4, 3), box(80, 34, -1, -10.5, -1, 2, 2, 2));
		part(body, "bust", 0, -8.3, -1.7, box(22, 61, -3.5, 0, -0.5, 7, 4, 3));

		PartDefinition head = part(body, "head", 0, -10, 0, box(56, 18, -4, -8, -4, 8, 8, 8), box(56, 0, -4.5, -8.5, -4.5, 9, 9, 9));
		part(head, "crown", 0, -7, 0, box(4, 20, -5, -5, -5, 10, 5, 10), box(44, 28, 4.2, -2.6, -4.4, 2, 3, 3));
		part(head, "back_hair", 0, -3, 4, box(32, 0, -5, 0, -0.6, 10, 17, 2));
		part(head, "right_lock", -4, -6, -4.3, box(122, 0, -1, 0, -0.5, 2, 11, 1));
		part(head, "left_lock", 4, -6, -4.3, mirror(122, 0, -1, 0, -0.5, 2, 11, 1));
		PartDefinition veil = part(head, "veil", 0, -8.9, 0.8, box(92, 17, -5.5, 0, -1, 11, 9, 7));
		part(veil, "drape", 0, 8.75, 5.9, box(92, 0, -5.52, 0, -4, 11, 13, 4));

		PartDefinition rightArm = part(body, "right_arm", -4.9, -7.4, 0, box(44, 19, -1.5, -1.4, -1.5, 3, 6, 3), box(34, 53, -2.3, -2.1, -2.1, 4, 4, 4));
		PartDefinition rightHand = part(rightArm, "right_forearm", 0, 4.6, 1.5, box(46, 44, -1.52, 0, -3, 3, 6, 3), box(58, 63, -2, 1.5, -3.5, 4, 3, 4));
		part(rightHand, "scythe", 0, 5.2, -1.5, box(0, 0, -0.5, -20, -0.5, 1, 32, 1), box(46, 34, -16, -21, 0, 17, 10, 0));
		PartDefinition leftArm = part(body, "left_arm", 4.9, -7.4, 0, mirror(44, 19, -1.5, -1.4, -1.5, 3, 6, 3), mirror(34, 53, -1.7, -2.1, -2.1, 4, 4, 4));
		part(leftArm, "left_forearm", 0, 4.6, 1.5, mirror(46, 44, -1.48, 0, -3, 3, 6, 3), mirror(58, 63, -2, 1.5, -3.5, 4, 3, 4));

		// A bell, in three rings of four panels each. Every ring leans out further than the one above, and starts just inside of it.
		PartDefinition skirt = part(root, "skirt", 0, 7, 0, box(88, 63, -3.5, -0.9, -2, 7, 2, 4), box(0, 54, -4, 0.4, -2.5, 8, 2, 5));
		panel(skirt, "skirt_front", 0, 0.6, -2.55, -0.13, 0, box(102, 56, -5, 0, 0, 10, 6, 1));
		panel(skirt, "skirt_back", 0, 0.6, 2.55, 0.13, 0, box(0, 61, -5, 0, -1, 10, 6, 1));
		panel(skirt, "skirt_right", -4.05, 0.6, 0, 0, 0.13, box(108, 33, 0, 0, -3.5, 1, 6, 7));
		panel(skirt, "skirt_left", 4.05, 0.6, 0, 0, -0.13, mirror(108, 33, -1, 0, -3.5, 1, 6, 7));
		PartDefinition second = part(skirt, "skirt2", 0, 5.6, 0);
		panel(second, "skirt2_front", 0, 0, -3.05, -0.24, 0, box(50, 56, -6, 0, 0, 12, 6, 1));
		panel(second, "skirt2_back", 0, 0, 3.05, 0.24, 0, box(76, 56, -6, 0, -1, 12, 6, 1));
		panel(second, "skirt2_right", -4.55, 0, 0, 0, 0.24, box(88, 33, 0, 0, -4.5, 1, 6, 9));
		panel(second, "skirt2_left", 4.55, 0, 0, 0, -0.24, mirror(88, 33, -1, 0, -4.5, 1, 6, 9));
		PartDefinition hem = part(second, "hem", 0, 4.75, 0);
		panel(hem, "hem_front", 0, 0, -4, -0.35, 0, box(0, 46, -8, 0, 0, 16, 7, 1));
		panel(hem, "hem_back", 0, 0, 4, 0.35, 0, box(58, 48, -8, 0, -1, 16, 7, 1));
		panel(hem, "hem_right", -5.5, 0, 0, 0, 0.35, box(4, 0, 0, 0, -6.5, 1, 7, 13));
		panel(hem, "hem_left", 5.5, 0, 0, 0, -0.35, mirror(4, 0, -1, 0, -6.5, 1, 7, 13));
		part(hem, "train", 0, 5.4, 5.9, box(0, 35, -6.5, 0, 0, 13, 1, 10));

		PartDefinition bats = part(root, "bats", 0, 6, 0);
		for (int i = 0; i < BATS; i++) {
			PartDefinition bat = part(bats, "bat" + i, 0, 0, 0, box(34, 46, -1.5, -2, -1.5, 3, 4, 3), box(122, 12, -1.5, -4, -0.5, 3, 2, 0));
			part(bat, "right_wing", -1.5, -1, 0, box(74, 63, -7, -2, 0, 7, 7, 0));
			part(bat, "left_wing", 1.5, -1, 0, mirror(74, 63, 0, -2, 0, 7, 7, 0));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	static LayerDefinition organist() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = part(root, "body", 0, 11, 0, box(74, 41, -3.5, -9, -2, 7, 4, 4), box(110, 35, -2.5, -5, -1.5, 5, 5, 3), box(106, 12, -1, -10.5, -1, 2, 2, 2));
		part(body, "bust", 0, -8.4, -1.7, box(56, 43, -3.02, 0, -0.5, 6, 4, 3));

		PartDefinition head = part(body, "head", 0, -10, 0, box(68, 16, -4, -8, -4, 8, 8, 8), box(0, 0, -4.5, -8.5, -4.5, 9, 9, 9));
		PartDefinition back = part(head, "back_hair", 0, -3, 3.5, box(42, 17, -5, 0, -0.6, 10, 8, 2));
		part(back, "ends", 0, 7.4, 0, box(100, 16, -5.5, 0, -1.1, 11, 7, 3));
		part(head, "right_lock", -4, -5, -4.2, box(106, 0, -1, 0, -0.6, 2, 10, 2));
		part(head, "left_lock", 4, -5, -4.2, mirror(106, 0, -1, 0, -0.6, 2, 10, 2));
		part(head, "hat", 2.6, -8.2, -1.6, box(32, 43, -3, -0.7, -3, 6, 1, 6), box(0, 42, -2, -4.6, -2, 4, 4, 4), box(42, 27, -3, -2.6, -2.8, 3, 3, 1));
		PartDefinition veil = part(head, "veil", 0, -8.9, 0.8, box(68, 0, -6, 0, -1, 12, 9, 7), box(0, 30, -5, 0.7, -5.8, 10, 2, 10));
		part(veil, "drape", 0, 8.75, 5.9, box(36, 0, -6.02, 0, -4, 12, 13, 4));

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
