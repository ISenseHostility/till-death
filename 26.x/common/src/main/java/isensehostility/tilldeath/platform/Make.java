package isensehostility.tilldeath.platform;

import isensehostility.tilldeath.land.CathedralStructure;
import isensehostility.tilldeath.land.ClubStructure;
import isensehostility.tilldeath.land.GreenhouseStructure;
import java.util.Collection;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

/** Puts new things together the way this version of the game wants it. */
public final class Make {
	private Make() {
	}

	private static <T> ResourceKey<T> key(ResourceKey<Registry<T>> registry, String name) {
		return ResourceKey.create(registry, Game.id(name));
	}

	/** The properties of a block that feels like one of the game's own. */
	public static BlockBehaviour.Properties like(String name, Block other) {
		return BlockBehaviour.Properties.ofFullCopy(other).setId(key(Registries.BLOCK, name));
	}

	public static Block stairs(Block of, BlockBehaviour.Properties properties) {
		return new StairBlock(of.defaultBlockState(), properties) { };
	}

	/** Stained glass that looks as if there were light behind it. */
	public static Block glass(BlockBehaviour.Properties properties) {
		return new TransparentBlock(properties.emissiveRendering(state -> true)) { };
	}

	/** Seen as if it were in full light, for as long as it gives any. */
	public static BlockBehaviour.Properties bright(BlockBehaviour.Properties properties, Predicate<BlockState> when) {
		return properties.emissiveRendering(when::test);
	}

	/** Nothing a piston could do anything about. */
	public static BlockBehaviour.Properties fixed(BlockBehaviour.Properties properties) {
		return properties.pushReaction(PushReaction.IMMOVEABLE);
	}

	/** Glass that one can see through. */
	public static Block pane(BlockBehaviour.Properties properties) {
		return new TransparentBlock(properties) { };
	}

	public static Item.Properties item(String name) {
		return new Item.Properties().setId(key(Registries.ITEM, name));
	}

	/** The properties of something to put on one's head. Earlier versions ask the item itself, see {@link Finery}. */
	public static Item.Properties worn(Item.Properties properties) {
		return properties.equippable(EquipmentSlot.HEAD);
	}

	public static Item blockItem(String name, Block block) {
		return new BlockItem(block, item(name).useBlockDescriptionPrefix());
	}

	/** Something for a jukebox. From 1.21 on, what is on it is written down in data/tilldeath/jukebox_song. */
	public static Item disc(String name, String song, SoundEvent sound, int seconds) {
		return new Item(item(name).stacksTo(1).rarity(Rarity.RARE).jukeboxPlayable(ResourceKey.create(Registries.JUKEBOX_SONG, Game.id(song))));
	}

	public static Item egg(String name, EntityType<? extends Mob> type) {
		return new SpawnEggItem(item(name).spawns(type).dispensed(DispenseBehaviorIds.SPAWN_EGG));
	}

	public static <T extends Entity> EntityType<T> creature(Map<String, EntityType<?>> into, String name, EntityType.EntityFactory<T> maker, MobCategory category, float wide, float high, float eyes, int range) {
		EntityType.Builder<T> builder = EntityType.Builder.of(maker, category).sized(wide, high).clientTrackingRange(range).fireImmune();
		builder.eyeHeight(eyes);
		EntityType<T> type = builder.build(key(Registries.ENTITY_TYPE, name));
		into.put(name, type);
		return type;
	}

	public static void structures(Registrar to) {
		to.put(Registries.STRUCTURE_TYPE, "cathedral", CathedralStructure.TYPE);
		to.put(Registries.STRUCTURE_TYPE, "greenhouse", GreenhouseStructure.TYPE);
		to.put(Registries.STRUCTURE_TYPE, "club", ClubStructure.TYPE);
	}

	public static CreativeModeTab tab(CreativeModeTab.Builder builder, String title, Supplier<Item> icon, Collection<Item> items) {
		return builder.title(Component.translatable(title)).icon(() -> new ItemStack(icon.get())).displayItems((parameters, output) -> items.forEach(output::accept)).build();
	}
}
