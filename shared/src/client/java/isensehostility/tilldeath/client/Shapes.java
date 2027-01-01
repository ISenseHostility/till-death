package isensehostility.tilldeath.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** What the four of them are made of. tools/make_creatures.py reads the boxes from this file, so that the paint always fits. */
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

	static LayerDefinition florist() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// All of her hangs on this, so that she can turn on her heel without being told to look elsewhere.
		PartDefinition figure = part(root, "figure", 0, 0, 0);

		PartDefinition body = part(figure, "body", 0, 9.5, 0, box(50, 26, -4, -9, -2, 8, 4, 4), box(0, 48, -3, -5, -1.5, 6, 2, 3), box(50, 34, -2.5, -3, -1.5, 5, 4, 3), box(52, 47, -2, -10.95, -2, 4, 2, 4));
		part(body, "bust", 0, -8.3, -1.7, box(88, 33, -3.5, 0, -0.5, 7, 4, 3));

		PartDefinition head = part(body, "head", 0, -10.8, 0, box(62, 0, -4, -8, -4, 8, 8, 8), box(0, 0, -4.5, -8.05, -4.5, 9, 8, 9));
		part(head, "lids", 0, 0, -4.03, box(64, 59, -4, -5, 0, 8, 2, 0));
		part(head, "tears", 0, 0, -4.05, box(98, 56, -4, -3, 0, 8, 3, 0));
		part(head, "back_hair", 0, -3, 3.9, box(108, 33, -4, 0, -0.6, 8, 5, 2));
		part(head, "right_lock", -4.5, -7.1, -4.3, box(116, 0, -1, 0, -0.5, 2, 12, 1));
		part(head, "left_lock", 4.5, -7.1, -4.3, mirror(116, 0, -1, 0, -0.5, 2, 12, 1));

		// The brim is round, or as round as it gets: one wide strip, and narrower ones in front of it and behind it.
		PartDefinition hat = part(head, "hat", 0, -8.1, 0, box(0, 35, -8, -0.7, -3, 16, 1, 6), box(94, 13, -4, -3.6, -4, 8, 3, 8));
		part(hat, "brim_front", 0, -0.7, 0, box(66, 53, -7, 0, -5, 14, 1, 2), box(16, 57, -6, 0, -6, 12, 1, 1), box(42, 57, -5, 0, -7, 10, 1, 1), box(80, 59, -3, 0, -8, 6, 1, 1));
		part(hat, "brim_back", 0, -0.7, 0, box(66, 56, -7, 0, 3, 14, 1, 2), box(16, 59, -6, 0, 5, 12, 1, 1), box(42, 59, -5, 0, 6, 10, 1, 1), box(94, 59, -3, 0, 7, 6, 1, 1));
		panel(hat, "hat_rose", -2.2, -2.3, -4.4, 0.1, 0.25, -0.3, box(88, 40, -2, -2, -1.5, 4, 4, 3));
		panel(hat, "hat_rose2", -4.9, -2, -2, 0, 0.95, 0.2, box(116, 40, -1.5, -1.5, -1.5, 3, 3, 3));
		panel(hat, "hat_bud", 0.9, -1.6, -4.5, 0, -0.1, 0.35, box(104, 47, -1, -1, -1, 2, 2, 2));
		panel(hat, "hat_leaf", -4, -2, -3.7, -0.35, 0.7, 0, box(104, 52, -4, -2.5, 0, 9, 4, 0));
		// Its ends lie on the brim, and hang down behind it.
		PartDefinition ribbon = part(hat, "ribbon", 1.5, -0.8, 4.1, box(30, 42, -3, -2, 0, 6, 3, 1), box(114, 56, -2, 0.05, 1, 4, 0, 3));
		part(ribbon, "tails", 0, 0.05, 4, box(22, 27, -2, 0, 0, 4, 8, 0));

		// Falls from the nape of her neck. Hung on her body and not on her head, because a braid this heavy does not care where she looks.
		PartDefinition braid = part(body, "braid", 0, -12.5, 4.5, box(74, 33, -2, 0, -1.5, 4, 5, 3));
		PartDefinition braid2 = part(braid, "braid2", 0, 4.2, 0, box(102, 40, -1.98, 0, -1.48, 4, 4, 3));
		PartDefinition braid3 = part(braid2, "braid3", 0, 3.8, 0, box(84, 47, -1.5, 0, -1, 3, 4, 2));
		part(braid3, "braid_end", 0, 3.8, 0, box(18, 48, -1, 0, -1.02, 2, 1, 2), box(94, 47, -1.5, 0.8, -1, 3, 4, 2));

		PartDefinition rightArm = part(body, "right_arm", -4.9, -7.4, 0, box(106, 24, -1.5, -1.4, -1.5, 3, 6, 3), box(62, 16, -2.9, -2.4, -2.5, 5, 5, 5));
		part(rightArm, "right_forearm", 0, 4.6, 1.5, box(30, 26, -1.52, 0, -3, 3, 6, 3), box(68, 47, -2, 0.5, -3.5, 4, 2, 4));
		PartDefinition leftArm = part(body, "left_arm", 4.9, -7.4, 0, mirror(106, 24, -1.5, -1.4, -1.5, 3, 6, 3), mirror(62, 16, -2.1, -2.4, -2.5, 5, 5, 5));
		part(leftArm, "left_forearm", 0, 4.6, 1.5, mirror(30, 26, -1.48, 0, -3, 3, 6, 3), mirror(68, 47, -2, 0.5, -3.5, 4, 2, 4));

		// Straight down to the knees, and only then does it remember that it is a gown.
		PartDefinition skirt = part(figure, "skirt", 0, 9.5, 0, box(30, 47, -3.5, -0.8, -2, 7, 2, 4), box(30, 17, -4, 0.7, -2.5, 8, 4, 5), box(52, 53, -3, -0.6, 2.6, 6, 3, 1), box(66, 34, -2, 2, 3, 4, 5, 0));
		panel(skirt, "apron", 0, -0.4, -2.1, 0.01, 0, 0, box(16, 17, -3, 0, -1, 6, 9, 1));
		PartDefinition knees = part(skirt, "knees", 0, 4.3, 0, box(0, 27, -3.5, 0, -2, 7, 4, 4));
		PartDefinition flare = part(knees, "flare", 0, 2.7, 0);
		panel(flare, "flare_front", 0, 0, -2.2, -0.5, 0, 0, box(44, 41, -7, 0, 0, 14, 5, 1));
		panel(flare, "flare_back", 0, 0, 2.2, 0.5, 0, 0, box(0, 42, -7, 0, -1, 14, 5, 1));
		panel(flare, "flare_right", -3.7, 0, 0, 0, 0, 0.5, box(36, 0, 0, 0, -6, 1, 5, 12));
		panel(flare, "flare_left", 3.7, 0, 0, 0, 0, -0.5, mirror(36, 0, -1, 0, -6, 1, 5, 12));
		PartDefinition frill = part(flare, "frill", 0, 2.6, 0);
		panel(frill, "frill_front", 0, 0, -3.2, -0.3, 0, 0, box(0, 53, -6, 0, 0, 12, 3, 1));
		panel(frill, "frill_back", 0, 0, 3.2, 0.3, 0, 0, box(26, 53, -6, 0, -1, 12, 3, 1));
		panel(frill, "frill_right", -4.7, 0, 0, 0, 0, 0.3, box(94, 0, 0, 0, -5, 1, 3, 10));
		panel(frill, "frill_left", 4.7, 0, 0, 0, 0, -0.3, mirror(94, 0, -1, 0, -5, 1, 3, 10));
		part(figure, "right_leg", -1.7, 16.5, 0, box(82, 16, -1.5, 2.5, -1.5, 3, 5, 3), box(0, 57, -1.5, 5.5, -2.5, 3, 2, 1));
		part(figure, "left_leg", 1.7, 16.5, 0, mirror(82, 16, -1.5, 2.5, -1.5, 3, 5, 3), mirror(0, 57, -1.5, 5.5, -2.5, 3, 2, 1));

		// Two halves of a pair, one on top of the other, and a bolt through both. Each has its blade on one side and its handle on the other.
		PartDefinition shears = part(body, "shears", 0, -4, -7, box(74, 41, -1, -1, -2, 2, 2, 4));
		part(shears, "right_half", 0, 0, 0, box(122, 5, -0.5, -3, -1, 2, 3, 1), box(118, 24, -0.5, -11, -1, 4, 8, 1), box(74, 26, -0.5, -16, -1, 3, 5, 1), box(122, 0, -0.5, -20, -1, 2, 4, 1), box(56, 17, -0.5, -22, -1, 1, 2, 1), box(122, 9, -2.5, 0, -1, 2, 3, 1), box(42, 26, -3.5, 2.6, -1.5, 2, 7, 2), box(8, 57, -2.5, 1.6, -1.5, 2, 1, 2));
		part(shears, "left_half", 0, 0, 0, mirror(122, 5, -1.5, -3, 0, 2, 3, 1), mirror(118, 24, -3.5, -11, 0, 4, 8, 1), mirror(74, 26, -2.5, -16, 0, 3, 5, 1), mirror(122, 0, -1.5, -20, 0, 2, 4, 1), mirror(56, 17, -0.5, -22, 0, 1, 2, 1), mirror(122, 9, 0.5, 0, 0, 2, 3, 1), mirror(42, 26, 1.5, 2.6, -0.5, 2, 7, 2), mirror(8, 57, 0.5, 1.6, -0.5, 2, 1, 2));

		PartDefinition bouquet = part(body, "bouquet", 2, -4, -5.5, box(0, 17, -2, -2, -2, 4, 6, 4), box(82, 24, -3, -4, -3, 6, 3, 6));
		panel(bouquet, "bloom", 0.2, -5.2, -1.9, 0.3, 0.1, 0.1, box(88, 40, -2, -2, -1.5, 4, 4, 3));
		panel(bouquet, "bloom2", 2.9, -4.5, -1.6, 0.25, -0.4, 0.45, box(116, 46, -1.5, -1.5, -1.5, 3, 3, 3));
		panel(bouquet, "bloom3", 1.7, -6.1, 1.2, 0.1, 0.5, 0.2, box(116, 40, -1.5, -1.5, -1.5, 3, 3, 3));
		panel(bouquet, "bloom4", -2.5, -4.6, -1, 0.1, 0.35, -0.4, box(116, 46, -1.5, -1.5, -1.5, 3, 3, 3));
		panel(bouquet, "bloom5", -1.2, -6, 1.3, -0.2, 0.3, -0.3, box(104, 47, -1, -1, -1, 2, 2, 2));
		panel(bouquet, "greens", 0, -4.6, 0.2, 0, -0.3, 0, box(104, 52, -4.5, -2.5, 0, 9, 4, 0));
		return LayerDefinition.create(mesh, 128, 128);
	}

	static LayerDefinition nightshade() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// Turns and leans around her hips. Her feet are told separately where the floor is.
		PartDefinition figure = part(root, "figure", 0, 9, 0);

		PartDefinition body = part(figure, "body", 0, -1.5, 0, box(88, 21, -4, -9, -2, 8, 4, 4), box(54, 37, -3, -5, -1.5, 6, 2, 3), box(60, 30, -2.5, -3, -1.5, 5, 4, 3), box(64, 16, -1, -10.5, -1, 2, 2, 2));
		part(body, "bust", 0, -8.3, -1.7, box(108, 29, -3.5, 0, -0.5, 7, 4, 3));
		// Turned up, as it has been since she bought it
		panel(body, "collar_back", 0, -8.6, 1.7, -0.75, 0, 0, box(0, 40, -4, -4, 0, 8, 4, 1));
		panel(body, "collar_right", -3.6, -8.6, 0, 0, 0, -0.6, box(40, 16, -1, -4, -2, 1, 4, 5));
		panel(body, "collar_left", 3.6, -8.6, 0, 0, 0, 0.6, mirror(40, 16, 0, -4, -2, 1, 4, 5));

		PartDefinition head = part(body, "head", 0, -10, 0, box(40, 0, -4, -8, -4, 8, 8, 8), box(0, 0, -4.5, -8.5, -4.5, 9, 9, 9));
		part(head, "bangs", 0, -8.3, -4.4, box(76, 36, -4.4, 0, -0.6, 7, 5, 1));
		part(head, "right_lock", -4.2, -6, -4.3, box(82, 0, -1, 0, -0.5, 2, 11, 1));
		part(head, "left_lock", 4.2, -6, -4.3, box(54, 25, -1, 0, -0.5, 2, 7, 1));
		PartDefinition tail = part(head, "ponytail", 0, -7.6, 3.9, box(76, 30, -1.5, -1.5, -0.5, 3, 3, 2), box(88, 0, -2, -1.9, 1, 4, 7, 4));
		PartDefinition tail2 = part(tail, "ponytail2", 0, 4.6, 3, box(108, 0, -2.5, 0, -1.5, 5, 7, 3));
		part(tail2, "ponytail3", 0, 6.4, 0, box(114, 20, -2, 0, -1, 4, 6, 2));

		PartDefinition rightArm = part(body, "right_arm", -4.9, -7.4, 0, box(52, 16, -1.5, -1.4, -1.5, 3, 6, 3), box(26, 33, -2.3, -2.1, -2.1, 4, 3, 4));
		PartDefinition rightHand = part(rightArm, "right_forearm", 0, 4.6, 1.5, box(0, 18, -1.52, 0, -3, 3, 6, 3), box(92, 36, -2, 0.3, -3.5, 4, 2, 4));
		part(rightHand, "right_sickle", 0, 5, -1.5, box(104, 0, -0.5, -7, -0.5, 1, 10, 1), box(88, 11, -11.5, -9.5, 0, 13, 10, 0));
		PartDefinition leftArm = part(body, "left_arm", 4.9, -7.4, 0, mirror(52, 16, -1.5, -1.4, -1.5, 3, 6, 3), mirror(26, 33, -1.7, -2.1, -2.1, 4, 3, 4));
		PartDefinition leftHand = part(leftArm, "left_forearm", 0, 4.6, 1.5, mirror(0, 18, -1.48, 0, -3, 3, 6, 3), mirror(92, 36, -2, 0.3, -3.5, 4, 2, 4));
		part(leftHand, "left_sickle", 0, 5, -1.5, mirror(104, 0, -0.5, -7, -0.5, 1, 10, 1), mirror(88, 11, -1.5, -9.5, 0, 13, 10, 0));

		// One blade would do. She likes to have something to come back with.
		PartDefinition scythe = part(body, "scythe", 0, -4, -6);
		panel(scythe, "upper_half", 0, 0, 0, 0, 0, 0, box(36, 0, -0.5, -16, -0.5, 1, 16, 1));
		panel(scythe, "lower_half", 0, 0, 0, 0, 0, Math.PI, box(36, 0, -0.5, -16, -0.5, 1, 16, 1));
		panel(scythe, "upper_blade", 0, -9, 0, 0, 0, 0, box(88, 11, -11.5, -9.5, 0, 13, 10, 0));
		panel(scythe, "lower_blade", 0, 9, 0, 0, 0, Math.PI, box(88, 11, -11.5, -9.5, 0, 13, 10, 0));

		part(figure, "hips", 0, -0.8, 0, box(86, 29, -3.5, -0.4, -2, 7, 3, 4));
		panel(figure, "belt", 0, 0.1, 0, 0, 0, 0.12, box(0, 27, -4, -0.5, -2.5, 8, 2, 5));
		PartDefinition rightTail = part(figure, "right_tail", -3.2, -1.2, 1.6, box(24, 18, -1.3, 0, 0, 4, 8, 1), box(72, 0, -1.3, 0, -3.5, 1, 8, 4));
		part(rightTail, "right_tail2", 0, 7.6, 0, box(42, 33, -1.7, 0, 0.1, 5, 6, 1), box(114, 10, -1.7, 0, -3.9, 1, 6, 4));
		PartDefinition leftTail = part(figure, "left_tail", 3.2, -1.2, 1.6, mirror(24, 18, -2.7, 0, 0, 4, 8, 1), mirror(72, 0, 0.3, 0, -3.5, 1, 8, 4));
		part(leftTail, "left_tail2", 0, 7.6, 0, mirror(42, 33, -3.3, 0, 0.1, 5, 6, 1), mirror(114, 10, 0.7, 0, -3.9, 1, 6, 4));

		// Three of her sixteen inches are heel. The rest is attitude.
		PartDefinition rightLeg = part(figure, "right_leg", -1.9, 0.5, 0, box(12, 18, -1.5, 0, -1.5, 3, 6, 3));
		PartDefinition rightShin = part(rightLeg, "right_shin", 0, 5.5, 0, box(72, 12, -2, -0.5, -2, 4, 6, 4), box(0, 34, -2.5, 0.5, -2.5, 5, 1, 5), box(0, 34, -2.5, 2.5, -2.5, 5, 1, 5));
		part(rightShin, "right_foot", 0, 5.5, 0, box(34, 25, -2, -1.5, -4, 4, 2, 6), box(64, 22, -2, 0.5, -4.5, 4, 1, 7), box(108, 36, -2, 1.5, -4.5, 4, 2, 4), box(18, 40, -2, 1.5, 0.5, 4, 2, 2));
		PartDefinition leftLeg = part(figure, "left_leg", 1.9, 0.5, 0, mirror(12, 18, -1.5, 0, -1.5, 3, 6, 3));
		PartDefinition leftShin = part(leftLeg, "left_shin", 0, 5.5, 0, mirror(72, 12, -2, -0.5, -2, 4, 6, 4), mirror(0, 34, -2.5, 0.5, -2.5, 5, 1, 5), mirror(0, 34, -2.5, 2.5, -2.5, 5, 1, 5));
		part(leftShin, "left_foot", 0, 5.5, 0, mirror(34, 25, -2, -1.5, -4, 4, 2, 6), mirror(64, 22, -2, 0.5, -4.5, 4, 1, 7), mirror(108, 36, -2, 1.5, -4.5, 4, 2, 4), mirror(18, 40, -2, 1.5, 0.5, 4, 2, 2));
		return LayerDefinition.create(mesh, 128, 128);
	}
}
