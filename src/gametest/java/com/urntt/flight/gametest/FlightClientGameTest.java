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
import static com.urntt.flight.gametest.GameTestSupport.loadSavedConfig;
import static com.urntt.flight.gametest.GameTestSupport.screenshotActionBar;
import static com.urntt.flight.gametest.GameTestSupport.setGameMode;
import static com.urntt.flight.gametest.GameTestSupport.unbindKey;
import static com.urntt.flight.gametest.GameTestSupport.waitForGround;
import static com.urntt.flight.gametest.GameTestSupport.y;
import static com.urntt.flight.config.Module.CREATIVE_FLIGHT;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.urntt.flight.FlightClient;
import com.urntt.flight.compat.OneConfigBridge;
import com.urntt.flight.config.ConfigMode;
import com.urntt.flight.config.FlightConfigScreen;
import com.urntt.flight.config.ModuleOptions;
import com.urntt.flight.config.Speed;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.options.InWorldGameRulesScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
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

	@Override
	public void runTest(final ClientGameTestContext context) {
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
			checkKeysInOtherModes(context, toggleKey);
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
	 * the mod allowed ends. In OneConfig mode, when OneConfig is installed, the toggle key changes OneConfig's setting
	 * and leaves the custom one alone, OneConfig's setting decides whether the player can take off, and OneConfig's
	 * file and the mod's card in its mod list follow the change. Expects the custom setting to be on and the player to
	 * be on the ground in Survival mode.
	 */
	private static void checkKeysInOtherModes(final ClientGameTestContext context, final KeyMapping toggleKey) {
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

		if (!OneConfigBridge.isAvailable()) {
			LOGGER.info("OneConfig is not installed, so the toggle key in OneConfig mode is not checked");
			return;
		}
		configure(context, config -> config.setMode(ConfigMode.ONECONFIG));
		check(!isOneConfigEnabled(context), "OneConfig's toggle should be off by default");
		checkCannotFly(context, "in Survival mode in OneConfig mode with OneConfig's toggle off");
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(isOneConfigEnabled(context), "in OneConfig mode the toggle key should change OneConfig's setting");
		check(isEnabled(context, CREATIVE_FLIGHT), "in OneConfig mode the toggle key should leave the custom setting alone");
		// Before anything opens OneConfig's screen: closing it saves, which would hide a change that was never saved.
		checkOneConfigFile(context, true);
		screenshotActionBar(context, "flight-toggled-in-oneconfig");
		checkTakesOff(context, "in Survival mode in OneConfig mode with OneConfig's toggle on");
		descendToGround(context);
		Path cardOn = screenshotOneConfigModList(context, "flight-oneconfig-card-on");
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(!isOneConfigEnabled(context), "in OneConfig mode the toggle key should turn OneConfig's setting off again");
		Path cardOff = screenshotOneConfigModList(context, "flight-oneconfig-card-off");
		checkCardFollowsToggle(cardOn, cardOff);
		configure(context, config -> config.setMode(ConfigMode.CUSTOM));
	}

	/**
	 * Waits until OneConfig's file for the mod holds {@code enabled} as the main toggle. OneConfig writes its file
	 * only when it saves, so this fails if a change was never saved.
	 */
	private static void checkOneConfigFile(final ClientGameTestContext context, final boolean enabled) {
		Path file = FabricLoader.getInstance().getConfigDir().resolve(OneConfigBridge.CONFIG_FILE_NAME);
		for (int tick = 0; tick < ONECONFIG_FILE_TIMEOUT_TICKS; tick++) {
			if (Boolean.valueOf(enabled).equals(readOneConfigToggle(file))) {
				LOGGER.info("OneConfig's file holds {} = {}", OneConfigBridge.ENABLED_PROPERTY, enabled);
				return;
			}
			context.waitTick();
		}
		throw new AssertionError("OneConfig's file " + file + " should hold " + OneConfigBridge.ENABLED_PROPERTY + " = "
				+ enabled + ", but holds: " + readOrMissing(file));
	}

	/** The main toggle in OneConfig's file, or {@code null} if the file or the value is missing or unreadable. */
	private static @Nullable Boolean readOneConfigToggle(final Path file) {
		try {
			JsonElement value = JsonParser.parseString(Files.readString(file)).getAsJsonObject()
					.get(OneConfigBridge.ENABLED_PROPERTY);
			return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()
					? value.getAsBoolean()
					: null;
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	private static String readOrMissing(final Path file) {
		try {
			return Files.readString(file);
		} catch (IOException e) {
			return "(unreadable: " + e + ")";
		}
	}

	/**
	 * Opens OneConfig's mod list the way the settings screen's "Open in OneConfig" button does, takes a screenshot
	 * with the cursor in a corner, and closes it again.
	 */
	private static Path screenshotOneConfigModList(final ClientGameTestContext context, final String name) {
		context.runOnClient(client -> OneConfigBridge.openOneConfig());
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
