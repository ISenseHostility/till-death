package isensehostility.tilldeath.platform;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** What every creature of ours is built on. It hides what this version of the game does in its own way. */
public abstract class Beast extends PathfinderMob {
	protected Beast(EntityType<? extends Beast> type, Level level) {
		super(type, level);
	}

	/** What players who see it have to know. Called while it is still being put together. */
	protected void facts(Facts facts) {
	}

	/** One tick of its own will, on the server. */
	protected void live(ServerLevel level) {
	}

	/** Somebody hits it. */
	protected boolean struck(ServerLevel level, DamageSource source, float damage) {
		return this.suffer(level, source, damage);
	}

	/** What it holds reaches further than itself, and can still be seen when the rest of it cannot. */
	@Override
	public AABB getBoundingBoxForCulling() {
		return super.getBoundingBoxForCulling().inflate(1.6, 0.8, 1.6);
	}

	/** Whether it can be talked to. */
	protected boolean isSociable() {
		return false;
	}

	/** Somebody talks to it, or holds something out to it. */
	protected void met(ServerLevel level, ServerPlayer player, ItemStack held) {
	}

	protected void write(Notes notes) {
	}

	protected void read(Notes notes) {
	}

	/** Whether a shield is of no use against it for a while, once it has hit one. */
	protected boolean hooksShields() {
		return false;
	}

	@Override
	public boolean canDisableShield() {
		return this.hooksShields() || super.canDisableShield();
	}

	/** Whether it never falls hard. */
	protected boolean isLight() {
		return false;
	}

	/** Whether nothing can carry it off: no boat, no cart and no portal. */
	protected boolean isRooted() {
		return false;
	}

	/** Whether one of the game's effects, by its name, does nothing to it. */
	protected boolean shrugsOff(String effect) {
		return false;
	}

	@Override
	public boolean addEffect(MobEffectInstance effect, @Nullable Entity from) {
		ResourceLocation name = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect());
		return (name == null || !this.shrugsOff(name.getPath())) && super.addEffect(effect, from);
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return !this.isRooted() && super.canRide(vehicle);
	}

	/** Nobody here goes on a lead. */
	@Override
	public boolean canBeLeashed(Player player) {
		return false;
	}

	@Override
	public boolean canChangeDimensions() {
		return !this.isRooted() && super.canChangeDimensions();
	}

	/** Takes the damage, without asking further. */
	protected final boolean suffer(ServerLevel level, DamageSource source, float damage) {
		return super.hurt(source, damage);
	}

	protected final void setExperience(int experience) {
		this.xpReward = experience;
	}

	@Override
	protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
		return dimensions.height * 0.88F;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!this.isSociable()) {
			return super.mobInteract(player, hand);
		}
		if (hand == InteractionHand.MAIN_HAND && this.level() instanceof ServerLevel level && player instanceof ServerPlayer there) {
			this.met(level, there, player.getItemInHand(hand));
		}
		return hand == InteractionHand.MAIN_HAND ? InteractionResult.SUCCESS : InteractionResult.PASS;
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		this.facts(this.entityData::define);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (this.level() instanceof ServerLevel level) {
			this.live(level);
		}
	}

	@Override
	public boolean hurt(DamageSource source, float damage) {
		if (this.level() instanceof ServerLevel level && this.isAlive()) {
			return this.struck(level, source, damage);
		}
		return super.hurt(source, damage);
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return !this.isLight() && super.causeFallDamage(distance, multiplier, source);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		this.write(new Saved(tag));
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		this.read(new Saved(tag));
	}

	private record Saved(CompoundTag tag) implements Notes {
		@Override
		public void put(String key, int value) {
			this.tag.putInt(key, value);
		}

		@Override
		public void put(String key, boolean value) {
			this.tag.putBoolean(key, value);
		}

		@Override
		public void put(String key, String value) {
			this.tag.putString(key, value);
		}

		@Override
		public int get(String key, int otherwise) {
			return this.tag.contains(key) ? this.tag.getInt(key) : otherwise;
		}

		@Override
		public boolean get(String key, boolean otherwise) {
			return this.tag.contains(key) ? this.tag.getBoolean(key) : otherwise;
		}

		@Override
		public String get(String key, String otherwise) {
			return this.tag.contains(key) ? this.tag.getString(key) : otherwise;
		}
	}
}
