package com.urntt.flight.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.urntt.flight.FlightClient;
import com.urntt.flight.compat.OneConfigBridge;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The mod's own settings and the configuration mode, persisted as JSON. Every change is written to disk immediately.
 */
public final class FlightConfig implements EditableSettings {
	private static final Logger LOGGER = LoggerFactory.getLogger(FlightClient.MOD_ID);
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private final Path path;
	private final Settings settings;

	private FlightConfig(final Path path, final Settings settings) {
		this.path = path;
		this.settings = settings;
	}

	/**
	 * Returns the location of the config file in the Fabric config directory.
	 */
	public static Path defaultPath() {
		return FabricLoader.getInstance().getConfigDir().resolve(FlightClient.MOD_ID + ".json");
	}

	/**
	 * Loads the configuration from {@code path}. A missing file is created with the defaults. A readable file is
	 * rewritten with any settings it lacks. An unreadable file falls back to the defaults and is left untouched
	 * until the next change is saved.
	 */
	public static FlightConfig load(final Path path) {
		if (Files.notExists(path)) {
			FlightConfig config = new FlightConfig(path, new Settings());
			config.save();
			return config;
		}

		Settings settings;
		try {
			settings = GSON.fromJson(Files.readString(path), Settings.class);
		} catch (IOException | JsonParseException e) {
			LOGGER.warn("Failed to read config file {}, using defaults", path, e);
			return new FlightConfig(path, new Settings());
		}

		if (settings == null) {
			settings = new Settings();
		}
		settings.normalize();
		FlightConfig config = new FlightConfig(path, settings);
		config.save();
		return config;
	}

	/**
	 * The mode the player chose, which may name OneConfig even while OneConfig is not installed, or {@code null} until
	 * the player chooses one.
	 */
	public @Nullable ConfigMode storedMode() {
		return this.settings.mode;
	}

	/**
	 * The mode that applies. Until the player chooses one, OneConfig manages the mod while it is available. OneConfig
	 * mode falls back to the custom settings while OneConfig is not available.
	 */
	public ConfigMode effectiveMode() {
		boolean oneConfig = OneConfigBridge.isAvailable();
		ConfigMode mode = this.settings.mode;
		if (mode == null) {
			return oneConfig ? ConfigMode.ONECONFIG : ConfigMode.CUSTOM;
		}
		return mode == ConfigMode.ONECONFIG && !oneConfig ? ConfigMode.CUSTOM : mode;
	}

	public void setMode(final ConfigMode mode) {
		this.settings.mode = mode;
		this.save();
	}

	/** The settings that apply in the {@linkplain #effectiveMode() effective mode}. */
	public FlightSettings effective() {
		return switch (this.effectiveMode()) {
			case DISABLED -> FlightValues.DISABLED;
			case CUSTOM -> this;
			case ONECONFIG -> OneConfigBridge.settings().orElse(this);
		};
	}

	/**
	 * The settings the toggle key binding and the reset rules change in the effective mode: none in disabled mode,
	 * OneConfig's in OneConfig mode, and the mod's own otherwise.
	 */
	public Optional<EditableSettings> editable() {
		return switch (this.effectiveMode()) {
			case DISABLED -> Optional.empty();
			case CUSTOM -> Optional.of(this);
			case ONECONFIG -> Optional.of(OneConfigBridge.settings().orElse(this));
		};
	}

	@Override
	public ModuleToggles toggles() {
		return this.settings.toggles(state -> state.enabled);
	}

	@Override
	public void setToggles(final ModuleToggles toggles) {
		this.settings.setToggles(toggles, (state, on) -> state.enabled = on);
		this.save();
	}

	@Override
	public ModuleOptions options() {
		return this.settings.options();
	}

	@Override
	public void setOptions(final ModuleOptions options) {
		this.settings.setOptions(options);
		this.save();
	}

	@Override
	public SceneRules sceneRules() {
		Settings s = this.settings;
		return new SceneRules(s.toggles(state -> state.singleplayerDefault), s.toggles(state -> state.multiplayerDefault),
				s.resetOnWorldExit, s.resetOnGameExit, s.multiplayerMode, s.servers);
	}

	/**
	 * Switches the state a reset restores for {@code module} in singleplayer worlds. Turning an exclusive module on
	 * turns the other exclusive modules off there.
	 */
	public void setSingleplayerDefault(final Module module, final boolean enabled) {
		ModuleToggles defaults = this.sceneRules().singleplayerDefaults().with(module, enabled);
		this.settings.setToggles(defaults, (state, on) -> state.singleplayerDefault = on);
		this.save();
	}

	/**
	 * Switches the state a reset restores for {@code module} on servers the multiplayer mode allows. Turning an
	 * exclusive module on turns the other exclusive modules off there.
	 */
	public void setMultiplayerDefault(final Module module, final boolean enabled) {
		ModuleToggles defaults = this.sceneRules().multiplayerDefaults().with(module, enabled);
		this.settings.setToggles(defaults, (state, on) -> state.multiplayerDefault = on);
		this.save();
	}

	public void setResetOnWorldExit(final boolean resetOnWorldExit) {
		this.settings.resetOnWorldExit = resetOnWorldExit;
		this.save();
	}

	public void setResetOnGameExit(final boolean resetOnGameExit) {
		this.settings.resetOnGameExit = resetOnGameExit;
		this.save();
	}

	public MultiplayerMode multiplayerMode() {
		return this.settings.multiplayerMode;
	}

	public void setMultiplayerMode(final MultiplayerMode multiplayerMode) {
		this.settings.multiplayerMode = multiplayerMode;
		this.save();
	}

	/** The server list used by the whitelist and blacklist modes. */
	public List<String> servers() {
		return List.copyOf(this.settings.servers);
	}

	public void setServers(final List<String> servers) {
		this.settings.servers = new ArrayList<>(servers);
		this.settings.normalize();
		this.save();
	}

	private void save() {
		try {
			Files.createDirectories(this.path.getParent());
			Files.writeString(this.path, GSON.toJson(this.settings));
		} catch (IOException e) {
			LOGGER.error("Failed to write config file {}", this.path, e);
		}
	}

	/**
	 * The serialized form. Field initializers are the defaults, which also apply to keys missing from the file.
	 */
	private static final class Settings {
		/** The mode the player chose, or {@code null} until then; Gson leaves it out of the file while it is. */
		private @Nullable ConfigMode mode;
		private CreativeFlight creativeFlight = new CreativeFlight();
		private FreeFlight freeFlight = new FreeFlight();
		private Jetpack jetpack = new Jetpack();
		private EntityFlight entityFlight = new EntityFlight();
		private boolean resetOnWorldExit = SceneRules.DEFAULTS.resetOnWorldExit();
		private boolean resetOnGameExit = SceneRules.DEFAULTS.resetOnGameExit();
		private MultiplayerMode multiplayerMode = SceneRules.DEFAULTS.multiplayerMode();
		private List<String> servers = new ArrayList<>(SceneRules.DEFAULTS.servers());

		/*
		 * Up to 1.1.x the only feature, now Creative Flight, kept its toggle and defaults at the top level. They are
		 * only read, moved to creativeFlight by normalize(), and then left out of the file, as Gson leaves out nulls.
		 */
		private @Nullable Boolean enabled;
		private @Nullable Boolean singleplayerDefault;
		private @Nullable Boolean multiplayerDefault;

		private ModuleState state(final Module module) {
			return switch (module) {
				case CREATIVE_FLIGHT -> this.creativeFlight;
				case FREE_FLIGHT -> this.freeFlight;
				case JETPACK -> this.jetpack;
				case ENTITY_FLIGHT -> this.entityFlight;
			};
		}

		private ModuleToggles toggles(final Predicate<ModuleState> on) {
			return new ModuleToggles(Arrays.stream(Module.values())
					.filter(module -> on.test(this.state(module)))
					.collect(Collectors.toSet()));
		}

		private void setToggles(final ModuleToggles toggles, final BiConsumer<ModuleState, Boolean> set) {
			for (Module module : Module.values()) {
				set.accept(this.state(module), toggles.isEnabled(module));
			}
		}

		private ModuleOptions options() {
			return new ModuleOptions(this.creativeFlight.takeOffOnEnable, Map.of(
					Speed.CREATIVE_FLIGHT, this.creativeFlight.speed,
					Speed.FREE_FLIGHT_HORIZONTAL, this.freeFlight.horizontalSpeed,
					Speed.FREE_FLIGHT_VERTICAL, this.freeFlight.verticalSpeed,
					Speed.ENTITY_FLIGHT_HORIZONTAL, this.entityFlight.horizontalSpeed,
					Speed.ENTITY_FLIGHT_VERTICAL, this.entityFlight.verticalSpeed,
					Speed.ENTITY_FLIGHT_DESCENT, this.entityFlight.descentSpeed));
		}

		private void setOptions(final ModuleOptions options) {
			this.creativeFlight.takeOffOnEnable = options.takeOffOnEnable();
			this.creativeFlight.speed = options.speed(Speed.CREATIVE_FLIGHT);
			this.freeFlight.horizontalSpeed = options.speed(Speed.FREE_FLIGHT_HORIZONTAL);
			this.freeFlight.verticalSpeed = options.speed(Speed.FREE_FLIGHT_VERTICAL);
			this.entityFlight.horizontalSpeed = options.speed(Speed.ENTITY_FLIGHT_HORIZONTAL);
			this.entityFlight.verticalSpeed = options.speed(Speed.ENTITY_FLIGHT_VERTICAL);
			this.entityFlight.descentSpeed = options.speed(Speed.ENTITY_FLIGHT_DESCENT);
		}

		/**
		 * Moves a 1.x file's settings to Creative Flight, replaces values Gson could not map (unknown multiplayer mode
		 * names, missing objects or lists), keeps at most one exclusive module on, brings every speed into its range,
		 * and tidies the server list. An
		 * unknown or missing configuration mode stays {@code null}, which counts as no choice.
		 */
		private void normalize() {
			if (this.creativeFlight == null) {
				this.creativeFlight = new CreativeFlight();
			}
			if (this.freeFlight == null) {
				this.freeFlight = new FreeFlight();
			}
			if (this.jetpack == null) {
				this.jetpack = new Jetpack();
			}
			if (this.entityFlight == null) {
				this.entityFlight = new EntityFlight();
			}
			if (this.enabled != null) {
				this.creativeFlight.enabled = this.enabled;
				this.enabled = null;
			}
			if (this.singleplayerDefault != null) {
				this.creativeFlight.singleplayerDefault = this.singleplayerDefault;
				this.singleplayerDefault = null;
			}
			if (this.multiplayerDefault != null) {
				this.creativeFlight.multiplayerDefault = this.multiplayerDefault;
				this.multiplayerDefault = null;
			}
			this.setToggles(this.toggles(state -> state.enabled), (state, on) -> state.enabled = on);
			this.setToggles(this.toggles(state -> state.singleplayerDefault), (state, on) -> state.singleplayerDefault = on);
			this.setToggles(this.toggles(state -> state.multiplayerDefault), (state, on) -> state.multiplayerDefault = on);
			this.setOptions(this.options());

			if (this.multiplayerMode == null) {
				this.multiplayerMode = SceneRules.DEFAULTS.multiplayerMode();
			}
			List<String> entries = new ArrayList<>();
			if (this.servers != null) {
				for (String entry : this.servers) {
					if (entry != null && !entry.isBlank()) {
						entries.add(entry.trim());
					}
				}
			}
			this.servers = entries;
		}
	}

	/**
	 * A module's toggle and the states the reset rules restore, with the defaults of {@link FlightValues#DEFAULTS}.
	 * Every subclass needs a constructor without parameters, so that Gson runs the field initializers.
	 */
	private abstract static class ModuleState {
		boolean enabled;
		boolean singleplayerDefault;
		boolean multiplayerDefault;

		ModuleState(final Module module) {
			this.enabled = FlightValues.DEFAULTS.toggles().isEnabled(module);
			this.singleplayerDefault = SceneRules.DEFAULTS.singleplayerDefaults().isEnabled(module);
			this.multiplayerDefault = SceneRules.DEFAULTS.multiplayerDefaults().isEnabled(module);
		}
	}

	private static final class CreativeFlight extends ModuleState {
		private boolean takeOffOnEnable = ModuleOptions.DEFAULTS.takeOffOnEnable();
		private double speed = ModuleOptions.DEFAULTS.speed(Speed.CREATIVE_FLIGHT);

		CreativeFlight() {
			super(Module.CREATIVE_FLIGHT);
		}
	}

	private static final class FreeFlight extends ModuleState {
		private double horizontalSpeed = ModuleOptions.DEFAULTS.speed(Speed.FREE_FLIGHT_HORIZONTAL);
		private double verticalSpeed = ModuleOptions.DEFAULTS.speed(Speed.FREE_FLIGHT_VERTICAL);

		FreeFlight() {
			super(Module.FREE_FLIGHT);
		}
	}

	/** The Jetpack has no options besides its toggle. */
	private static final class Jetpack extends ModuleState {
		Jetpack() {
			super(Module.JETPACK);
		}
	}

	private static final class EntityFlight extends ModuleState {
		private double horizontalSpeed = ModuleOptions.DEFAULTS.speed(Speed.ENTITY_FLIGHT_HORIZONTAL);
		private double verticalSpeed = ModuleOptions.DEFAULTS.speed(Speed.ENTITY_FLIGHT_VERTICAL);
		private double descentSpeed = ModuleOptions.DEFAULTS.speed(Speed.ENTITY_FLIGHT_DESCENT);

		EntityFlight() {
			super(Module.ENTITY_FLIGHT);
		}
	}
}
