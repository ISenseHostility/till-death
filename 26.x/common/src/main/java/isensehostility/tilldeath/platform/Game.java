package isensehostility.tilldeath.platform;

import isensehostility.tilldeath.TillDeath;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Everything we ask of the game that its versions answer in different ways. */
public final class Game {
	private Game() {
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(TillDeath.ID, path);
	}

	static Identifier own(String path) {
		return Identifier.withDefaultNamespace(path);
	}

	/** One of the game's own blocks, by its name. For those that are not kept in the same place in every version. */
	public static Block block(String name) {
		return BuiltInRegistries.BLOCK.getValue(own(name));
	}

	public static Block chain() {
		return Blocks.IRON_CHAIN;
	}

	/** One of the game's own sounds, by its name. */
	public static SoundEvent sound(String name) {
		return SoundEvent.createVariableRangeEvent(own(name));
	}

	// The world

	public static boolean isDay(Level level) {
		return level.isBrightOutside();
	}

	/** What a world is called. */
	public static String world(Level level) {
		return level.dimension().identifier().toString();
	}

	/** The world of that name. Nothing if there is none any more. */
	public static @Nullable ServerLevel world(MinecraftServer server, String name) {
		for (ServerLevel level : server.getAllLevels()) {
			if (world(level).equals(name)) {
				return level;
			}
		}
		return null;
	}

	/** Fences, panes and stairs look at their neighbours once those have been built as well. */
	public static void joinLater(WorldGenLevel level, BlockPos pos) {
		level.getChunk(pos).markPosForPostProcessing(pos);
	}

	/** Has a chest filled from a loot table when it is first opened. */
	public static void stock(WorldGenLevel level, BlockPos pos, String table, long seed) {
		if (level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity container) {
			container.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, id(table)), seed);
		}
	}

	public static List<ItemStack> roll(ServerLevel level, String table, Vec3 where) {
		LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, where).create(LootContextParamSets.CHEST);
		return level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id(table))).getRandomItems(params);
	}

	// Creatures

	/** Puts a creature that belongs to a place there, for good. It is told about its place before the world gets to see it. */
	public static <T extends Mob> @Nullable T settle(WorldGenLevel level, EntityType<T> type, BlockPos pos, float yaw, Consumer<T> told) {
		T mob = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (mob == null) {
			return null;
		}
		mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, Mth.wrapDegrees(yaw), 0);
		mob.yBodyRot = mob.getYRot();
		mob.yHeadRot = mob.getYRot();
		mob.setPersistenceRequired();
		told.accept(mob);
		level.addFreshEntity(mob);
		return mob;
	}

	/** Takes something from one world to another. It is not the same object afterwards. */
	public static void carry(Entity entity, ServerLevel to, Vec3 spot) {
		entity.teleportTo(to, spot.x, spot.y, spot.z, Set.of(), entity.getYRot(), 0, false);
	}

	/** Keeps the place where something is from being put away for the next 15 seconds. */
	public static void stay(ServerLevel level, BlockPos pos) {
		level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(pos), 2);
	}

	public static boolean hurt(ServerLevel level, Entity target, DamageSource source, float damage) {
		return target.hurtServer(level, source, damage);
	}

	/** Tells everyone, itself included, that something has just been given a push. */
	public static void nudge(Entity entity) {
		entity.syncVelocity = true;
	}

	/** One of the game's own effects, by its name. No bubbles: whoever has it knows where it comes from. */
	public static void give(LivingEntity target, String effect, int ticks, int level) {
		BuiltInRegistries.MOB_EFFECT.get(own(effect)).ifPresent(found -> target.addEffect(new MobEffectInstance(found, ticks, level, true, false, true)));
	}

	/** Takes one of the game's own effects away again. */
	public static void cure(LivingEntity target, String effect) {
		BuiltInRegistries.MOB_EFFECT.get(own(effect)).ifPresent(target::removeEffect);
	}

	public static ServerBossEvent bossBar(LivingEntity boss, BossEvent.BossBarColor color) {
		ServerBossEvent bar = new ServerBossEvent(Mth.createInsecureUUID(boss.getRandom()), boss.getType().getDescription(), color, BossEvent.BossBarOverlay.NOTCHED_10);
		bar.setDarkenScreen(true);
		return bar;
	}

	// Players and what they hold

	/** A line above the hotbar. */
	public static void tell(ServerPlayer player, Component message) {
		player.sendOverlayMessage(message);
	}

	/** Awards one of our advancements. They use a single criterion called "done" that only code can meet. */
	public static void award(ServerPlayer player, String name) {
		AdvancementHolder advancement = player.level().getServer().getAdvancements().get(id("vows/" + name));
		if (advancement != null) {
			player.getAdvancements().award(advancement, "done");
		}
	}

	/** Whether somebody has one of our advancements. It is as good a memory as any. */
	public static boolean has(ServerPlayer player, String name) {
		AdvancementHolder advancement = player.level().getServer().getAdvancements().get(id("vows/" + name));
		return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
	}

	/** Where somebody sleeps, if that is in the Overworld. */
	public static @Nullable BlockPos bed(ServerPlayer player) {
		ServerPlayer.RespawnConfig bed = player.getRespawnConfig();
		return bed != null && bed.respawnData().globalPos().dimension() == Level.OVERWORLD ? bed.respawnData().globalPos().pos() : null;
	}

	public static void hand(ServerPlayer player, ItemStack stack) {
		// It says yes even when only a part of it has found room.
		if (!player.getInventory().add(stack) || !stack.isEmpty()) {
			player.drop(stack, false, Prediction.SERVER_ONLY);
		}
	}

	public static void use(ItemStack stack, int count, Player by) {
		if (!by.isCreative()) {
			stack.shrink(count);
		}
	}

	public static void wear(ItemStack stack, LivingEntity by, InteractionHand hand) {
		stack.hurtAndBreak(1, by, hand);
	}

	// Saved data

	public static int number(CompoundTag tag, String key) {
		return tag.getIntOr(key, 0);
	}

	public static long big(CompoundTag tag, String key) {
		return tag.getLongOr(key, 0);
	}
}
