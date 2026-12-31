package isensehostility.tilldeath.platform;

import net.minecraft.network.syncher.EntityDataAccessor;

/** What every player who sees a creature should know about it, and how each of these things starts out. */
@FunctionalInterface
public interface Facts {
	<T> void define(EntityDataAccessor<T> fact, T first);
}
