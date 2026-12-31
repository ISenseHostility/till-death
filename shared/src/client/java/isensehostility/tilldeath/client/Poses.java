package isensehostility.tilldeath.client;

import isensehostility.tilldeath.creature.Motion;
import java.util.function.Consumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * How the two of them move. Each of these takes hold of a model once, and from then on bends it to one moment after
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
}
