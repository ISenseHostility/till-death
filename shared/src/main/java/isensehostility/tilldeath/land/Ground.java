package isensehostility.tilldeath.land;

/** What can be known of a place before it exists. */
public interface Ground {
	/** The highest block there. Far below everything if there is nothing but the void. */
	int height(int x, int z);
}
