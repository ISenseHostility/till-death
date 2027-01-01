package isensehostility.tilldeath.test;

import com.mojang.datafixers.util.Pair;
import isensehostility.tilldeath.platform.Game;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.phys.Vec3;

/** What the tests ask of the game that its versions answer in different ways. */
final class Props {
	private Props() {
	}

	/** The names of the rules for the time, the weather and the spawning of creatures. */
	static final List<String> RULES = List.of("advance_time", "advance_weather", "spawn_mobs");

	static BlockPos nearest(ServerLevel level, BlockPos from, int cells, String name) {
		ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, Game.id(name));
		Registry<Structure> registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		Holder<Structure> holder = registry.getOrThrow(key);
		Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), from, cells, false);
		return found == null ? null : found.getFirst();
	}

	/** What starts in the chunk of that place. */
	static <T extends StructurePiece> T piece(ServerLevel level, BlockPos at, Class<T> type) {
		return level.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS).getAllStarts().values().stream().flatMap(start -> start.getPieces().stream())
			.filter(type::isInstance).map(type::cast).findFirst().orElse(null);
	}


	static void select(ServerPlayer player, int slot) {
		player.getInventory().setSelectedSlot(slot);
	}

	static List<String> recipes(MinecraftServer server) {
		return server.getRecipeManager().getRecipes().stream().map(recipe -> recipe.id().identifier().toString()).toList();
	}

	/** Whether there is such an advancement, and whether the player has it: 0, 1 or 2. */
	static int advancement(MinecraftServer server, ServerPlayer player, String name) {
		AdvancementHolder there = server.getAdvancements().get(Game.id(name));
		return there == null ? 0 : player.getAdvancements().getOrStartProgress(there).isDone() ? 2 : 1;
	}

	/** How many of our files of one kind there are. */
	private static int files(MinecraftServer server, String folder) {
		return server.getResourceManager().listResources(folder, name -> name.getNamespace().equals("tilldeath") && name.getPath().endsWith(".json")).size();
	}

	/** Our loot tables, by name. */
	static List<String> tables(MinecraftServer server) {
		String folder = "loot_table";
		return server.getResourceManager().listResources(folder, name -> name.getNamespace().equals("tilldeath")).keySet().stream()
			.map(name -> name.getPath().substring(folder.length() + 1).replace(".json", "")).sorted().toList();
	}

	static int recipeFiles(MinecraftServer server) {
		return files(server, "recipe");
	}

	static int advancementFiles(MinecraftServer server) {
		return files(server, "advancement");
	}

	static int advancements(MinecraftServer server) {
		return (int) server.getAdvancements().getAllAdvancements().stream().filter(one -> one.id().getNamespace().equals("tilldeath")).count();
	}

	/** What the advancements are called, and what they say. */
	static List<Component> titles(MinecraftServer server) {
		List<Component> all = new ArrayList<>();
		for (AdvancementHolder one : server.getAdvancements().getAllAdvancements()) {
			if (one.id().getNamespace().equals("tilldeath") && one.value().display().isPresent()) {
				all.add(one.value().display().get().title());
				all.add(one.value().display().get().description());
			}
		}
		return all;
	}

	static void click(ServerPlayer player, Entity on) {
		player.interactOn(on, InteractionHand.MAIN_HAND, Vec3.ZERO);
	}

	/** Lets it be hurt again at once. */
	static void expose(Entity one) {
		((net.minecraft.world.entity.LivingEntity) one).damageCooldownTime = 0;
	}

	static boolean isResting(ServerPlayer player, ItemStack stack) {
		return player.getCooldowns().isOnCooldown(stack);
	}

	static boolean has(ServerPlayer player, String effect) {
		return player.getActiveEffects().stream().anyMatch(one -> one.getDescriptionId().equals("effect.minecraft." + effect));
	}

	static Mob husk(ServerLevel level) {
		return EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
	}

	static void put(Entity one, Vec3 at) {
		one.snapTo(at.x, at.y, at.z, 0, 0);
	}

	static List<ItemStack> drops(ServerLevel level, BlockState state, BlockPos pos, ServerPlayer player, ItemStack tool) {
		return Block.getDrops(state, level, pos, null, player, tool);
	}

	static List<Item> items() {
		return BuiltInRegistries.ITEM.stream().filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("tilldeath")).toList();
	}

	static List<Block> blocks() {
		return BuiltInRegistries.BLOCK.stream().filter(block -> BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("tilldeath")).toList();
	}

	static List<EntityType<?>> creatures() {
		List<EntityType<?>> all = new ArrayList<>();
		BuiltInRegistries.ENTITY_TYPE.forEach(type -> {
			if (BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("tilldeath")) {
				all.add(type);
			}
		});
		return all;
	}

	static Screen screen(Minecraft client) {
		return client.gui.screen();
	}

	/** Takes out of a shop what has just been paid for, and the change as well. */
	static void take(AbstractContainerMenu menu, int slot, ServerPlayer player) {
		menu.clicked(slot, 0, ContainerInput.PICKUP, player);
		ItemStack got = menu.getCarried();
		menu.setCarried(ItemStack.EMPTY);
		player.getInventory().add(got);
		for (int i = 0; i < slot; i++) {
			player.getInventory().add(menu.getSlot(i).remove(64));
		}
	}
}
