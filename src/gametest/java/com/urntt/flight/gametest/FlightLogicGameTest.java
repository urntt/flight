package com.urntt.flight.gametest;

import static com.urntt.flight.gametest.GameTestSupport.check;
import static com.urntt.flight.config.Module.CREATIVE_FLIGHT;
import static com.urntt.flight.config.Module.FREE_FLIGHT;
import static com.urntt.flight.config.Module.ENTITY_FLIGHT;
import static com.urntt.flight.config.Module.JETPACK;

import com.urntt.flight.EntityFlight;
import com.urntt.flight.FlightController;
import com.urntt.flight.FreeFlight;
import com.urntt.flight.Scene;
import com.urntt.flight.ServerAddresses;
import com.urntt.flight.SpeedScroll;
import com.urntt.flight.compat.OneConfigBridge;
import com.urntt.flight.config.ConfigMode;
import com.urntt.flight.config.EditableSettings;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.urntt.flight.config.FlightConfig;
import com.urntt.flight.config.FlightValues;
import com.urntt.flight.config.ModuleOptions;
import com.urntt.flight.config.ModuleToggles;
import com.urntt.flight.config.MultiplayerMode;
import com.urntt.flight.config.SceneRules;
import com.urntt.flight.config.Speed;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Checks the address matching, the configuration, and the controller without a world. Each check uses its own
 * configuration file, so the game's configuration is left alone. Restarting the game is not possible in a game test,
 * so this is also where "reset on game exit" is covered. Most controllers here read the custom settings directly,
 * whatever the configuration mode, because a new file is in OneConfig mode while OneConfig is installed.
 */
@SuppressWarnings("UnstableApiUsage")
public final class FlightLogicGameTest implements FabricClientGameTest {
	private static final Scene SERVER_A = Scene.multiplayer("a.example.com");
	private static final Scene SERVER_B = Scene.multiplayer("b.example.com:25570");
	private static final Scene UNKNOWN_SERVER = Scene.multiplayer(null);

	@Override
	public void runTest(final ClientGameTestContext context) {
		Path directory = createTempDirectory();
		checkAddressMatching();
		checkDefaults(directory);
		checkUpgradeFromOlderConfig(directory);
		checkMultiplayerRules(directory);
		checkResetRules(directory);
		checkModes(directory);
		checkWithoutSceneRules();
		checkAbilityUpdateRule(directory);
		checkSpeeds();
		checkOptions(directory);
		checkCreativeFlight(directory);
		checkExclusiveModules(directory);
		checkFreeFlightVelocity();
		checkEntityFlightVelocity();
		checkScrolling(directory);
		GameTestSupport.LOGGER.info("Logic checks passed");
	}

	private static void checkAddressMatching() {
		checkMatch("mc.example.com", "mc.example.com", true);
		checkMatch("MC.Example.com", "mc.example.COM:25565", true);
		checkMatch("mc.example.com", "mc.example.com:25566", true);
		checkMatch("mc.example.com:25565", "mc.example.com", true);
		checkMatch("mc.example.com:25566", "mc.example.com", false);
		checkMatch("mc.example.com", "play.example.com", false);
		checkMatch("  mc.example.com  ", "mc.example.com", true);
		checkMatch("192.168.1.5", "192.168.1.5:51234", true);
		checkMatch("[::1]:25565", "[::1]", true);
		checkMatch("::1", "[::1]:25570", true);
		checkMatch("bücher.example", "xn--bcher-kva.example", true);
		checkMatch("localhost", "localhost:41234", true);

		for (String valid : List.of("mc.example.com:25566", "localhost", "192.168.1.5", "[::1]:25565", "bücher.example")) {
			check(ServerAddresses.isValid(valid), "'" + valid + "' should be valid");
		}
		for (String invalid : List.of("", "   ", "mc.example.com:abc", "mc.example.com:99999", "[::1", "mc example.com",
				"not a host:port:x")) {
			check(!ServerAddresses.isValid(invalid), "'" + invalid + "' should be invalid");
		}
	}

	private static void checkMatch(final String entry, final String address, final boolean expected) {
		check(ServerAddresses.matches(entry, address) == expected,
				"'" + entry + "' should " + (expected ? "" : "not ") + "match '" + address + "'");
	}

	private static void checkDefaults(final Path directory) {
		FlightConfig config = FlightConfig.load(directory.resolve("defaults.json"));
		check(config.toggles().equals(ModuleToggles.NONE), "every module should be off by default");
		SceneRules rules = config.sceneRules();
		check(rules.singleplayerDefaults().equals(ModuleToggles.NONE), "every singleplayer default should be off");
		check(rules.multiplayerDefaults().equals(ModuleToggles.NONE), "every server default should be off");
		check(!rules.resetOnWorldExit(), "reset on world exit should be off by default");
		check(!rules.resetOnGameExit(), "reset on game exit should be off by default");
		check(rules.multiplayerMode() == MultiplayerMode.DISABLED, "multiplayer should be disabled by default");
		check(rules.servers().isEmpty(), "the server list should be empty by default");
		check(FlightValues.copyOf(config).equals(FlightValues.DEFAULTS),
				"a new configuration should hold the defaults, was " + FlightValues.copyOf(config));
		check(Files.exists(directory.resolve("defaults.json")), "a missing config file should be created");
	}

	/**
	 * A 1.0.0 file stores every setting but no mode, and its defaults were on, so its values must be kept rather than
	 * replaced with the new defaults. Up to 1.1.x, the only feature, now Creative Flight, kept its toggle and defaults
	 * at the top level; they move to Creative Flight. A 1.1.x file also keeps its chosen mode.
	 */
	private static void checkUpgradeFromOlderConfig(final Path directory) {
		Path path = directory.resolve("upgrade.json");
		write(path, "{\"enabled\": true, \"singleplayerDefault\": true, \"multiplayerDefault\": true, "
				+ "\"multiplayerMode\": \"bogus\", \"servers\": [\" a.example.com \", \"\"]}");

		FlightConfig config = FlightConfig.load(path);
		check(config.storedMode() == null, "a file without a mode should count as no choice");
		check(config.toggles().equals(ModuleToggles.of(CREATIVE_FLIGHT)),
				"the 1.0.0 toggle should move to Creative Flight, got " + config.toggles());
		SceneRules rules = config.sceneRules();
		check(rules.singleplayerDefaults().equals(ModuleToggles.of(CREATIVE_FLIGHT))
				&& rules.multiplayerDefaults().equals(ModuleToggles.of(CREATIVE_FLIGHT)),
				"the 1.0.0 defaults should move to Creative Flight, got " + rules);
		check(rules.multiplayerMode() == MultiplayerMode.DISABLED, "an unknown mode should fall back to disabled");
		check(rules.servers().equals(List.of("a.example.com")), "entries should be trimmed and blanks dropped");
		JsonObject saved = JsonParser.parseString(read(path)).getAsJsonObject();
		check(saved.has("resetOnWorldExit") && !saved.has("mode"),
				"missing settings should be written to the file, but no mode: " + saved);
		check(!saved.has("enabled") && !saved.has("singleplayerDefault") && !saved.has("multiplayerDefault"),
				"the 1.0.0 keys should be left out of the rewritten file: " + saved);
		JsonObject creativeFlight = saved.getAsJsonObject("creativeFlight");
		check(creativeFlight != null && creativeFlight.get("enabled").getAsBoolean()
				&& creativeFlight.get("singleplayerDefault").getAsBoolean()
				&& creativeFlight.get("multiplayerDefault").getAsBoolean(),
				"the rewritten file should keep the values under creativeFlight: " + saved);
		check(FlightConfig.load(path).toggles().equals(ModuleToggles.of(CREATIVE_FLIGHT)),
				"the migrated file should load with the same values");

		write(path, "{\"mode\": \"custom\", \"enabled\": false, \"singleplayerDefault\": true, "
				+ "\"multiplayerDefault\": false, \"resetOnWorldExit\": true, \"resetOnGameExit\": false, "
				+ "\"multiplayerMode\": \"whitelist\", \"servers\": [\"a.example.com\"]}");
		FlightConfig upgraded = FlightConfig.load(path);
		check(upgraded.storedMode() == ConfigMode.CUSTOM, "a 1.1.x file should keep its chosen mode");
		check(upgraded.toggles().equals(ModuleToggles.NONE), "a 1.1.x toggle that was off should stay off");
		SceneRules upgradedRules = upgraded.sceneRules();
		check(upgradedRules.equals(new SceneRules(ModuleToggles.of(CREATIVE_FLIGHT), ModuleToggles.NONE, true, false,
						MultiplayerMode.WHITELIST, List.of("a.example.com"))),
				"a 1.1.x file should keep its scene rules, with its defaults under Creative Flight, got "
						+ upgradedRules);

		write(path, "not json {");
		FlightConfig broken = FlightConfig.load(path);
		check(!broken.toggles().isEnabled(CREATIVE_FLIGHT), "an unreadable file should fall back to the defaults");
		check(read(path).equals("not json {"), "an unreadable file should be left untouched");
	}

	private static void checkMultiplayerRules(final Path directory) {
		FlightConfig config = FlightConfig.load(directory.resolve("rules.json"));
		config.setEnabled(CREATIVE_FLIGHT, true);
		FlightController controller = customController(config);

		check(!controller.isActive(CREATIVE_FLIGHT), "nothing should be active outside a world");
		controller.onJoin(Scene.SINGLEPLAYER);
		check(controller.isActive(CREATIVE_FLIGHT), "singleplayer should always be allowed");

		controller.onJoin(SERVER_A);
		check(!controller.isAllowed(), "the disabled mode should rule out every server");
		check(controller.toggle(CREATIVE_FLIGHT) == FlightController.ToggleResult.BLOCKED, "toggling should be blocked");
		check(config.toggles().isEnabled(CREATIVE_FLIGHT), "a blocked toggle should leave the state unchanged");

		config.setServers(List.of("a.example.com"));
		config.setMultiplayerMode(MultiplayerMode.WHITELIST);
		check(controller.isActive(CREATIVE_FLIGHT), "a whitelisted server should be allowed");
		check(controller.toggle(CREATIVE_FLIGHT) == FlightController.ToggleResult.DISABLED, "toggling should work when allowed");
		check(controller.toggle(CREATIVE_FLIGHT) == FlightController.ToggleResult.ENABLED, "toggling should work when allowed");
		controller.onJoin(SERVER_B);
		check(!controller.isAllowed(), "a server missing from the whitelist should be ruled out");
		controller.onJoin(UNKNOWN_SERVER);
		check(!controller.isAllowed(), "an unknown address should not count as whitelisted");

		config.setMultiplayerMode(MultiplayerMode.BLACKLIST);
		check(controller.isAllowed(), "an unknown address should not count as blacklisted");
		controller.onJoin(SERVER_B);
		check(controller.isAllowed(), "a server missing from the blacklist should be allowed");
		controller.onJoin(SERVER_A);
		check(!controller.isAllowed(), "a blacklisted server should be ruled out");

		controller.onDisconnect();
		check(!controller.isActive(CREATIVE_FLIGHT), "nothing should be active after disconnecting");
	}

	private static void checkResetRules(final Path directory) {
		FlightConfig config = FlightConfig.load(directory.resolve("reset.json"));
		config.setResetOnGameExit(true);
		config.setSingleplayerDefault(CREATIVE_FLIGHT, true);
		config.setEnabled(CREATIVE_FLIGHT, false);

		// A fresh controller stands for a game that has just started.
		FlightController controller = customController(config);
		controller.onJoin(SERVER_A);
		check(!config.toggles().isEnabled(CREATIVE_FLIGHT), "a ruled-out server should not apply the game exit reset");
		controller.onDisconnect();
		controller.onJoin(Scene.SINGLEPLAYER);
		check(config.toggles().isEnabled(CREATIVE_FLIGHT), "the first allowed world after starting should restore the default");
		controller.onDisconnect();
		config.setEnabled(CREATIVE_FLIGHT, false);
		controller.onJoin(Scene.SINGLEPLAYER);
		check(!config.toggles().isEnabled(CREATIVE_FLIGHT), "later worlds should keep the state without reset on world exit");
		controller.onDisconnect();

		config.setResetOnWorldExit(true);
		controller.onJoin(Scene.SINGLEPLAYER);
		check(config.toggles().isEnabled(CREATIVE_FLIGHT), "reset on world exit should restore the singleplayer default");
		controller.onDisconnect();

		config.setMultiplayerMode(MultiplayerMode.WHITELIST);
		config.setServers(List.of("a.example.com"));
		config.setMultiplayerDefault(CREATIVE_FLIGHT, false);
		controller.onJoin(SERVER_A);
		check(!config.toggles().isEnabled(CREATIVE_FLIGHT), "an allowed server should restore the server default");
		controller.onDisconnect();
	}

	/**
	 * Checks the configuration modes: until the player chooses one, OneConfig mode while OneConfig is installed and
	 * custom mode otherwise; OneConfig mode only while OneConfig is installed; and disabled mode keeping the feature
	 * off and ignoring the toggle key and the reset rules.
	 */
	private static void checkModes(final Path directory) {
		ConfigMode unchosen = OneConfigBridge.isAvailable() ? ConfigMode.ONECONFIG : ConfigMode.CUSTOM;
		Path path = directory.resolve("modes.json");
		FlightConfig config = FlightConfig.load(path);
		check(config.storedMode() == null, "no mode should be chosen by default");
		check(!read(path).contains("\"mode\""), "a mode that was not chosen should be left out of the file");
		check(config.effectiveMode() == unchosen, "without a choice, the mode should be " + unchosen + ", was "
				+ config.effectiveMode());

		config.setMode(ConfigMode.CUSTOM);
		check(read(path).contains("\"mode\": \"custom\""), "a chosen mode should be saved");
		check(config.effectiveMode() == ConfigMode.CUSTOM, "a chosen custom mode should apply");

		config.setMode(ConfigMode.ONECONFIG);
		FlightConfig reloaded = FlightConfig.load(path);
		check(reloaded.storedMode() == ConfigMode.ONECONFIG, "OneConfig mode should be saved");
		check(reloaded.effectiveMode() == unchosen, "OneConfig mode should apply only while OneConfig is installed, "
				+ "expected " + unchosen + ", was " + reloaded.effectiveMode());

		config.setEnabled(CREATIVE_FLIGHT, true);
		config.setSingleplayerDefault(CREATIVE_FLIGHT, false);
		config.setResetOnWorldExit(true);
		config.setMode(ConfigMode.DISABLED);
		FlightController controller = new FlightController(config::effective, config::editable);
		controller.onJoin(Scene.SINGLEPLAYER);
		check(config.toggles().isEnabled(CREATIVE_FLIGHT), "disabled mode should not apply the reset rules");
		check(!controller.isActive(CREATIVE_FLIGHT), "disabled mode should keep the feature off");
		check(FlightValues.copyOf(config.effective()).equals(FlightValues.DISABLED),
				"disabled mode should apply the disabled values");
		check(config.editable().isEmpty(), "disabled mode should offer nothing to edit");
		check(controller.toggle(CREATIVE_FLIGHT) == FlightController.ToggleResult.UNAVAILABLE,
				"toggling should be unavailable in disabled mode");
		check(config.toggles().isEnabled(CREATIVE_FLIGHT), "toggling in disabled mode should change nothing");

		config.setMode(ConfigMode.CUSTOM);
		check(controller.isActive(CREATIVE_FLIGHT), "custom mode should apply the custom settings again");
	}

	/**
	 * Settings without scene rules, as OneConfig's are, start with the master toggle off and Creative Flight on, so
	 * nothing is active and the toggle keys and the scroll wheel change nothing. Once the master toggle is on, every
	 * scene allows the modules, and joining a world resets nothing.
	 */
	private static void checkWithoutSceneRules() {
		check(FlightValues.ONECONFIG_DEFAULTS.sceneRules() == null, "OneConfig's settings should have no scene rules");
		SettingsWithoutSceneRules settings = new SettingsWithoutSceneRules();
		check(!settings.masterEnabled() && settings.toggles().equals(ModuleToggles.of(CREATIVE_FLIGHT)),
				"OneConfig's master toggle should be off and only Creative Flight on by default, got "
						+ FlightValues.copyOf(settings));
		FlightController controller = new FlightController(() -> settings, () -> Optional.of(settings));
		controller.onJoin(SERVER_A);
		check(controller.isAllowed() && !controller.isActive(CREATIVE_FLIGHT),
				"without scene rules, a server should be allowed while the master toggle keeps Creative Flight off");
		check(controller.toggle(CREATIVE_FLIGHT) == FlightController.ToggleResult.MASTER_OFF
						&& settings.toggles().isEnabled(CREATIVE_FLIGHT),
				"the toggle key should change nothing while the master toggle is off");
		check(controller.scroll(CREATIVE_FLIGHT, 1).isEmpty() && settings.options().equals(ModuleOptions.DEFAULTS),
				"the scroll wheel should change nothing while the master toggle is off");

		settings.masterEnabled = true;
		check(controller.isActive(CREATIVE_FLIGHT), "Creative Flight should be active once the master toggle is on");
		check(controller.toggle(CREATIVE_FLIGHT) == FlightController.ToggleResult.DISABLED
						&& controller.toggle(CREATIVE_FLIGHT) == FlightController.ToggleResult.ENABLED,
				"the toggle key should work on any server without scene rules");
		controller.onDisconnect();

		for (Scene scene : List.of(Scene.SINGLEPLAYER, SERVER_A, SERVER_B, UNKNOWN_SERVER)) {
			controller.onJoin(scene);
			check(controller.isActive(CREATIVE_FLIGHT), "without scene rules, the feature should be active in " + scene);
			check(settings.toggles().isEnabled(CREATIVE_FLIGHT),
					"without scene rules, joining " + scene + " should reset nothing");
			controller.onDisconnect();
		}
	}

	/**
	 * While the feature is active, an ability update may start flight but never ends it. Otherwise, in disabled mode
	 * or on a ruled-out server, updates apply as in vanilla.
	 */
	private static void checkAbilityUpdateRule(final Path directory) {
		FlightConfig config = FlightConfig.load(directory.resolve("abilities.json"));
		config.setEnabled(CREATIVE_FLIGHT, true);
		FlightController controller = customController(config);

		controller.onJoin(Scene.SINGLEPLAYER);
		check(controller.flyingAfterAbilityUpdate(true, false), "an active mod should keep the player flying");
		check(controller.flyingAfterAbilityUpdate(false, true), "an update should still be able to start flight");
		check(!controller.flyingAfterAbilityUpdate(false, false), "an update should not start flight on its own");

		config.setEnabled(CREATIVE_FLIGHT, false);
		check(!controller.flyingAfterAbilityUpdate(true, false), "a disabled mod should let the update end flight");
		check(controller.flyingAfterAbilityUpdate(false, true), "a disabled mod should keep vanilla updates");

		config.setEnabled(CREATIVE_FLIGHT, true);
		controller.onJoin(SERVER_A);
		check(!controller.flyingAfterAbilityUpdate(true, false), "a ruled-out server should let the update end flight");
		controller.onDisconnect();

		config.setMode(ConfigMode.DISABLED);
		FlightController modeController = new FlightController(config::effective, config::editable);
		modeController.onJoin(Scene.SINGLEPLAYER);
		check(!modeController.flyingAfterAbilityUpdate(true, false),
				"disabled mode should let the update end flight");
		modeController.onDisconnect();
	}

	/** Every speed is clamped to its range and rounded to its precision; not a number becomes zero. */
	private static void checkSpeeds() {
		for (Speed speed : Speed.values()) {
			check(speed.normalize(-1.0) == 0.0, speed + " should not go below zero");
			check(speed.normalize(1.0e9) == speed.max(), speed + " should stop at " + speed.max());
			check(speed.normalize(Double.NaN) == 0.0, speed + " should turn not a number into zero");
			check(speed.normalize(speed.defaultValue()) == speed.defaultValue(), speed + "'s default should be in range");
			check(speed.normalize(1.26) == 1.3 && speed.normalize(1.24) == 1.2,
					speed + " should round to " + Speed.PRECISION);
			check(speed.fromSteps(speed.toSteps(speed.max())) == speed.max() && speed.toSteps(speed.max()) == speed.maxSteps(),
					speed + "'s slider steps should cover its range");
			check(ModuleOptions.DEFAULTS.speed(speed) == speed.defaultValue(), speed + " should default to "
					+ speed.defaultValue());
		}
		check(Speed.CREATIVE_FLIGHT.defaultValue() == 1.0 && Speed.CREATIVE_FLIGHT.max() == 4.0,
				"Creative Flight's speed should default to vanilla and reach four times vanilla");
		check(Speed.CREATIVE_FLIGHT.format(1.5).getString().equals("150%"),
				"a multiple should show as a percentage, got " + Speed.CREATIVE_FLIGHT.format(1.5).getString());
		check(!ModuleOptions.DEFAULTS.takeOffOnEnable(), "take off on enable should be off by default");
	}

	/** Options from the file are brought into range, written back, and saved when changed. */
	private static void checkOptions(final Path directory) {
		Path path = directory.resolve("options.json");
		write(path, "{\"creativeFlight\": {\"enabled\": true, \"takeOffOnEnable\": true, \"speed\": 9.87}}");
		FlightConfig config = FlightConfig.load(path);
		check(config.options().takeOffOnEnable(), "take off on enable should be read from the file");
		check(config.options().speed(Speed.CREATIVE_FLIGHT) == Speed.MAX_MULTIPLE,
				"a speed above the range should be clamped, got " + config.options().speed(Speed.CREATIVE_FLIGHT));
		JsonObject saved = JsonParser.parseString(read(path)).getAsJsonObject().getAsJsonObject("creativeFlight");
		check(saved.get("speed").getAsDouble() == Speed.MAX_MULTIPLE,
				"the clamped speed should be written back: " + saved);

		config.setOptions(config.options().withSpeed(Speed.CREATIVE_FLIGHT, 2.04).withTakeOffOnEnable(false));
		ModuleOptions reloaded = FlightConfig.load(path).options();
		check(reloaded.speed(Speed.CREATIVE_FLIGHT) == 2.0 && !reloaded.takeOffOnEnable(),
				"changed options should be saved, got " + reloaded);

		write(path, "{\"creativeFlight\": {\"enabled\": true}}");
		check(FlightConfig.load(path).options().equals(ModuleOptions.DEFAULTS),
				"missing options should take their defaults");

		write(path, "{\"entityFlight\": {\"enabled\": true, \"horizontalSpeed\": 20.0, \"descentSpeed\": 2.5}}");
		config = FlightConfig.load(path);
		check(config.toggles().equals(ModuleToggles.of(ENTITY_FLIGHT))
				&& config.options().speed(Speed.ENTITY_FLIGHT_HORIZONTAL) == 20.0
				&& config.options().speed(Speed.ENTITY_FLIGHT_VERTICAL) == Speed.ENTITY_FLIGHT_VERTICAL.defaultValue()
				&& config.options().speed(Speed.ENTITY_FLIGHT_DESCENT) == 2.5,
				"Entity Flight's toggle and speeds should be read from the file, got " + FlightValues.copyOf(config));
	}

	/**
	 * Creative Flight's speed applies only while it is active, and turning it on during play is noticed once, unlike
	 * joining a world with it on or a reset turning it on.
	 */
	private static void checkCreativeFlight(final Path directory) {
		FlightConfig config = FlightConfig.load(directory.resolve("creative.json"));
		config.setEnabled(CREATIVE_FLIGHT, true);
		config.setOptions(config.options().withSpeed(Speed.CREATIVE_FLIGHT, 2.5));
		FlightController controller = customController(config);
		check(controller.creativeFlightSpeedFactor() == 1.0F, "outside a world the vanilla speed should apply");

		controller.onJoin(Scene.SINGLEPLAYER);
		check(controller.creativeFlightSpeedFactor() == 2.5F,
				"an active Creative Flight should apply its speed, got " + controller.creativeFlightSpeedFactor());
		check(!controller.creativeFlightJustEnabled(), "joining a world with Creative Flight on should not count");
		config.setEnabled(CREATIVE_FLIGHT, false);
		check(controller.creativeFlightSpeedFactor() == 1.0F, "an inactive Creative Flight should keep the vanilla speed");
		check(!controller.creativeFlightJustEnabled(), "turning Creative Flight off should not count");
		check(controller.toggle(CREATIVE_FLIGHT) == FlightController.ToggleResult.ENABLED, "the toggle should turn it on");
		check(controller.creativeFlightJustEnabled(), "turning Creative Flight on during play should count");
		check(!controller.creativeFlightJustEnabled(), "turning Creative Flight on should count only once");
		controller.onDisconnect();

		config.setEnabled(CREATIVE_FLIGHT, false);
		config.setSingleplayerDefault(CREATIVE_FLIGHT, true);
		config.setResetOnWorldExit(true);
		controller.onJoin(Scene.SINGLEPLAYER);
		check(config.toggles().isEnabled(CREATIVE_FLIGHT), "the reset should turn Creative Flight on");
		check(!controller.creativeFlightJustEnabled(), "a reset on joining a world should not count");
		controller.onDisconnect();

		controller.onJoin(SERVER_A);
		check(controller.creativeFlightSpeedFactor() == 1.0F, "a ruled-out server should keep the vanilla speed");
		controller.onDisconnect();
	}

	/**
	 * Free Flight, Creative Flight, and the Jetpack exclude each other: turning one on turns the others off, by toggle,
	 * in the scene defaults, and in a hand-edited file, where the first in declaration order wins.
	 */
	private static void checkExclusiveModules(final Path directory) {
		check(ModuleToggles.of(CREATIVE_FLIGHT).with(FREE_FLIGHT, true).equals(ModuleToggles.of(FREE_FLIGHT)),
				"turning Free Flight on should turn Creative Flight off");
		check(ModuleToggles.of(FREE_FLIGHT).with(FREE_FLIGHT, false).equals(ModuleToggles.NONE),
				"turning Free Flight off should leave every module off");
		check(ModuleToggles.of(CREATIVE_FLIGHT, FREE_FLIGHT).equals(ModuleToggles.of(CREATIVE_FLIGHT)),
				"of two exclusive modules, the first in declaration order should be kept");
		check(ModuleToggles.of(FREE_FLIGHT).with(JETPACK, true).equals(ModuleToggles.of(JETPACK))
				&& ModuleToggles.of(JETPACK).with(CREATIVE_FLIGHT, true).equals(ModuleToggles.of(CREATIVE_FLIGHT)),
				"the Jetpack should exclude Free Flight and Creative Flight both ways");
		check(ModuleToggles.of(FREE_FLIGHT, JETPACK).equals(ModuleToggles.of(FREE_FLIGHT)),
				"of Free Flight and the Jetpack, Free Flight should be kept");
		check(ModuleToggles.of(CREATIVE_FLIGHT).with(ENTITY_FLIGHT, true).equals(ModuleToggles.of(CREATIVE_FLIGHT, ENTITY_FLIGHT))
				&& ModuleToggles.of(ENTITY_FLIGHT, CREATIVE_FLIGHT).with(JETPACK, true)
						.equals(ModuleToggles.of(ENTITY_FLIGHT, JETPACK)),
				"Entity Flight should combine with the other modules");

		Path path = directory.resolve("exclusive.json");
		write(path, "{\"creativeFlight\": {\"enabled\": true, \"singleplayerDefault\": true}, "
				+ "\"freeFlight\": {\"enabled\": true, \"singleplayerDefault\": true}}");
		FlightConfig config = FlightConfig.load(path);
		check(config.toggles().equals(ModuleToggles.of(CREATIVE_FLIGHT))
				&& config.sceneRules().singleplayerDefaults().equals(ModuleToggles.of(CREATIVE_FLIGHT)),
				"a file with both on should keep only Creative Flight on, got " + FlightValues.copyOf(config));
		JsonObject saved = JsonParser.parseString(read(path)).getAsJsonObject().getAsJsonObject("freeFlight");
		check(!saved.get("enabled").getAsBoolean() && !saved.get("singleplayerDefault").getAsBoolean(),
				"the file should be rewritten with Free Flight off: " + saved);

		FlightController controller = customController(config);
		controller.onJoin(Scene.SINGLEPLAYER);
		check(controller.toggle(FREE_FLIGHT) == FlightController.ToggleResult.ENABLED
				&& config.toggles().equals(ModuleToggles.of(FREE_FLIGHT)),
				"the Free Flight key should turn Creative Flight off, got " + config.toggles());
		check(controller.isActive(FREE_FLIGHT) && !controller.isActive(CREATIVE_FLIGHT),
				"only Free Flight should be active");
		config.setSingleplayerDefault(FREE_FLIGHT, true);
		check(config.sceneRules().singleplayerDefaults().equals(ModuleToggles.of(FREE_FLIGHT)),
				"a Free Flight default should turn the Creative Flight default off");
		controller.onDisconnect();
	}

	/**
	 * Free Flight's velocity follows the keys relative to the view: forward along the yaw, left to its left, never
	 * faster diagonally, jump up, sneak down, and nothing without input or with opposite keys.
	 */
	private static void checkFreeFlightVelocity() {
		double h = 0.5;
		double v = 0.25;
		checkVelocity(keys(true, false, false, false, false, false), 0.0F, new Vec3(0.0, 0.0, h), "forward facing south");
		checkVelocity(keys(false, true, false, false, false, false), 0.0F, new Vec3(0.0, 0.0, -h), "back facing south");
		checkVelocity(keys(false, false, true, false, false, false), 0.0F, new Vec3(h, 0.0, 0.0), "left facing south");
		checkVelocity(keys(true, false, false, false, false, false), 90.0F, new Vec3(-h, 0.0, 0.0), "forward facing west");
		double diagonal = h / Math.sqrt(2.0);
		checkVelocity(keys(true, false, false, true, false, false), 0.0F, new Vec3(-diagonal, 0.0, diagonal),
				"forward and right facing south");
		checkVelocity(keys(false, false, false, false, true, false), 0.0F, new Vec3(0.0, v, 0.0), "jump");
		checkVelocity(keys(false, false, false, false, false, true), 0.0F, new Vec3(0.0, -v, 0.0), "sneak");
		checkVelocity(keys(true, true, true, true, true, true), 30.0F, Vec3.ZERO, "every key");
		checkVelocity(keys(false, false, false, false, false, false), 30.0F, Vec3.ZERO, "no key");
	}

	/**
	 * Entity Flight's velocity moves horizontally as Free Flight's does, rises and sinks with the vehicle keys, stays
	 * level with both, and sinks at the descent speed with neither, whatever jump and sneak do.
	 */
	private static void checkEntityFlightVelocity() {
		double h = 0.5;
		double v = 0.25;
		double descent = 0.1;
		Input forward = keys(true, false, false, false, false, false);
		Input jumpAndSneak = keys(false, false, false, false, true, true);
		checkEntityVelocity(forward, false, false, 0.0F, new Vec3(0.0, -descent, h), "forward facing south");
		checkEntityVelocity(forward, false, false, 90.0F, new Vec3(-h, -descent, 0.0), "forward facing west");
		checkEntityVelocity(jumpAndSneak, true, false, 0.0F, new Vec3(0.0, v, 0.0), "the ascend key");
		checkEntityVelocity(jumpAndSneak, false, true, 0.0F, new Vec3(0.0, -v, 0.0), "the descend key");
		checkEntityVelocity(jumpAndSneak, true, true, 0.0F, Vec3.ZERO, "both vehicle keys");
		checkEntityVelocity(jumpAndSneak, false, false, 0.0F, new Vec3(0.0, -descent, 0.0), "no vehicle key");
		Vec3 hover = EntityFlight.velocity(jumpAndSneak, false, false, 0.0F, h, v, 0.0);
		check(hover.lengthSqr() == 0.0, "a descent speed of zero should hover, got " + hover);
	}

	private static void checkEntityVelocity(final Input keys, final boolean ascend, final boolean descend,
			final float yRot, final Vec3 expected, final String situation) {
		Vec3 velocity = EntityFlight.velocity(keys, ascend, descend, yRot, 0.5, 0.25, 0.1);
		check(velocity.distanceTo(expected) < 1.0e-9, "Entity Flight with " + situation + " should move " + expected
				+ ", got " + velocity);
	}

	/**
	 * A notch of the scroll wheel changes a module's adjustable speeds by a tenth of their defaults in whole steps, so
	 * scrolling back returns to the same values, within their ranges, and leaves the descent speed and the other
	 * modules alone. The controller saves the result, except in disabled mode.
	 */
	private static void checkScrolling(final Path directory) {
		ModuleOptions up = ModuleOptions.DEFAULTS.scrolled(FREE_FLIGHT, 1);
		check(up.speed(Speed.FREE_FLIGHT_HORIZONTAL) == 12.1 && up.speed(Speed.FREE_FLIGHT_VERTICAL) == 8.3,
				"a notch up should add 1.1 and 0.8 blocks/s to Free Flight's speeds, got " + up);
		check(up.scrolled(FREE_FLIGHT, -1).equals(ModuleOptions.DEFAULTS), "a notch back should return to the defaults");
		check(up.speed(Speed.CREATIVE_FLIGHT) == 1.0 && up.speed(Speed.ENTITY_FLIGHT_HORIZONTAL) == 10.0,
				"scrolling Free Flight should leave the other modules alone, got " + up);
		check(ModuleOptions.DEFAULTS.scrolled(CREATIVE_FLIGHT, 3).speed(Speed.CREATIVE_FLIGHT) == 1.3,
				"three notches up should add 30% to Creative Flight's speed");
		check(ModuleOptions.DEFAULTS.scrolled(CREATIVE_FLIGHT, -100).speed(Speed.CREATIVE_FLIGHT) == 0.0
				&& ModuleOptions.DEFAULTS.scrolled(CREATIVE_FLIGHT, 100).speed(Speed.CREATIVE_FLIGHT) == Speed.MAX_MULTIPLE,
				"scrolling should stop at the ends of the range");
		ModuleOptions entity = ModuleOptions.DEFAULTS.withSpeed(Speed.ENTITY_FLIGHT_DESCENT, 2.0).scrolled(ENTITY_FLIGHT, 2);
		check(entity.speed(Speed.ENTITY_FLIGHT_HORIZONTAL) == 12.0 && entity.speed(Speed.ENTITY_FLIGHT_VERTICAL) == 6.0
				&& entity.speed(Speed.ENTITY_FLIGHT_DESCENT) == 2.0,
				"two notches up should add 2 and 1 blocks/s to Entity Flight's speeds and keep its descent speed, got "
						+ entity);
		String message = SpeedScroll.message(FREE_FLIGHT, up).getString();
		check(message.equals("Free Flight: 12.1 / 8.3 blocks/s"), "the action bar should show both speeds, got " + message);

		Path path = directory.resolve("scroll.json");
		FlightConfig config = FlightConfig.load(path);
		FlightController controller = customController(config);
		check(controller.scroll(CREATIVE_FLIGHT, 2).map(options -> options.speed(Speed.CREATIVE_FLIGHT)).orElse(0.0) == 1.2
				&& FlightConfig.load(path).options().speed(Speed.CREATIVE_FLIGHT) == 1.2,
				"scrolling should save the new speed");
		FlightController disabled = new FlightController(() -> FlightValues.DISABLED, Optional::empty);
		check(disabled.scroll(CREATIVE_FLIGHT, 1).isEmpty(), "disabled mode should change nothing");
	}

	private static Input keys(final boolean forward, final boolean backward, final boolean left, final boolean right,
			final boolean jump, final boolean shift) {
		return new Input(forward, backward, left, right, jump, shift, false);
	}

	private static void checkVelocity(final Input keys, final float yRot, final Vec3 expected, final String situation) {
		Vec3 velocity = FreeFlight.velocity(keys, yRot, 0.5, 0.25);
		check(velocity.distanceTo(expected) < 1.0e-9, "Free Flight with " + situation + " should move " + expected
				+ ", got " + velocity);
	}

	/** A controller that reads the custom settings of {@code config}, whatever its mode. */
	private static FlightController customController(final FlightConfig config) {
		return new FlightController(() -> config, () -> Optional.of(config));
	}

	/** Editable settings without scene rules, standing in for OneConfig's, which only exist while it is installed. */
	private static final class SettingsWithoutSceneRules implements EditableSettings {
		private boolean masterEnabled = FlightValues.ONECONFIG_DEFAULTS.masterEnabled();
		private ModuleToggles toggles = FlightValues.ONECONFIG_DEFAULTS.toggles();

		@Override
		public boolean masterEnabled() {
			return this.masterEnabled;
		}
		private ModuleOptions options = FlightValues.ONECONFIG_DEFAULTS.options();

		@Override
		public ModuleToggles toggles() {
			return this.toggles;
		}

		@Override
		public void setToggles(final ModuleToggles toggles) {
			this.toggles = toggles;
		}

		@Override
		public ModuleOptions options() {
			return this.options;
		}

		@Override
		public void setOptions(final ModuleOptions options) {
			this.options = options;
		}

		@Override
		public @Nullable SceneRules sceneRules() {
			return null;
		}
	}

	private static Path createTempDirectory() {
		try {
			return Files.createTempDirectory("flight-gametest");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void write(final Path path, final String content) {
		try {
			Files.writeString(path, content);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static String read(final Path path) {
		try {
			return Files.readString(path);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
