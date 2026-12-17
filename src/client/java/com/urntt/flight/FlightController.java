package com.urntt.flight;

import com.urntt.flight.config.EditableSettings;
import com.urntt.flight.config.FlightSettings;
import com.urntt.flight.config.Module;
import com.urntt.flight.config.ModuleOptions;
import com.urntt.flight.config.SceneRules;
import com.urntt.flight.config.Speed;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * Decides which modules are active right now, from the settings of the configuration mode and the current
 * {@link Scene}. It is the only place that combines the toggles with the scene rules (defaults, reset rules, and
 * multiplayer rules), and it owns the rule that keeps the player flying across ability updates. Settings without
 * scene rules, which OneConfig's are, allow every scene and reset nothing.
 */
public final class FlightController {
	/** Outcome of {@link #toggle(Module)}. */
	public enum ToggleResult {
		ENABLED,
		DISABLED,
		/** The current server is not allowed, so the toggles were left unchanged. */
		BLOCKED,
		/** Disabled mode is selected, so nothing was changed. */
		UNAVAILABLE,
		/** The master toggle on the mod's OneConfig card is off, so nothing was changed. */
		MASTER_OFF
	}

	private final Supplier<FlightSettings> settings;
	private final Supplier<Optional<EditableSettings>> editable;
	private Scene scene = Scene.NONE;
	private boolean allowedWorldJoinedSinceStart = false;
	/** Whether Creative Flight was active when {@link #creativeFlightJustEnabled()} last looked. */
	private boolean creativeFlightWasActive = false;

	/**
	 * @param settings the settings that apply right now
	 * @param editable the settings the toggle key and the reset rules change right now, or none if nothing may change
	 *                 them
	 */
	public FlightController(final Supplier<FlightSettings> settings, final Supplier<Optional<EditableSettings>> editable) {
		this.settings = settings;
		this.editable = editable;
	}

	public Scene scene() {
		return this.scene;
	}

	/**
	 * Called when the player joins a world. On an allowed scene, restores every module's default state for the scene
	 * if a reset rule applies: always with "reset on world exit", and for the first allowed world since the game
	 * started with "reset on game exit". Applying the reset on join instead of on exit lets it pick the next scene's
	 * default and also works after a crash. Disabled mode and settings without scene rules change nothing.
	 */
	public void onJoin(final Scene scene) {
		this.scene = scene;
		if (!this.isAllowed()) {
			return;
		}

		boolean firstWorld = !this.allowedWorldJoinedSinceStart;
		this.allowedWorldJoinedSinceStart = true;
		this.editable.get().ifPresent(settings -> {
			SceneRules rules = settings.sceneRules();
			if (rules != null && (rules.resetOnWorldExit() || (rules.resetOnGameExit() && firstWorld))) {
				settings.setToggles(rules.defaults(scene instanceof Scene.Singleplayer));
			}
		});
		// Joining a world with Creative Flight on does not count as turning it on.
		this.creativeFlightWasActive = this.isActive(Module.CREATIVE_FLIGHT);
	}

	public void onDisconnect() {
		this.scene = Scene.NONE;
	}

	/**
	 * Returns whether {@code module} applies now: the master toggle is on, the module is on, and the current scene
	 * allows it.
	 */
	public boolean isActive(final Module module) {
		FlightSettings settings = this.settings.get();
		return settings.masterEnabled() && settings.toggles().isEnabled(module) && this.isAllowed(settings);
	}

	/** The modules' options in the settings that apply now. */
	public ModuleOptions options() {
		return this.settings.get().options();
	}

	/**
	 * Returns whether Creative Flight has become active since the last call, in the same world: by its toggle, the
	 * configuration screen, OneConfig, or a mode change. Joining a world does not count. Call it once per tick.
	 */
	public boolean creativeFlightJustEnabled() {
		boolean active = this.isActive(Module.CREATIVE_FLIGHT);
		boolean justEnabled = active && !this.creativeFlightWasActive;
		this.creativeFlightWasActive = active;
		return justEnabled;
	}

	/**
	 * The factor Creative Flight applies to the vanilla flying speed: its speed setting while it is active, and 1
	 * otherwise.
	 */
	public float creativeFlightSpeedFactor() {
		return this.isActive(Module.CREATIVE_FLIGHT) ? (float) this.options().speed(Speed.CREATIVE_FLIGHT) : 1.0F;
	}

	/**
	 * Returns whether the multiplayer rules allow the modules in the current scene.
	 */
	public boolean isAllowed() {
		return this.isAllowed(this.settings.get());
	}

	private boolean isAllowed(final FlightSettings settings) {
		SceneRules rules = settings.sceneRules();
		return switch (this.scene) {
			case Scene.None none -> false;
			case Scene.Singleplayer singleplayer -> true;
			case Scene.Multiplayer multiplayer -> rules == null || switch (rules.multiplayerMode()) {
				case DISABLED -> false;
				case WHITELIST -> isListed(rules.servers(), multiplayer.address());
				case BLACKLIST -> !isListed(rules.servers(), multiplayer.address());
			};
		};
	}

	/**
	 * Returns the flying state after the game mode or the server changes the player's abilities. While Creative Flight
	 * is active, such an update may start flight, as in vanilla, but never ends it: only the player ends flight, by
	 * double-tapping jump or by landing.
	 *
	 * @param wasFlying whether the player was flying before the update
	 * @param updated the flying state the update would set
	 */
	public boolean flyingAfterAbilityUpdate(final boolean wasFlying, final boolean updated) {
		return updated || (wasFlying && this.isActive(Module.CREATIVE_FLIGHT));
	}

	/**
	 * Flips and saves the toggle of {@code module} in the settings of the configuration mode. Turning an exclusive
	 * module on turns the other exclusive modules off. Disabled mode and a master toggle that is off change nothing,
	 * and the toggles stay unchanged on a server the multiplayer rules rule out.
	 */
	public ToggleResult toggle(final Module module) {
		Optional<EditableSettings> editable = this.editable.get();
		if (editable.isEmpty()) {
			return ToggleResult.UNAVAILABLE;
		}
		if (!editable.get().masterEnabled()) {
			return ToggleResult.MASTER_OFF;
		}
		if (this.scene instanceof Scene.Multiplayer && !this.isAllowed()) {
			return ToggleResult.BLOCKED;
		}
		EditableSettings settings = editable.get();
		boolean enabled = !settings.toggles().isEnabled(module);
		settings.setEnabled(module, enabled);
		return enabled ? ToggleResult.ENABLED : ToggleResult.DISABLED;
	}

	/**
	 * Adjusts and saves {@code module}'s speeds by {@code notches} notches of the scroll wheel in the settings of the
	 * configuration mode, and returns the new options; empty in disabled mode and while the master toggle is off,
	 * which change nothing.
	 */
	public Optional<ModuleOptions> scroll(final Module module, final int notches) {
		return this.editable.get().filter(FlightSettings::masterEnabled).map(settings -> {
			ModuleOptions adjusted = settings.options().scrolled(module, notches);
			settings.setOptions(adjusted);
			return adjusted;
		});
	}

	private static boolean isListed(final List<String> servers, final @Nullable String address) {
		return address != null && servers.stream().anyMatch(entry -> ServerAddresses.matches(entry, address));
	}
}
