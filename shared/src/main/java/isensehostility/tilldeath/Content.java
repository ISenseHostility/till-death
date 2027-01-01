package isensehostility.tilldeath;

import isensehostility.tilldeath.block.AltarBlock;
import isensehostility.tilldeath.block.CandelabraBlock;
import isensehostility.tilldeath.block.CreepingRose;
import isensehostility.tilldeath.block.DanceFloor;
import isensehostility.tilldeath.block.FlowerStall;
import isensehostility.tilldeath.block.Neon;
import isensehostility.tilldeath.block.NeonSign;
import isensehostility.tilldeath.block.NeonTube;
import isensehostility.tilldeath.block.OrganBlock;
import isensehostility.tilldeath.block.PipeBlock;
import isensehostility.tilldeath.block.PottingTable;
import isensehostility.tilldeath.block.PrizeRose;
import isensehostility.tilldeath.block.Speaker;
import isensehostility.tilldeath.block.Turntable;
import isensehostility.tilldeath.block.VelvetCurtain;
import isensehostility.tilldeath.creature.Florist;
import isensehostility.tilldeath.creature.Nightshade;
import isensehostility.tilldeath.creature.Organist;
import isensehostility.tilldeath.creature.Widow;
import isensehostility.tilldeath.item.FloristsShears;
import isensehostility.tilldeath.item.Invitation;
import isensehostility.tilldeath.item.Keepsake;
import isensehostility.tilldeath.item.Parasol;
import isensehostility.tilldeath.item.PhoneNumber;
import isensehostility.tilldeath.item.PlatformBoots;
import isensehostility.tilldeath.item.RoseCrown;
import isensehostility.tilldeath.item.Sickle;
import isensehostility.tilldeath.item.WeddingBand;
import isensehostility.tilldeath.item.WidowsScythe;
import isensehostility.tilldeath.land.CathedralPiece;
import isensehostility.tilldeath.land.ClubPiece;
import isensehostility.tilldeath.land.GreenhousePiece;
import isensehostility.tilldeath.platform.Flower;
import isensehostility.tilldeath.platform.Game;
import isensehostility.tilldeath.platform.Make;
import isensehostility.tilldeath.platform.Registrar;
import java.util.ArrayList;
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
import net.minecraft.world.level.Level;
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
	public static Block WROUGHT_IRON;
	public static Block WROUGHT_IRON_STAIRS;
	public static Block WROUGHT_IRON_SLAB;
	public static Block GREENHOUSE_GLASS;
	public static Block GHOST_ORCHID;
	public static Block BAT_FLOWER;
	public static Block BLEEDING_HEART;
	public static Block SPIDER_LILY;
	public static Block PRIZE_ROSE;
	public static Block CREEPING_ROSE;
	public static Block POTTING_TABLE;
	public static Block FLOWER_STALL;
	public static Block DANCE_FLOOR;
	public static Block NEON_TUBE;
	public static Block NEON_SIGN;
	public static Block VELVET_CURTAIN;
	public static Block SPEAKER;
	public static Block TURNTABLE;
	/** What only the Florist grows. */
	public static final List<Block> FLOWERS = new ArrayList<>();
	/** Each of these in a pot. */
	public static final List<Block> POTS = new ArrayList<>();

	public static Item SCYTHE;
	public static Item PARASOL;
	public static Item WIDOWS_RING;
	public static Item WEDDING_BAND;
	public static Item INVITATION;
	public static Item SHEARS;
	public static Item ROSE_CROWN;
	public static Item COMPLAINT;
	public static Item SICKLE;
	public static Item PLATFORM_BOOTS;
	public static Item PHONE_NUMBER;
	public static Item FLYER;

	public static EntityType<Widow> WIDOW;
	public static EntityType<Organist> ORGANIST;
	public static EntityType<Florist> FLORIST;
	public static EntityType<Nightshade> NIGHTSHADE;

	public static final StructurePieceType CATHEDRAL_PIECE = (context, tag) -> new CathedralPiece(tag);
	public static final StructurePieceType GREENHOUSE_PIECE = (context, tag) -> new GreenhousePiece(tag);
	public static final StructurePieceType CLUB_PIECE = (context, tag) -> new ClubPiece(tag);

	private static final Map<String, Block> BLOCKS = new LinkedHashMap<>();
	/** Blocks nobody can carry around. */
	private static final Map<String, Block> BARE = new LinkedHashMap<>();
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
			Noises.OWN.forEach((name, sound) -> to.put(Registries.SOUND_EVENT, name, sound));
		} else if (registry.equals(Registries.BLOCK)) {
			blocks(to);
			BLOCKS.forEach((name, block) -> to.put(Registries.BLOCK, name, block));
			BARE.forEach((name, block) -> to.put(Registries.BLOCK, name, block));
		} else if (registry.equals(Registries.ENTITY_TYPE)) {
			creatures();
			CREATURES.forEach((name, type) -> to.put(Registries.ENTITY_TYPE, name, type));
		} else if (registry.equals(Registries.ITEM)) {
			items();
			ITEMS.forEach((name, item) -> to.put(Registries.ITEM, name, item));
		} else if (registry.equals(Registries.STRUCTURE_PIECE)) {
			to.put(Registries.STRUCTURE_PIECE, "cathedral", CATHEDRAL_PIECE);
			to.put(Registries.STRUCTURE_PIECE, "greenhouse", GREENHOUSE_PIECE);
			to.put(Registries.STRUCTURE_PIECE, "club", CLUB_PIECE);
		} else if (registry.equals(Registries.STRUCTURE_TYPE)) {
			Make.structures(to);
		} else if (registry.equals(Registries.CREATIVE_MODE_TAB)) {
			to.put(Registries.CREATIVE_MODE_TAB, "till_death", Make.tab(to.tab(), "itemGroup.tilldeath", () -> WIDOWS_RING, ITEMS.values()));
		}
	}

	public static void attributes(BiConsumer<EntityType<? extends LivingEntity>, AttributeSupplier.Builder> to) {
		to.accept(WIDOW, Widow.createAttributes());
		to.accept(ORGANIST, Organist.createAttributes());
		to.accept(FLORIST, Florist.createAttributes());
		to.accept(NIGHTSHADE, Nightshade.createAttributes());
	}

	private static Block block(String name, Block like, Function<BlockBehaviour.Properties, Block> maker) {
		Block block = maker.apply(Make.like(name, like));
		BLOCKS.put(name, block);
		return block;
	}

	private static Block flower(Registrar to, String name, String effect, int seconds, int light) {
		Block flower = block(name, Blocks.ALLIUM, p -> new Flower(p.lightLevel(state -> light), effect, seconds));
		Block pot = to.pot(name, flower, Make.like("potted_" + name, Blocks.POTTED_ALLIUM).lightLevel(state -> light));
		BARE.put("potted_" + name, pot);
		FLOWERS.add(flower);
		POTS.add(pot);
		return flower;
	}

	private static Item item(String name, Function<Item.Properties, Item> maker) {
		Item item = maker.apply(Make.item(name));
		ITEMS.put(name, item);
		return item;
	}

	private static void blocks(Registrar to) {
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
		WROUGHT_IRON = block("wrought_iron", Blocks.IRON_BLOCK, p -> new Block(p.strength(3, 6)));
		WROUGHT_IRON_STAIRS = block("wrought_iron_stairs", Blocks.IRON_BLOCK, p -> Make.stairs(WROUGHT_IRON, p.strength(3, 6)));
		WROUGHT_IRON_SLAB = block("wrought_iron_slab", Blocks.IRON_BLOCK, p -> new SlabBlock(p.strength(3, 6)));
		GREENHOUSE_GLASS = block("greenhouse_glass", Blocks.GLASS, p -> Make.pane(p.strength(0.6F, 3)));
		GHOST_ORCHID = flower(to, "ghost_orchid", "glowing", 10, 8);
		BAT_FLOWER = flower(to, "bat_flower", "night_vision", 15, 0);
		BLEEDING_HEART = flower(to, "bleeding_heart", "regeneration", 7, 0);
		SPIDER_LILY = flower(to, "spider_lily", "poison", 8, 0);
		PRIZE_ROSE = block("prize_rose", Blocks.LANTERN, p -> new PrizeRose(p.noOcclusion().explosionResistance(1200).lightLevel(state -> state.getValue(PrizeRose.CUT) ? 0 : 9)));
		POTTING_TABLE = block("potting_table", Blocks.DARK_OAK_PLANKS, p -> new PottingTable(p.noOcclusion()));
		FLOWER_STALL = block("flower_stall", Blocks.DARK_OAK_PLANKS, p -> new FlowerStall(Make.fixed(p.noOcclusion().explosionResistance(1200).lightLevel(state -> 8))));
		DANCE_FLOOR = block("dance_floor", Blocks.REDSTONE_LAMP, p -> new DanceFloor(Make.bright(p.strength(1.5F, 6).isValidSpawn((state, level, pos, type) -> false).lightLevel(DanceFloor::glow), state -> DanceFloor.glow(state) > 0)));
		NEON_TUBE = block("neon_tube", Blocks.GLASS, p -> new NeonTube(Make.bright(p.lightLevel(state -> state.getValue(Neon.LIT) ? 12 : 0), state -> state.getValue(Neon.LIT))));
		NEON_SIGN = block("neon_sign", Blocks.GLASS, p -> new NeonSign(Make.bright(p.lightLevel(state -> state.getValue(Neon.LIT) ? 10 : 0), state -> state.getValue(Neon.LIT))));
		VELVET_CURTAIN = block("velvet_curtain", Game.block("black_wool"), p -> new VelvetCurtain(p.noOcclusion()));
		SPEAKER = block("speaker", Blocks.NOTE_BLOCK, Speaker::new);
		TURNTABLE = block("turntable", Blocks.JUKEBOX, p -> new Turntable(p.noOcclusion()));
		CREEPING_ROSE = new CreepingRose(Make.like("creeping_rose", Blocks.WITHER_ROSE).replaceable().noLootTable());
		BARE.put("creeping_rose", CREEPING_ROSE);
	}

	private static void creatures() {
		WIDOW = Make.creature(CREATURES, "widow", Widow::new, MobCategory.MONSTER, 0.7F, 2.1F, 1.85F, 10);
		ORGANIST = Make.creature(CREATURES, "organist", Organist::new, MobCategory.MISC, 0.6F, 1.95F, 1.7F, 10);
		FLORIST = Make.creature(CREATURES, "florist", Florist::new, MobCategory.MISC, 0.65F, 2.05F, 1.8F, 10);
		NIGHTSHADE = Make.creature(CREATURES, "nightshade", Nightshade::new, MobCategory.MISC, 0.65F, 2.2F, 1.9F, 10);
	}

	private static void items() {
		BLOCKS.forEach((name, block) -> ITEMS.put(name, Make.blockItem(name, block)));
		SCYTHE = item("widows_scythe", p -> new WidowsScythe(p.durability(1310).rarity(Rarity.EPIC).fireResistant()));
		PARASOL = item("lace_parasol", p -> new Parasol(p.durability(432)));
		WIDOWS_RING = item("widows_ring", p -> new Keepsake(p.stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
		WEDDING_BAND = item("wedding_band", p -> new WeddingBand(p.durability(WeddingBand.RESTS).rarity(Rarity.EPIC).fireResistant()));
		INVITATION = item("funeral_invitation", p -> new Invitation(p.stacksTo(16).rarity(Rarity.UNCOMMON), Invitation.CATHEDRALS, Level.END));
		SHEARS = item("florists_shears", p -> new FloristsShears(p.durability(1310).rarity(Rarity.EPIC).fireResistant()));
		ROSE_CROWN = item("wither_rose_crown", p -> new RoseCrown(Make.worn(p.stacksTo(1).rarity(Rarity.RARE))));
		COMPLAINT = item("letter_of_complaint", p -> new Invitation(p.stacksTo(16).rarity(Rarity.UNCOMMON), Invitation.GREENHOUSES, Level.NETHER));
		SICKLE = item("nightshades_sickle", p -> new Sickle(p.durability(1310).rarity(Rarity.EPIC).fireResistant()));
		PLATFORM_BOOTS = item("platform_boots", p -> new PlatformBoots(p.rarity(Rarity.EPIC).fireResistant()));
		PHONE_NUMBER = item("phone_number", p -> new PhoneNumber(p.stacksTo(16).rarity(Rarity.RARE)));
		FLYER = item("club_flyer", p -> new Invitation(p.stacksTo(16).rarity(Rarity.UNCOMMON), Invitation.CLUBS, Level.OVERWORLD));
		for (Song song : Song.values()) {
			if (song != Song.SILENCE) {
				ITEMS.put("music_disc_" + song.id(), Make.disc("music_disc_" + song.id(), song.id(), song.disc(), song.seconds()));
			}
		}
		ITEMS.put("widow_spawn_egg", Make.egg("widow_spawn_egg", WIDOW));
		ITEMS.put("organist_spawn_egg", Make.egg("organist_spawn_egg", ORGANIST));
		ITEMS.put("florist_spawn_egg", Make.egg("florist_spawn_egg", FLORIST));
		ITEMS.put("nightshade_spawn_egg", Make.egg("nightshade_spawn_egg", NIGHTSHADE));
	}

	public static Item disc(Song song) {
		return ITEMS.get("music_disc_" + song.id());
	}
}
