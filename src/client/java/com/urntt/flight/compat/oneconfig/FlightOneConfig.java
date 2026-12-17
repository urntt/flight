package com.urntt.flight.compat.oneconfig;

import com.urntt.flight.FlightClient;
import com.urntt.flight.compat.OneConfigBridge;
import com.urntt.flight.config.EditableSettings;
import com.urntt.flight.config.FlightValues;
import com.urntt.flight.config.Module;
import com.urntt.flight.config.ModuleOptions;
import com.urntt.flight.config.ModuleToggles;
import com.urntt.flight.config.SceneRules;
import org.jspecify.annotations.Nullable;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.annotations.MasterToggle;

/**
 * The settings OneConfig manages in OneConfig mode: the toggle on the mod's card, which switches Creative Flight and
 * is off by default. There are no defaults, reset rules, or multiplayer rules; OneConfig's profiles take their place,
 * so once the toggle is on, the player can take off in every game mode in singleplayer and on every server.
 */
public final class FlightOneConfig extends Config implements EditableSettings {
	/** The mod icon, as named in {@code fabric.mod.json}, as a resource path for OneConfig's mod card. */
	private static final String ICON_PATH = "/assets/" + FlightClient.MOD_ID + "/icon.png";

	/**
	 * The toggle on the mod's OneConfig card, which switches Creative Flight. Its name is
	 * {@link OneConfigBridge#ENABLED_PROPERTY}. Never assign it from outside OneConfig: see {@link #setEnabled}.
	 */
	@MasterToggle
	public boolean enabled = FlightValues.ONECONFIG_DEFAULTS.toggles().isEnabled(Module.CREATIVE_FLIGHT);

	public FlightOneConfig() {
		super(OneConfigBridge.CONFIG_FILE_NAME, ICON_PATH, FlightClient.MOD_ID, Category.UTILITY);
	}

	@Override
	public ModuleToggles toggles() {
		return this.enabled ? ModuleToggles.of(Module.CREATIVE_FLIGHT) : ModuleToggles.NONE;
	}

	/**
	 * Changes the toggle through its property in OneConfig's config tree, which also updates the field. Assigning the
	 * field instead would leave the mod's card in OneConfig showing the old state until the game restarts. Setting the
	 * property does not write OneConfig's file until OneConfig saves for another reason, so save right away, as every
	 * setter of the mod's own configuration does.
	 */
	@Override
	public void setToggles(final ModuleToggles toggles) {
		this.getTree().getProp(OneConfigBridge.ENABLED_PROPERTY).setAs(toggles.isEnabled(Module.CREATIVE_FLIGHT));
		this.save();
	}

	/** OneConfig's page has no options besides the toggle yet, so the defaults apply. */
	@Override
	public ModuleOptions options() {
		return FlightValues.ONECONFIG_DEFAULTS.options();
	}

	/** OneConfig's page has no options besides the toggle yet, so there is nothing to change. */
	@Override
	public void setOptions(final ModuleOptions options) {
	}

	/** OneConfig has no scene rules; its profiles take their place. */
	@Override
	public @Nullable SceneRules sceneRules() {
		return FlightValues.ONECONFIG_DEFAULTS.sceneRules();
	}
}
