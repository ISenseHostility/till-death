package isensehostility.tilldeath.test.stage;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import isensehostility.tilldeath.test.DeathTest;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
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
		if (client.gui.screen() instanceof AccessibilityOnboardingScreen) {
			client.options.onboardAccessibility = false;
			client.gui.setScreen(new TitleScreen());
		}
		return client.gui.overlay() == null && client.gui.screen() instanceof TitleScreen;
	}

	static void setScreen(Minecraft client, Screen screen) {
		client.gui.setScreen(screen);
	}

	static void createWorld(Minecraft client, String seed) {
		client.createWorldOpenFlows().createFreshLevel(
			"stage",
			new LevelSettings("Stage", GameType.SURVIVAL, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT),
			new WorldOptions(WorldOptions.parseSeed(seed).orElseThrow(), true, false),
			WorldPresets::createNormalWorldDimensions,
			client.gui.screen()
		);
	}

	static boolean isPlaying(Minecraft client) {
		return client.level != null && client.player != null && client.gui.overlay() == null && !(client.gui.screen() instanceof LevelLoadingScreen);
	}

	static void leaveWorld(Minecraft client) {
		client.disconnectWithSavingScreen();
	}

	static void toggleGui(Minecraft client) {
		client.gui.hud.toggle();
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
			client.gameRenderer.update(DeltaTracker.ONE);
			client.gameRenderer.extract(DeltaTracker.ONE, true);
			client.gameRenderer.render();
			RenderSystem.getDevice().createCommandEncoder().submit();
			Path file = client.gameDirectory.toPath().resolve("screenshots").resolve(name + ".png");
			Files.createDirectories(file.getParent());
			Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
				try (image) {
					image.writeToFile(file);
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
			});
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
		client.gameRenderer.resize(width, height);
	}
}
