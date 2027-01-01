package isensehostility.tilldeath.client;

import isensehostility.tilldeath.Song;
import isensehostility.tilldeath.creature.Musician;
import isensehostility.tilldeath.platform.Beast;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** One piece of music, for as long as it is played: on the organ, or by whatever the Florist has hidden between her roses. */
public final class HouseMusic extends AbstractTickableSoundInstance {
	/** In blocks. The same as in sounds.json. */
	private static final double EARSHOT = 64;
	private static final float FADES_BY = 0.1F;
	/** What each of them is playing. Nobody in here is kept from being forgotten together with their world. */
	private static final Map<Beast, HouseMusic> PLAYING = new WeakHashMap<>();

	private final WeakReference<Beast> musician;
	private final Song song;
	private final int began;
	private boolean isLeaving;

	private HouseMusic(Beast musician, Song song) {
		super(song.sound(), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
		this.musician = new WeakReference<>(musician);
		this.song = song;
		this.began = musician.tickCount;
		this.looping = song.goesRound();
		this.follow(musician);
	}

	/** Asked once a tick for everyone with music around them the player's side knows of. */
	public static void hear(Beast musician) {
		Song song = song(musician);
		if (song == Song.SILENCE) {
			// The music itself has noticed as well, and is gone at once.
			PLAYING.remove(musician);
			return;
		}
		Minecraft game = Minecraft.getInstance();
		if (game.player == null || game.level != musician.level() || game.options.getSoundSourceVolume(SoundSource.RECORDS) <= 0) {
			return;
		}
		double far = game.player.distanceToSqr(musician);
		if (far > (EARSHOT + 8) * (EARSHOT + 8)) {
			return;
		}

		HouseMusic playing = PLAYING.get(musician);
		if (playing == null || !playing.isStill(musician, song)) {
			if (playing != null) {
				playing.isLeaving = true;
				// Taken out first, because a map holds on to the key it has if a new one only looks the same.
				PLAYING.remove(musician);
			}
			playing = new HouseMusic(musician, song);
			PLAYING.put(musician, playing);
			game.getSoundManager().play(playing);
		}
		// One orchestra is enough.
		if (far < EARSHOT * EARSHOT && musician.tickCount % 20 == 0) {
			game.getMusicManager().stopPlaying();
		}
	}

	/** Whether this is what she is playing, and whether it can still be heard. */
	private boolean isStill(Beast musician, Song song) {
		if (this.song != song || this.isLeaving || this.isStopped() || this.musician.get() != musician) {
			return false;
		}
		// The game throws out all sounds when it loads them anew, or changes to other speakers. What has simply ended stays over.
		return !song.goesRound() || musician.tickCount - this.began < 40 || Minecraft.getInstance().getSoundManager().isActive(this);
	}

	private static Song song(Beast musician) {
		return ((Musician) musician).song();
	}

	private void follow(Beast musician) {
		this.x = musician.getX();
		this.y = musician.getY() + 1.5;
		this.z = musician.getZ();
	}

	@Override
	public void tick() {
		Beast musician = this.musician.get();
		if (musician == null || musician.isRemoved()) {
			this.isLeaving = true;
		} else {
			Song song = song(musician);
			if (song == Song.SILENCE) {
				this.stop();
				return;
			}
			this.isLeaving |= song != this.song;
			this.follow(musician);
		}
		if (this.isLeaving) {
			this.volume -= FADES_BY;
			if (this.volume <= 0) {
				this.volume = 0;
				this.stop();
			}
		}
	}
}
