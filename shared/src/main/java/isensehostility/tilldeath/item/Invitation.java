package isensehostility.tilldeath.item;

import isensehostility.tilldeath.Noises;
import isensehostility.tilldeath.platform.Gadget;
import isensehostility.tilldeath.platform.Game;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;

/** A letter that has the way to its address in it. The right piece of furniture there turns it into an appointment. */
public class Invitation extends Gadget {
	public static final TagKey<Structure> CATHEDRALS = TagKey.create(Registries.STRUCTURE, Game.id("invited_to"));
	public static final TagKey<Structure> GREENHOUSES = TagKey.create(Registries.STRUCTURE, Game.id("complained_about"));
	public static final TagKey<Structure> CLUBS = TagKey.create(Registries.STRUCTURE, Game.id("advertised_on"));

	private final TagKey<Structure> address;
	private final ResourceKey<Level> world;

	public Invitation(Item.Properties properties, TagKey<Structure> address, ResourceKey<Level> world) {
		super(properties);
		this.address = address;
		this.world = world;
	}

	@Override
	protected boolean used(Level level, Player player, ItemStack held, InteractionHand hand) {
		player.playSound(Noises.PAGE, 1, 1);
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer reader)) {
			return true;
		}
		this.rest(player, held, 60);
		BlockPos there = level.dimension() == this.world ? server.findNearestMapStructure(this.address, player.blockPosition(), 60, false) : null;
		if (there == null) {
			Game.tell(reader, Component.translatable(this.getDescriptionId() + ".nowhere"));
			return true;
		}
		Vec3 way = new Vec3(there.getX() + 0.5 - player.getX(), 0, there.getZ() + 0.5 - player.getZ());
		int far = (int) way.length();
		if (far < 48) {
			Game.tell(reader, Component.translatable(this.getDescriptionId() + ".here"));
			return true;
		}
		int eighth = Math.floorMod(Math.round((float) (Mth.atan2(way.z, way.x) * 4 / Math.PI)), 8);
		Game.tell(reader, Component.translatable(this.getDescriptionId() + ".way", far, Component.translatable("item.tilldeath.funeral_invitation.way." + eighth)));
		way = way.normalize();
		for (int i = 3; i < 26; i++) {
			server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX() + way.x * i * 0.5, player.getEyeY() - 0.3, player.getZ() + way.z * i * 0.5, 1, 0.02, 0.02, 0.02, 0);
		}
		return true;
	}
}
