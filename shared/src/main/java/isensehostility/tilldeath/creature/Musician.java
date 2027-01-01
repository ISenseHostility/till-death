package isensehostility.tilldeath.creature;

import isensehostility.tilldeath.Song;
import isensehostility.tilldeath.platform.Beast;
import java.util.function.Consumer;

/** Somebody with music around them. */
public interface Musician {
	Song song();

	/** Where the music is made: on the player's side. */
	final class Audience {
		/** Told of everyone who makes music, once a tick. */
		public static Consumer<Beast> listener = musician -> {
		};

		private Audience() {
		}
	}
}
