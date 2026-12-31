package isensehostility.tilldeath.test.stage;

import com.mojang.blaze3d.platform.InputConstants;
import isensehostility.tilldeath.test.stage.mixin.KeyMappingAccess;
import java.util.function.Function;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;

/** The hands on the keyboard and the mouse. */
public final class Input {
	private final Stage stage;

	Input(Stage stage) {
		this.stage = stage;
	}

	public void holdKey(Function<Options, KeyMapping> key) {
		this.stage.runOnClient(client -> {
			InputConstants.Key bound = ((KeyMappingAccess) key.apply(client.options)).tilldeath$key();
			KeyMapping.set(bound, true);
			KeyMapping.click(bound);
		});
	}

	public void releaseKey(Function<Options, KeyMapping> key) {
		this.stage.runOnClient(client -> KeyMapping.set(((KeyMappingAccess) key.apply(client.options)).tilldeath$key(), false));
	}

	public void holdKeyFor(Function<Options, KeyMapping> key, int ticks) {
		this.holdKey(key);
		this.stage.waitTicks(ticks);
		this.releaseKey(key);
	}

	public void holdShift() {
		this.holdKey((Options options) -> options.keyShift);
	}

	public void releaseShift() {
		this.releaseKey((Options options) -> options.keyShift);
	}

	public void lookAt(float yaw, float pitch) {
		this.stage.runOnClient(client -> {
			client.player.setYRot(yaw);
			client.player.setXRot(pitch);
		});
	}
}
