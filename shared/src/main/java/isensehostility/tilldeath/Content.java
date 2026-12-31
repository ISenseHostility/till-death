package isensehostility.tilldeath;

import isensehostility.tilldeath.block.AltarBlock;
import isensehostility.tilldeath.block.CandelabraBlock;
import isensehostility.tilldeath.block.OrganBlock;
import isensehostility.tilldeath.block.PipeBlock;
import isensehostility.tilldeath.creature.Organist;
import isensehostility.tilldeath.creature.Widow;
import isensehostility.tilldeath.item.Invitation;
import isensehostility.tilldeath.item.Keepsake;
import isensehostility.tilldeath.item.Parasol;
import isensehostility.tilldeath.item.WeddingBand;
import isensehostility.tilldeath.item.WidowsScythe;
import isensehostility.tilldeath.land.CathedralPiece;
import isensehostility.tilldeath.platform.Make;
import isensehostility.tilldeath.platform.Registrar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Everything the mod adds to the game's registries. */
public final class Content {
	/** In the order in which they have to be filled: later ones need earlier ones. */
	public static final List<ResourceKey<? extends Registry<?>>> REGISTRIES = List.of(
		Registries.SOUND_EVENT, Registries.BLOCK, Registries.ENTITY_TYPE, Registries.ITEM, Registries.STRUCTURE_PIECE, Registries.STRUCTURE_TYPE, Registries.CREATIVE_MODE_TAB
	);

	public static Block BRICKS;
	public static Block BRICK_STAIRS;
	public static Block BRICK_SLAB;
	public static Block BRICK_WALL;
	public static Block CRACKED_BRICKS;
	public static Block CHISELED_BRICKS;
	public static Block PILLAR;
	public static Block TILES;
	public static Block ROSE_GLASS;
	public static Block VESPER_GLASS;
	public static Block CANDELABRA;
	public static Block ORGAN;
	public static Block ORGAN_PIPE;
	public static Block ALTAR;

	public static Item SCYTHE;
	public static Item PARASOL;
	public static Item WIDOWS_RING;
	public static Item WEDDING_BAND;
	public static Item INVITATION;

	public static EntityType<Widow> WIDOW;
	public static EntityType<Organist> ORGANIST;

	public static final StructurePieceType CATHEDRAL_PIECE = (context, tag) -> new CathedralPiece(tag);

	private static final Map<String, Block> BLOCKS = new LinkedHashMap<>();
	private static final Map<String, Item> ITEMS = new LinkedHashMap<>();
	private static final Map<String, EntityType<?>> CREATURES = new LinkedHashMap<>();

	private Content() {
	}

	/** Fills one registry, at the moment the game is ready for it. */
	public static void register(ResourceKey<? extends Registry<?>> registry, Registrar to) {
		if (registry.equals(Registries.SOUND_EVENT)) {
			for (Song song : Song.values()) {
				if (song != Song.SILENCE) {
					to.put(Registries.SOUND_EVENT, "music." + song.id(), song.sound());
					to.put(Registries.SOUND_EVENT, "disc." + song.id(), song.disc());
				}
			}
			to.put(Registries.SOUND_EVENT, "organ.choke", Noises.CHOKE);
			to.put(Registries.SOUND_EVENT, "organ.wake", Noises.WAKE);
			to.put(Registries.SOUND_EVENT, "organ.key", Noises.KEY);
		} else if (registry.equals(Registries.BLOCK)) {
			blocks();
			BLOCKS.forEach((name, block) -> to.put(Registries.BLOCK, name, block));
		} else if (registry.equals(Registries.ENTITY_TYPE)) {
			creatures();
			CREATURES.forEach((name, type) -> to.put(Registries.ENTITY_TYPE, name, type));
		} else if (registry.equals(Registries.ITEM)) {
			items();
			ITEMS.forEach((name, item) -> to.put(Registries.ITEM, name, item));
		} else if (registry.equals(Registries.STRUCTURE_PIECE)) {
			to.put(Registries.STRUCTURE_PIECE, "cathedral", CATHEDRAL_PIECE);
		} else if (registry.equals(Registries.STRUCTURE_TYPE)) {
			Make.structures(to, "cathedral");
		} else if (registry.equals(Registries.CREATIVE_MODE_TAB)) {
			to.put(Registries.CREATIVE_MODE_TAB, "till_death", Make.tab(to.tab(), "itemGroup.tilldeath", () -> WIDOWS_RING, ITEMS.values()));
		}
	}

	public static void attributes(BiConsumer<EntityType<? extends LivingEntity>, AttributeSupplier.Builder> to) {
		to.accept(WIDOW, Widow.createAttributes());
		to.accept(ORGANIST, Organist.createAttributes());
	}

	private static Block block(String name, Block like, Function<BlockBehaviour.Properties, Block> maker) {
		Block block = maker.apply(Make.like(name, like));
		BLOCKS.put(name, block);
		return block;
	}

	private static Item item(String name, Function<Item.Properties, Item> maker) {
		Item item = maker.apply(Make.item(name));
		ITEMS.put(name, item);
		return item;
	}

	private static void blocks() {
		BRICKS = block("mourning_bricks", Blocks.POLISHED_BLACKSTONE_BRICKS, Block::new);
		BRICK_STAIRS = block("mourning_brick_stairs", Blocks.POLISHED_BLACKSTONE_BRICKS, p -> Make.stairs(BRICKS, p));
		BRICK_SLAB = block("mourning_brick_slab", Blocks.POLISHED_BLACKSTONE_BRICKS, SlabBlock::new);
		BRICK_WALL = block("mourning_brick_wall", Blocks.POLISHED_BLACKSTONE_BRICKS, p -> new WallBlock(p.forceSolidOn()));
		CRACKED_BRICKS = block("cracked_mourning_bricks", Blocks.POLISHED_BLACKSTONE_BRICKS, Block::new);
		CHISELED_BRICKS = block("chiseled_mourning_bricks", Blocks.POLISHED_BLACKSTONE_BRICKS, Block::new);
		PILLAR = block("mourning_pillar", Blocks.POLISHED_BLACKSTONE_BRICKS, RotatedPillarBlock::new);
		TILES = block("mourning_tiles", Blocks.POLISHED_BLACKSTONE_BRICKS, Block::new);
		ROSE_GLASS = block("rose_glass", Blocks.GLASS, p -> Make.glass(p.lightLevel(state -> 7)));
		VESPER_GLASS = block("vesper_glass", Blocks.GLASS, p -> Make.glass(p.lightLevel(state -> 7)));
		CANDELABRA = block("candelabra", Blocks.LANTERN, p -> new CandelabraBlock(p.noOcclusion().lightLevel(state -> 14)));
		ORGAN = block("organ", Blocks.DARK_OAK_PLANKS, p -> new OrganBlock(p.noOcclusion()));
		ORGAN_PIPE = block("organ_pipe", Blocks.IRON_BLOCK, p -> new PipeBlock(p.strength(3, 6).noOcclusion().lightLevel(state -> state.getValue(PipeBlock.SOUNDING) ? 11 : 0)));
		ALTAR = block("mourning_altar", Blocks.POLISHED_BLACKSTONE_BRICKS, p -> new AltarBlock(p.noOcclusion().lightLevel(state -> 5)));
	}

	private static void creatures() {
		WIDOW = Make.creature(CREATURES, "widow", Widow::new, MobCategory.MONSTER, 0.7F, 2.1F, 1.85F, 10);
		ORGANIST = Make.creature(CREATURES, "organist", Organist::new, MobCategory.MISC, 0.6F, 1.95F, 1.7F, 10);
	}

	private static void items() {
		BLOCKS.forEach((name, block) -> ITEMS.put(name, Make.blockItem(name, block)));
		SCYTHE = item("widows_scythe", p -> new WidowsScythe(p.durability(1310).rarity(Rarity.EPIC).fireResistant()));
		PARASOL = item("lace_parasol", p -> new Parasol(p.durability(432)));
		WIDOWS_RING = item("widows_ring", p -> new Keepsake(p.stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
		WEDDING_BAND = item("wedding_band", p -> new WeddingBand(p.durability(WeddingBand.RESTS).rarity(Rarity.EPIC).fireResistant()));
		INVITATION = item("funeral_invitation", p -> new Invitation(p.stacksTo(16).rarity(Rarity.UNCOMMON)));
		for (Song song : Song.values()) {
			if (song != Song.SILENCE) {
				ITEMS.put("music_disc_" + song.id(), Make.disc("music_disc_" + song.id(), song.id(), song.disc(), song.seconds()));
			}
		}
		ITEMS.put("widow_spawn_egg", Make.egg("widow_spawn_egg", WIDOW));
		ITEMS.put("organist_spawn_egg", Make.egg("organist_spawn_egg", ORGANIST));
	}
}
