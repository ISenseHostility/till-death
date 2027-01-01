package isensehostility.tilldeath.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** A flower that is at home in the Nether as well. */
public class Flower extends FlowerBlock {
	/** @param effect one of the game's own, by its name: what it does to a suspicious stew */
	public Flower(BlockBehaviour.Properties properties, String effect, int seconds) {
		super(BuiltInRegistries.MOB_EFFECT.get(new ResourceLocation(effect)), seconds, properties);
	}

	@Override
	protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
		return super.mayPlaceOn(state, level, pos) || state.is(Blocks.SOUL_SAND) || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.NETHERRACK);
	}
}
