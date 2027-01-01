package isensehostility.tilldeath.creature;

/** How a creature holds itself at one moment, for whoever draws it. Any version of the game can fill this in. */
public final class Motion {
	/** In ticks, with the part of the current one. */
	public float age;
	public float walk;
	public float stride;
	public float headYaw;
	public float headPitch;

	// What these mean differs from one creature to the next.
	public float a;
	public float b;
	public float c;
	public float d;
	public float e;
	public float f;
	public float g;
	public boolean on;
	public boolean seated;
	/** Which of its textures it wears. */
	public int look;

	/** A creature that has more to say than how fast it walks. */
	public interface Maker {
		void move(Motion motion, float partialTick);
	}
}
