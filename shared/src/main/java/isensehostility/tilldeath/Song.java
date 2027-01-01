package isensehostility.tilldeath;

import isensehostility.tilldeath.platform.Game;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;

/**
 * All the music there is. The first four change the fight with the Widow, and are played only by whoever has no choice.
 * Worlds remember them by their number, so new ones go to the end.
 */
public enum Song {
	/** The Widow mends herself. */
	REQUIEM(0xC2476B, 73),
	/** Everyone who hears it grows heavy. */
	DIRGE(0x6B7FC2, 69),
	/** The Widow does not let up. */
	TOCCATA(0xE0A24A, 64),
	/** The lights go out. */
	NOCTURNE(0x8E5BD0, 64),
	/** Evening song. What she plays when nobody makes her. */
	VESPER(0xD9A9E8, 87),
	WEDDING(0xF4E4C8, 70),
	SILENCE(0x8A8296, 0),
	/** What the Florist works to when somebody has trampled on the seedlings. */
	DEADHEADING(0x4FB8A8, 85),
	/** Her music box. It only knows the one tune. */
	POTPOURRI(0x9FD8C4, 88),
	/** What Nightshade puts on as long as nobody is fighting. */
	BELLADONNA(0xB36BFF, 112),
	/** What she fights to. Ten ticks to a beat, and she counts on it: see tools/make_music.py before touching that. */
	CURFEW(0xFF4FA3, 108);

	public static final List<Song> BATTLE = List.of(REQUIEM, DIRGE, TOCCATA, NOCTURNE);
	/** What she can be asked for at home, in the order in which her pages are turned. */
	public static final List<Song> HOME = List.of(VESPER, REQUIEM, DIRGE, TOCCATA, NOCTURNE);
	private static final Song[] ALL = values();

	public final int color;
	private final int seconds;
	private final SoundEvent sound;
	private final SoundEvent disc;

	Song(int color, int seconds) {
		this.color = color;
		this.seconds = seconds;
		this.sound = SoundEvent.createVariableRangeEvent(Game.id("music." + this.id()));
		this.disc = SoundEvent.createVariableRangeEvent(Game.id("disc." + this.id()));
	}

	public String id() {
		return this.name().toLowerCase(java.util.Locale.ROOT);
	}

	/** As she plays it: it goes round for as long as she likes. */
	public SoundEvent sound() {
		return this.sound;
	}

	/** As it is on a record, with a beginning and an end. */
	public SoundEvent disc() {
		return this.disc;
	}

	/** How long the record is. tools/make_music.py prints it. */
	public int seconds() {
		return this.seconds;
	}

	/** Whether it starts again when it is over. */
	public boolean goesRound() {
		return this != WEDDING;
	}

	public static Song of(int number) {
		return number >= 0 && number < ALL.length ? ALL[number] : SILENCE;
	}

	public Component title() {
		return Component.translatable("song.tilldeath." + this.id()).withStyle(style -> style.withColor(this.color));
	}

	/** What it does to a fight, in a few words. */
	public Component warning() {
		return Component.translatable("song.tilldeath.playing", this.title(), Component.translatable("song.tilldeath." + this.id() + ".fight"));
	}

	/** What it does for people who are fond of her. */
	public Component comfort() {
		return Component.translatable("song.tilldeath.playing", this.title(), Component.translatable("song.tilldeath." + this.id() + ".home"));
	}
}
