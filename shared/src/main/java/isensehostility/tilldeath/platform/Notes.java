package isensehostility.tilldeath.platform;

/** What a creature writes down when the world is saved, and reads when it is opened again. */
public interface Notes {
	void put(String key, int value);

	void put(String key, boolean value);

	void put(String key, String value);

	int get(String key, int otherwise);

	boolean get(String key, boolean otherwise);

	String get(String key, String otherwise);
}
