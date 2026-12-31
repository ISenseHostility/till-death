package isensehostility.tilldeath.test.stage.mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Newer versions start with 25 chunks at the spawn point, this one with 441. The tests are never there for long. */
@Mixin(MinecraftServer.class)
public abstract class QuickStartMixin {
	@ModifyConstant(method = "prepareLevels", constant = @Constant(intValue = 11))
	private int tilldeath$near(int radius) {
		return 3;
	}

	@ModifyConstant(method = "prepareLevels", constant = @Constant(intValue = 441))
	private int tilldeath$few(int chunks) {
		return 25;
	}
}
