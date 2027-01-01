package isensehostility.tilldeath.client;

import isensehostility.tilldeath.creature.Motion;
import java.util.function.Consumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * How the four of them move. Each of these takes hold of a model once, and from then on bends it to one moment after
 * another. Whatever is changed here is set every time: not every version of the game puts a model back by itself.
 */
final class Poses {
	private static final float DEGREE = Mth.DEG_TO_RAD;

	private Poses() {
	}

	private static float mix(float by, float from, float to) {
		return from + (to - from) * by;
	}

	private static void turn(ModelPart part, float xRot, float yRot, float zRot) {
		part.xRot = xRot;
		part.yRot = yRot;
		part.zRot = zRot;
	}

	/** Moves a part from how it is now towards something else. */
	private static void lean(ModelPart part, float by, float xRot, float yRot, float zRot) {
		part.xRot = mix(by, part.xRot, xRot);
		part.yRot = mix(by, part.yRot, yRot);
		part.zRot = mix(by, part.zRot, zRot);
	}

	static Consumer<Motion> widow(ModelPart root) {
		ModelPart body = root.getChild("body");
		ModelPart head = body.getChild("head");
		ModelPart hair = head.getChild("back_hair");
		ModelPart drape = head.getChild("veil").getChild("drape");
		ModelPart rightLock = head.getChild("right_lock");
		ModelPart leftLock = head.getChild("left_lock");
		ModelPart rightArm = body.getChild("right_arm");
		ModelPart rightHand = rightArm.getChild("right_forearm");
		ModelPart scythe = rightHand.getChild("scythe");
		ModelPart leftArm = body.getChild("left_arm");
		ModelPart leftHand = leftArm.getChild("left_forearm");
		ModelPart skirt = root.getChild("skirt");
		ModelPart second = skirt.getChild("skirt2");
		ModelPart hem = second.getChild("hem");
		ModelPart train = hem.getChild("train");
		ModelPart bats = root.getChild("bats");
		ModelPart bust = body.getChild("bust");
		return m -> {
			boolean isFlying = m.d > 0.5F;
			body.visible = !isFlying;
			skirt.visible = !isFlying;
			bats.visible = isFlying;
			if (isFlying) {
				swarm(bats, m.age);
				return;
			}

			// A gown is cut to fit whoever wears it.
			bust.xRot = -0.45F;
			float stride = Math.min(1, m.stride);
			float breath = Mth.sin(m.age * 0.07F);
			float step = Mth.sin(m.walk * 0.5F) * stride;
			body.y = 7;
			turn(body, 0.06F * stride, 0.05F * step, 0);
			turn(head, m.headPitch * DEGREE, m.headYaw * DEGREE, 0);

			// She carries it upright, as if it were a cane.
			turn(rightArm, -0.3F + 0.02F * breath + 0.12F * step, 0, 0.16F);
			turn(rightHand, -0.6F, 0, 0);
			turn(scythe, 0.9F, 0.25F, -0.1F);
			turn(leftArm, 0.05F - 0.02F * breath - 0.25F * step, 0, -0.1F);
			turn(leftHand, -0.3F, 0, 0.12F);

			// Both hands on it, and her head down
			float grief = m.e;
			float sigh = Mth.sin(m.age * 0.045F);
			lean(body, grief, 0.13F + 0.008F * sigh, 0.14F, 0);
			lean(head, grief, 0.26F + 0.03F * sigh, -0.1F, 0);
			lean(rightArm, grief, -1.02F, -0.53F, 0);
			lean(rightHand, grief, -0.05F, -0.25F, 0);
			// Upright, with its end on the floor
			place(scythe, mix(grief, 0, 2.29F), mix(grief, 5.2F, 9.62F), mix(grief, -1.5F, 3.34F));
			lean(scythe, grief, 0.84F, 0.36F, -0.10F);
			lean(leftArm, grief, -0.89F, 0.36F, 0);
			lean(leftHand, grief, -0.44F, 0.23F, 0);

			// Arms up, with something bad about to happen
			lean(rightArm, m.a, -2.5F + 0.05F * breath, 0, -0.55F);
			lean(rightHand, m.a, -0.3F, 0, 0);
			lean(scythe, m.a, 2.6F, 0, -0.25F);
			lean(leftArm, m.a, -2.3F - 0.05F * breath, 0, 0.75F);
			lean(leftHand, m.a, -0.45F, 0, -0.25F);
			lean(body, m.a, -0.1F, 0, 0);

			// And down again, straight through whoever stands there
			lean(body, m.b, 0.28F, 0.5F, 0);
			lean(rightArm, m.b, -1.35F, 0.5F, 0.1F);
			lean(rightHand, m.b, -0.15F, 0, 0);
			lean(scythe, m.b, 2.75F, 0.15F, 0.15F);
			lean(leftArm, m.b, 0.75F, 0, -0.55F);
			lean(leftHand, m.b, -0.35F, 0, 0);

			// Low to the ground, or no longer able to stay up
			body.y += 2.5F * m.c;
			body.xRot += 0.5F * m.c;
			head.xRot -= (0.2F + 0.5F * m.b) * m.c;
			body.zRot += 0.05F * m.c * Mth.sin(m.age * 0.35F) * (1 - m.b);
			float reeling = m.c * (1 - m.b);
			lean(rightArm, reeling, -0.95F, 0, 0.25F);
			lean(rightHand, reeling, -0.5F, 0, 0);
			lean(scythe, reeling, 1.0F, 0.25F, -0.45F);
			lean(leftArm, reeling, -0.5F, 0.35F, -0.05F);
			lean(leftHand, reeling, -1.1F, 0.4F, 0.2F);

			// Hair and lace hang down, whatever the rest of her does.
			float down = -(head.xRot + body.xRot);
			turn(hair, clamp(down * 0.9F, -0.55F, 0.45F) + 0.06F + 0.1F * stride + 0.015F * breath, 0, 0.02F * step);
			turn(drape, hair.xRot + 0.03F + 0.03F * stride, 0, 0.02F * step);
			turn(rightLock, clamp(down, -0.75F, 0.2F) + 0.16F, 0, -0.07F);
			turn(leftLock, clamp(down, -0.75F, 0.2F) + 0.16F, 0, 0.07F);

			skirt.y = 7 + 1.5F * m.c;
			skirt.z = -1.5F * m.c * Mth.sin(body.xRot);
			turn(skirt, 0.04F * stride + 0.1F * m.c, body.yRot * 0.4F, 0.03F * step);
			turn(second, 0.06F * stride + 0.01F * breath, 0, 0.05F * step);
			turn(hem, 0.08F * stride + 0.015F * breath, 0.04F * step, 0.05F * Mth.sin(m.walk * 0.5F - 0.8F) * stride);
			turn(train, -(skirt.xRot + second.xRot + hem.xRot) - 0.03F, 0.12F * Mth.sin(m.walk * 0.5F - 1.4F) * stride, 0);
		};
	}

	private static void place(ModelPart part, float x, float y, float z) {
		part.x = x;
		part.y = y;
		part.z = z;
	}

	/** Neither Mth nor Math has one in every version this is compiled for. */
	private static float clamp(float value, float low, float high) {
		return Math.max(low, Math.min(high, value));
	}

	/** Every one of them on its own way around the middle. */
	private static void swarm(ModelPart bats, float age) {
		for (int i = 0; i < Shapes.BATS; i++) {
			ModelPart bat = bats.getChild("bat" + i);
			float way = (i % 3 == 0 ? -1 : 1) * age * (0.16F + 0.02F * (i % 4)) + i * 2.4F;
			float far = 6.5F + 3 * Mth.sin(age * 0.07F + i * 1.7F) + i % 3;
			bat.x = Mth.cos(way) * far;
			bat.z = Mth.sin(way) * far;
			bat.y = -11 + i * 3 + 2.5F * Mth.sin(age * 0.19F + i * 2.1F);
			// Ahead is where it is going.
			turn(bat, 0.15F * Mth.sin(age * 0.19F + i), -way + (i % 3 == 0 ? Mth.PI : 0), 0.25F * Mth.sin(age * 0.11F + i));
			float beat = Mth.sin(age * 1.15F + i * 1.3F);
			turn(bat.getChild("right_wing"), 0, 0.35F * beat, 0.6F * beat);
			turn(bat.getChild("left_wing"), 0, -0.35F * beat, -0.6F * beat);
		}
	}

	static Consumer<Motion> organist(ModelPart root) {
		ModelPart body = root.getChild("body");
		ModelPart head = body.getChild("head");
		ModelPart hair = head.getChild("back_hair");
		ModelPart ends = hair.getChild("ends");
		ModelPart hat = head.getChild("hat");
		ModelPart veil = head.getChild("veil");
		ModelPart drape = veil.getChild("drape");
		ModelPart rightLock = head.getChild("right_lock");
		ModelPart leftLock = head.getChild("left_lock");
		ModelPart rightArm = body.getChild("right_arm");
		ModelPart rightHand = rightArm.getChild("right_forearm");
		ModelPart leftArm = body.getChild("left_arm");
		ModelPart leftHand = leftArm.getChild("left_forearm");
		ModelPart skirt = root.getChild("skirt");
		ModelPart second = skirt.getChild("skirt2");
		ModelPart hem = second.getChild("hem");
		ModelPart rightLeg = root.getChild("right_leg");
		ModelPart rightShin = rightLeg.getChild("right_shin");
		ModelPart leftLeg = root.getChild("left_leg");
		ModelPart leftShin = leftLeg.getChild("left_shin");
		ModelPart bust = body.getChild("bust");
		return m -> {
			bust.xRot = -0.42F;
			turn(hat, -0.07F, -0.2F, 0.17F);
			hat.visible = m.look == 0;
			veil.visible = m.look == 1;

			float stride = Math.min(1, m.stride);
			float breath = Mth.sin(m.age * 0.075F);
			float step = Mth.cos(m.walk * 0.6662F) * stride;
			// A bench is lower than she is.
			float sunk = m.seated ? 3 : 0;
			body.y = 11 + sunk;
			skirt.y = 11 + sunk;
			rightLeg.y = 12 + sunk;
			leftLeg.y = 12 + sunk;

			turn(body, 0.03F * stride, 0.06F * step, 0);
			turn(head, m.headPitch * DEGREE, m.headYaw * DEGREE, 0.02F * breath);
			if (m.seated) {
				turn(rightLeg, -1.42F, 0.06F, 0);
				turn(rightShin, 1.36F, 0, 0);
				turn(leftLeg, -1.42F, -0.06F, 0);
				turn(leftShin, 1.36F, 0, 0);
				// Over her knees, and down on the other side
				turn(skirt, 0, 0, 0);
				second.y = -1.7F;
				second.z = -2.2F;
				turn(second, 0.04F, 0, 0);
				hem.y = 0.9F;
				hem.z = -2;
				turn(hem, 0.1F, 0, 0);
				// Hands in her lap
				turn(rightArm, -0.42F + 0.015F * breath, -0.25F, 0);
				turn(rightHand, -0.75F, -0.45F, 0);
				turn(leftArm, -0.42F + 0.015F * breath, 0.25F, 0);
				turn(leftHand, -0.75F, 0.45F, 0);
			} else {
				turn(rightLeg, 0.42F * step, 0, 0);
				turn(rightShin, 0.5F * Math.max(0, step) + 0.12F * stride, 0, 0);
				turn(leftLeg, -0.42F * step, 0, 0);
				turn(leftShin, 0.5F * Math.max(0, -step) + 0.12F * stride, 0, 0);
				turn(skirt, 0.02F * stride, 0.04F * step, 0);
				second.y = 1.8F;
				second.z = 0;
				hem.y = 3.3F;
				hem.z = 0;
				turn(second, 0.03F * stride + 0.01F * breath, 0, 0.05F * step);
				turn(hem, 0.04F * stride, 0, 0.06F * Mth.cos(m.walk * 0.6662F - 0.7F) * stride);
				// Hands folded in front of her, unless she is on her way somewhere
				turn(rightArm, mix(stride, -0.24F + 0.02F * breath, -0.5F * step), mix(stride, -0.3F, 0), mix(stride, 0.02F, 0.1F));
				turn(rightHand, mix(stride, -0.62F, -0.35F), mix(stride, -0.75F, 0), 0);
				turn(leftArm, mix(stride, -0.24F + 0.02F * breath, 0.5F * step), mix(stride, 0.3F, 0), mix(stride, -0.02F, -0.1F));
				turn(leftHand, mix(stride, -0.7F, -0.35F), mix(stride, 0.75F, 0), 0);
			}

			if (m.on) {
				float beat = m.age * 0.16F * m.a;
				body.xRot = 0.1F + 0.05F * Mth.sin(beat);
				body.zRot = 0.05F * Mth.sin(beat * 0.5F);
				turn(head, 0.08F + 0.08F * Mth.sin(beat + 0.6F), 0.12F * Mth.sin(beat * 0.5F), 0.06F * Mth.sin(beat * 0.5F + 0.8F));
				// Up and down the keys, each hand for itself
				turn(rightArm, -0.62F + 0.05F * Mth.sin(beat * 1.5F), 0.12F + 0.2F * Mth.sin(beat * 0.75F), 0.06F);
				turn(rightHand, -0.92F + 0.14F * Mth.sin(beat * 3), -0.1F, 0);
				turn(leftArm, -0.62F + 0.05F * Mth.sin(beat * 1.5F + 2), -0.12F + 0.2F * Mth.sin(beat * 0.75F + 1.9F), -0.06F);
				turn(leftHand, -0.92F + 0.14F * Mth.sin(beat * 3 + 2.4F), 0.1F, 0);
				rightShin.xRot += 0.1F * Mth.sin(beat);
				leftShin.xRot += 0.1F * Mth.sin(beat + 2.2F);
			}

			float down = -(head.xRot + body.xRot);
			turn(hair, clamp(down * 0.9F, -0.5F, 0.4F) + 0.05F + 0.12F * stride + 0.015F * breath, 0, 0.03F * step);
			turn(ends, 0.06F + 0.08F * stride + 0.02F * breath, 0, 0.03F * step);
			turn(drape, hair.xRot + 0.06F + 0.03F * stride, 0, 0.03F * step);
			turn(rightLock, clamp(down, -0.6F, 0.2F) + 0.14F, 0, 0.04F);
			turn(leftLock, clamp(down, -0.6F, 0.2F) + 0.14F, 0, -0.04F);
		};
	}

	/** Where a spot on a part ends up, in the eyes of whatever the part hangs on. */
	private static float[] spot(ModelPart part, float x, float y, float z) {
		float down = y * Mth.cos(part.xRot) - z * Mth.sin(part.xRot);
		float back = y * Mth.sin(part.xRot) + z * Mth.cos(part.xRot);
		float side = x * Mth.cos(part.yRot) + back * Mth.sin(part.yRot);
		return new float[] {
			part.x + side * Mth.cos(part.zRot) - down * Mth.sin(part.zRot),
			part.y + side * Mth.sin(part.zRot) + down * Mth.cos(part.zRot),
			part.z + back * Mth.cos(part.yRot) - x * Mth.sin(part.yRot)
		};
	}

	/** Puts a fist where it is wanted, and bends the elbow to suit. roll lifts the elbow away from her side. */
	private static void reach(ModelPart arm, ModelPart hand, float[] to, float roll) {
		float x = to[0] - arm.x;
		float y = to[1] - arm.y;
		float z = to[2] - arm.z;
		float far = (float) Math.sqrt(x * x + y * y + z * z);
		// The elbow is 4.6 below the shoulder and 1.5 behind it, the fist 5 below the elbow and 1.5 in front of it.
		float bend = (float) Math.acos(clamp((far * far - 50.66F) / 50.52F, -1, 0.82F)) - 0.607F;
		float down = 4.6F + 5 * Mth.cos(bend) - 1.5F * Mth.sin(bend);
		float ahead = 5 * Mth.sin(bend) + 1.5F * Mth.cos(bend) - 1.5F;
		float side = x * Mth.cos(roll) + y * Mth.sin(roll);
		float below = y * Mth.cos(roll) - x * Mth.sin(roll);
		turn(arm, (float) (Math.atan2(ahead, down) - Math.acos(clamp(below / far, -1, 1))), (float) Math.atan2(-side, -z), roll);
		turn(hand, -bend, 0, 0);
	}

	private static void move(ModelPart part, float by, float x, float y, float z) {
		place(part, mix(by, part.x, x), mix(by, part.y, y), mix(by, part.z, z));
	}

	private static void draw(float[] hand, float by, float... to) {
		for (int i = 0; i < 3; i++) {
			hand[i] = mix(by, hand[i], to[i]);
		}
	}

	/** How far the four sides of a ruffle stand out. */
	private static void spread(ModelPart ruffle, String name, float by) {
		ruffle.getChild(name + "front").xRot = -by;
		ruffle.getChild(name + "back").xRot = by;
		ruffle.getChild(name + "right").zRot = by;
		ruffle.getChild(name + "left").zRot = -by;
	}

	static Consumer<Motion> florist(ModelPart root) {
		ModelPart figure = root.getChild("figure");
		ModelPart body = figure.getChild("body");
		ModelPart bust = body.getChild("bust");
		ModelPart head = body.getChild("head");
		ModelPart lids = head.getChild("lids");
		ModelPart tears = head.getChild("tears");
		ModelPart hair = head.getChild("back_hair");
		ModelPart hat = head.getChild("hat");
		ModelPart tails = hat.getChild("ribbon").getChild("tails");
		ModelPart rightLock = head.getChild("right_lock");
		ModelPart leftLock = head.getChild("left_lock");
		ModelPart braid = body.getChild("braid");
		ModelPart braid2 = braid.getChild("braid2");
		ModelPart braid3 = braid2.getChild("braid3");
		ModelPart braidEnd = braid3.getChild("braid_end");
		ModelPart rightArm = body.getChild("right_arm");
		ModelPart rightHand = rightArm.getChild("right_forearm");
		ModelPart leftArm = body.getChild("left_arm");
		ModelPart leftHand = leftArm.getChild("left_forearm");
		ModelPart shears = body.getChild("shears");
		ModelPart rightHalf = shears.getChild("right_half");
		ModelPart leftHalf = shears.getChild("left_half");
		ModelPart bouquet = body.getChild("bouquet");
		ModelPart skirt = figure.getChild("skirt");
		ModelPart knees = skirt.getChild("knees");
		ModelPart flare = knees.getChild("flare");
		ModelPart frill = flare.getChild("frill");
		ModelPart rightLeg = figure.getChild("right_leg");
		ModelPart leftLeg = figure.getChild("left_leg");
		return m -> {
			bust.xRot = -0.44F;
			shears.visible = !m.on;
			bouquet.visible = m.on;

			float stride = Math.min(1, m.stride);
			float breath = Mth.sin(m.age * 0.065F);
			float sway = Mth.sin(m.age * 0.04F);
			float step = Mth.cos(m.walk * 0.6662F) * stride;
			float late = Mth.cos(m.walk * 0.6662F - 0.8F) * stride;

			float twirl = m.a * Math.max(m.d, clamp(m.f, 0, 1));
			float plant = m.a - twirl;
			// Before a lunge she draws them back, and only then does she let them go. Nobody gets that much notice of a snip.
			float ahead = clamp(m.c * 3.5F, 0, 1);
			float aim = ahead * clamp(1 - Math.abs(m.b - 0.45F) / 0.45F, 0, 1);
			float thrust = mix(ahead, m.b, clamp((m.b - 0.45F) / 0.55F, 0, 1));
			float tend = m.on ? 0 : m.e;
			float keep = m.on ? 1 : 0;
			float grief = m.c * (1 - clamp(m.b * 2, 0, 1)) * (1 - m.a);
			float rush = m.c * thrust;

			// Towards her left, so that what she has in her right hand arrives first.
			turn(figure, 0, -m.f, 0);
			turn(body, 0.05F * stride, -0.16F + 0.06F * step, 0.03F);
			turn(head, m.headPitch * DEGREE, m.headYaw * DEGREE, -0.03F);

			// Across her body, ready for whoever comes too close to something
			place(shears, -0.5F, -3.8F + 0.1F * breath, -6.8F);
			turn(shears, 0.15F, 0.1F, 0.95F + 0.03F * breath + 0.05F * step);

			// Levelled at somebody, both elbows back
			lean(body, aim, 0.16F, 0, 0);
			move(shears, aim, 0, -2.2F, -6);
			lean(shears, aim, 1.5F, 0, 0);
			lean(body, thrust, 0.36F + 0.5F * rush, 0, 0);
			move(shears, thrust, 0, -5.5F, -13.5F);
			lean(shears, thrust, 1.25F - 0.5F * rush, 0, 0);

			// Into the ground with them, again and again
			float push = Mth.sin(m.age * 0.7F);
			lean(body, plant, 0.3F + 0.05F * push, 0, 0);
			move(shears, plant, 0, -1 + 1.2F * push, -11);
			lean(shears, plant, 2.65F, 0, 0);

			// Held out at arm's length, and around she goes
			lean(body, twirl, -0.1F, 0, -0.08F);
			move(shears, twirl, -13.5F, -9.5F, -1);
			lean(shears, twirl, 1.57F, 1.57F, 0.08F);

			// Held low, with the other hand free for better things
			lean(body, tend, 0.14F + 0.01F * sway, 0.1F, 0);
			move(shears, tend, -6, -1, -3.6F);
			lean(shears, tend, 2.1F, 0.6F, 0);

			// A little bored
			lean(body, keep, 0.02F, 0.05F * sway, 0.035F * sway);

			// She has let go of them, and they stand where they fell.
			lean(body, grief, 0.1F + 0.012F * sway, -0.12F, 0.05F);
			move(shears, grief, -10.5F, -1, -5);
			lean(shears, grief, 2.95F, 0.2F, 0.1F);

			float open = 0.61F * m.d;
			turn(rightHalf, 0, 0, open);
			turn(leftHalf, 0, 0, -open);
			float[] right = spot(rightHalf, -2.5F, 6.5F, -0.5F);
			float[] left = spot(leftHalf, 2.5F, 6.5F, 0.5F);
			draw(right, Math.max(tend, twirl), 0, 2.2F, 0);
			right = spot(shears, right[0], right[1], right[2]);
			left = spot(shears, left[0], left[1], left[2]);

			// Her arm goes around the front of her, and not through her.
			draw(left, twirl, 13, -10 + 0.4F * breath, -24 * (1 - twirl));
			draw(left, tend, 6, -7.6F + 0.25F * sway, -8.6F);
			place(bouquet, 4, -2.5F, -5);
			turn(bouquet, 0.1F, 0.2F, 0.5F + 0.02F * sway);
			draw(left, keep, spot(bouquet, 0, 1, -2.4F));
			// Every now and then she has a look at her gloves. There is never anything on them.
			float look = keep * (1 - m.c) * clamp(4 * Mth.sin(m.age * 0.0125F) - 2.6F, 0, 1);
			draw(right, keep, -4.9F, -0.2F, -0.9F);
			draw(right, look, -6.5F, -7.5F, -7);
			// Her knuckles at her lips, and the other arm around herself
			draw(left, grief * (1 - keep), 1.3F, -10.4F + 0.1F * sway, -6.8F);
			draw(right, grief, 1, -1.5F, -4.2F);
			float rightRoll = mix(keep * (1 - grief), 0.25F, 0.95F - 0.6F * look);
			reach(rightArm, rightHand, right, rightRoll);
			reach(leftArm, leftHand, left, -0.25F);

			// Whatever she does with the rest of her, she keeps an eye on people.
			head.xRot -= body.xRot * (0.8F * m.b + 0.4F * plant);
			head.yRot -= body.yRot;
			lean(head, grief, 0.2F + 0.02F * sway, -0.5F, 0.08F);
			head.zRot += keep * 0.05F * Mth.sin(m.age * 0.04F - 0.9F);
			lean(head, 0.7F * look, 0.25F, 0.55F, 0.08F);
			lean(head, 0.6F * tend, 0.22F, -0.12F, -0.06F);

			lids.visible = m.age % 90 < 3 || grief > 0.7F;
			tears.visible = grief > 0.7F;
			tears.y = m.age * 0.05F % 1 * 2;
			turn(hat, -0.03F, 0, 0.13F);

			float down = -(head.xRot + body.xRot);
			turn(tails, clamp(down, -0.3F, 0.8F) + 0.06F + 0.25F * stride + 0.9F * twirl + 0.03F * breath, 0, -0.12F + 0.05F * late);
			turn(hair, clamp(down * 0.6F, -0.3F, 0.3F) + 0.04F + 0.1F * stride, 0, 0.02F * step);
			turn(rightLock, clamp(down, -0.7F, 0.2F) + 0.15F, 0, 0.02F + 0.4F * twirl);
			turn(leftLock, clamp(down, -0.7F, 0.2F) + 0.15F - 0.4F * grief * (1 - keep), 0, -0.02F - 0.4F * twirl);

			if (m.on) {
				// Over her shoulder, where customers can see it
				place(braid, -3.5F, -10.9F, -2.5F);
				turn(braid, -0.42F - body.xRot, 0, 0.05F);
				turn(braid2, 0.36F, 0, -0.04F + 0.03F * sway);
				turn(braid3, 0.06F, 0, 0.04F * sway);
				turn(braidEnd, 0.03F, 0, 0.04F * sway);
			} else {
				float[] nape = spot(head, 0, -1.8F, 4.6F);
				place(braid, nape[0], nape[1], nape[2]);
				turn(braid, 0.1F - Math.min(0, body.xRot) + 0.12F * stride + 0.9F * twirl, 0.3F * twirl, 0.04F * step);
				turn(braid2, 0.06F * stride - 0.1F * body.xRot, 0, 0.05F * late - 0.15F * twirl);
				turn(braid3, 0.06F * stride - 0.4F * body.xRot, 0, 0.06F * late - 0.2F * twirl);
				turn(braidEnd, 0.06F * stride - 0.4F * body.xRot, 0, 0.06F * late - 0.2F * twirl);
			}

			float sunk = 1.2F * grief + 1.5F * m.c * m.b;
			body.y = 9.5F + sunk;
			body.z = -4 * rush;
			skirt.y = 9.5F + sunk;
			skirt.z = -4 * rush;
			turn(skirt, 0.02F * stride + 0.3F * rush, 0.05F * step - 0.4F * body.yRot * tend, 0.03F * sway * keep);
			turn(knees, 0.03F * stride, 0, 0.03F * step);
			turn(flare, 0.04F * stride, 0.25F * twirl, 0.05F * late);
			turn(frill, 0, 0.2F * twirl, 0.04F * late);
			spread(flare, "flare_", 0.5F + 0.02F * breath + 0.25F * twirl);
			spread(frill, "frill_", 0.3F + 0.02F * breath + 0.3F * twirl);
			turn(rightLeg, 0.3F * step * (1 - rush) - 0.4F * rush, 0, 0);
			turn(leftLeg, -0.3F * step * (1 - rush) + 0.5F * rush, 0, 0);
		};
	}

	/** Puts a foot down ahead of her hip and up from the floor, flat, and bends the knee to suit. sunk is how far down her hips are. */
	private static void stand(ModelPart leg, ModelPart shin, ModelPart foot, float ahead, float up, float sunk, float lean) {
		// Both halves of a leg are 5.5 long, and what is left is boot.
		float down = 11 - up - sunk;
		float far = clamp((float) Math.sqrt(ahead * ahead + down * down), 1, 10.99F);
		float bend = (float) Math.acos(far / 11);
		leg.xRot = -(float) Math.atan2(ahead, down) - bend - lean;
		shin.xRot = 2 * bend;
		foot.xRot = -leg.xRot - shin.xRot - lean;
	}

	static Consumer<Motion> nightshade(ModelPart root) {
		ModelPart figure = root.getChild("figure");
		ModelPart body = figure.getChild("body");
		ModelPart bust = body.getChild("bust");
		ModelPart head = body.getChild("head");
		ModelPart bangs = head.getChild("bangs");
		ModelPart rightLock = head.getChild("right_lock");
		ModelPart leftLock = head.getChild("left_lock");
		ModelPart hair = head.getChild("ponytail");
		ModelPart hair2 = hair.getChild("ponytail2");
		ModelPart hair3 = hair2.getChild("ponytail3");
		ModelPart rightArm = body.getChild("right_arm");
		ModelPart rightHand = rightArm.getChild("right_forearm");
		ModelPart rightSickle = rightHand.getChild("right_sickle");
		ModelPart leftArm = body.getChild("left_arm");
		ModelPart leftHand = leftArm.getChild("left_forearm");
		ModelPart leftSickle = leftHand.getChild("left_sickle");
		ModelPart scythe = body.getChild("scythe");
		ModelPart rightTail = figure.getChild("right_tail");
		ModelPart rightTail2 = rightTail.getChild("right_tail2");
		ModelPart leftTail = figure.getChild("left_tail");
		ModelPart leftTail2 = leftTail.getChild("left_tail2");
		ModelPart rightLeg = figure.getChild("right_leg");
		ModelPart rightShin = rightLeg.getChild("right_shin");
		ModelPart rightFoot = rightShin.getChild("right_foot");
		ModelPart leftLeg = figure.getChild("left_leg");
		ModelPart leftShin = leftLeg.getChild("left_shin");
		ModelPart leftFoot = leftShin.getChild("left_foot");
		return m -> {
			bust.xRot = -0.44F;
			scythe.visible = !m.on;
			rightSickle.visible = m.on && !m.seated;
			leftSickle.visible = m.on && !m.seated;

			float stride = Math.min(1, m.stride);
			float breath = Mth.sin(m.age * 0.08F);
			float sway = Mth.sin(m.age * 0.045F);
			float way = m.walk * 0.6F;
			float step = Mth.sin(way) * stride;
			float late = Mth.sin(way - 0.8F) * stride;

			float leap = m.f;
			float guard = m.d * (1 - m.a) * (1 - m.b);
			float calm = m.seated ? 0 : m.e;
			float decks = m.seated ? 1 : 0;
			float fallen = clamp(m.c * 2 - 1, 0, 1);
			float landed = clamp(m.c * 2, 0, 1) * (1 - fallen) * (1 - leap);
			// From one side to the other, and for the next one back again
			float side = m.g;
			float drawn = m.a * (1 - m.b);

			// ---- From the hips up
			float turned = -0.35F * guard - 0.3F * side * drawn + 0.35F * side * m.b;
			turn(figure, 0, turned, 0);
			turn(body, 0.05F + 0.06F * stride, 0.05F * step, 0);
			turn(head, m.headPitch * DEGREE, m.headYaw * DEGREE, 0);
			lean(body, guard, 0.14F + 0.015F * breath, -0.1F, 0);
			lean(body, calm, 0.01F * breath, 0.04F * sway, 0.05F);
			lean(body, drawn, -0.06F, -0.5F * side, 0.06F * side);
			lean(body, m.b, 0.34F, 0.65F * side, 0);
			lean(body, leap, 0.3F, 0, 0);
			lean(body, landed, 0.5F, 0, 0);
			lean(body, fallen, 0.38F + 0.03F * sway, 0.1F, 0.04F);
			// Whatever the rest of her does, she never takes her eyes off anybody.
			head.xRot -= body.xRot * (1 - fallen) * 0.8F;
			head.yRot -= (body.yRot + turned) * (1 - 0.3F * m.b);
			lean(head, 0.7F * fallen, 0.35F + 0.03F * sway, 0.1F, 0.05F);

			// ---- What she holds, and who holds it
			// Across the front of her, one end up and one end down
			place(scythe, -2, -2.6F + 0.1F * breath, -6.6F);
			turn(scythe, 0.1F, 0.1F, 0.95F);
			lean(scythe, guard, 0.05F, 0.25F, 1.1F + 0.03F * breath);
			// Upright beside her, for company
			move(scythe, calm, -8, -4.5F, -3);
			lean(scythe, calm, 0.06F, 1.35F, 0);
			// All the way back
			move(scythe, drawn, -6 * side, -5, -2.5F);
			lean(scythe, drawn, -0.95F, 0, 0.3F * side);
			// And all the way through
			move(scythe, m.b, -1.5F * side, -4.5F, -9.5F);
			lean(scythe, m.b, 1.35F, 0, 1.45F * side);
			move(scythe, leap, 0, -15, -4);
			lean(scythe, leap, -0.6F, 0, 1.57F);
			move(scythe, landed, 0, -4, -9);
			lean(scythe, landed, 0.3F, 0, 1.57F);
			// Something to hold on to
			move(scythe, fallen, -6.5F, -12, -8);
			lean(scythe, fallen, -0.3F, 1.2F, 0);
			// On her back, whenever she needs both hands for something more important
			move(scythe, decks, 0, -4, 4.8F);
			lean(scythe, decks, 0, 0, 0.75F);

			if (m.on) {
				turn(rightArm, -0.5F - 0.3F * step, 0.1F, 0.25F);
				turn(rightHand, -0.7F, 0, 0);
				turn(leftArm, -0.2F + 0.3F * step, -0.1F, -0.3F);
				turn(leftHand, -0.6F, 0, 0);
				turn(rightSickle, 1.3F, 1.57F, 0);
				turn(leftSickle, 1.3F, -1.57F, 0);
				lean(rightArm, guard, -0.95F + 0.03F * breath, -0.2F, 0.2F);
				lean(rightHand, guard, -1.15F, 0, 0);
				lean(leftArm, guard, -0.35F - 0.03F * breath, 0.2F, -0.45F);
				lean(leftHand, guard, -1.2F, 0, 0);
				// The one on that side first
				float right = side > 0 ? 1 : 0;
				lean(rightArm, drawn * right, -2.5F, 0, -0.5F);
				lean(rightHand, drawn * right, -0.9F, 0, 0);
				lean(leftArm, drawn * (1 - right), -2.5F, 0, 0.5F);
				lean(leftHand, drawn * (1 - right), -0.9F, 0, 0);
				lean(rightArm, m.b * right, -1.1F, -0.7F, 0);
				lean(rightHand, m.b * right, -0.1F, 0, 0);
				lean(leftArm, m.b * (1 - right), -1.1F, 0.7F, 0);
				lean(leftHand, m.b * (1 - right), -0.1F, 0, 0);
				// Point first
				float rightOut = Math.max(Math.max(drawn, m.b) * right, leap);
				float leftOut = Math.max(Math.max(drawn, m.b) * (1 - right), leap);
				lean(rightSickle, rightOut, 1.4F, 0, -1.57F);
				lean(leftSickle, leftOut, 1.4F, 0, 1.57F);
				lean(rightArm, leap, -2.7F, 0, -0.5F);
				lean(rightHand, leap, -0.5F, 0, 0);
				lean(leftArm, leap, -2.7F, 0, 0.5F);
				lean(leftHand, leap, -0.5F, 0, 0);
				lean(rightArm, landed, -0.8F, 0, 0.6F);
				lean(rightHand, landed, -0.3F, 0, 0);
				lean(leftArm, landed, -0.8F, 0, -0.6F);
				lean(leftHand, landed, -0.3F, 0, 0);
				lean(rightArm, fallen, -0.55F, -0.2F, 0.1F);
				lean(rightHand, fallen, -0.6F, 0, 0);
				lean(leftArm, fallen, -0.5F, 0.2F, -0.1F);
				lean(leftHand, fallen, -0.6F, 0, 0);
			} else {
				float[] right = spot(scythe, 0, 5, 0);
				float[] left = spot(scythe, 0, -3.5F, 0);
				draw(right, calm, spot(scythe, 0, -3, 0));
				draw(left, calm, 4.6F, -0.3F, -1.6F);
				draw(right, drawn, spot(scythe, 0, 4 * side, 0));
				draw(left, drawn, spot(scythe, 0, -4 * side, 0));
				draw(right, m.b, spot(scythe, 0, 2 + 2 * side, 0));
				draw(left, m.b, spot(scythe, 0, 2 - 2 * side, 0));
				draw(right, leap, spot(scythe, 0, 5, 0));
				draw(left, leap, spot(scythe, 0, -5, 0));
				draw(right, landed, spot(scythe, 0, 4, 0));
				draw(left, landed, spot(scythe, 0, -3.5F, 0));
				draw(right, fallen, spot(scythe, 0, 4, 0));
				draw(left, fallen, 3.5F, 0, -6);
				reach(rightArm, rightHand, right, 0.2F);
				reach(leftArm, leftHand, left, mix(calm, -0.2F, -0.85F));
			}
			if (m.seated) {
				// One hand on the record, and one on the knob that makes it worse
				float beat = Mth.sin(m.age * 0.5236F);
				float scratch = clamp(6 * Mth.sin(m.age * 0.03F) - 4, 0, 1) * Mth.sin(m.age * 0.9F);
				turn(body, 0.2F + 0.03F * beat, 0.06F * sway, 0.03F * Mth.sin(m.age * 0.2618F));
				head.xRot += 0.06F * beat;
				reach(rightArm, rightHand, new float[] {-4.5F + 0.4F * scratch, -2, -7.6F + 1.2F * scratch}, 0.25F);
				reach(leftArm, leftHand, new float[] {4.8F, -2 + 0.15F * beat, -7.2F}, -0.3F);
			}

			// ---- From the hips down
			float sunk = 0.25F + 0.05F * breath + 0.9F * guard + 0.5F * drawn + 1.6F * m.b + 2.6F * landed + 4.4F * fallen + 0.25F * stride;
			sunk = mix(leap, sunk, 0);
			figure.y = 9 + sunk;
			figure.z = -1.5F * m.b;
			float walk = 4.2F * step;
			float rightAhead = walk + 2.2F * guard - 2.5F * side * drawn - 3.4F * side * m.b;
			float leftAhead = -walk - 2.2F * guard + 2.5F * side * drawn + 3.4F * side * m.b;
			float rightUp = 2 * Math.max(0, Mth.cos(way)) * stride;
			float leftUp = 2 * Math.max(0, -Mth.cos(way)) * stride;
			stand(rightLeg, rightShin, rightFoot, mix(leap, rightAhead, 2.5F), mix(leap, rightUp, 4.5F), sunk, 0);
			stand(leftLeg, leftShin, leftFoot, mix(leap, leftAhead, -2), mix(leap, leftUp, 3), sunk, 0);
			rightLeg.zRot = 0.05F + 0.08F * guard + 0.12F * landed;
			leftLeg.zRot = -rightLeg.zRot;
			rightLeg.yRot = 0.12F + 0.1F * landed;
			leftLeg.yRot = -rightLeg.yRot;
			rightFoot.zRot = -rightLeg.zRot;
			leftFoot.zRot = -leftLeg.zRot;
			if (fallen > 0) {
				// Down on one knee
				lean(leftLeg, fallen, 0.25F, -0.1F, -0.05F);
				lean(leftShin, fallen, 1.35F, 0, 0);
				lean(leftFoot, fallen, 0.75F, 0, 0);
			}

			// ---- What only ever follows
			float down = -(head.xRot + body.xRot);
			turn(bangs, clamp(down * 0.5F, -0.3F, 0.1F), 0, 0.08F);
			turn(rightLock, clamp(down, -0.7F, 0.2F) + 0.12F, 0, 0.05F + 0.2F * leap);
			turn(leftLock, clamp(down, -0.7F, 0.2F) + 0.12F, 0, -0.05F - 0.2F * leap);
			float twist = 0.5F * side * (m.b - drawn);
			turn(hair, clamp(down * 0.8F, -0.6F, 0.6F) + 0.25F + 0.2F * stride + 1.1F * leap + 0.02F * breath, 0, 0.1F * late + twist);
			turn(hair2, -0.16F + 0.12F * stride + 0.25F * leap, 0, 0.12F * late + 0.6F * twist);
			turn(hair3, -0.06F + 0.1F * stride + 0.02F * sway, 0, 0.12F * late + 0.5F * twist);

			float flare = 0.1F + 0.25F * stride + 0.3F * guard + 0.35F * m.b + 1.1F * leap + 0.5F * landed + 0.55F * fallen;
			turn(rightTail, flare + 0.15F * late + 0.02F * breath, 0, 0.1F + 0.06F * guard + 0.25F * leap + 0.15F * landed);
			turn(leftTail, flare - 0.15F * late + 0.02F * breath, 0, -rightTail.zRot);
			turn(rightTail2, 0.06F + 0.15F * stride + 0.1F * late - 0.2F * landed + 0.35F * fallen, 0, 0.04F);
			turn(leftTail2, 0.06F + 0.15F * stride - 0.1F * late - 0.2F * landed + 0.35F * fallen, 0, -0.04F);
		};
	}
}
