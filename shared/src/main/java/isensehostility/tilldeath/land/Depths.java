package isensehostility.tilldeath.land;

/** What is where underground, before anything is built there. */
@FunctionalInterface
public interface Depths {
	int AIR = 0;
	int ROCK = 1;
	int LAVA = 2;

	int at(int x, int y, int z);
}
