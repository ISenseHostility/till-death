package isensehostility.tilldeath.test.stage.mixin;

import isensehostility.tilldeath.test.stage.StageWorld;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IntegratedServer.class)
public abstract class IntegratedServerMixin {
	@Inject(method = "tickServer", at = @At("RETURN"))
	private void tilldeath$ticked(CallbackInfo ci) {
		StageWorld.ticked((MinecraftServer) (Object) this);
	}
}
