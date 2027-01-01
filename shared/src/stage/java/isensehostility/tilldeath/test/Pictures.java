package isensehostility.tilldeath.test;

import isensehostility.tilldeath.Content;
import isensehostility.tilldeath.Song;
import isensehostility.tilldeath.block.FlowerStall;
import isensehostility.tilldeath.creature.Florist;
import isensehostility.tilldeath.creature.Nightshade;
import isensehostility.tilldeath.creature.Widow;
import isensehostility.tilldeath.land.Frame;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** Goes everywhere, and photographs it. Nothing is checked here: somebody has to look at the pictures. */
final class Pictures {
	private static final String NOBODY = "Spouse:\"00000000-0000-0001-0000-000000000001\"";

	/** Those worth taking again after the figures have been drawn anew. */
	private static final Set<String> AGAIN = Set.of(
		"widow", "widow-face", "widow-behind", "widow-mourning", "widow-reeling", "widow-lunging", "widow-casting", "organist", "organist-face", "organist-side", "organist-behind", "bride", "bride-face", "bride-behind",
		"seated-side-vesper", "both", "inside-nave", "inside-choir", "inside-vault", "outside-corner", "outside-front", "outside-rose", "outside-door", "items", "blocks", "walls", "held-widows_scythe", "held-lace_parasol", "held-florists_shears"
	);

	private final DeathTest test;
	private Frame church;
	private Predicate<String> wanted = name -> true;
	private int width = 1280;
	private int height = 720;

	Pictures(DeathTest test) {
		this.test = test;
	}

	void take(String which) {
		boolean all = which.isEmpty() || which.equals("again");
		if (which.equals("again")) {
			this.wanted = AGAIN::contains;
		}
		this.test.game.runCommand("gamemode spectator @a");
		this.test.stage.toggleGui();
		if (all || which.equals("things")) {
			this.things();
		}
		if (which.equals("things")) {
			return;
		}
		if (all || which.startsWith("club")) {
			this.club(which);
			if (which.equals("club-readme")) {
				this.leaflet();
			}
			if (!all) {
				return;
			}
		}
		if (all || which.startsWith("garden")) {
			this.garden(which);
			if (!all) {
				return;
			}
		}
		this.church = which.equals("readme") ? this.test.cathedral(9, this.test.wellLit()) : this.test.cathedral(9);
		if (this.church == null) {
			return;
		}
		if (all || which.equals("outside")) {
			this.outside();
		}
		if (all || which.equals("inside")) {
			this.inside();
		}
		if (all || which.equals("people")) {
			this.people();
		}
		if (all || which.equals("readme") || which.equals("cathedral")) {
			this.cathedral();
		}
		if (all || which.equals("readme")) {
			this.readme();
		}
	}

	/** A place in the church: across from the middle of the aisle, up from the floor, and deep from the front. */
	private Vec3 in(double across, double up, double deep) {
		BlockPos zero = this.church.pos(0, 0, 0);
		BlockPos right = this.church.pos(1, 0, 0);
		BlockPos ahead = this.church.pos(0, 0, 1);
		return new Vec3(
			zero.getX() + 0.5 + (right.getX() - zero.getX()) * across + (ahead.getX() - zero.getX()) * deep, zero.getY() + up,
			zero.getZ() + 0.5 + (right.getZ() - zero.getZ()) * across + (ahead.getZ() - zero.getZ()) * deep
		);
	}

	private void shoot(String name, Vec3 from, Vec3 to) {
		if (!this.wanted.test(name)) {
			return;
		}
		// The eye of whoever looks is above the place where they are.
		this.test.go(from.add(0, -1.62, 0));
		this.test.lookAt(to);
		// Land that has just come into view fades in.
		this.test.stage.waitTicks(25);
		this.test.game.waitForChunksRender(60);
		this.test.stage.takeScreenshot(name, this.width, this.height);
	}

	/** How wide the view is, in degrees. The less, the more of the picture somebody fills without looking bent. */
	private void zoom(int degrees) {
		this.test.stage.runOnClient(client -> client.options.fov().set(degrees));
		this.test.stage.waitTicks(3);
	}

	// ---- Places

	private void outside() {
		this.shoot("outside-corner", this.in(-34, 20, -44), this.in(0, 15, 8));
		this.shoot("outside-corner2", this.in(38, 9, -30), this.in(0, 17, 8));
		this.shoot("outside-front", this.in(0, 12, -40), this.in(0, 18, 0));
		this.shoot("outside-door", this.in(-2.5, 3, -6.5), this.in(0.5, 9, 1));
		this.shoot("outside-steps", this.in(9, 6, -17), this.in(0, 1, -5));
		this.shoot("outside-rose", this.in(0, 15, -12), this.in(0, 15, 0));
		this.shoot("outside-side", this.in(58, 20, 14), this.in(0, 13, 14));
		this.shoot("outside-back", this.in(-28, 24, 66), this.in(0, 13, 26));
		this.shoot("outside-top", this.in(0, 78, 13), this.in(0, 0, 14));
		this.shoot("outside-far", this.in(-70, 38, -62), this.in(0, 6, 14));
	}

	private void inside() {
		this.shoot("inside-nave", this.in(0, 3.2, 1), this.in(0, 7, 30));
		this.shoot("inside-nave-high", this.in(0, 13, 2), this.in(0, 7, 30));
		this.shoot("inside-arena", this.in(-3, 5, 13), this.in(0.5, 4, 27));
		this.shoot("inside-choir", this.in(3, 5, 20), this.in(0, 7, 34));
		this.shoot("inside-organ", this.in(0, 7, 27), this.in(0, 7, 34));
		this.shoot("inside-back", this.in(0, 8, 30), this.in(0, 12, 0));
		this.shoot("inside-vault", this.in(0, 2.5, 20), this.in(0, 20, 14));
		this.shoot("inside-pipes", this.in(-1, 3.5, 13.5), this.in(-7, 3, 17));
		this.shoot("inside-widow", this.in(2.6, 4.2, 22), this.in(0, 3.2, 25));
		this.shoot("inside-organist", this.in(-2.6, 5.2, 30), this.in(0, 4.2, 32.4));
		this.shoot("inside-organist-front", this.in(1.7, 4.9, 33.2), this.in(0, 4.3, 32));
		this.test.command("effect give @a minecraft:night_vision 100000 0 true");
		this.shoot("inside-crypt", this.in(0, -4, 9.6), this.in(0, -5.2, 25));
		this.shoot("inside-crypt-end", this.in(2.4, -3.8, 20), this.in(-0.5, -5.6, 25));
		this.shoot("inside-stairs", this.in(-11.4, -3.6, -0.5), this.in(-8.5, -5, 6));
		this.shoot("inside-study", this.in(-8, 16.4, -0.6), this.in(-11.6, 14.6, 3));
		this.shoot("inside-vestry", this.in(8, 16.4, -0.6), this.in(11.6, 14.6, 2));
		this.shoot("inside-bells", this.in(8.4, 21, -0.6), this.in(10.6, 21.6, 2));
		this.test.command("effect clear @a");
	}

	// ---- People

	private void clear() {
		this.test.ask(level -> {
			level.getEntitiesOfClass(Entity.class, DeathTest.player(level).getBoundingBox().inflate(80), one -> !(one instanceof Player)).forEach(Entity::discard);
			return null;
		});
		this.test.stage.waitTicks(5);
	}

	private void summon(String name, Vec3 at, Vec3 facing, String more) {
		double yaw = Math.toDegrees(Math.atan2(-(facing.x - at.x), facing.z - at.z));
		this.test.command("summon tilldeath:%s %.2f %.2f %.2f {NoAI:1b,Rotation:[%.1ff,0f]%s}", name, at.x, at.y, at.z, yaw, more.isEmpty() ? "" : "," + more);
		this.test.stage.waitTicks(3);
	}

	private void has(Widow.Doing doing) {
		this.test.ask(level -> {
			level.getEntitiesOfClass(Widow.class, DeathTest.player(level).getBoundingBox().inflate(60)).forEach(widow -> DeathTest.call(widow, "begin", doing));
			return null;
		});
	}

	private void people() {
		Vec3 stands = this.in(0, 1.07, 19);
		Vec3 eye = this.in(0.6, 2.9, 16.1);
		this.test.go(this.in(0, 5, 14));
		this.clear();

		this.summon("widow", stands, eye, "");
		this.has(Widow.Doing.STALKING);
		this.shoot("widow", eye, stands.add(0, 1.15, 0));
		this.shoot("widow-face", this.in(0.35, 3.1, 17.6), stands.add(0, 1.75, 0));
		this.shoot("widow-side", this.in(-2.9, 2.7, 18.4), stands.add(0, 1.1, 0));
		this.shoot("widow-behind", this.in(-1.2, 3.2, 21.6), stands.add(0, 1.1, 0));
		this.has(Widow.Doing.MOURNING);
		this.shoot("widow-mourning", eye, stands.add(0, 1.15, 0));
		this.moment("widow-rising", Widow.Doing.RISING, 20, eye, stands);
		this.moment("widow-raising", Widow.Doing.SWEEPING, 9, eye, stands);
		this.moment("widow-sweeping", Widow.Doing.SWEEPING, 15, eye, stands);
		this.moment("widow-lunging", Widow.Doing.LUNGING, 12, this.in(3.4, 2.8, 17.4), stands);
		this.moment("widow-casting", Widow.Doing.CASTING, 16, eye, stands);
		this.moment("widow-flying", Widow.Doing.FLYING, 14, eye, stands);
		this.moment("widow-reeling", Widow.Doing.REELING, 20, eye, stands);
		this.clear();

		this.summon("organist", stands, eye, "");
		this.shoot("organist", eye, stands.add(0, 1, 0));
		this.shoot("organist-face", this.in(0.35, 2.9, 17.6), stands.add(0, 1.6, 0));
		this.shoot("organist-side", this.in(-2.9, 2.6, 18.4), stands.add(0, 1, 0));
		this.shoot("organist-behind", this.in(-1.2, 3.1, 21.6), stands.add(0, 1, 0));
		this.clear();
		this.summon("organist", stands, eye, NOBODY);
		this.shoot("bride", eye, stands.add(0, 1, 0));
		this.shoot("bride-face", this.in(0.35, 2.9, 17.6), stands.add(0, 1.6, 0));
		this.shoot("bride-behind", this.in(-1.2, 3.1, 21.6), stands.add(0, 1, 0));
		this.clear();

		// At the organ
		Vec3 seat = this.in(0, 3, 32);
		for (Song song : List.of(Song.VESPER, Song.TOCCATA)) {
			this.summon("organist", seat, this.in(0, 3, 40), "Seated:1b,Song:" + song.ordinal());
			this.shoot("seated-" + song.id(), this.in(-2.4, 4.9, 31), this.in(0, 4.1, 32.3));
			this.shoot("seated-side-" + song.id(), this.in(2.7, 4.3, 32.2), this.in(0, 4, 32.4));
			this.clear();
		}

		// Both of them, as for a poster
		this.summon("widow", this.in(-0.75, 1.07, 19), this.in(0.4, 1, 15), "");
		this.has(Widow.Doing.STALKING);
		this.summon("organist", this.in(0.95, 1.07, 18.6), this.in(-0.1, 1, 15), "");
		this.shoot("both", this.in(0.1, 2.7, 15.4), this.in(0.1, 2.1, 19));
		this.shoot("both-wide", this.in(0, 3.4, 12.5), this.in(0, 5, 30));
		this.clear();
	}

	/** Everything that belongs to the Florist. "garden-1", "garden-2" and so on go to another greenhouse each. */
	private void garden(String which) {
		int number = which.contains("-") && which.substring(which.indexOf('-') + 1).matches("\\d+") ? Integer.parseInt(which.substring(which.indexOf('-') + 1)) : 0;
		this.church = this.test.greenhouse(9, new BlockPos(300 + number * 2600, 64, 300 - number * 1700));
		if (this.church == null) {
			return;
		}
		if (which.endsWith("readme")) {
			this.brochure();
			return;
		}
		String name = "garden" + (number > 0 ? number : "") + "-";
		this.shoot(name + "front", this.in(-1, 5, -17), this.in(0, 6, 8));
		this.shoot(name + "corner", this.in(-21, 11, -9), this.in(0, 6, 16));
		this.shoot(name + "side", this.in(27, 9, 21), this.in(0, 6, 21));
		this.shoot(name + "back", this.in(14, 10, 55), this.in(0, 6, 28));
		this.shoot(name + "door", this.in(-1.6, 1.6, -5.5), this.in(0.3, 3, 1));
		if (number > 0) {
			return;
		}
		this.shoot(name + "house", this.in(0, 2.9, 1.5), this.in(0, 3.5, 20));
		this.shoot(name + "dome", this.in(-4, 4, 12.5), this.in(1, 4, 24));
		this.shoot(name + "up", this.in(-3, 2.2, 15), this.in(0.5, 12, 22));
		this.shoot(name + "high", this.in(7, 9, 15), this.in(-1, 1, 24));
		this.shoot(name + "roses", this.in(-2.2, 2.7, 23.4), this.in(-5, 1.7, 26));
		this.shoot(name + "workshop", this.in(0, 3.2, 31), this.in(0, 1.8, 40));
		this.shoot(name + "table", this.in(1.6, 3, 37.5), this.in(-0.3, 1.5, 40));
		this.shoot(name + "herself", this.in(1.2, 2.9, 20.8), this.in(3.2, 2, 24.2));
		this.florist();
	}

	/** Everything that belongs to Nightshade. "club-1", "club-2" and so on go to another club each. */
	private void club(String which) {
		int number = which.contains("-") && which.substring(which.indexOf('-') + 1).matches("\\d+") ? Integer.parseInt(which.substring(which.indexOf('-') + 1)) : 0;
		this.church = this.test.club(9, which.equals("club-readme") ? this.test.wellLitClub() : new BlockPos(300 + number * 2600, 64, 300 - number * 1700));
		if (this.church == null) {
			return;
		}
		String name = "club" + (number > 0 ? number : "") + "-";
		this.shoot(name + "front", this.in(-3, 21, -11), this.in(0, 19.5, 2));
		this.shoot(name + "corner", this.in(-11, 24, -8), this.in(0, 19, 6));
		this.shoot(name + "top", this.in(0, 52, 4), this.in(0, 17, 5));
		this.test.command("time set 18000");
		this.test.go(this.in(0, 6, 41));
		this.test.stage.waitTicks(60);
		this.shoot(name + "night", this.in(-2, 20.5, -9), this.in(0, 19, 4));
		this.shoot(name + "way-down", this.in(0, 20.2, 2.5), this.in(0, 13, 11));
		this.shoot(name + "stairs", this.in(0, 13.5, 10), this.in(0, 5, 20));
		this.shoot(name + "lobby", this.in(0, 3.5, 20.5), this.in(-0.5, 2, 28));
		this.shoot(name + "hall", this.in(0, 3.2, 29.5), this.in(0, 3.5, 52));
		if (number > 0) {
			this.test.command("time set 3000");
			return;
		}
		if (which.equals("club-readme")) {
			return;
		}
		this.shoot(name + "hall-corner", this.in(-12, 7, 30), this.in(3, 1, 48));
		this.shoot(name + "hall-back", this.in(3, 5, 52), this.in(-1, 3, 29));
		this.shoot(name + "floor", this.in(6, 8, 33), this.in(-1, 0, 43));
		this.shoot(name + "bar", this.in(-5, 3, 44), this.in(-12, 2, 39));
		this.shoot(name + "booths", this.in(6.5, 3, 37), this.in(12.5, 1.8, 42));
		this.shoot(name + "stage", this.in(0, 3.2, 46), this.in(0, 4, 56));
		this.shoot(name + "office", this.in(10.3, 4.2, 56.5), this.in(13.5, 2, 53));
		this.shoot(name + "herself", this.in(1.3, 3.6, 51.2), this.in(0, 3.1, 55));
		this.shoot(name + "decks", this.in(-2.6, 4.6, 53.4), this.in(0, 3, 54.8));
		this.nightshade();
		this.test.command("time set 3000");
		this.test.go(this.in(0, 6, 41));
		this.test.stage.waitTicks(60);
		this.shoot(name + "closed", this.in(0, 3.2, 29.5), this.in(0, 3.5, 52));
	}

	private void duel(Nightshade.Doing doing, boolean isSplit) {
		this.test.ask(level -> {
			level.getEntitiesOfClass(Nightshade.class, DeathTest.player(level).getBoundingBox().inflate(60)).forEach(one -> {
				Duel.set(one, "SPLIT", isSplit);
				DeathTest.call(one, "begin", doing);
			});
			return null;
		});
	}

	private void moment(String name, Nightshade.Doing doing, boolean isSplit, int ticks, Vec3 from, Vec3 stands) {
		this.duel(Nightshade.Doing.CIRCLING, isSplit);
		this.test.go(from.add(0, -1.62, 0));
		this.test.lookAt(stands.add(0, 1.2, 0));
		this.test.stage.waitTicks(12);
		this.duel(doing, isSplit);
		this.test.stage.waitTicks(ticks);
		this.test.stage.takeScreenshot(name, this.width, this.height);
	}

	private void nightshade() {
		Vec3 stands = this.in(0, 1, 42);
		Vec3 eye = this.in(0.7, 2.7, 38.6);
		this.test.go(this.in(0, 5, 39));
		this.clear();
		this.summon("nightshade", stands, eye, "Open:1b");
		this.duel(Nightshade.Doing.CIRCLING, false);
		this.shoot("nightshade", eye, stands.add(0, 1.25, 0));
		this.shoot("nightshade-face", this.in(0.35, 3, 40.3), stands.add(0, 1.9, 0));
		this.shoot("nightshade-side", this.in(-3.1, 2.6, 41.4), stands.add(0, 1.2, 0));
		this.shoot("nightshade-behind", this.in(-1.3, 3.1, 44.9), stands.add(0, 1.2, 0));
		this.moment("nightshade-rising", Nightshade.Doing.RISING, false, 30, eye, stands);
		this.moment("nightshade-drawing", Nightshade.Doing.SLASHING, false, 20, eye, stands);
		this.moment("nightshade-slashing", Nightshade.Doing.SLASHING, false, 25, eye, stands);
		this.moment("nightshade-sickles", Nightshade.Doing.CIRCLING, true, 20, eye, stands);
		this.moment("nightshade-flurry", Nightshade.Doing.FLURRYING, true, 30, eye, stands);
		this.moment("nightshade-leaping", Nightshade.Doing.STOMPING, true, 14, this.in(2.4, 2.4, 38.6), stands);
		this.moment("nightshade-reeling", Nightshade.Doing.REELING, false, 20, eye, stands);
		this.moment("nightshade-calm", Nightshade.Doing.VISITING, false, 30, eye, stands);
		this.clear();
	}

	/** Nightshade's share of the front page */
	private void leaflet() {
		this.width = 1600;
		this.height = 900;
		this.zoom(64);
		this.shoot("readme-crypt-1", this.in(-2, 20.3, -9), this.in(0.5, 19.3, 4));
		this.shoot("readme-crypt-2", this.in(3.5, 20.6, -8), this.in(-0.5, 19.2, 4));
		this.shoot("readme-crypt-3", this.in(-6, 21.5, -7), this.in(0, 19, 4));
		this.shoot("readme-crypt-4", this.in(-0.8, 20, -5.5), this.in(0.2, 19, 4));
		this.shoot("readme-crypt-5", this.in(4.5, 21, -5.5), this.in(-0.4, 19, 3));
		this.zoom(72);
		this.shoot("readme-club-1", this.in(0, 3.4, 30), this.in(0, 3.3, 52));
		this.shoot("readme-club-2", this.in(6.5, 5.5, 31), this.in(-1, 2.2, 47));
		this.shoot("readme-club-3", this.in(-5, 4, 30.5), this.in(1, 2.8, 50));
		this.zoom(40);
		this.shoot("readme-decks-1", this.in(1.2, 3.9, 49), this.in(0, 3.6, 55));
		this.shoot("readme-decks-2", this.in(-1.6, 4.1, 50), this.in(0.2, 3.5, 55));

		Vec3 stands = this.in(0, 1, 43);
		Vec3 front = this.in(0.9, 2.5, 38.3);
		this.test.go(this.in(0, 5, 41));
		this.clear();
		this.summon("nightshade", stands, front, "Open:1b");
		this.zoom(36);
		this.duel(Nightshade.Doing.CIRCLING, false);
		this.test.stage.waitTicks(20);
		this.shoot("readme-nightshade-1", front, stands.add(0, 1.25, 0));
		this.shoot("readme-nightshade-2", this.in(0.6, 2.9, 39.6), stands.add(0, 1.65, 0));
		this.moment("readme-nightshade-3", Nightshade.Doing.VISITING, false, 30, front, stands);
		this.moment("readme-nightshade-4", Nightshade.Doing.RISING, false, 30, front, stands);
		this.moment("readme-nightshade-5", Nightshade.Doing.CIRCLING, true, 20, front, stands);
		this.zoom(48);
		this.moment("readme-duel-1", Nightshade.Doing.STOMPING, true, 14, this.in(2.6, 2.1, 38.6), stands);
		this.moment("readme-duel-2", Nightshade.Doing.FLURRYING, true, 30, this.in(-2.2, 2.4, 38.4), stands);
		this.moment("readme-duel-3", Nightshade.Doing.SLASHING, false, 20, this.in(-1.5, 2.2, 38.4), stands);
		this.clear();
		this.zoom(70);
		this.width = 1280;
		this.height = 720;
	}

	/** Those that are on the front page. */
	private void brochure() {
		this.wanted = name -> true;
		this.width = 1600;
		this.height = 900;
		this.zoom(60);
		this.shoot("readme-greenhouse-1", this.in(-23, 10, -12), this.in(1, 7, 16));
		this.shoot("readme-greenhouse-2", this.in(-28, 8, 4), this.in(0, 7, 20));
		this.shoot("readme-greenhouse-3", this.in(24, 12, -10), this.in(-1, 6, 17));
		this.shoot("readme-greenhouse-4", this.in(-13, 4, -14), this.in(1, 7, 12));
		this.zoom(72);
		this.shoot("readme-dome-1", this.in(-3.5, 3.4, 11.5), this.in(1.5, 4.6, 24));
		this.shoot("readme-dome-2", this.in(0, 3.2, 9), this.in(0, 5, 24));
		this.shoot("readme-dome-3", this.in(7.5, 5.5, 13.5), this.in(-2, 3.2, 24));

		Vec3 stands = this.in(0, 1, 22);
		Vec3 front = this.in(0.9, 2.5, 17.3);
		this.test.go(this.in(0, 5, 20));
		this.clear();
		this.summon("florist", stands, front, "");
		this.zoom(36);
		this.does(Florist.Doing.STALKING);
		this.test.stage.waitTicks(20);
		this.shoot("readme-florist-1", front, stands.add(0, 1.3, 0));
		this.shoot("readme-florist-2", this.in(0.7, 2.9, 18.6), stands.add(0, 1.65, 0));
		this.moment("readme-florist-3", Florist.Doing.RISING, 36, this.in(-0.9, 2.3, 16.4), stands);
		this.moment("readme-florist-4", Florist.Doing.LUNGING, 16, this.in(-2.4, 2.3, 17.2), stands);
		this.moment("readme-florist-5", Florist.Doing.TWIRLING, 24, this.in(0.5, 2.5, 16), stands);
		this.does(Florist.Doing.TENDING);
		this.test.stage.waitTicks(20);
		this.shoot("readme-florist-6", front, stands.add(0, 1.3, 0));
		this.clear();

		this.zoom(33);
		this.stall();
		this.shoot("readme-stall-1", this.in(-1.1, 2.7, 17.4), this.in(0, 1.9, 22.4));
		this.shoot("readme-stall-2", this.in(1.4, 2.6, 17.6), this.in(0, 1.9, 22.4));
		this.shoot("readme-stall-3", this.in(-2.9, 2.7, 18.6), this.in(0, 1.9, 22.6));
		this.clear();
		this.zoom(70);
		this.width = 1280;
		this.height = 720;
	}

	/** Her shop, in the middle of the dome, and her behind it. */
	private void stall() {
		BlockPos stall = this.church.pos(0, 1, 22);
		this.test.command("setblock %d %d %d tilldeath:flower_stall[facing=%s]", stall.getX(), stall.getY(), stall.getZ(), new String[] {"north", "east", "south", "west"}[Math.floorMod(Math.round((this.church.yaw() - 180) / 90), 4)]);
		this.test.ask(level -> Florist.hire(level, stall, level.getBlockState(stall).getValue(FlowerStall.FACING), null));
		this.test.stage.waitTicks(40);
	}

	private void does(Florist.Doing doing) {
		this.test.ask(level -> {
			level.getEntitiesOfClass(Florist.class, DeathTest.player(level).getBoundingBox().inflate(60)).forEach(florist -> DeathTest.call(florist, "begin", doing));
			return null;
		});
	}

	private void moment(String name, Florist.Doing doing, int ticks, Vec3 from, Vec3 stands) {
		this.does(Florist.Doing.STALKING);
		this.test.go(from.add(0, -1.62, 0));
		this.test.lookAt(stands.add(0, 1.15, 0));
		this.test.stage.waitTicks(12);
		this.does(doing);
		this.test.stage.waitTicks(ticks);
		this.test.stage.takeScreenshot(name, this.width, this.height);
	}

	private void florist() {
		Vec3 stands = this.in(0, 1, 23);
		Vec3 eye = this.in(0.6, 2.8, 20);
		this.test.go(this.in(0, 5, 20));
		this.clear();
		this.summon("florist", stands, eye, "");
		this.does(Florist.Doing.STALKING);
		this.shoot("florist", eye, stands.add(0, 1.2, 0));
		this.shoot("florist-face", this.in(0.35, 3, 21.5), stands.add(0, 1.8, 0));
		this.shoot("florist-side", this.in(-2.9, 2.6, 22.4), stands.add(0, 1.1, 0));
		this.shoot("florist-behind", this.in(-1.2, 3.1, 25.6), stands.add(0, 1.2, 0));
		this.moment("florist-rising", Florist.Doing.RISING, 36, eye, stands);
		this.moment("florist-snipping", Florist.Doing.SNIPPING, 11, this.in(2.4, 2.6, 20.6), stands);
		this.moment("florist-aiming", Florist.Doing.LUNGING, 16, this.in(2.8, 2.6, 20.8), stands);
		this.moment("florist-planting", Florist.Doing.PLANTING, 20, eye, stands);
		this.moment("florist-twirling", Florist.Doing.TWIRLING, 24, eye, stands);
		this.moment("florist-reeling", Florist.Doing.REELING, 20, eye, stands);
		this.does(Florist.Doing.TENDING);
		this.test.stage.waitTicks(20);
		this.shoot("florist-tending", eye, stands.add(0, 1.2, 0));
		this.does(Florist.Doing.KEEPING);
		this.test.stage.waitTicks(20);
		this.shoot("florist-keeping", eye, stands.add(0, 1.2, 0));
		this.shoot("florist-keeping-face", this.in(-0.35, 3, 21.5), stands.add(0, 1.8, 0));
		this.clear();

		// Roses of every age, as if somebody had stood still
		String[] ages = {"sprout", "bloom", "wilted", "bloom"};
		for (int i = 0; i < 4; i++) {
			BlockPos at = this.church.pos(i * 2 - 3, 1, 23);
			this.test.command("setblock %d %d %d tilldeath:creeping_rose[age=%s,tame=%b]", at.getX(), at.getY(), at.getZ(), ages[i], i == 3);
		}
		this.shoot("creeping", this.in(0, 2.6, 19.2), this.in(0, 1.4, 23));
		for (int i = 0; i < 4; i++) {
			BlockPos at = this.church.pos(i * 2 - 3, 1, 23);
			this.test.command("setblock %d %d %d minecraft:air", at.getX(), at.getY(), at.getZ());
		}

		this.stall();
		this.shoot("stall", this.in(-0.7, 2.6, 18.9), this.in(0, 2, 22.4));
		this.shoot("stall-side", this.in(3.2, 2.7, 20.4), this.in(0, 2, 22.4));
		this.clear();
	}

	/** The church itself, from where all of it can be seen. */
	private void cathedral() {
		this.width = 1600;
		this.height = 900;
		this.zoom(55);
		this.shoot("readme-cathedral-1", this.in(-31, 15, -39), this.in(1, 20, 8));
		this.shoot("readme-cathedral-2", this.in(-24, 11, -44), this.in(0, 20, 6));
		this.shoot("readme-cathedral-3", this.in(-43, 18, -28), this.in(0, 19, 12));
		this.shoot("readme-cathedral-4", this.in(31, 15, -39), this.in(-1, 20, 8));
		this.shoot("readme-cathedral-5", this.in(43, 18, -28), this.in(0, 19, 12));
		this.zoom(70);
		this.width = 1280;
		this.height = 720;
	}

	/** For those who have not decided yet whether they want to go there. */
	private void readme() {
		this.wanted = name -> true;
		this.width = 1600;
		this.height = 900;
		this.zoom(65);
		this.shoot("readme-nave-1", this.in(0, 3.4, 0.5), this.in(0, 6.6, 30));
		this.shoot("readme-nave-2", this.in(0, 5, 5), this.in(0, 6.5, 30));

		Vec3 stands = this.in(0, 1.07, 19);
		Vec3 front = this.in(0.9, 2.5, 14.3);
		Vec3 half = this.in(0.7, 2.9, 15.6);
		this.test.go(this.in(0, 5, 14));
		this.clear();
		this.zoom(36);
		this.summon("widow", stands, front, "");
		this.has(Widow.Doing.STALKING);
		this.test.stage.waitTicks(10);
		this.shoot("readme-widow-1", front, stands.add(0, 1.3, 0));
		this.shoot("readme-widow-2", half, stands.add(0, 1.65, 0));
		this.moment("readme-widow-3", Widow.Doing.CASTING, 16, this.in(0.9, 2.3, 13.4), stands.add(0, 0.3, 0));
		this.moment("readme-widow-4", Widow.Doing.SWEEPING, 15, this.in(0.9, 2.5, 13.4), stands);
		this.clear();
		this.summon("organist", stands, front, "");
		this.shoot("readme-organist-1", this.in(0.9, 2.4, 14.9), stands.add(0, 1.05, 0));
		this.shoot("readme-organist-2", this.in(0.7, 2.8, 16), stands.add(0, 1.4, 0));
		this.clear();
		this.summon("organist", stands, front, NOBODY);
		this.shoot("readme-bride-1", this.in(0.9, 2.4, 14.9), stands.add(0, 1.05, 0));
		this.shoot("readme-bride-2", this.in(0.7, 2.8, 16), stands.add(0, 1.4, 0));
		this.clear();
		this.summon("organist", this.in(0, 3, 32), this.in(0, 3, 40), "Seated:1b,Song:" + Song.VESPER.ordinal());
		this.shoot("readme-organist-3", this.in(3.6, 4.6, 32.1), this.in(0.4, 4.3, 32.6));
		this.clear();
		this.summon("widow", this.in(0.85, 1.07, 19), this.in(0.4, 1, 14), "");
		this.has(Widow.Doing.STALKING);
		this.summon("organist", this.in(-0.8, 1.07, 18.6), this.in(0, 1, 14), "");
		this.test.stage.waitTicks(10);
		this.shoot("readme-both-1", this.in(0.1, 2.5, 13.8), this.in(0.05, 2.3, 19));
		this.shoot("readme-both-2", this.in(0.1, 2.8, 15.2), this.in(0.05, 2.65, 19));
		this.clear();
		this.zoom(70);
		this.width = 1280;
		this.height = 720;
	}

	private void moment(String name, Widow.Doing doing, int ticks, Vec3 from, Vec3 stands) {
		if (!this.wanted.test(name)) {
			return;
		}
		this.has(Widow.Doing.STALKING);
		this.test.go(from.add(0, -1.62, 0));
		this.test.lookAt(stands.add(0, 1.15, 0));
		this.test.stage.waitTicks(12);
		this.has(doing);
		this.test.stage.waitTicks(ticks);
		this.test.stage.takeScreenshot(name, this.width, this.height);
	}

	// ---- Blocks and things

	private void things() {
		int x = 200;
		int y = 200;
		int z = 200;
		this.test.go(new Vec3(x, y + 4, z));
		this.test.command("fill %d %d %d %d %d %d minecraft:smooth_quartz", x - 22, y - 1, z - 14, x + 22, y - 1, z + 14);
		List<Block> blocks = this.test.ask(level -> Props.blocks());
		for (int i = 0; i < blocks.size(); i++) {
			this.test.command("setblock %d %d %d %s", x - 7 + i % 8 * 2, y + i / 8 * 2, z - 4 - i / 8, BuiltInRegistries.BLOCK.getKey(blocks.get(i)));
		}
		// The first thing ever built here: it takes a while until it has been lit, and drawn.
		this.test.stage.waitTicks(100);
		this.shoot("blocks", new Vec3(x + 0.5, y + 3.6, z + 1.6), new Vec3(x + 0.5, y + 1, z - 4.5));

		// How they look next to more of the same
		String[] walls = {"mourning_bricks", "cracked_mourning_bricks", "chiseled_mourning_bricks", "mourning_pillar", "mourning_tiles", "rose_glass", "vesper_glass", "wrought_iron", "greenhouse_glass"};
		for (int i = 0; i < walls.length; i++) {
			int left = x - 16 + i * 5;
			this.test.command("fill %d %d %d %d %d %d tilldeath:%s", left, y, z + 12, left + 3, y + 3, z + 12, walls[i]);
		}
		this.test.stage.waitTicks(60);
		this.shoot("walls", new Vec3(x + 1, y + 4, z - 5), new Vec3(x + 1, y + 1.5, z + 12));

		// An organ, with everything that belongs to it
		this.test.command("fill %d %d %d %d %d %d minecraft:air", x - 20, y, z - 13, x + 20, y + 8, z + 13);
		this.test.command("setblock %d %d %d tilldeath:organ[facing=south]", x, y, z - 4);
		int[] lengths = {4, 3, 2};
		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < 3; i++) {
				for (int up = 0; up < lengths[i]; up++) {
					this.test.command("setblock %d %d %d tilldeath:organ_pipe[foot=%b,top=%b,sounding=%b]", x + side * (i + 1), y + up, z - 5, up == 0, up == lengths[i] - 1, side > 0 && i == 0);
				}
			}
			this.test.command("setblock %d %d %d tilldeath:candelabra", x + side * 2, y, z - 3);
			this.test.command("setblock %d %d %d tilldeath:mourning_altar", x + 5 + side, y, z - 4);
		}
		this.test.command("setblock %d %d %d tilldeath:mourning_altar", x + 5, y, z - 4);
		this.shoot("organ", new Vec3(x + 1.6, y + 2.6, z + 0.2), new Vec3(x + 1, y + 1, z - 4));
		this.shoot("organ-near", new Vec3(x - 1.2, y + 2, z - 1.4), new Vec3(x + 0.5, y + 0.8, z - 3.5));
		this.shoot("altar", new Vec3(x + 6.8, y + 2.2, z - 1.2), new Vec3(x + 5.5, y + 0.7, z - 3.5));

		// Everything one can hold
		this.test.game.runCommand("gamemode survival @a");
		this.test.askPlayer(player -> {
			player.getInventory().clearContent();
			List<Item> items = Props.items();
			for (int i = 0; i < items.size() && i < 36; i++) {
				player.getInventory().setItem((i + 9) % 36, new ItemStack(items.get(i)));
			}
			return null;
		});
		this.test.lookAt(new Vec3(x, y + 60, z + 40));
		// The game has a lot to say about new recipes. It is done after a while.
		this.test.stage.waitTicks(300);
		this.test.stage.toggleGui();
		this.test.stage.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
		this.test.stage.waitTicks(6);
		if (this.wanted.test("items")) {
			this.test.stage.takeScreenshot("items");
		}
		this.test.stage.setScreen(() -> null);
		for (Item item : List.of(Content.SCYTHE, Content.PARASOL, Content.SHEARS, Content.ROSE_CROWN, Content.SICKLE, Content.PLATFORM_BOOTS)) {
			this.test.hold(new ItemStack(item));
			this.test.stage.waitTicks(12);
			this.test.stage.takeScreenshot("held-" + BuiltInRegistries.ITEM.getKey(item).getPath());
		}
		this.test.stage.toggleGui();
		this.test.game.runCommand("gamemode spectator @a");
		this.test.game.runCommand("clear @a");
	}
}
