package isensehostility.tilldeath;

import isensehostility.tilldeath.platform.Game;
import java.util.List;
import net.minecraft.sounds.SoundEvent;

/** Every sound but the music: our own, and those of the game that its versions keep in different places. */
public final class Noises {
	/** A pipe that is hit while it sounds. */
	public static final SoundEvent CHOKE = SoundEvent.createVariableRangeEvent(Game.id("organ.choke"));
	/** All the wrong keys at once. */
	public static final SoundEvent WAKE = SoundEvent.createVariableRangeEvent(Game.id("organ.wake"));
	public static final SoundEvent KEY = SoundEvent.createVariableRangeEvent(Game.id("organ.key"));
	/** A pair of shears as long as an arm */
	public static final SoundEvent SNIP = SoundEvent.createVariableRangeEvent(Game.id("shears.snip"));
	/** A rose that opens, and means it */
	public static final SoundEvent BLOOM = SoundEvent.createVariableRangeEvent(Game.id("rose.bloom"));
	public static final List<SoundEvent> OWN = List.of(CHOKE, WAKE, KEY, SNIP, BLOOM);

	public static final SoundEvent SWEEP = Game.sound("entity.player.attack.sweep");
	public static final SoundEvent WIND_UP = Game.sound("item.trident.throw");
	public static final SoundEvent DASH = Game.sound("entity.phantom.swoop");
	public static final SoundEvent WINGS = Game.sound("entity.bat.takeoff");
	public static final SoundEvent SQUEAK = Game.sound("entity.bat.ambient");
	public static final SoundEvent ROSES = Game.sound("entity.evoker.prepare_attack");
	public static final SoundEvent THORNS = Game.sound("entity.evoker_fangs.attack");
	public static final SoundEvent PLANT = Game.sound("item.crop.plant");
	public static final SoundEvent UNSHEATHE = Game.sound("item.armor.equip_chain");
	public static final SoundEvent DRINK = Game.sound("entity.witch.drink");
	public static final SoundEvent STAGGER = Game.sound("entity.ravager.stunned");
	public static final SoundEvent HURT = Game.sound("entity.witch.hurt");
	public static final SoundEvent LAUGH = Game.sound("entity.witch.celebrate");
	public static final SoundEvent GONE = Game.sound("entity.wither.death");
	public static final SoundEvent STEP = Game.sound("block.wool.step");
	public static final SoundEvent CHIME = Game.sound("block.amethyst_block.chime");
	public static final SoundEvent GIFT = Game.sound("entity.item.pickup");
	public static final SoundEvent PAGE = Game.sound("item.book.page_turn");
	public static final SoundEvent VOW = Game.sound("item.totem.use");
	public static final SoundEvent ALTAR = Game.sound("block.respawn_anchor.charge");

	private Noises() {
	}
}
