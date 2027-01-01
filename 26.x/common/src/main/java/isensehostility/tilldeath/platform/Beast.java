package isensehostility.tilldeath.platform;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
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
	public float getSecondsToDisableBlocking() {
		return this.hooksShields() ? 4 : super.getSecondsToDisableBlocking();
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
		return effect.getEffect().unwrapKey().stream().noneMatch(key -> this.shrugsOff(key.identifier().getPath())) && super.addEffect(effect, from);
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return !this.isRooted() && super.canRide(vehicle);
	}

	/** Nobody here goes on a lead. */
	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return !this.isRooted() && super.canUsePortal(ignorePassenger);
	}

	/** Takes the damage, without asking further. */
	protected final boolean suffer(ServerLevel level, DamageSource source, float damage) {
		return super.hurtServer(level, source, damage);
	}

	protected final void setExperience(int experience) {
		this.xpReward = experience;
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
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		this.facts(builder::define);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		this.live(level);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return this.isAlive() ? this.struck(level, source, damage) : super.hurtServer(level, source, damage);
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return !this.isLight() && super.causeFallDamage(distance, multiplier, source);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		this.write(new Saved(null, output));
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.read(new Saved(input, null));
	}

	private record Saved(ValueInput input, ValueOutput output) implements Notes {
		@Override
		public void put(String key, int value) {
			this.output.putInt(key, value);
		}

		@Override
		public void put(String key, boolean value) {
			this.output.putBoolean(key, value);
		}

		@Override
		public void put(String key, String value) {
			this.output.putString(key, value);
		}

		@Override
		public int get(String key, int otherwise) {
			return this.input.getIntOr(key, otherwise);
		}

		@Override
		public boolean get(String key, boolean otherwise) {
			return this.input.getBooleanOr(key, otherwise);
		}

		@Override
		public String get(String key, String otherwise) {
			return this.input.getStringOr(key, otherwise);
		}
	}
}
