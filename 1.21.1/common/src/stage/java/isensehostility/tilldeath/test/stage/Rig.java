package isensehostility.tilldeath.test.stage;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import isensehostility.tilldeath.test.DeathTest;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** The parts of the stage that every version of the game does differently. */
final class Rig {
	private Rig() {
	}

	static Stage.Script script() {
		return new DeathTest();
	}

	static boolean isReady(Minecraft client) {
		if (client.screen instanceof AccessibilityOnboardingScreen) {
			client.options.onboardAccessibility = false;
			client.setScreen(new TitleScreen());
		}
		return client.getOverlay() == null && client.screen instanceof TitleScreen;
	}

	static void setScreen(Minecraft client, Screen screen) {
		client.setScreen(screen);
	}

	static void createWorld(Minecraft client, String seed) {
		client.createWorldOpenFlows().createFreshLevel(
			"stage",
			new LevelSettings("Stage", GameType.SURVIVAL, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
			new WorldOptions(WorldOptions.parseSeed(seed).orElseThrow(), true, false),
			WorldPresets::createNormalWorldDimensions,
			client.screen
		);
	}

	static boolean isPlaying(Minecraft client) {
		return client.level != null && client.player != null && client.getOverlay() == null && client.screen == null;
	}

	static void leaveWorld(Minecraft client) {
		client.level.disconnect();
		client.disconnect();
		client.setScreen(new TitleScreen());
	}

	static void toggleGui(Minecraft client) {
		client.options.hideGui = !client.options.hideGui;
	}

	static boolean hasDrawnAll(Minecraft client) {
		return client.levelRenderer.hasRenderedAllSections();
	}

	static Path photograph(Minecraft client, String name, int width, int height) {
		Window window = client.getWindow();
		int realWidth = window.getWidth();
		int realHeight = window.getHeight();
		size(client, width, height);
		try {
			client.getMainRenderTarget().bindWrite(true);
			client.noRender = false;
			client.gameRenderer.render(DeltaTracker.ONE, true);
			Path file = client.gameDirectory.toPath().resolve("screenshots").resolve(name + ".png");
			Files.createDirectories(file.getParent());
			try (NativeImage image = Screenshot.takeScreenshot(client.getMainRenderTarget())) {
				image.writeToFile(file);
			}
			return file;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} finally {
			size(client, realWidth, realHeight);
		}
	}

	private static void size(Minecraft client, int width, int height) {
		client.getWindow().setWidth(width);
		client.getWindow().setHeight(height);
		client.getMainRenderTarget().resize(width, height, Minecraft.ON_OSX);
		client.gameRenderer.resize(width, height);
	}
}
