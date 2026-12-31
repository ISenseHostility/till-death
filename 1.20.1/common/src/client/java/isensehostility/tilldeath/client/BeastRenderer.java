package isensehostility.tilldeath.client;

import com.mojang.blaze3d.vertex.PoseStack;
import isensehostility.tilldeath.creature.Motion;
import isensehostility.tilldeath.platform.Beast;
import isensehostility.tilldeath.platform.Game;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** Draws any of our creatures. */
public class BeastRenderer<T extends Beast & Motion.Maker> extends MobRenderer<T, BeastModel<T>> {
	private final List<ResourceLocation> skins;

	public BeastRenderer(EntityRendererProvider.Context context, Look<T> look) {
		super(context, new BeastModel<>(context.bakeLayer(TillDeathClient.layer(look)), look), look.shadow());
		this.skins = look.skins().stream().map(skin -> Game.id("textures/entity/" + skin + ".png")).toList();
		if (look.glows().stream().anyMatch(glow -> !glow.isEmpty())) {
			this.addLayer(new Glow<>(this, look.glows()));
		}
	}

	@Override
	public ResourceLocation getTextureLocation(T beast) {
		// Asked for before the model has been told anything.
		Motion motion = new Motion();
		beast.move(motion, 1);
		return this.skins.get(motion.look);
	}

	/** Their church is a dark one. They are not supposed to vanish in it. */
	@Override
	protected int getBlockLightLevel(T beast, BlockPos pos) {
		return Math.max(12, super.getBlockLightLevel(beast, pos));
	}

	/** Whatever shines by itself. */
	private static final class Glow<T extends Beast & Motion.Maker> extends RenderLayer<T, BeastModel<T>> {
		private final List<RenderType> glows;

		private Glow(RenderLayerParent<T, BeastModel<T>> parent, List<String> glows) {
			super(parent);
			this.glows = glows.stream().map(glow -> RenderType.eyes(Game.id("textures/entity/" + (glow.isEmpty() ? "none" : glow) + ".png"))).toList();
		}

		@Override
		public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T beast, float walk, float stride, float partialTick, float age, float headYaw, float headPitch) {
			if (!beast.isInvisible()) {
				RenderType glow = this.glows.get(this.getParentModel().motion.look);
				this.getParentModel().renderToBuffer(poseStack, buffers.getBuffer(glow), light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
			}
		}
	}
}
