package isensehostility.tilldeath.platform;

import isensehostility.tilldeath.Noises;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** A creature that keeps a shop, across the same counter as the game's own villagers. */
public abstract class Trader extends Beast implements Merchant {
	private static final double ACROSS = 8;

	private @Nullable Player customer;
	private MerchantOffers offers = new MerchantOffers();

	protected Trader(EntityType<? extends Trader> type, Level level) {
		super(type, level);
	}

	/** Somebody has bought something. */
	protected abstract void sold(Player to, Item what);

	/** Puts something on the shelf. The second thing it costs may be {@link Items#AIR}. */
	protected final void offer(Item costs, int many, Item alsoCosts, int manyOfThose, Item gives, int count, int stock) {
		Optional<ItemCost> also = alsoCosts == Items.AIR ? Optional.empty() : Optional.of(new ItemCost(alsoCosts, manyOfThose));
		this.offers.add(new MerchantOffer(new ItemCost(costs, many), also, new ItemStack(gives, count), 0, stock, 0, 0));
	}

	protected final void clearShelf() {
		this.offers.clear();
	}

	protected final int onOffer() {
		return this.offers.size();
	}

	/** How much of everything has been sold, in the order in which it was put there. */
	protected final String sales() {
		return this.offers.stream().map(offer -> String.valueOf(offer.getUses())).collect(Collectors.joining(" "));
	}

	/** Takes as much off the shelf again as had been sold already. */
	protected final void takeBack(String sales) {
		String[] each = sales.split(" ");
		for (int i = 0; i < each.length && i < this.offers.size() && !each[i].isEmpty(); i++) {
			for (int sold = Integer.parseInt(each[i]); sold > 0; sold--) {
				this.offers.get(i).increaseUses();
			}
		}
	}

	public final boolean isServing() {
		return this.customer != null;
	}

	protected final void serve(ServerPlayer player) {
		this.setTradingPlayer(player);
		this.openTradingScreen(player, this.getDisplayName(), 1);
	}

	@Override
	public void setTradingPlayer(@Nullable Player player) {
		this.customer = player;
	}

	@Override
	public @Nullable Player getTradingPlayer() {
		if (this.customer != null && (this.isRemoved() || !this.isAlive() || this.customer.isRemoved() || this.customer.level() != this.level() || this.distanceToSqr(this.customer) > ACROSS * ACROSS)) {
			this.customer = null;
		}
		return this.customer;
	}

	@Override
	public boolean stillValid(Player player) {
		return this.getTradingPlayer() == player;
	}

	@Override
	public MerchantOffers getOffers() {
		return this.offers;
	}

	@Override
	public void overrideOffers(@Nullable MerchantOffers others) {
		if (others != null) {
			this.offers = others;
		}
	}

	@Override
	public void notifyTrade(MerchantOffer offer) {
		offer.increaseUses();
		if (this.customer != null) {
			this.sold(this.customer, offer.getResult().getItem());
		}
	}

	@Override
	public void notifyTradeUpdated(ItemStack stack) {
	}

	@Override
	public int getVillagerXp() {
		return 0;
	}

	@Override
	public void overrideXp(int experience) {
	}

	@Override
	public boolean showProgressBar() {
		return false;
	}

	@Override
	public SoundEvent getNotifyTradeSound() {
		return Noises.GIFT;
	}

	@Override
	public boolean isClientSide() {
		return this.level().isClientSide();
	}
}
