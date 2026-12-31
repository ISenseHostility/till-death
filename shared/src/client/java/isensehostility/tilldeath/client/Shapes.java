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

	/** Cloth that hangs at an angle: xRot leans it to the front or to the back, zRot to one side, and yRot turns it around. */
	private static void panel(PartDefinition on, String name, double x, double y, double z, double xRot, double yRot, double zRot, Box box) {
		CubeListBuilder cube = CubeListBuilder.create().texOffs(box.u, box.v).mirror(box.mirrored).addBox(box.x, box.y, box.z, box.wide, box.high, box.deep);
		on.addOrReplaceChild(name, cube, PartPose.offsetAndRotation((float) x, (float) y, (float) z, (float) xRot, (float) yRot, (float) zRot));
	}

	static LayerDefinition widow() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = part(root, "body", 0, 7, 0, box(0, 44, -4, -9, -2, 8, 4, 4), box(0, 59, -3, -5, -1.5, 6, 2, 3), box(42, 57, -2.5, -3, -1.5, 5, 4, 3), box(120, 11, -1, -10.5, -1, 2, 2, 2));
		part(body, "bust", 0, -8.3, -1.7, box(22, 57, -3.5, 0, -0.5, 7, 4, 3));

		PartDefinition head = part(body, "head", 0, -10, 0, box(88, 0, -4, -8, -4, 8, 8, 8), box(52, 0, -4.5, -8.5, -4.5, 9, 9, 9));
		part(head, "crown", 0, -7, 0, box(88, 16, -5, -5, -5, 10, 5, 10), box(34, 43, 4.2, -2.6, -4.4, 2, 3, 3));
		part(head, "back_hair", 0, -3, 4, box(32, 0, -4.03, 0, -0.6, 8, 17, 2));
		part(head, "right_lock", -4, -6, -4.3, box(120, 0, -1, 0, -0.5, 2, 10, 1));
		part(head, "left_lock", 4, -6, -4.3, mirror(120, 0, -1, 0, -0.5, 2, 10, 1));
		// It hangs from there in three widths, turned towards each other. What lies against her head moves with it, the drape falls straight down.
		PartDefinition veil = part(head, "veil", 0, -7.5, 5.75);
		panel(veil, "veil_back", 0, 0, 0, 0, 0, 0, box(50, 33, -4, 0, -1, 8, 8, 1));
		panel(veil, "veil_left", 4, 0, 0, 0, 0.87, 0, box(34, 34, 0, 0, -1, 4, 8, 1));
		panel(veil, "veil_right", -4, 0, 0, 0, -0.87, 0, mirror(34, 34, -4, 0, -1, 4, 8, 1));
		PartDefinition drape = part(veil, "drape", 0, 7.7, 0.08);
		panel(drape, "drape_back", 0, 0, 0, 0.05, 0, 0, box(32, 19, -4, 0, -1, 8, 14, 1));
		panel(drape, "drape_left", 4, 0, 0, 0.05, 0.87, 0, box(72, 18, 0, 0, -1, 4, 14, 1));
		panel(drape, "drape_right", -4, 0, 0, 0.05, -0.87, 0, mirror(72, 18, -4, 0, -1, 4, 14, 1));

		PartDefinition rightArm = part(body, "right_arm", -4.9, -7.4, 0, box(20, 20, -1.5, -1.4, -1.5, 3, 6, 3), box(112, 42, -2.3, -2.1, -2.1, 4, 4, 4));
		PartDefinition rightHand = part(rightArm, "right_forearm", 0, 4.6, 1.5, box(68, 33, -1.52, 0, -3, 3, 6, 3), box(58, 57, -2, 1.5, -3.5, 4, 3, 4));
		part(rightHand, "scythe", 0, 5.2, -1.5, box(0, 0, -0.5, -20, -0.5, 1, 32, 1), box(0, 34, -16, -21, 0, 17, 10, 0));
		PartDefinition leftArm = part(body, "left_arm", 4.9, -7.4, 0, mirror(20, 20, -1.5, -1.4, -1.5, 3, 6, 3), mirror(112, 42, -1.7, -2.1, -2.1, 4, 4, 4));
		part(leftArm, "left_forearm", 0, 4.6, 1.5, mirror(68, 33, -1.48, 0, -3, 3, 6, 3), mirror(58, 57, -2, 1.5, -3.5, 4, 3, 4));

		// A bell, in three rings of four panels each. Every ring leans out further than the one above, and starts just inside of it.
		PartDefinition skirt = part(root, "skirt", 0, 7, 0, box(100, 57, -3.5, -0.9, -2, 7, 2, 4), box(24, 50, -4, 0.4, -2.5, 8, 2, 5));
		panel(skirt, "skirt_front", 0, 0.6, -2.55, -0.13, 0, 0, box(102, 50, -5, 0, 0, 10, 6, 1));
		panel(skirt, "skirt_back", 0, 0.6, 2.55, 0.13, 0, 0, box(0, 52, -5, 0, -1, 10, 6, 1));
		panel(skirt, "skirt_right", -4.05, 0.6, 0, 0, 0, 0.13, box(4, 20, 0, 0, -3.5, 1, 6, 7));
		panel(skirt, "skirt_left", 4.05, 0.6, 0, 0, 0, -0.13, mirror(4, 20, -1, 0, -3.5, 1, 6, 7));
		PartDefinition second = part(skirt, "skirt2", 0, 5.6, 0);
		panel(second, "skirt2_front", 0, 0, -3.05, -0.24, 0, 0, box(50, 50, -6, 0, 0, 12, 6, 1));
		panel(second, "skirt2_back", 0, 0, 3.05, 0.24, 0, 0, box(76, 50, -6, 0, -1, 12, 6, 1));
		panel(second, "skirt2_right", -4.55, 0, 0, 0, 0, 0.24, box(52, 18, 0, 0, -4.5, 1, 6, 9));
		panel(second, "skirt2_left", 4.55, 0, 0, 0, 0, -0.24, mirror(52, 18, -1, 0, -4.5, 1, 6, 9));
		PartDefinition hem = part(second, "hem", 0, 4.75, 0);
		panel(hem, "hem_front", 0, 0, -4, -0.35, 0, 0, box(44, 42, -8, 0, 0, 16, 7, 1));
		panel(hem, "hem_back", 0, 0, 4, 0.35, 0, 0, box(78, 42, -8, 0, -1, 16, 7, 1));
		panel(hem, "hem_right", -5.5, 0, 0, 0, 0, 0.35, box(4, 0, 0, 0, -6.5, 1, 7, 13));
		panel(hem, "hem_left", 5.5, 0, 0, 0, 0, -0.35, mirror(4, 0, -1, 0, -6.5, 1, 7, 13));
		part(hem, "train", 0, 5.4, 5.9, box(82, 31, -6.5, 0, 0, 13, 1, 10));

		PartDefinition bats = part(root, "bats", 0, 6, 0);
		for (int i = 0; i < BATS; i++) {
			PartDefinition bat = part(bats, "bat" + i, 0, 0, 0, box(88, 57, -1.5, -2, -1.5, 3, 4, 3), box(82, 18, -1.5, -4, -0.5, 3, 2, 0));
			part(bat, "right_wing", -1.5, -1, 0, box(74, 57, -7, -2, 0, 7, 7, 0));
			part(bat, "left_wing", 1.5, -1, 0, mirror(74, 57, 0, -2, 0, 7, 7, 0));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	static LayerDefinition organist() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = part(root, "body", 0, 11, 0, box(32, 38, -3.5, -9, -2, 7, 4, 4), box(110, 19, -2.5, -5, -1.5, 5, 5, 3), box(98, 10, -1, -10.5, -1, 2, 2, 2));
		part(body, "bust", 0, -8.4, -1.7, box(0, 39, -3.02, 0, -0.5, 6, 4, 3));

		PartDefinition head = part(body, "head", 0, -10, 0, box(36, 0, -4, -8, -4, 8, 8, 8), box(0, 0, -4.5, -8.5, -4.5, 9, 9, 9));
		PartDefinition back = part(head, "back_hair", 0, -3, 3.5, box(98, 0, -4, 0, -0.6, 8, 8, 2));
		part(back, "ends", 0, 7.4, 0, box(74, 27, -5, 0, -0.7, 10, 7, 2));
		part(head, "right_lock", -4, -5, -4.2, box(122, 9, -1, 0, -0.5, 2, 7, 1));
		part(head, "left_lock", 4, -5, -4.2, mirror(122, 9, -1, 0, -0.5, 2, 7, 1));
		part(head, "hat", 1, -8.1, -0.6, box(98, 36, -3.5, -1, -3.5, 7, 1, 7), box(0, 30, -2.5, -4.9, -2.5, 5, 4, 5), box(120, 27, -3.3, -3, -3.3, 3, 3, 1));
		// It hangs from there in three widths, turned towards each other. What lies against her head moves with it, the drape falls straight down.
		PartDefinition veil = part(head, "veil", 0, -7.6, 5.6, box(0, 18, -5, -0.6, -10.6, 10, 2, 10));
		panel(veil, "veil_back", 0, 0, 0, 0, 0, 0, box(98, 27, -5, 0, -1, 10, 8, 1));
		panel(veil, "veil_left", 5, 0, 0, 0, 0.87, 0, box(118, 0, 0, 0, -1, 3, 8, 1));
		panel(veil, "veil_right", -5, 0, 0, 0, -0.87, 0, mirror(118, 0, -3, 0, -1, 3, 8, 1));
		PartDefinition drape = part(veil, "drape", 0, 7.7, 0.08);
		panel(drape, "drape_back", 0, 0, 0, 0.05, 0, 0, box(68, 0, -5, 0, -1, 10, 14, 1));
		panel(drape, "drape_left", 5, 0, 0, 0.05, 0.87, 0, box(90, 0, 0, 0, -1, 3, 14, 1));
		panel(drape, "drape_right", -5, 0, 0, 0.05, -0.87, 0, mirror(90, 0, -3, 0, -1, 3, 14, 1));

		PartDefinition rightArm = part(body, "right_arm", -4.4, -7.4, 0, box(110, 10, -1.5, -1.4, -1.5, 3, 6, 3), box(54, 38, -2.3, -2.1, -2.1, 4, 4, 4));
		part(rightArm, "right_forearm", 0, 4.6, 1.5, box(20, 30, -1.52, 0, -3, 3, 6, 3), box(98, 44, -2, 2.5, -3.5, 4, 2, 4));
		PartDefinition leftArm = part(body, "left_arm", 4.4, -7.4, 0, mirror(110, 10, -1.5, -1.4, -1.5, 3, 6, 3), mirror(54, 38, -1.7, -2.1, -2.1, 4, 4, 4));
		part(leftArm, "left_forearm", 0, 4.6, 1.5, mirror(20, 30, -1.48, 0, -3, 3, 6, 3), mirror(98, 44, -2, 2.5, -3.5, 4, 2, 4));

		PartDefinition skirt = part(root, "skirt", 0, 11, 0, box(40, 16, -4, -1.5, -2.5, 8, 4, 5), box(18, 39, -3, -0.4, 2.4, 6, 4, 1));
		PartDefinition second = part(skirt, "skirt2", 0, 1.8, 0, box(40, 27, -5, 0, -3.5, 10, 4, 7));
		part(second, "hem", 0, 3.3, 0, box(68, 15, -6, 0, -4.5, 12, 3, 9));

		PartDefinition rightLeg = part(root, "right_leg", -1.7, 12, 0, box(74, 36, -1.5, 0, -1.5, 3, 6, 3));
		part(rightLeg, "right_shin", 0, 6, -1.5, box(86, 36, -1.52, 0, 0.03, 3, 6, 3), box(32, 30, -1.5, 4, -1, 3, 2, 1));
		PartDefinition leftLeg = part(root, "left_leg", 1.7, 12, 0, mirror(74, 36, -1.5, 0, -1.5, 3, 6, 3));
		part(leftLeg, "left_shin", 0, 6, -1.5, mirror(86, 36, -1.48, 0, 0.03, 3, 6, 3), mirror(32, 30, -1.5, 4, -1, 3, 2, 1));
		return LayerDefinition.create(mesh, 128, 128);
	}
}
