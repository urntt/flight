package com.urntt.flight.gametest;

import static com.urntt.flight.gametest.GameTestSupport.LOGGER;
import static com.urntt.flight.gametest.GameTestSupport.MAX_FLOATING_TICKS;
import static com.urntt.flight.gametest.GameTestSupport.bindKey;
import static com.urntt.flight.gametest.GameTestSupport.check;
import static com.urntt.flight.gametest.GameTestSupport.checkCannotFly;
import static com.urntt.flight.gametest.GameTestSupport.checkTakesOff;
import static com.urntt.flight.gametest.GameTestSupport.configure;
import static com.urntt.flight.gametest.GameTestSupport.descendToGround;
import static com.urntt.flight.gametest.GameTestSupport.isEnabled;
import static com.urntt.flight.gametest.GameTestSupport.isFlying;
import static com.urntt.flight.gametest.GameTestSupport.isOneConfigEnabled;
import static com.urntt.flight.gametest.GameTestSupport.isOneConfigMasterEnabled;
import static com.urntt.flight.gametest.GameTestSupport.loadSavedConfig;
import static com.urntt.flight.gametest.GameTestSupport.screenshotActionBar;
import static com.urntt.flight.gametest.GameTestSupport.setGameMode;
import static com.urntt.flight.gametest.GameTestSupport.unbindKey;
import static com.urntt.flight.gametest.GameTestSupport.waitForGround;
import static com.urntt.flight.gametest.GameTestSupport.y;
import static com.urntt.flight.config.Module.CREATIVE_FLIGHT;
import static com.urntt.flight.config.Module.ENTITY_FLIGHT;
import static com.urntt.flight.config.Module.FREE_FLIGHT;
import static com.urntt.flight.config.Module.JETPACK;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.urntt.flight.EntityFlight;
import com.urntt.flight.FlightClient;
import com.urntt.flight.SpeedScroll;
import com.urntt.flight.compat.OneConfigBridge;
import com.urntt.flight.config.ConfigMode;
import com.urntt.flight.config.FlightConfigScreen;
import com.urntt.flight.config.Module;
import com.urntt.flight.config.ModuleOptions;
import com.urntt.flight.config.Speed;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.options.InWorldGameRulesScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Checks flight, game mode changes, fall damage, the toggle key in each configuration mode, the reset on world exit,
 * the settings key, and the game rule screens in singleplayer worlds. {@code FlightConfigScreenGameTest} covers the
 * settings screen itself.
 */
@SuppressWarnings("UnstableApiUsage")
public final class FlightClientGameTest implements FabricClientGameTest {
	/** How far the player flies up before landing to measure fall damage. */
	private static final double FALL_HEIGHT = 10.0;
	/** Game modes switched through while flying, ending in Survival mode. */
	private static final List<GameType> GAME_MODE_CYCLE =
			List.of(GameType.CREATIVE, GameType.ADVENTURE, GameType.SPECTATOR, GameType.SURVIVAL);
	/** Ticks to wait after a game mode change before checking that the player still hovers. */
	private static final int HOVER_CHECK_TICKS = 10;
	/** Ticks to wait for OneConfig to write its file. */
	private static final int ONECONFIG_FILE_TIMEOUT_TICKS = 100;
	/** Ticks for OneConfig's screen to fade in before a screenshot. */
	private static final int ONECONFIG_SCREEN_TICKS = 20;
	/**
	 * The smallest share of the screenshot, in percent, that the name bar of the mod's card in OneConfig's mod list
	 * must cover. It covers about 0.65% of the 854 x 480 window.
	 */
	private static final double MIN_NAME_BAR_PERCENT = 0.3;
	/** Ticks for the flying speed to build up or die down before and between measurements. */
	private static final int SPEED_SETTLE_TICKS = 20;
	/** Ticks over which a flying speed is averaged. */
	private static final int SPEED_MEASURE_TICKS = 10;
	/** Ticks of each Free Flight movement measured. */
	private static final int FREE_FLIGHT_TICKS = 8;
	/** How far, in blocks, a movement that Free Flight sets exactly may be off. */
	private static final double SPEED_TOLERANCE = 1.0e-3;
	/** Ticks the player must stay at the same height to hover. */
	private static final int HOVER_TICKS = 40;
	/** Ticks of each Jetpack climb measured. */
	private static final int JETPACK_TICKS = 10;
	/** How much faster a jump starts with Jump Boost II, in blocks per tick. */
	private static final double JUMP_BOOST_II = 0.2;
	/** Half the width of the platform for the edge check, in blocks. */
	private static final int PLATFORM_RADIUS = 2;
	/** Half the width of the pool for the water check, in blocks. */
	private static final int POOL_RADIUS = 4;

	/**
	 * The local player's pose and swimming state at the end of the last client tick. The server, which does not know
	 * about Free Flight, sees sneak or sprint under water and sends a crouching pose or swimming, which the client
	 * replaces with its own on its next tick, before the camera and the next frame use them. Reading them between
	 * ticks could therefore see the server's.
	 */
	private static Pose poseAfterTick = Pose.STANDING;
	private static boolean swimmingAfterTick = false;

	@Override
	public void runTest(final ClientGameTestContext context) {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player != null) {
				poseAfterTick = client.player.getPose();
				swimmingAfterTick = client.player.isSwimming();
			}
		});
		configure(context, config -> {
			// The reset rules only exist in custom mode.
			config.setMode(ConfigMode.CUSTOM);
			config.setEnabled(CREATIVE_FLIGHT, true);
			config.setSingleplayerDefault(CREATIVE_FLIGHT, true);
			config.setResetOnWorldExit(false);
			config.setResetOnGameExit(false);
		});
		KeyMapping toggleKey = bindKey(context, CREATIVE_FLIGHT.toggleKeyName(), "key.keyboard.j");
		KeyMapping openSettingsKey = bindKey(context, FlightClient.OPEN_SETTINGS_KEY_NAME, "key.keyboard.k");
		KeyMapping freeFlightKey = bindKey(context, FREE_FLIGHT.toggleKeyName(), "key.keyboard.u");
		KeyMapping jetpackKey = bindKey(context, JETPACK.toggleKeyName(), "key.keyboard.y");
		KeyMapping entityFlightKey = bindKey(context, ENTITY_FLIGHT.toggleKeyName(), "key.keyboard.h");
		KeyMapping speedKey = bindKey(context, SpeedScroll.KEY_NAME, "key.keyboard.v");

		// Commands are allowed so that the game rules can be edited from the World Options screen, as in the README.
		try (TestSingleplayerContext singleplayer = context.worldBuilder()
				.adjustSettings(settings -> settings.setAllowCommands(true))
				.create()) {
			singleplayer.getConnection().waitForChunksRender();
			TestServerContext server = singleplayer.getServer();
			// Health must only change through fall damage while it is measured.
			server.runCommand("gamerule natural_health_regeneration false");
			// A damaging landing makes the server resend the player's velocity, which skews the next measurement, so
			// fall damage stays off except while checkFallDamage measures it.
			server.runCommand("gamerule fall_damage false");
			setGameMode(context, server, GameType.SURVIVAL);
			waitForGround(context);
			check(!context.computeOnClient(client -> client.player.getAbilities().mayfly),
					"Survival mode should not grant the mayfly ability itself");

			checkTakesOff(context, "in Survival mode");
			checkGameModeChangesKeepFlight(context, server);
			descendToGround(context);
			check(!isFlying(context), "landing should end the flight");

			checkNotKickedInSingleplayer(context);
			checkFallDamage(context, server);

			context.getInput().pressKey(toggleKey);
			context.waitTick();
			check(!isEnabled(context, CREATIVE_FLIGHT), "toggle key should disable the feature");
			check(!loadSavedConfig().toggles().isEnabled(CREATIVE_FLIGHT), "disabled state should be saved to the config file");
			screenshotActionBar(context, "flight-toggled-off");
			checkCannotFly(context, "in Survival mode with the mod disabled");
			checkVanillaCreativeFlight(context, server);

			context.getInput().pressKey(toggleKey);
			context.waitTick();
			check(isEnabled(context, CREATIVE_FLIGHT), "toggle key should enable the feature again");
			check(loadSavedConfig().toggles().isEnabled(CREATIVE_FLIGHT), "enabled state should be saved to the config file");
			screenshotActionBar(context, "flight-toggled-on");

			checkTakesOff(context, "in Survival mode before turning the mod off mid-air");
			context.getInput().pressKey(toggleKey);
			context.waitTick();
			check(!isFlying(context), "turning the mod off should end the flight it allowed");
			waitForGround(context);
			context.getInput().pressKey(toggleKey);
			context.waitTick();
			check(isEnabled(context, CREATIVE_FLIGHT), "toggle key should enable the feature again");

			checkCreativeFlightSpeed(context);
			checkTakeOffOnEnable(context, toggleKey);
			checkFreeFlight(context, server, freeFlightKey, toggleKey);
			checkJetpack(context, server, jetpackKey, toggleKey);
			checkEntityFlight(context, server, entityFlightKey, speedKey);
			checkSpeedScroll(context, speedKey, freeFlightKey, toggleKey);
			checkKeysInOtherModes(context, toggleKey, speedKey);
			checkSettingsKeyAndGameRules(context, openSettingsKey);

			// Leave this world disabled to check the reset on world exit below, and that joining the next world with
			// Creative Flight on does not start a flight.
			configure(context, config -> {
				config.setResetOnWorldExit(true);
				config.setOptions(config.options().withTakeOffOnEnable(true));
			});
			context.getInput().pressKey(toggleKey);
			context.waitTick();
			check(!isEnabled(context, CREATIVE_FLIGHT), "toggle key should disable the feature before leaving");
		}

		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getConnection().waitForChunksRender();
			check(isEnabled(context, CREATIVE_FLIGHT), "reset on world exit should restore the singleplayer default");
			context.waitTicks(5);
			check(!isFlying(context), "joining a world with Creative Flight on should not start a flight");
			configure(context, config -> config.setOptions(ModuleOptions.DEFAULTS));

			configure(context, config -> config.setResetOnWorldExit(false));
			context.getInput().pressKey(toggleKey);
			context.waitTick();
			check(!isEnabled(context, CREATIVE_FLIGHT), "toggle key should disable the feature before leaving");
		}

		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getConnection().waitForChunksRender();
			check(!isEnabled(context, CREATIVE_FLIGHT), "without reset on world exit the state should carry over");
		}

		configure(context, config -> config.setEnabled(CREATIVE_FLIGHT, true));
		unbindKey(context, toggleKey);
		unbindKey(context, openSettingsKey);
		unbindKey(context, freeFlightKey);
		unbindKey(context, jetpackKey);
		unbindKey(context, entityFlightKey);
		unbindKey(context, speedKey);
	}

	/**
	 * Measures flying at twice the vanilla speed: both the horizontal and the vertical speed double. Expects
	 * Creative Flight on and the player on the ground in Survival mode, and leaves them so.
	 */
	private static void checkCreativeFlightSpeed(final ClientGameTestContext context) {
		double[] vanilla = measureFlightSpeeds(context, "at 100% speed");
		configure(context, config -> config.setOptions(config.options().withSpeed(Speed.CREATIVE_FLIGHT, 2.0)));
		double[] doubled = measureFlightSpeeds(context, "at 200% speed");
		configure(context, config -> config.setOptions(ModuleOptions.DEFAULTS));
		String[] axes = {"horizontal", "vertical"};
		for (int i = 0; i < axes.length; i++) {
			double ratio = doubled[i] / vanilla[i];
			LOGGER.info("{} flying speed at 200% is {} times the speed at 100%", axes[i], "%.3f".formatted(ratio));
			check(Math.abs(ratio - 2.0) < 0.1, "the " + axes[i] + " flying speed at 200% should be twice the speed at "
					+ "100%, got " + ratio + " times");
		}
	}

	/**
	 * Takes off, flies forward and then up from a hover, and lands. Returns the horizontal and the vertical speed in
	 * blocks per tick, each averaged over {@link #SPEED_MEASURE_TICKS} ticks once the speed has built up. Flight speeds
	 * up the same way at every speed setting, so the measurements can be compared.
	 */
	private static double[] measureFlightSpeeds(final ClientGameTestContext context, final String situation) {
		checkTakesOff(context, "before measuring the flying speed " + situation);
		context.waitTicks(SPEED_SETTLE_TICKS);

		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(SPEED_SETTLE_TICKS);
		double[] start = horizontalPosition(context);
		context.waitTicks(SPEED_MEASURE_TICKS);
		double[] end = horizontalPosition(context);
		context.getInput().releaseKey(options -> options.keyUp);
		double horizontal = Math.hypot(end[0] - start[0], end[1] - start[1]) / SPEED_MEASURE_TICKS;
		context.waitTicks(SPEED_SETTLE_TICKS);

		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(SPEED_SETTLE_TICKS);
		double startY = y(context);
		context.waitTicks(SPEED_MEASURE_TICKS);
		double vertical = (y(context) - startY) / SPEED_MEASURE_TICKS;
		context.getInput().releaseKey(options -> options.keyJump);

		LOGGER.info("Flying speed {}: {} blocks/tick horizontally, {} blocks/tick up", situation,
				"%.4f".formatted(horizontal), "%.4f".formatted(vertical));
		descendToGround(context);
		return new double[] {horizontal, vertical};
	}

	private static double[] horizontalPosition(final ClientGameTestContext context) {
		return context.computeOnClient(client -> new double[] {client.player.getX(), client.player.getZ()});
	}

	/**
	 * Turning Creative Flight on starts a flight only with take off on enable, and then jumps off the ground first.
	 * Expects Creative Flight on and the player on the ground in Survival mode, and leaves them so.
	 */
	private static void checkTakeOffOnEnable(final ClientGameTestContext context, final KeyMapping toggleKey) {
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		context.getInput().pressKey(toggleKey);
		context.waitTicks(5);
		check(isEnabled(context, CREATIVE_FLIGHT) && !isFlying(context),
				"turning Creative Flight on should not start a flight while take off on enable is off");

		configure(context, config -> config.setOptions(config.options().withTakeOffOnEnable(true)));
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		double ground = y(context);
		context.getInput().pressKey(toggleKey);
		context.waitTicks(5);
		double height = y(context) - ground;
		LOGGER.info("Height 5 ticks after turning Creative Flight on with take off on enable: {}",
				"%.2f".formatted(height));
		check(isEnabled(context, CREATIVE_FLIGHT) && isFlying(context),
				"turning Creative Flight on should start a flight with take off on enable");
		check(height > 0.5, "taking off on enable should jump off the ground first, rose " + height + " blocks");
		descendToGround(context);
		check(!isFlying(context), "landing should end the flight started on enable");
		configure(context, config -> config.setOptions(ModuleOptions.DEFAULTS));
	}

	/**
	 * Checks Free Flight, turned on with its key, which turns Creative Flight off. Sneaking neither crouches nor slows
	 * the player, though on the ground it still stops them at edges. The player rises, sinks, and moves at exactly the
	 * set speeds and hovers without input, also in water, where they do not swim. Jump does not open the elytra, and
	 * turning Free Flight off mid-air lets the player fall. Expects Creative Flight on and the player on the ground in
	 * Survival mode, and leaves them so.
	 */
	private static void checkFreeFlight(final ClientGameTestContext context, final TestServerContext server,
			final KeyMapping freeFlightKey, final KeyMapping creativeFlightKey) {
		context.getInput().pressKey(freeFlightKey);
		context.waitTick();
		check(isEnabled(context, FREE_FLIGHT) && !isEnabled(context, CREATIVE_FLIGHT),
				"turning Free Flight on should turn Creative Flight off");
		screenshotActionBar(context, "flight-free-flight-on");
		double horizontal = Speed.perTick(Speed.FREE_FLIGHT_HORIZONTAL.defaultValue());
		double vertical = Speed.perTick(Speed.FREE_FLIGHT_VERTICAL.defaultValue());

		// On a platform one block up, sneak still stops the player at the edge, as the server, which sees sneak held,
		// would otherwise move them back, but neither crouches nor slows them.
		BlockPos ground = context.computeOnClient(client -> client.player.blockPosition());
		server.runCommand(fill(ground.offset(-PLATFORM_RADIUS, 0, -PLATFORM_RADIUS),
				ground.offset(PLATFORM_RADIUS, 0, PLATFORM_RADIUS), "stone"));
		server.runCommand(String.format(Locale.ROOT, "tp @a %d.5 %d %d.5", ground.getX(), ground.getY() + 1, ground.getZ()));
		context.waitFor(client -> client.player.getY() >= ground.getY() + 1);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(2);
		check(context.computeOnClient(client -> client.player.onGround()), "sneak should sink onto the platform");
		double[] start = horizontalPosition(context);
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTick();
		double[] firstTick = horizontalPosition(context);
		for (int tick = 1; tick < FREE_FLIGHT_TICKS; tick++) {
			context.waitTick();
			checkStanding(context, "while sneaking during Free Flight");
		}
		context.getInput().releaseKey(options -> options.keyUp);
		double[] end = horizontalPosition(context);
		double firstStep = Math.hypot(firstTick[0] - start[0], firstTick[1] - start[1]);
		double moved = Math.hypot(end[0] - start[0], end[1] - start[1]);
		LOGGER.info("Holding sneak and forward on a platform during Free Flight moved {} blocks in the first tick and {} "
				+ "in {} ticks", "%.3f".formatted(firstStep), "%.3f".formatted(moved), FREE_FLIGHT_TICKS);
		check(Math.abs(firstStep - horizontal) < SPEED_TOLERANCE,
				"sneak should not slow Free Flight, moved " + firstStep + " blocks in a tick");
		// The player stops while their hitbox still overlaps the platform, which ends half a block past its center row.
		double halfWidth = context.computeOnClient(client -> client.player.getBbWidth() / 2.0);
		check(moved < PLATFORM_RADIUS + 0.5 + halfWidth && context.computeOnClient(client -> client.player.onGround()),
				"sneak on the ground should stop the player at the platform's edge, moved " + moved + " blocks");
		context.getInput().releaseKey(options -> options.keyShift);
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(PLATFORM_RADIUS + 1);
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitFor(client -> client.player.onGround() && client.player.getY() < ground.getY() + 0.5);
		context.waitTick();
		checkStanding(context, "on the ground while sneaking during Free Flight");
		context.getInput().releaseKey(options -> options.keyShift);
		server.runCommand(fill(ground.offset(-PLATFORM_RADIUS, 0, -PLATFORM_RADIUS),
				ground.offset(PLATFORM_RADIUS, 0, PLATFORM_RADIUS), "air"));

		checkFreeFlightSpeeds(context, horizontal, vertical, "at the default speeds");
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(2);
		context.getInput().releaseKey(options -> options.keyJump);
		checkHovers(context, "during Free Flight");
		configure(context, config -> config.setOptions(config.options()
				.withSpeed(Speed.FREE_FLIGHT_HORIZONTAL, 22.0).withSpeed(Speed.FREE_FLIGHT_VERTICAL, 15.0)));
		checkFreeFlightSpeeds(context, Speed.perTick(22.0), Speed.perTick(15.0), "at 22 and 15 blocks/s");
		configure(context, config -> config.setOptions(ModuleOptions.DEFAULTS));

		checkFreeFlightInWater(context, server, horizontal);

		server.runCommand("item replace entity @a armor.chest with minecraft:elytra");
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(10);
		context.getInput().releaseKey(options -> options.keyJump);
		// Jump must be seen released for a tick, or the next press would not count as one.
		context.waitTick();
		tapJump(context);
		check(!context.computeOnClient(client -> client.player.isFallFlying()),
				"jump should not open the elytra during Free Flight");

		context.getInput().pressKey(freeFlightKey);
		context.waitTick();
		check(!isEnabled(context, FREE_FLIGHT), "the Free Flight key should turn it off");
		double before = y(context);
		context.waitTicks(5);
		double fell = before - y(context);
		LOGGER.info("Fell {} blocks in 5 ticks after turning Free Flight off mid-air", "%.2f".formatted(fell));
		check(fell > 0.5, "turning Free Flight off mid-air should let the player fall, fell " + fell + " blocks");
		// Without Free Flight, jump does open the elytra, so the check above means something.
		tapJump(context);
		check(context.computeOnClient(client -> client.player.isFallFlying()),
				"jump should open the elytra while falling without Free Flight");
		waitForGround(context);
		server.runCommand("item replace entity @a armor.chest with minecraft:air");

		context.getInput().pressKey(freeFlightKey);
		context.waitTick();
		context.getInput().pressKey(creativeFlightKey);
		context.waitTick();
		check(isEnabled(context, CREATIVE_FLIGHT) && !isEnabled(context, FREE_FLIGHT),
				"turning Creative Flight on should turn Free Flight off");
	}

	/**
	 * Checks the Jetpack, turned on with its key, which turns Creative Flight off. Walking keeps the vanilla speed,
	 * holding jump rises steadily at the speed a jump starts with, faster with Jump Boost, letting go falls, and it
	 * does nothing in water. Expects Creative Flight on and the player on the ground in Survival mode, and leaves them
	 * so.
	 */
	private static void checkJetpack(final ClientGameTestContext context, final TestServerContext server,
			final KeyMapping jetpackKey, final KeyMapping creativeFlightKey) {
		double walking = walkingSpeed(context, "without the Jetpack");
		context.getInput().pressKey(jetpackKey);
		context.waitTick();
		check(isEnabled(context, JETPACK) && !isEnabled(context, CREATIVE_FLIGHT),
				"turning the Jetpack on should turn Creative Flight off");
		screenshotActionBar(context, "flight-jetpack-on");
		double jetpackWalking = walkingSpeed(context, "with the Jetpack");
		check(Math.abs(jetpackWalking - walking) < SPEED_TOLERANCE,
				"the Jetpack should keep the vanilla walking speed " + walking + ", got " + jetpackWalking);

		double jump = context.computeOnClient(client -> client.player.getAttributeValue(Attributes.JUMP_STRENGTH));
		checkJetpackRise(context, jump, "without effects");
		server.runCommand("effect give @a minecraft:jump_boost 60 1 true");
		context.waitTicks(2);
		checkJetpackRise(context, jump + JUMP_BOOST_II, "with Jump Boost II");
		server.runCommand("effect clear @a minecraft:jump_boost");

		// A pit of water, one block lower than the ground around it so that the water stays put.
		BlockPos ground = context.computeOnClient(client -> client.player.blockPosition());
		BlockPos from = ground.offset(-POOL_RADIUS, -3, -POOL_RADIUS);
		BlockPos to = ground.offset(POOL_RADIUS, -1, POOL_RADIUS);
		server.runCommand(fill(from, to, "water"));
		server.runCommand(String.format(Locale.ROOT, "tp @a %d.5 %d %d.5", ground.getX(), ground.getY() - 3, ground.getZ()));
		context.waitFor(client -> client.player.isUnderWater());
		double startY = y(context);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(JETPACK_TICKS);
		context.getInput().releaseKey(options -> options.keyJump);
		double rose = (y(context) - startY) / JETPACK_TICKS;
		LOGGER.info("Holding jump with the Jetpack in water rose {} blocks/tick", "%.4f".formatted(rose));
		check(rose < jump / 2, "the Jetpack should do nothing in water, but the player rose " + rose + " blocks/tick");
		server.runCommand(String.format(Locale.ROOT, "tp @a %d.5 %d %d.5", ground.getX() + POOL_RADIUS + 2,
				ground.getY(), ground.getZ()));
		server.runCommand(fill(from, to.below(), "dirt"));
		server.runCommand(fill(from.atY(to.getY()), to, "grass_block"));
		waitForGround(context);

		context.getInput().pressKey(creativeFlightKey);
		context.waitTick();
		check(isEnabled(context, CREATIVE_FLIGHT) && !isEnabled(context, JETPACK),
				"turning Creative Flight on should turn the Jetpack off");
	}

	/**
	 * Holds jump from the ground with the Jetpack on, checks that every tick once in the air rises exactly
	 * {@code expected} blocks, and that letting go falls back to the ground.
	 */
	private static void checkJetpackRise(final ClientGameTestContext context, final double expected,
			final String situation) {
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(JETPACK_TICKS / 2);
		double startY = y(context);
		context.waitTicks(JETPACK_TICKS);
		double rose = (y(context) - startY) / JETPACK_TICKS;
		context.getInput().releaseKey(options -> options.keyJump);
		LOGGER.info("Holding jump with the Jetpack {} rose {} blocks/tick (expected {})", situation,
				"%.4f".formatted(rose), "%.4f".formatted(expected));
		check(Math.abs(rose - expected) < SPEED_TOLERANCE, "the Jetpack should rise " + expected + " blocks/tick "
				+ situation + ", got " + rose);
		// The player keeps rising for a while after letting go, as after a jump.
		double top = y(context);
		context.waitTicks(JETPACK_TICKS * 2);
		check(y(context) < top, "letting go of jump should let the player fall " + situation);
		waitForGround(context);
	}

	/**
	 * Checks Entity Flight with a boat and a saddled horse, mounted with {@code /ride}. Each rises, moves, and sinks
	 * at the set speeds and hovers without input; a boat faces where the player looks and strafes without turning, and
	 * falls once Entity Flight is turned off mid-air; a horse's jump is held back, as jump also raises it; sneak still
	 * dismounts. Turning Entity Flight on leaves Creative Flight on. Expects Creative Flight on and the player on the
	 * ground in Survival mode, and leaves them so, with Entity Flight off.
	 */
	private static void checkEntityFlight(final ClientGameTestContext context, final TestServerContext server,
			final KeyMapping entityFlightKey, final KeyMapping speedKey) {
		KeyMapping ascendKey = Objects.requireNonNull(KeyMapping.get(EntityFlight.ASCEND_KEY_NAME));
		KeyMapping descendKey = Objects.requireNonNull(KeyMapping.get(EntityFlight.DESCEND_KEY_NAME));
		check(context.computeOnClient(client -> ascendKey.getDefaultKey().equals(client.options.keyJump.getDefaultKey())
				&& descendKey.getDefaultKey().equals(client.options.keySprint.getDefaultKey())),
				"the vehicle keys should default to the jump and sprint keys");
		context.getInput().pressKey(entityFlightKey);
		context.waitTick();
		check(isEnabled(context, ENTITY_FLIGHT) && isEnabled(context, CREATIVE_FLIGHT),
				"turning Entity Flight on should leave Creative Flight on");
		screenshotActionBar(context, "flight-entity-flight-on");
		double horizontal = Speed.perTick(Speed.ENTITY_FLIGHT_HORIZONTAL.defaultValue());
		double vertical = Speed.perTick(Speed.ENTITY_FLIGHT_VERTICAL.defaultValue());

		mount(context, server, "oak_boat", "", AbstractBoat.class);
		checkVehicleSpeeds(context, ascendKey, descendKey, horizontal, vertical, "a boat");
		checkScrollAdjustsSpeed(context, speedKey, ENTITY_FLIGHT);
		// The boat turns to where the player looks, and the sideways keys move it sideways instead of turning both.
		float yaw = 60.0F;
		context.runOnClient(client -> client.player.setYRot(yaw));
		context.waitTick();
		float boatYaw = context.computeOnClient(client -> client.player.getVehicle().getYRot());
		check(Math.abs(Mth.wrapDegrees(boatYaw - yaw)) < 0.01F, "the boat should face where the player looks, "
				+ yaw + "°, got " + boatYaw + "°");
		Vec3 strafe = measureVehicleMovement(context, options -> options.keyLeft);
		float yawAfter = context.computeOnClient(client -> client.player.getYRot());
		double radians = Math.toRadians(yaw);
		Vec3 expected = new Vec3(Math.cos(radians), 0.0, Math.sin(radians)).scale(horizontal);
		LOGGER.info("Strafing left in a boat with Entity Flight moved {} per tick (expected {}), and the view turned "
				+ "from {}° to {}°", strafe, expected, yaw, yawAfter);
		check(strafe.distanceTo(expected) < SPEED_TOLERANCE, "strafing should move the boat " + expected
				+ " per tick, got " + strafe);
		check(Math.abs(Mth.wrapDegrees(yawAfter - yaw)) < 0.01F, "strafing should not turn the player, turned from "
				+ yaw + "° to " + yawAfter + "°");
		context.getInput().pressKey(entityFlightKey);
		context.waitTick();
		check(!isEnabled(context, ENTITY_FLIGHT), "the Entity Flight key should turn it off");
		double before = vehicleY(context);
		context.waitTicks(10);
		double fell = before - vehicleY(context);
		LOGGER.info("The boat fell {} blocks in 10 ticks after turning Entity Flight off mid-air", "%.2f".formatted(fell));
		check(fell > 0.5, "turning Entity Flight off mid-air should let the boat fall, fell " + fell + " blocks");
		context.waitFor(client -> client.player.getVehicle().onGround());
		context.getInput().pressKey(entityFlightKey);
		context.waitTick();
		dismount(context, server, "oak_boat");

		// Without Entity Flight, holding jump on a horse charges its leap, so the check below means something.
		context.getInput().pressKey(entityFlightKey);
		context.waitTick();
		mount(context, server, "horse", "{Tame: 1b, equipment: {saddle: {id: \"minecraft:saddle\"}}}",
				AbstractHorse.class);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(5);
		float charge = context.computeOnClient(client -> client.player.getJumpRidingScale());
		context.getInput().releaseKey(options -> options.keyJump);
		check(charge > 0.0F, "holding jump should charge the horse's leap without Entity Flight, got " + charge);
		context.waitTicks(20);
		context.waitFor(client -> client.player.getVehicle().onGround());
		context.getInput().pressKey(entityFlightKey);
		context.waitTick();
		check(isEnabled(context, ENTITY_FLIGHT), "the Entity Flight key should turn it on again");
		double startY = vehicleY(context);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(5);
		charge = context.computeOnClient(client -> client.player.getJumpRidingScale());
		boolean jumpable = context.computeOnClient(client -> client.player.jumpableVehicle() != null);
		context.getInput().releaseKey(options -> options.keyJump);
		check(charge == 0.0F && !jumpable, "holding jump should not charge the horse's leap during Entity Flight, got "
				+ charge + (jumpable ? " with a jump bar" : ""));
		check(vehicleY(context) > startY + vertical * 3, "jump should raise the horse during Entity Flight");
		checkVehicleSpeeds(context, ascendKey, descendKey, horizontal, vertical, "a horse");
		dismount(context, server, "horse");
		waitForGround(context);

		context.getInput().pressKey(entityFlightKey);
		context.waitTick();
		check(!isEnabled(context, ENTITY_FLIGHT) && isEnabled(context, CREATIVE_FLIGHT),
				"turning Entity Flight off should leave Creative Flight on");
	}

	/**
	 * Checks that the scroll wheel adjusts the speeds of the module that moves the player while the speed key is held,
	 * and otherwise switches the hotbar slot: without the key, and with it while no module moves the player. Entity
	 * Flight's speeds are checked in {@link #checkEntityFlight}. Expects Creative Flight on and the player on the
	 * ground in Survival mode, and leaves them so.
	 */
	private static void checkSpeedScroll(final ClientGameTestContext context, final KeyMapping speedKey,
			final KeyMapping freeFlightKey, final KeyMapping creativeFlightKey) {
		checkScrollSwitchesSlot(context, speedKey, "with the speed key while standing on the ground");
		checkTakesOff(context, "before scrolling its speed");
		checkScrollSwitchesSlot(context, null, "without the speed key while flying");
		checkScrollAdjustsSpeed(context, speedKey, CREATIVE_FLIGHT);
		descendToGround(context);
		context.getInput().pressKey(freeFlightKey);
		context.waitTick();
		checkScrollAdjustsSpeed(context, speedKey, FREE_FLIGHT);
		context.getInput().pressKey(creativeFlightKey);
		context.waitTick();
		check(isEnabled(context, CREATIVE_FLIGHT), "the toggle key should turn Creative Flight on again");
		waitForGround(context);
	}

	/**
	 * Scrolls a notch up while holding the speed key and checks that {@code module}'s speeds change by a notch and are
	 * saved, and that the hotbar slot stays; then scrolls back down.
	 */
	private static void checkScrollAdjustsSpeed(final ClientGameTestContext context, final KeyMapping speedKey,
			final Module module) {
		int slot = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
		ModuleOptions before = context.computeOnClient(client -> FlightClient.controller().options());
		ModuleOptions expected = before.scrolled(module, 1);
		context.getInput().holdKey(speedKey);
		context.getInput().scroll(1.0);
		context.waitTick();
		ModuleOptions after = context.computeOnClient(client -> FlightClient.controller().options());
		ModuleOptions saved = loadSavedConfig().options();
		int slotAfter = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
		screenshotActionBar(context, "flight-speed-" + module.name().toLowerCase(Locale.ROOT).replace('_', '-'));
		context.getInput().scroll(-1.0);
		context.waitTick();
		context.getInput().releaseKey(speedKey);
		ModuleOptions restored = context.computeOnClient(client -> FlightClient.controller().options());
		LOGGER.info("Scrolling with the speed key adjusted {} to {}", module.displayName().getString(),
				SpeedScroll.message(module, after).getString());
		check(after.equals(expected) && saved.equals(expected), "a notch up with the speed key should adjust and save "
				+ module + " as " + expected + ", got " + after + " and saved " + saved);
		check(restored.equals(before) && loadSavedConfig().options().equals(before),
				"a notch down should restore and save " + before + ", got " + restored);
		check(slotAfter == slot, "scrolling with the speed key should keep hotbar slot " + slot + ", got " + slotAfter);
	}

	/**
	 * Scrolls a notch up, holding {@code speedKey} unless it is {@code null}, and checks that the hotbar slot changes
	 * and the speeds do not; then scrolls back down.
	 */
	private static void checkScrollSwitchesSlot(final ClientGameTestContext context, final @Nullable KeyMapping speedKey,
			final String situation) {
		int slot = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
		ModuleOptions before = context.computeOnClient(client -> FlightClient.controller().options());
		if (speedKey != null) {
			context.getInput().holdKey(speedKey);
		}
		context.getInput().scroll(1.0);
		context.waitTick();
		int slotAfter = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
		ModuleOptions after = context.computeOnClient(client -> FlightClient.controller().options());
		context.getInput().scroll(-1.0);
		context.waitTick();
		if (speedKey != null) {
			context.getInput().releaseKey(speedKey);
		}
		check(slotAfter != slot && after.equals(before), "scrolling " + situation + " should switch the hotbar slot, "
				+ "not the speeds, but the slot went from " + slot + " to " + slotAfter);
	}

	/**
	 * Summons {@code type} with {@code nbt} next to the player and mounts the player on it, then waits until the
	 * player controls it.
	 */
	private static void mount(final ClientGameTestContext context, final TestServerContext server, final String type,
			final String nbt, final Class<? extends Entity> vehicleClass) {
		server.runCommand(("execute at @p run summon minecraft:" + type + " ~ ~ ~ " + nbt).strip());
		server.runCommand("ride @p mount @n[type=minecraft:" + type + "]");
		context.waitFor(client -> vehicleClass.isInstance(client.player.getControlledVehicle()));
		context.waitTicks(2);
	}

	/** Checks that sneak dismounts the player, and removes the vehicle. */
	private static void dismount(final ClientGameTestContext context, final TestServerContext server,
			final String type) {
		context.getInput().holdKey(options -> options.keyShift);
		context.waitFor(client -> !client.player.isPassenger(), 20);
		context.getInput().releaseKey(options -> options.keyShift);
		server.runCommand("kill @e[type=minecraft:" + type + "]");
		server.runCommand("kill @e[type=minecraft:item]");
	}

	/**
	 * Rises, hovers, moves forward, sinks, and sinks without input at a set descent speed in the vehicle the player
	 * controls during Entity Flight, and checks that every tick covers exactly the set distance. Ends higher than it
	 * started.
	 */
	private static void checkVehicleSpeeds(final ClientGameTestContext context, final KeyMapping ascendKey,
			final KeyMapping descendKey, final double horizontal, final double vertical, final String vehicle) {
		double rose = measureVehicleMovement(context, options -> ascendKey).y;
		// Rise some more, so that the sinking below stays clear of the ground.
		context.getInput().holdKey(ascendKey);
		context.waitTicks(FREE_FLIGHT_TICKS * 2);
		context.getInput().releaseKey(ascendKey);
		double before = vehicleY(context);
		context.waitTicks(HOVER_TICKS);
		double drift = Math.abs(vehicleY(context) - before);
		Vec3 forward = measureVehicleMovement(context, options -> options.keyUp);
		double sank = -measureVehicleMovement(context, options -> descendKey).y;
		configure(context, config -> config.setOptions(config.options().withSpeed(Speed.ENTITY_FLIGHT_DESCENT, 2.0)));
		double descent = -measureVehicleMovement(context, null).y;
		configure(context, config -> config.setOptions(ModuleOptions.DEFAULTS));

		LOGGER.info("Entity Flight in {}: rose {}, moved {} level ({} up), sank {} blocks/tick (expected {} and {}), "
				+ "drifted {} blocks in {} ticks, and sank {} blocks/tick at 2 blocks/s", vehicle, "%.4f".formatted(rose),
				"%.4f".formatted(forward.horizontalDistance()), "%.4f".formatted(forward.y), "%.4f".formatted(sank),
				"%.4f".formatted(vertical), "%.4f".formatted(horizontal), "%.4f".formatted(drift), HOVER_TICKS,
				"%.4f".formatted(descent));
		check(Math.abs(rose - vertical) < SPEED_TOLERANCE && Math.abs(sank - vertical) < SPEED_TOLERANCE,
				"Entity Flight should raise and lower " + vehicle + " " + vertical + " blocks/tick, got " + rose + " and "
						+ sank);
		check(drift < SPEED_TOLERANCE, vehicle + " should hover during Entity Flight, but moved " + drift + " blocks");
		check(Math.abs(forward.horizontalDistance() - horizontal) < SPEED_TOLERANCE && Math.abs(forward.y) < SPEED_TOLERANCE,
				"Entity Flight should move " + vehicle + " " + horizontal + " blocks/tick level, got " + forward);
		check(Math.abs(descent - Speed.perTick(2.0)) < SPEED_TOLERANCE, vehicle + " should sink "
				+ Speed.perTick(2.0) + " blocks/tick at a descent speed of 2 blocks/s, got " + descent);
	}

	/**
	 * Holds {@code key}, or nothing if it is {@code null}, and returns the vehicle's movement per tick once it is
	 * steady: the vehicle moves before the player takes in the keys of a tick, so it follows the movement keys a tick
	 * late.
	 */
	private static Vec3 measureVehicleMovement(final ClientGameTestContext context,
			final @Nullable Function<Options, KeyMapping> key) {
		if (key != null) {
			context.getInput().holdKey(key);
		}
		context.waitTicks(2);
		Vec3 start = context.computeOnClient(client -> client.player.getVehicle().position());
		context.waitTicks(FREE_FLIGHT_TICKS);
		Vec3 end = context.computeOnClient(client -> client.player.getVehicle().position());
		if (key != null) {
			context.getInput().releaseKey(key);
		}
		context.waitTicks(2);
		return end.subtract(start).scale(1.0 / FREE_FLIGHT_TICKS);
	}

	private static double vehicleY(final ClientGameTestContext context) {
		return context.computeOnClient(client -> client.player.getVehicle().getY());
	}

	/** Walks forward from a standstill and returns the speed once it has built up, in blocks per tick. */
	private static double walkingSpeed(final ClientGameTestContext context, final String situation) {
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(SPEED_SETTLE_TICKS);
		double[] start = horizontalPosition(context);
		context.waitTicks(SPEED_MEASURE_TICKS);
		double[] end = horizontalPosition(context);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(SPEED_SETTLE_TICKS);
		double speed = Math.hypot(end[0] - start[0], end[1] - start[1]) / SPEED_MEASURE_TICKS;
		LOGGER.info("Walking speed {}: {} blocks/tick", situation, "%.4f".formatted(speed));
		return speed;
	}

	/**
	 * Rises, moves forward, and sinks during Free Flight and checks that every tick covers exactly the set distance.
	 * Ends higher than it started.
	 */
	private static void checkFreeFlightSpeeds(final ClientGameTestContext context, final double horizontal,
			final double vertical, final String situation) {
		double startY = y(context);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(FREE_FLIGHT_TICKS);
		context.getInput().releaseKey(options -> options.keyJump);
		double rose = (y(context) - startY) / FREE_FLIGHT_TICKS;

		double[] start = horizontalPosition(context);
		double levelY = y(context);
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(FREE_FLIGHT_TICKS);
		context.getInput().releaseKey(options -> options.keyUp);
		double[] end = horizontalPosition(context);
		double moved = Math.hypot(end[0] - start[0], end[1] - start[1]) / FREE_FLIGHT_TICKS;
		double drift = Math.abs(y(context) - levelY);

		// Sinking only half as long stays clear of the ground.
		double topY = y(context);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(FREE_FLIGHT_TICKS / 2);
		context.getInput().releaseKey(options -> options.keyShift);
		double sank = (topY - y(context)) / (FREE_FLIGHT_TICKS / 2);

		LOGGER.info("Free Flight {}: rose {}, moved {}, sank {} blocks/tick (expected {} and {})", situation,
				"%.4f".formatted(rose), "%.4f".formatted(moved), "%.4f".formatted(sank), "%.4f".formatted(vertical),
				"%.4f".formatted(horizontal));
		check(Math.abs(rose - vertical) < SPEED_TOLERANCE && Math.abs(sank - vertical) < SPEED_TOLERANCE,
				"Free Flight should rise and sink " + vertical + " blocks/tick " + situation + ", got " + rose + " and "
						+ sank);
		check(Math.abs(moved - horizontal) < SPEED_TOLERANCE && drift < SPEED_TOLERANCE,
				"Free Flight should move " + horizontal + " blocks/tick level " + situation + ", got " + moved
						+ " and drifted " + drift + " blocks");
	}

	/**
	 * Fills a glass pool around the hovering player and checks that Free Flight ignores the water: the player hovers,
	 * moves at the set speed, and does not swim while sprinting. The glass keeps the water from flowing out.
	 */
	private static void checkFreeFlightInWater(final ClientGameTestContext context, final TestServerContext server,
			final double horizontal) {
		BlockPos center = context.computeOnClient(client -> client.player.blockPosition());
		BlockPos from = center.offset(-POOL_RADIUS, -2, -POOL_RADIUS);
		BlockPos to = center.offset(POOL_RADIUS, 3, POOL_RADIUS);
		server.runCommand(fill(from.offset(-1, -1, -1), to.offset(1, 1, 1), "glass hollow"));
		server.runCommand(fill(from, to, "water"));
		context.waitFor(client -> client.player.isInWater() && client.player.isUnderWater());
		checkHovers(context, "in water during Free Flight");

		double[] start = horizontalPosition(context);
		context.getInput().holdKey(options -> options.keySprint);
		context.getInput().holdKey(options -> options.keyUp);
		for (int tick = 0; tick < POOL_RADIUS; tick++) {
			context.waitTick();
			check(!context.computeOnClient(client -> swimmingAfterTick),
					"sprinting in water should not swim during Free Flight");
		}
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keySprint);
		double[] end = horizontalPosition(context);
		double moved = Math.hypot(end[0] - start[0], end[1] - start[1]) / POOL_RADIUS;
		LOGGER.info("Free Flight in water moved {} blocks/tick (expected {})", "%.4f".formatted(moved),
				"%.4f".formatted(horizontal));
		check(Math.abs(moved - horizontal) < SPEED_TOLERANCE, "water should not slow Free Flight, moved " + moved
				+ " blocks/tick");
		checkStanding(context, "in water during Free Flight");
		server.runCommand(fill(from.offset(-1, -1, -1), to.offset(1, 1, 1), "air"));
	}

	/** Holds jump for one tick, which the game sees as held, unlike a press and release within one tick. */
	private static void tapJump(final ClientGameTestContext context) {
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTick();
		context.getInput().releaseKey(options -> options.keyJump);
	}

	/** Checks that the player stays at the same height without input. */
	private static void checkHovers(final ClientGameTestContext context, final String situation) {
		double before = y(context);
		context.waitTicks(HOVER_TICKS);
		double drift = Math.abs(y(context) - before);
		LOGGER.info("Height changed by {} in {} ticks without input {}", "%.4f".formatted(drift), HOVER_TICKS, situation);
		check(drift < SPEED_TOLERANCE, "the player should hover " + situation + ", but moved " + drift + " blocks");
	}

	/** Checks that the local player neither crouches nor takes the crouching pose; see {@link #poseAfterTick}. */
	private static void checkStanding(final ClientGameTestContext context, final String situation) {
		Pose pose = context.computeOnClient(client -> poseAfterTick);
		boolean crouching = context.computeOnClient(client -> client.player.isCrouching());
		check(!crouching && pose == Pose.STANDING, "the player should stand " + situation + ", but the pose is " + pose
				+ " and crouching is " + crouching);
	}

	private static String fill(final BlockPos from, final BlockPos to, final String block) {
		return String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:%s", from.getX(), from.getY(), from.getZ(),
				to.getX(), to.getY(), to.getZ(), block);
	}

	/**
	 * Switches through every game mode while flying and checks that the player keeps flying and hovering.
	 */
	private static void checkGameModeChangesKeepFlight(final ClientGameTestContext context, final TestServerContext server) {
		for (GameType mode : GAME_MODE_CYCLE) {
			double before = y(context);
			setGameMode(context, server, mode);
			context.waitTicks(HOVER_CHECK_TICKS);
			check(isFlying(context), "switching to " + mode.getName() + " mode should keep the player flying");
			double drop = before - y(context);
			LOGGER.info("Height lost in {} ticks after switching to {} mode while flying: {}",
					HOVER_CHECK_TICKS, mode.getName(), "%.2f".formatted(drop));
			check(drop < 0.1, "the player should keep hovering after switching to " + mode.getName() + " mode, but fell "
					+ drop + " blocks");
		}
	}

	/**
	 * Hovers longer than a server without allow-flight tolerates, then flies forward. The integrated server of a
	 * singleplayer world allows flight and skips the movement speed check for the world's owner, so the player stays
	 * connected.
	 */
	private static void checkNotKickedInSingleplayer(final ClientGameTestContext context) {
		checkTakesOff(context, "before hovering in singleplayer");
		context.waitTicks(MAX_FLOATING_TICKS * 2);
		context.getInput().holdKey(options -> options.keySprint);
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(MAX_FLOATING_TICKS / 2);
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keySprint);
		check(context.computeOnClient(client -> client.level != null && client.player != null),
				"the owner of a singleplayer world should not be kicked for flying");
		check(isFlying(context), "the player should still be flying after hovering and flying forward");
		LOGGER.info("Still connected after hovering for {} ticks and flying forward for {} ticks in singleplayer",
				MAX_FLOATING_TICKS * 2, MAX_FLOATING_TICKS / 2);
		descendToGround(context);
	}

	/**
	 * Flies up and lands twice: once with the default game rules, where the server applies fall damage because it does
	 * not consider the player able to fly, and once with the {@code fall_damage} game rule turned off, as the README
	 * suggests.
	 */
	private static void checkFallDamage(final ClientGameTestContext context, final TestServerContext server) {
		// The game rule's default; the rest of the test keeps it off.
		server.runCommand("gamerule fall_damage true");
		check(server.computeOnServer(s -> s.getGameRules().get(GameRules.FALL_DAMAGE)),
				"the fall_damage game rule should be back at its default, on");
		float damage = flyUpAndLand(context, server);
		LOGGER.info("Fall damage after flying {} blocks up and landing with default game rules: {}", FALL_HEIGHT, damage);
		check(damage > 0.0F, "the server should apply fall damage after landing from a flight in Survival mode");

		server.runCommand("gamerule fall_damage false");
		check(!server.computeOnServer(s -> s.getGameRules().get(GameRules.FALL_DAMAGE)),
				"the fall_damage game rule should be off after the command from the README");
		damage = flyUpAndLand(context, server);
		LOGGER.info("Fall damage after flying {} blocks up and landing with fall_damage off: {}", FALL_HEIGHT, damage);
		check(damage == 0.0F, "landing should not hurt with the fall_damage game rule off, got " + damage);
	}

	/**
	 * Heals the player, takes off, climbs {@link #FALL_HEIGHT} blocks, sneaks down until landing, and returns the
	 * health lost.
	 */
	private static float flyUpAndLand(final ClientGameTestContext context, final TestServerContext server) {
		server.runOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			player.setHealth(player.getMaxHealth());
		});
		double ground = y(context);
		float healthBefore = serverHealth(server);
		checkTakesOff(context, "before measuring fall damage");
		context.getInput().holdKey(options -> options.keyJump);
		context.waitFor(client -> client.player.getY() >= ground + FALL_HEIGHT);
		context.getInput().releaseKey(options -> options.keyJump);
		descendToGround(context);
		context.waitTicks(5);
		return healthBefore - serverHealth(server);
	}

	private static float serverHealth(final TestServerContext server) {
		return server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth());
	}

	/**
	 * With the mod disabled, Creative mode flight and its end on switching to Survival mode stay vanilla.
	 */
	private static void checkVanillaCreativeFlight(final ClientGameTestContext context, final TestServerContext server) {
		setGameMode(context, server, GameType.CREATIVE);
		checkTakesOff(context, "in Creative mode with the mod disabled");
		setGameMode(context, server, GameType.SURVIVAL);
		check(!isFlying(context), "switching to Survival mode should end the flight while the mod is disabled");
		waitForGround(context);
	}

	/**
	 * In disabled mode the toggle key changes nothing and says so, the player cannot take off, and a flight that only
	 * the mod allowed ends. Then checks OneConfig mode, when OneConfig is installed. Expects the custom setting to be
	 * on and the player to be on the ground in Survival mode.
	 */
	private static void checkKeysInOtherModes(final ClientGameTestContext context, final KeyMapping toggleKey,
			final KeyMapping speedKey) {
		checkTakesOff(context, "in Survival mode before switching to disabled mode");
		configure(context, config -> config.setMode(ConfigMode.DISABLED));
		context.waitTick();
		check(!isFlying(context), "switching to disabled mode should end the flight the mod allowed");
		waitForGround(context);
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(isEnabled(context, CREATIVE_FLIGHT), "the toggle key should change nothing in disabled mode");
		screenshotActionBar(context, "flight-toggle-unavailable");
		checkCannotFly(context, "in Survival mode in disabled mode");
		configure(context, config -> config.setMode(ConfigMode.CUSTOM));
		checkOneConfigMode(context, toggleKey, speedKey);
	}

	/**
	 * In OneConfig mode, when OneConfig is installed, the master toggle on the mod's card decides whether the modules
	 * are active: while it is off, the player cannot take off, the toggle key changes nothing, and the mod's page is
	 * greyed out. Once it is on, Creative Flight, on by default, lets the player take off; the scroll wheel and the
	 * toggle key change the settings on the mod's OneConfig page and leave the custom ones alone; OneConfig's file and
	 * the card follow the changes; and turning an exclusive module on on the page turns the others off. Expects the
	 * custom Creative Flight to be on and the player to be on the ground in Survival mode.
	 */
	private static void checkOneConfigMode(final ClientGameTestContext context, final KeyMapping toggleKey,
			final KeyMapping speedKey) {
		if (!OneConfigBridge.isAvailable()) {
			LOGGER.info("OneConfig is not installed, so OneConfig mode is not checked");
			return;
		}
		configure(context, config -> config.setMode(ConfigMode.ONECONFIG));
		check(!isOneConfigMasterEnabled(context), "OneConfig's master toggle should be off by default");
		check(isOneConfigEnabled(context, CREATIVE_FLIGHT), "Creative Flight should be on by default on OneConfig's page");
		checkCannotFly(context, "in Survival mode in OneConfig mode with the master toggle off");
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(isOneConfigEnabled(context, CREATIVE_FLIGHT),
				"with OneConfig's master toggle off, the toggle key should change nothing");
		screenshotActionBar(context, "flight-toggle-master-off");
		Path cardOff = screenshotOneConfig(context, OneConfigTestSupport::openModList, "flight-oneconfig-card-off");
		screenshotOneConfig(context, OneConfigBridge::openOneConfig, "flight-oneconfig-page-off");

		context.runOnClient(client -> OneConfigTestSupport.setMasterEnabled(true));
		Path cardOn = screenshotOneConfig(context, OneConfigTestSupport::openModList, "flight-oneconfig-card-on");
		checkCardFollowsToggle(cardOn, cardOff);
		screenshotOneConfig(context, OneConfigBridge::openOneConfig, "flight-oneconfig-page-on");
		checkTakesOff(context, "in Survival mode in OneConfig mode with the master toggle on");

		// Before anything opens OneConfig's screen again: closing it saves, which would hide a change that was never
		// saved.
		Speed speed = Speed.CREATIVE_FLIGHT;
		double scrolled = speed.scrolled(speed.defaultValue(), 1);
		context.getInput().holdKey(speedKey);
		context.getInput().scroll(1.0);
		context.waitTick();
		context.getInput().releaseKey(speedKey);
		double applied = context.computeOnClient(client -> FlightClient.controller().options().speed(speed));
		check(applied == scrolled, "in OneConfig mode scrolling should adjust the speed on OneConfig's page to "
				+ scrolled + ", got " + applied);
		checkOneConfigFile(context, OneConfigBridge.speedProperty(speed), scrolled);
		context.getInput().holdKey(speedKey);
		context.getInput().scroll(-1.0);
		context.waitTick();
		context.getInput().releaseKey(speedKey);
		checkOneConfigFile(context, OneConfigBridge.speedProperty(speed), speed.defaultValue());
		descendToGround(context);

		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(!isOneConfigEnabled(context, CREATIVE_FLIGHT),
				"in OneConfig mode the toggle key should switch Creative Flight on OneConfig's page");
		check(isEnabled(context, CREATIVE_FLIGHT), "in OneConfig mode the toggle key should leave the custom setting alone");
		checkOneConfigFile(context, OneConfigBridge.toggleProperty(CREATIVE_FLIGHT), false);
		screenshotActionBar(context, "flight-toggled-in-oneconfig");
		checkCannotFly(context, "in Survival mode in OneConfig mode with Creative Flight off on OneConfig's page");
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(isOneConfigEnabled(context, CREATIVE_FLIGHT),
				"in OneConfig mode the toggle key should turn Creative Flight on again");

		context.runOnClient(client -> OneConfigTestSupport.setToggle(FREE_FLIGHT, true));
		check(isOneConfigEnabled(context, FREE_FLIGHT) && !isOneConfigEnabled(context, CREATIVE_FLIGHT),
				"turning Free Flight on on OneConfig's page should turn Creative Flight off");
		context.runOnClient(client -> OneConfigTestSupport.setToggle(CREATIVE_FLIGHT, true));
		check(isOneConfigEnabled(context, CREATIVE_FLIGHT) && !isOneConfigEnabled(context, FREE_FLIGHT),
				"turning Creative Flight on on OneConfig's page should turn Free Flight off");

		context.runOnClient(client -> OneConfigTestSupport.setMasterEnabled(false));
		checkCannotFly(context, "in Survival mode in OneConfig mode after turning the master toggle off");
		configure(context, config -> config.setMode(ConfigMode.CUSTOM));
	}

	/**
	 * Waits until OneConfig's file for the mod holds {@code expected} under {@code id}. OneConfig writes its file only
	 * when it saves, so this fails if a change was never saved.
	 */
	private static void checkOneConfigFile(final ClientGameTestContext context, final String id,
			final Object expected) {
		Path file = FabricLoader.getInstance().getConfigDir().resolve(OneConfigBridge.CONFIG_FILE_NAME);
		for (int tick = 0; tick < ONECONFIG_FILE_TIMEOUT_TICKS; tick++) {
			if (holds(readOneConfigValue(file, id), expected)) {
				LOGGER.info("OneConfig's file holds {} = {}", id, expected);
				return;
			}
			context.waitTick();
		}
		throw new AssertionError("OneConfig's file " + file + " should hold " + id + " = " + expected + ", but holds: "
				+ readOrMissing(file));
	}

	/** A value in OneConfig's file, or {@code null} if the file or the value is missing or unreadable. */
	private static @Nullable JsonElement readOneConfigValue(final Path file, final String id) {
		try {
			return JsonParser.parseString(Files.readString(file)).getAsJsonObject().get(id);
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	/**
	 * Whether {@code value} is {@code expected}: the same boolean, or a number within float precision, as OneConfig
	 * stores the speeds as floats.
	 */
	private static boolean holds(final @Nullable JsonElement value, final Object expected) {
		if (value == null || !value.isJsonPrimitive()) {
			return false;
		}
		return switch (expected) {
			case Boolean bool -> value.getAsJsonPrimitive().isBoolean() && value.getAsBoolean() == bool;
			case Double number -> value.getAsJsonPrimitive().isNumber()
					&& Math.abs(value.getAsDouble() - number) < 1.0e-6;
			default -> throw new IllegalArgumentException("unexpected value " + expected);
		};
	}

	private static String readOrMissing(final Path file) {
		try {
			return Files.readString(file);
		} catch (IOException e) {
			return "(unreadable: " + e + ")";
		}
	}

	/** Opens a OneConfig screen with {@code open}, takes a screenshot with the cursor in a corner, and closes it. */
	private static Path screenshotOneConfig(final ClientGameTestContext context, final Runnable open,
			final String name) {
		context.runOnClient(client -> open.run());
		context.waitFor(client -> client.gui.screen() != null);
		context.waitTicks(ONECONFIG_SCREEN_TICKS);
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(2);
		Path screenshot = context.takeScreenshot(name);
		context.setScreen(() -> null);
		return screenshot;
	}

	/**
	 * Checks that the mod's card in OneConfig's mod list follows the toggle: its name bar is OneConfig's blue while the
	 * toggle is on and grey while it is off. Only pixels that are blue with the toggle on and grey with it off count,
	 * so whatever looks the same in both screenshots drops out. This depends on OneConfig's look: if it fails after a
	 * OneConfig update, start with the two screenshots.
	 */
	private static void checkCardFollowsToggle(final Path on, final Path off) {
		BufferedImage onImage = readImage(on);
		BufferedImage offImage = readImage(off);
		check(onImage.getWidth() == offImage.getWidth() && onImage.getHeight() == offImage.getHeight(),
				"the two screenshots of OneConfig's mod list should have the same size");
		int count = 0;
		int minX = Integer.MAX_VALUE;
		int minY = Integer.MAX_VALUE;
		int maxX = -1;
		int maxY = -1;
		for (int y = 0; y < onImage.getHeight(); y++) {
			for (int x = 0; x < onImage.getWidth(); x++) {
				if (isOneConfigBlue(onImage.getRGB(x, y)) && isOneConfigGrey(offImage.getRGB(x, y))) {
					count++;
					minX = Math.min(minX, x);
					minY = Math.min(minY, y);
					maxX = Math.max(maxX, x);
					maxY = Math.max(maxY, y);
				}
			}
		}
		double percent = 100.0 * count / (onImage.getWidth() * onImage.getHeight());
		LOGGER.info("The card's name bar changed from blue to grey in {} pixels ({}%), x {}..{}, y {}..{}",
				count, String.format(Locale.ROOT, "%.2f", percent), minX, maxX, minY, maxY);
		check(percent >= MIN_NAME_BAR_PERCENT, "the mod's card in OneConfig's mod list should follow the toggle: only "
				+ String.format(Locale.ROOT, "%.2f", percent) + "% of the screenshot changed from blue to grey");
	}

	/** The blue of a toggle that is on, at OneConfig's default theme: about rgb(50, 81, 255). */
	private static boolean isOneConfigBlue(final int rgb) {
		int red = (rgb >> 16) & 0xFF;
		int blue = rgb & 0xFF;
		return blue > 200 && blue - red > 150;
	}

	/** The grey of a toggle that is off, at OneConfig's default theme: about rgb(51, 59, 71). */
	private static boolean isOneConfigGrey(final int rgb) {
		int red = (rgb >> 16) & 0xFF;
		int blue = rgb & 0xFF;
		return Math.abs(blue - red) < 40 && blue < 120;
	}

	private static BufferedImage readImage(final Path path) {
		try {
			BufferedImage image = ImageIO.read(path.toFile());
			check(image != null, "could not read " + path);
			return image;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * Opens the settings with the key binding, then takes screenshots of the game rules the README points to, in
	 * English and in Simplified Chinese.
	 */
	private static void checkSettingsKeyAndGameRules(final ClientGameTestContext context,
			final KeyMapping openSettingsKey) {
		context.getInput().pressKey(openSettingsKey);
		context.waitForScreen(FlightConfigScreen.class);
		context.setScreen(() -> null);

		// Keep the cursor away from the widgets so no tooltip covers them.
		context.getInput().setCursorPos(0, 0);
		for (String language : List.of("en_us", "zh_cn")) {
			switchLanguage(context, language);
			takeGameRuleScreenshot(context, "fall", "game-rules-fall-" + language);
			takeGameRuleScreenshot(context, "movement", "game-rules-movement-" + language);
		}
		switchLanguage(context, "en_us");
	}

	/**
	 * Follows the path the README gives to the game rules (Game Menu, World Options, Edit Game Rules) and takes
	 * screenshots of the World Options screen and of the rules matching {@code search}. The game rules button sits in
	 * a scrolling container that {@code clickScreenButton} cannot reach, so the rules screen is opened the same way
	 * the button opens it.
	 */
	private static void takeGameRuleScreenshot(final ClientGameTestContext context, final String search,
			final String name) {
		context.setScreen(() -> new PauseScreen(true));
		context.clickScreenButton("options.worldOptions.button");
		context.waitForScreen(WorldOptionsScreen.class);
		context.takeScreenshot("world-options-" + name);
		context.setScreen(() -> {
			Minecraft client = Minecraft.getInstance();
			Screen worldOptions = client.gui.screen();
			return new InWorldGameRulesScreen(client.player.connection,
					rules -> client.gui.setScreen(worldOptions), worldOptions);
		});
		// The screen asks the server for the current values first.
		context.waitTicks(10);
		context.getInput().typeChars(search);
		context.waitTick();
		context.takeScreenshot(name);
		context.setScreen(() -> null);
	}

	private static void switchLanguage(final ClientGameTestContext context, final String language) {
		CompletableFuture<Void> reload = context.computeOnClient(client -> {
			client.getLanguageManager().setSelected(language);
			client.options.languageCode = language;
			return client.reloadResourcePacks();
		});
		context.waitFor(client -> reload.isDone() && client.gui.overlay() == null);
	}
}
