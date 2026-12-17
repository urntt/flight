package com.urntt.flight.compat.oneconfig;

import com.urntt.flight.FlightClient;
import com.urntt.flight.compat.OneConfigBridge;
import com.urntt.flight.config.EditableSettings;
import com.urntt.flight.config.FlightValues;
import com.urntt.flight.config.Module;
import com.urntt.flight.config.ModuleOptions;
import com.urntt.flight.config.ModuleToggles;
import com.urntt.flight.config.SceneRules;
import com.urntt.flight.config.SettingKeys;
import com.urntt.flight.config.Speed;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.Property;
import org.polyfrost.oneconfig.api.config.v1.ValueFormatter;
import org.polyfrost.oneconfig.api.config.v1.annotations.MasterToggle;
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider;
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch;

/**
 * The settings OneConfig manages in OneConfig mode. The toggle on the mod's card is the master toggle, off by default:
 * while it is off, every module is off and the mod's page is greyed out. The page holds each module's toggle, with
 * Creative Flight on by default, so that turning the card on works as in 1.x, and the modules' options, with the same
 * defaults as the mod's own. There are no defaults, reset rules, or multiplayer rules; OneConfig's profiles take their
 * place, so once the card is on, the modules apply in singleplayer and on every server. Titles, descriptions, and
 * subcategories are the mod's translation keys, which OneConfig translates.
 *
 * <p>The fields are named after {@link OneConfigBridge}'s property ids, which OneConfig takes from the field names
 * and uses as keys in its file. Never assign them from outside OneConfig: every setter goes through the property, see
 * {@link #set}.
 */
public final class FlightOneConfig extends Config implements EditableSettings {
	/** The mod icon, as named in {@code fabric.mod.json}, as a resource path for OneConfig's mod card. */
	private static final String ICON_PATH = "/assets/" + FlightClient.MOD_ID + "/icon.png";
	private static final FlightValues DEFAULTS = FlightValues.ONECONFIG_DEFAULTS;

	/** The master toggle: the name bar of the mod's card in OneConfig's mod list. */
	@MasterToggle
	public boolean enabled = DEFAULTS.masterEnabled();

	@Switch(title = SettingKeys.CREATIVE_FLIGHT,
			description = SettingKeys.CREATIVE_FLIGHT + SettingKeys.DESCRIPTION,
			subcategory = SettingKeys.CREATIVE_FLIGHT)
	public boolean creativeFlight = DEFAULTS.toggles().isEnabled(Module.CREATIVE_FLIGHT);

	@Switch(title = SettingKeys.TAKE_OFF_ON_ENABLE,
			description = SettingKeys.TAKE_OFF_ON_ENABLE + SettingKeys.DESCRIPTION,
			subcategory = SettingKeys.CREATIVE_FLIGHT)
	public boolean takeOffOnEnable = DEFAULTS.options().takeOffOnEnable();

	@Slider(title = SettingKeys.CREATIVE_FLIGHT_SPEED,
			description = SettingKeys.CREATIVE_FLIGHT_SPEED + SettingKeys.DESCRIPTION,
			subcategory = SettingKeys.CREATIVE_FLIGHT,
			min = 0.0F, max = Speed.MAX_MULTIPLE, step = Speed.PRECISION, formatter = PercentFormatter.class)
	public float creativeFlightSpeed = defaultSpeed(Speed.CREATIVE_FLIGHT);

	@Switch(title = SettingKeys.FREE_FLIGHT,
			description = SettingKeys.FREE_FLIGHT + SettingKeys.DESCRIPTION,
			subcategory = SettingKeys.FREE_FLIGHT)
	public boolean freeFlight = DEFAULTS.toggles().isEnabled(Module.FREE_FLIGHT);

	@Slider(title = SettingKeys.FREE_FLIGHT_HORIZONTAL_SPEED,
			description = SettingKeys.FREE_FLIGHT_HORIZONTAL_SPEED + SettingKeys.DESCRIPTION,
			subcategory = SettingKeys.FREE_FLIGHT,
			min = 0.0F, max = Speed.MAX_BLOCKS_PER_SECOND, step = Speed.PRECISION)
	public float freeFlightHorizontalSpeed = defaultSpeed(Speed.FREE_FLIGHT_HORIZONTAL);

	@Slider(title = SettingKeys.FREE_FLIGHT_VERTICAL_SPEED,
			description = SettingKeys.FREE_FLIGHT_VERTICAL_SPEED + SettingKeys.DESCRIPTION,
			subcategory = SettingKeys.FREE_FLIGHT,
			min = 0.0F, max = Speed.MAX_BLOCKS_PER_SECOND, step = Speed.PRECISION)
	public float freeFlightVerticalSpeed = defaultSpeed(Speed.FREE_FLIGHT_VERTICAL);

	@Switch(title = SettingKeys.JETPACK,
			description = SettingKeys.JETPACK + SettingKeys.DESCRIPTION,
			subcategory = SettingKeys.JETPACK)
	public boolean jetpack = DEFAULTS.toggles().isEnabled(Module.JETPACK);

	@Switch(title = SettingKeys.ENTITY_FLIGHT,
			description = SettingKeys.ENTITY_FLIGHT + SettingKeys.DESCRIPTION,
			subcategory = SettingKeys.ENTITY_FLIGHT)
	public boolean entityFlight = DEFAULTS.toggles().isEnabled(Module.ENTITY_FLIGHT);

	@Slider(title = SettingKeys.ENTITY_FLIGHT_HORIZONTAL_SPEED,
			description = SettingKeys.ENTITY_FLIGHT_HORIZONTAL_SPEED + SettingKeys.DESCRIPTION,
			subcategory = SettingKeys.ENTITY_FLIGHT,
			min = 0.0F, max = Speed.MAX_BLOCKS_PER_SECOND, step = Speed.PRECISION)
	public float entityFlightHorizontalSpeed = defaultSpeed(Speed.ENTITY_FLIGHT_HORIZONTAL);

	@Slider(title = SettingKeys.ENTITY_FLIGHT_VERTICAL_SPEED,
			description = SettingKeys.ENTITY_FLIGHT_VERTICAL_SPEED + SettingKeys.DESCRIPTION,
			subcategory = SettingKeys.ENTITY_FLIGHT,
			min = 0.0F, max = Speed.MAX_BLOCKS_PER_SECOND, step = Speed.PRECISION)
	public float entityFlightVerticalSpeed = defaultSpeed(Speed.ENTITY_FLIGHT_VERTICAL);

	@Slider(title = SettingKeys.ENTITY_FLIGHT_DESCENT_SPEED,
			description = SettingKeys.ENTITY_FLIGHT_DESCENT_SPEED + SettingKeys.DESCRIPTION,
			subcategory = SettingKeys.ENTITY_FLIGHT,
			min = 0.0F, max = Speed.MAX_BLOCKS_PER_SECOND, step = Speed.PRECISION)
	public float entityFlightDescentSpeed = defaultSpeed(Speed.ENTITY_FLIGHT_DESCENT);

	public FlightOneConfig() {
		super(OneConfigBridge.CONFIG_FILE_NAME, ICON_PATH, FlightClient.MOD_ID, Category.UTILITY);
		// While the card is off, nothing on the page applies, so OneConfig greys it out.
		this.disableAllUnless(OneConfigBridge.ENABLED_PROPERTY);
		// Turning an exclusive module on, here or on the page, turns the other exclusive modules off. OneConfig sets
		// the new value before it runs the callback; returning false keeps it.
		for (Module module : Module.values()) {
			if (module.isExclusive()) {
				this.<Boolean>addCallback(OneConfigBridge.toggleProperty(module), on -> {
					if (on) {
						for (Module other : Module.values()) {
							if (other != module && other.isExclusive()) {
								this.set(OneConfigBridge.toggleProperty(other), false);
							}
						}
					}
					return false;
				});
			}
		}
	}

	@Override
	public boolean masterEnabled() {
		return this.enabled;
	}

	/** The modules' toggles on the page; given several exclusive ones, for example from a hand-edited file, the first. */
	@Override
	public ModuleToggles toggles() {
		Set<Module> enabled = EnumSet.noneOf(Module.class);
		for (Module module : Module.values()) {
			if (this.isEnabled(module)) {
				enabled.add(module);
			}
		}
		return new ModuleToggles(enabled);
	}

	@Override
	public void setToggles(final ModuleToggles toggles) {
		for (Module module : Module.values()) {
			this.set(OneConfigBridge.toggleProperty(module), toggles.isEnabled(module));
		}
		this.save();
	}

	@Override
	public ModuleOptions options() {
		Map<Speed, Double> speeds = new EnumMap<>(Speed.class);
		for (Speed speed : Speed.values()) {
			speeds.put(speed, (double) this.speed(speed));
		}
		return new ModuleOptions(this.takeOffOnEnable, speeds);
	}

	@Override
	public void setOptions(final ModuleOptions options) {
		this.set(OneConfigBridge.TAKE_OFF_ON_ENABLE_PROPERTY, options.takeOffOnEnable());
		for (Speed speed : Speed.values()) {
			this.set(OneConfigBridge.speedProperty(speed), (float) options.speed(speed));
		}
		this.save();
	}

	/** OneConfig has no scene rules; its profiles take their place. */
	@Override
	public @Nullable SceneRules sceneRules() {
		return DEFAULTS.sceneRules();
	}

	/**
	 * Changes a setting through its property in OneConfig's config tree, which also updates the field. Assigning the
	 * field instead would leave OneConfig's card and page showing the old value until the game restarts. Setting the
	 * property does not write OneConfig's file until OneConfig saves for another reason, so every setter saves right
	 * away, as every setter of the mod's own configuration does.
	 */
	private void set(final String id, final Object value) {
		Property<?> property = this.getTree().getProp(id);
		if (property == null) {
			throw new IllegalStateException("OneConfig has no property " + id + " for " + FlightClient.MOD_ID);
		}
		property.setAs(value);
	}

	private boolean isEnabled(final Module module) {
		return switch (module) {
			case CREATIVE_FLIGHT -> this.creativeFlight;
			case FREE_FLIGHT -> this.freeFlight;
			case JETPACK -> this.jetpack;
			case ENTITY_FLIGHT -> this.entityFlight;
		};
	}

	private float speed(final Speed speed) {
		return switch (speed) {
			case CREATIVE_FLIGHT -> this.creativeFlightSpeed;
			case FREE_FLIGHT_HORIZONTAL -> this.freeFlightHorizontalSpeed;
			case FREE_FLIGHT_VERTICAL -> this.freeFlightVerticalSpeed;
			case ENTITY_FLIGHT_HORIZONTAL -> this.entityFlightHorizontalSpeed;
			case ENTITY_FLIGHT_VERTICAL -> this.entityFlightVerticalSpeed;
			case ENTITY_FLIGHT_DESCENT -> this.entityFlightDescentSpeed;
		};
	}

	private static float defaultSpeed(final Speed speed) {
		return (float) DEFAULTS.options().speed(speed);
	}

	/**
	 * Shows a multiple of a vanilla speed as on the mod's own screen, for example "150%". Absolute speeds show only
	 * their number, because OneConfig's value box has no room for the unit; their descriptions name it.
	 */
	public static final class PercentFormatter implements ValueFormatter {
		@Override
		public String format(final Number value) {
			return Speed.Unit.MULTIPLE.format(value.doubleValue()).getString();
		}
	}
}
