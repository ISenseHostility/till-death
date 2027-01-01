package isensehostility.tilldeath.client;

import com.mojang.blaze3d.vertex.PoseStack;
import isensehostility.tilldeath.creature.Motion;
import isensehostility.tilldeath.platform.Beast;
import isensehostility.tilldeath.platform.Game;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

/** Draws any of our creatures. */
public class BeastRenderer<T extends Beast & Motion.Maker> extends MobRenderer<T, BeastState, BeastModel> {
	private final List<Identifier> skins;

	public BeastRenderer(EntityRendererProvider.Context context, Look<T> look) {
		super(context, new BeastModel(context.bakeLayer(TillDeathClient.layer(look)), look), look.shadow());
		this.skins = look.skins().stream().map(skin -> Game.id("textures/entity/" + skin + ".png")).toList();
		if (look.glows().stream().anyMatch(glow -> !glow.isEmpty())) {
			this.addLayer(new Glow(this, look.glows()));
		}
	}

	@Override
	public Identifier getTextureLocation(BeastState state) {
		return this.skins.get(state.motion.look);
	}

	@Override
	public BeastState createRenderState() {
		return new BeastState();
	}

	@Override
	public void extractRenderState(T beast, BeastState state, float partialTick) {
		super.extractRenderState(beast, state, partialTick);
		state.motion.age = state.ageInTicks;
		state.motion.walk = state.walkAnimationPos;
		state.motion.stride = state.walkAnimationSpeed;
		state.motion.headYaw = state.yRot;
		state.motion.headPitch = state.xRot;
		beast.move(state.motion, partialTick);
	}

	/** What they hold reaches further than they do, and can still be seen when the rest of them cannot. */
	@Override
	protected AABB getBoundingBoxForCulling(T beast, float partialTick) {
		return super.getBoundingBoxForCulling(beast, partialTick).inflate(1.6, 0.8, 1.6);
	}

	/** Their church is a dark one. They are not supposed to vanish in it. */
	@Override
	protected int getBlockLightLevel(T beast, BlockPos pos) {
		return Math.max(12, super.getBlockLightLevel(beast, pos));
	}

	/** Whatever shines by itself. */
	private static final class Glow extends RenderLayer<BeastState, BeastModel> {
		private final List<RenderType> glows;

		private Glow(RenderLayerParent<BeastState, BeastModel> parent, List<String> glows) {
			super(parent);
			this.glows = glows.stream().map(glow -> RenderTypes.eyes(Game.id("textures/entity/" + (glow.isEmpty() ? "none" : glow + "_lit") + ".png"))).toList();
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, BeastState state, float yRot, float xRot) {
			if (!state.isInvisible) {
				collector.order(1).submitModel(this.getParentModel(), state, poseStack, this.glows.get(state.motion.look), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
			}
		}
	}
}
