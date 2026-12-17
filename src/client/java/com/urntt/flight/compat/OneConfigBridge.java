package com.urntt.flight.compat;

import com.urntt.flight.FlightClient;
import com.urntt.flight.config.EditableSettings;
import com.urntt.flight.config.Module;
import com.urntt.flight.config.Speed;
import java.util.Optional;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * Connects the mod to its optional OneConfig integration without referencing OneConfig classes. The integration in
 * {@code compat.oneconfig} registers itself here when OneConfig calls its entrypoint, so while OneConfig is not
 * installed nothing is registered and OneConfig mode is unavailable.
 */
public final class OneConfigBridge {
	/** OneConfig's mod id. */
	public static final String MOD_ID = "oneconfig";

	/**
	 * The name of OneConfig's file for this mod. OneConfig keeps its files in the same config directory as the mod's
	 * own {@code flight.json} and watches them for changes, so its file needs a name of its own.
	 */
	public static final String CONFIG_FILE_NAME = FlightClient.MOD_ID + "-oneconfig.json";

	/*
	 * The ids of the properties of the OneConfig settings. OneConfig names each property after its field, and uses the
	 * id as its key in the file, so the fields carry these names and keep them across versions.
	 */

	/** The master toggle on the mod's card. In 1.x, it only switched Creative Flight. */
	public static final String ENABLED_PROPERTY = "enabled";
	public static final String TAKE_OFF_ON_ENABLE_PROPERTY = "takeOffOnEnable";

	/** The id of the property that holds {@code module}'s toggle. */
	public static String toggleProperty(final Module module) {
		return switch (module) {
			case CREATIVE_FLIGHT -> "creativeFlight";
			case FREE_FLIGHT -> "freeFlight";
			case JETPACK -> "jetpack";
			case ENTITY_FLIGHT -> "entityFlight";
		};
	}

	/** The id of the property that holds {@code speed}. */
	public static String speedProperty(final Speed speed) {
		return switch (speed) {
			case CREATIVE_FLIGHT -> "creativeFlightSpeed";
			case FREE_FLIGHT_HORIZONTAL -> "freeFlightHorizontalSpeed";
			case FREE_FLIGHT_VERTICAL -> "freeFlightVerticalSpeed";
			case ENTITY_FLIGHT_HORIZONTAL -> "entityFlightHorizontalSpeed";
			case ENTITY_FLIGHT_VERTICAL -> "entityFlightVerticalSpeed";
			case ENTITY_FLIGHT_DESCENT -> "entityFlightDescentSpeed";
		};
	}

	private static @Nullable Supplier<EditableSettings> settings;
	private static @Nullable Runnable openOneConfig;

	private OneConfigBridge() {
	}

	/**
	 * Called by the OneConfig integration once its settings are registered with OneConfig.
	 *
	 * @param settings the settings OneConfig holds
	 * @param openOneConfig opens the mod's page in OneConfig
	 */
	public static void register(final Supplier<EditableSettings> settings, final Runnable openOneConfig) {
		OneConfigBridge.settings = settings;
		OneConfigBridge.openOneConfig = openOneConfig;
	}

	/** Whether OneConfig is installed and holds this mod's settings. */
	public static boolean isAvailable() {
		return settings != null;
	}

	/** The settings OneConfig holds, if it is available. */
	public static Optional<EditableSettings> settings() {
		return settings != null ? Optional.of(settings.get()) : Optional.empty();
	}

	/** Opens the mod's page in OneConfig, if OneConfig is available. */
	public static void openOneConfig() {
		if (openOneConfig != null) {
			openOneConfig.run();
		}
	}
}
