package isensehostility.tilldeath.client;

import isensehostility.tilldeath.Song;
import isensehostility.tilldeath.creature.Organist;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** One piece of music, for as long as one Organist plays it. It comes from where she sits. */
public final class OrganMusic extends AbstractTickableSoundInstance {
	/** In blocks. The same as in sounds.json. */
	private static final double EARSHOT = 64;
	private static final float FADES_BY = 0.1F;
	/** What each of them is playing. Nobody in here is kept from being forgotten together with their world. */
	private static final Map<Organist, OrganMusic> PLAYING = new WeakHashMap<>();

	private final WeakReference<Organist> organist;
	private final Song song;
	private final int began;
	private boolean isLeaving;

	private OrganMusic(Organist organist, Song song) {
		super(song.sound(), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
		this.organist = new WeakReference<>(organist);
		this.song = song;
		this.began = organist.tickCount;
		this.looping = song.goesRound();
		this.follow(organist);
	}

	/** Asked once a tick for every Organist the player's side knows of. */
	public static void hear(Organist organist) {
		Song song = organist.song();
		if (song == Song.SILENCE) {
			// The music itself has noticed as well, and is gone at once.
			PLAYING.remove(organist);
			return;
		}
		Minecraft game = Minecraft.getInstance();
		if (game.player == null || game.level != organist.level() || game.options.getSoundSourceVolume(SoundSource.RECORDS) <= 0) {
			return;
		}
		double far = game.player.distanceToSqr(organist);
		if (far > (EARSHOT + 8) * (EARSHOT + 8)) {
			return;
		}

		OrganMusic playing = PLAYING.get(organist);
		if (playing == null || !playing.isStill(organist, song)) {
			if (playing != null) {
				playing.isLeaving = true;
				// Taken out first, because a map holds on to the key it has if a new one only looks the same.
				PLAYING.remove(organist);
			}
			playing = new OrganMusic(organist, song);
			PLAYING.put(organist, playing);
			game.getSoundManager().play(playing);
		}
		// One orchestra is enough.
		if (far < EARSHOT * EARSHOT && organist.tickCount % 20 == 0) {
			game.getMusicManager().stopPlaying();
		}
	}

	/** Whether this is what she is playing, and whether it can still be heard. */
	private boolean isStill(Organist organist, Song song) {
		if (this.song != song || this.isLeaving || this.isStopped() || this.organist.get() != organist) {
			return false;
		}
		// The game throws out all sounds when it loads them anew, or changes to other speakers. What has simply ended stays over.
		return !song.goesRound() || organist.tickCount - this.began < 40 || Minecraft.getInstance().getSoundManager().isActive(this);
	}

	private void follow(Organist organist) {
		this.x = organist.getX();
		this.y = organist.getY() + 1.5;
		this.z = organist.getZ();
	}

	@Override
	public void tick() {
		Organist organist = this.organist.get();
		if (organist == null || organist.isRemoved()) {
			this.isLeaving = true;
		} else {
			Song song = organist.song();
			if (song == Song.SILENCE) {
				this.stop();
				return;
			}
			this.isLeaving |= song != this.song;
			this.follow(organist);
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
