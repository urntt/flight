package com.urntt.flight.gametest;

import static com.urntt.flight.gametest.GameTestSupport.LOGGER;
import static com.urntt.flight.gametest.GameTestSupport.MAX_FLOATING_TICKS;
import static com.urntt.flight.gametest.GameTestSupport.MAX_JUMP_HEIGHT;
import static com.urntt.flight.gametest.GameTestSupport.bindKey;
import static com.urntt.flight.gametest.GameTestSupport.check;
import static com.urntt.flight.gametest.GameTestSupport.checkCannotFly;
import static com.urntt.flight.gametest.GameTestSupport.checkTakesOff;
import static com.urntt.flight.gametest.GameTestSupport.climb;
import static com.urntt.flight.gametest.GameTestSupport.configure;
import static com.urntt.flight.gametest.GameTestSupport.descendToGround;
import static com.urntt.flight.gametest.GameTestSupport.doubleTapJump;
import static com.urntt.flight.gametest.GameTestSupport.isEnabled;
import static com.urntt.flight.gametest.GameTestSupport.isFlying;
import static com.urntt.flight.gametest.GameTestSupport.isOneConfigEnabled;
import static com.urntt.flight.gametest.GameTestSupport.isOneConfigMasterEnabled;
import static com.urntt.flight.gametest.GameTestSupport.screenshotActionBar;
import static com.urntt.flight.gametest.GameTestSupport.setGameMode;
import static com.urntt.flight.gametest.GameTestSupport.unbindKey;
import static com.urntt.flight.gametest.GameTestSupport.waitForGround;
import static com.urntt.flight.config.Module.CREATIVE_FLIGHT;
import static com.urntt.flight.config.Module.ENTITY_FLIGHT;
import static com.urntt.flight.config.Module.FREE_FLIGHT;

import com.urntt.flight.EntityFlight;
import com.urntt.flight.FlightClient;
import com.urntt.flight.Scene;
import com.urntt.flight.compat.OneConfigBridge;
import com.urntt.flight.config.ConfigMode;
import com.urntt.flight.config.MultiplayerMode;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.GameType;

/**
 * Checks the multiplayer modes on a local dedicated server, which the client reaches as {@code localhost}, that, when
 * OneConfig is installed, OneConfig mode has no multiplayer rules, and that the server's own flight check still
 * applies: the mod does not try to get around it.
 */
@SuppressWarnings("UnstableApiUsage")
public final class FlightMultiplayerGameTest implements FabricClientGameTest {
	/** Ticks to wait for the kick beyond the vanilla limit, covering the take-off and network latency. */
	private static final int KICK_GRACE_TICKS = 100;
	/**
	 * How long the server lets a boat float: vanilla scales the limit by how much weaker the vehicle's gravity is than
	 * a player's, and a boat's is half as strong.
	 */
	private static final int BOAT_FLOATING_TICKS = 2 * MAX_FLOATING_TICKS;

	@Override
	public void runTest(final ClientGameTestContext context) {
		configure(context, config -> {
			// The multiplayer rules only exist in custom mode.
			config.setMode(ConfigMode.CUSTOM);
			config.setEnabled(CREATIVE_FLIGHT, true);
			config.setMultiplayerDefault(CREATIVE_FLIGHT, true);
			config.setResetOnWorldExit(false);
			config.setMultiplayerMode(MultiplayerMode.DISABLED);
			config.setServers(List.of());
		});
		KeyMapping toggleKey = bindKey(context, CREATIVE_FLIGHT.toggleKeyName(), "key.keyboard.j");

		// The default server properties keep vanilla's allow-flight=false.
		try (TestDedicatedServerContext server = context.worldBuilder().createServer()) {
			// The connection is not closed with try-with-resources: the server ends it by kicking the player below.
			TestDedicatedServerConnection connection = server.connect();
			connection.waitForChunksRender();
			// A damaging landing makes the server resend the player's velocity, which skews the next measurement.
			server.runCommand("gamerule fall_damage false");
			setGameMode(context, server, GameType.SURVIVAL);
			waitForGround(context);
			Scene scene = context.computeOnClient(client -> FlightClient.controller().scene());
			LOGGER.info("Connected to {}", scene);
			check(scene instanceof Scene.Multiplayer, "a dedicated server should count as multiplayer, got " + scene);

			checkCannotFly(context, "on a server with multiplayer disabled");
			context.getInput().pressKey(toggleKey);
			context.waitTick();
			check(isEnabled(context, CREATIVE_FLIGHT), "a blocked toggle should leave the state unchanged");
			screenshotActionBar(context, "flight-blocked-on-server");

			configure(context, config -> {
				config.setServers(List.of("localhost"));
				config.setMultiplayerMode(MultiplayerMode.WHITELIST);
			});
			checkTakesOff(context, "on a whitelisted server");

			configure(context, config -> config.setMultiplayerMode(MultiplayerMode.BLACKLIST));
			context.waitTick();
			check(!isFlying(context), "the flight should end once the multiplayer mode rules out the server");
			waitForGround(context);
			checkCannotFly(context, "on a blacklisted server");
			// The multiplayer mode rules out every module, not just Creative Flight.
			configure(context, config -> config.setEnabled(FREE_FLIGHT, true));
			double gain = climb(context, "with Free Flight on a blacklisted server");
			check(gain <= MAX_JUMP_HEIGHT, "Free Flight should not lift the player on a blacklisted server, rose "
					+ gain + " blocks");
			waitForGround(context);
			configure(context, config -> config.setEnabled(CREATIVE_FLIGHT, true));
			checkOneConfigMode(context, toggleKey);

			configure(context, config -> config.setMultiplayerMode(MultiplayerMode.WHITELIST));
			checkKickedForFloating(context, () -> {
				doubleTapJump(context);
				check(isFlying(context), "double-tapping jump should start flight on a whitelisted server");
			}, "Creative Flight", MAX_FLOATING_TICKS);

			// Free Flight floats too, so the server kicks for it as well. The player rejoins where the kick left them, in
			// the air.
			configure(context, config -> config.setEnabled(FREE_FLIGHT, true));
			server.connect().waitForChunksRender();
			checkKickedForFloating(context, () -> {
				context.getInput().holdKey(options -> options.keyJump);
				context.waitTicks(4);
				context.getInput().releaseKey(options -> options.keyJump);
				check(!context.computeOnClient(client -> client.player.onGround()),
						"Free Flight should lift the player on a whitelisted server");
			}, "Free Flight", MAX_FLOATING_TICKS);

			// A vehicle that Entity Flight keeps in the air floats as well.
			configure(context, config -> {
				config.setEnabled(CREATIVE_FLIGHT, true);
				config.setEnabled(ENTITY_FLIGHT, true);
			});
			server.connect().waitForChunksRender();
			waitForGround(context);
			server.runCommand("execute at @p run summon minecraft:oak_boat ~ ~ ~");
			server.runCommand("ride @p mount @n[type=minecraft:oak_boat]");
			context.waitFor(client -> client.player.getControlledVehicle() instanceof AbstractBoat);
			KeyMapping ascendKey = Objects.requireNonNull(KeyMapping.get(EntityFlight.ASCEND_KEY_NAME));
			checkKickedForFloating(context, () -> {
				context.getInput().holdKey(ascendKey);
				context.waitTicks(4);
				context.getInput().releaseKey(ascendKey);
				check(!context.computeOnClient(client -> client.player.getVehicle().onGround()),
						"Entity Flight should lift the boat on a whitelisted server");
			}, "Entity Flight", BOAT_FLOATING_TICKS);
			configure(context, config -> config.setEnabled(ENTITY_FLIGHT, false));
		}

		configure(context, config -> {
			config.setMultiplayerMode(MultiplayerMode.DISABLED);
			config.setServers(List.of());
		});
		unbindKey(context, toggleKey);
	}

	/**
	 * OneConfig mode has no multiplayer rules, so once its master toggle is on, the player can take off even on a
	 * server the custom rules rule out, and the toggle key works there. While the master toggle is off, the modules are
	 * off and the toggle key changes nothing. Expects to run on such a server, with the player on the ground. The
	 * flight is short and ends on the ground, well before the server's floating limit.
	 */
	private static void checkOneConfigMode(final ClientGameTestContext context, final KeyMapping toggleKey) {
		if (!OneConfigBridge.isAvailable()) {
			LOGGER.info("OneConfig is not installed, so OneConfig mode is not checked on a server");
			return;
		}
		configure(context, config -> config.setMode(ConfigMode.ONECONFIG));
		check(!isOneConfigMasterEnabled(context) && isOneConfigEnabled(context, CREATIVE_FLIGHT),
				"OneConfig's master toggle should be off and Creative Flight on before the server check");
		checkCannotFly(context, "on a server in OneConfig mode with the master toggle off");
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(isOneConfigEnabled(context, CREATIVE_FLIGHT),
				"with OneConfig's master toggle off, the toggle key should change nothing");

		context.runOnClient(client -> OneConfigTestSupport.setMasterEnabled(true));
		checkTakesOff(context, "on a server in OneConfig mode");
		descendToGround(context);
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(!isOneConfigEnabled(context, CREATIVE_FLIGHT), "in OneConfig mode the toggle key should work on any server");
		checkCannotFly(context, "on a server in OneConfig mode with Creative Flight off");
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(isOneConfigEnabled(context, CREATIVE_FLIGHT),
				"in OneConfig mode the toggle key should turn Creative Flight on again");
		context.runOnClient(client -> OneConfigTestSupport.setMasterEnabled(false));
		configure(context, config -> config.setMode(ConfigMode.CUSTOM));
	}

	/**
	 * Takes off with {@code takeOff}, hovers on a server that does not allow flight, and checks that the server kicks
	 * the player, as it would any client that floats longer than {@code maxFloatingTicks}.
	 */
	private static void checkKickedForFloating(final ClientGameTestContext context, final Runnable takeOff,
			final String module, final int maxFloatingTicks) {
		takeOff.run();
		int ticks = context.waitFor(client -> client.level == null, maxFloatingTicks + KICK_GRACE_TICKS);
		context.waitForScreen(DisconnectedScreen.class);
		String expectedReason = context.computeOnClient(
				client -> Component.translatable("multiplayer.disconnect.flying").getString());
		String shown = context.computeOnClient(client -> client.gui.screen().getNarrationMessage().getString());
		LOGGER.info("Disconnected {} ticks after taking off with {}: {}", ticks, module, shown);
		check(shown.contains(expectedReason), "expected to be kicked with '" + expectedReason + "', got '" + shown + "'");
		context.takeScreenshot("flight-kicked-for-floating-" + module.toLowerCase(Locale.ROOT).replace(' ', '-'));
		context.setScreen(() -> null);
	}
}
