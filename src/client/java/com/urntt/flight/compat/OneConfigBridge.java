package com.urntt.flight.compat;

import com.urntt.flight.FlightClient;
import com.urntt.flight.config.EditableSettings;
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

	/** The id of the main toggle's property: OneConfig names it after its field, and it is its key in the file. */
	public static final String ENABLED_PROPERTY = "enabled";

	private static @Nullable Supplier<EditableSettings> settings;
	private static @Nullable Runnable openOneConfig;

	private OneConfigBridge() {
	}

	/**
	 * Called by the OneConfig integration once its settings are registered with OneConfig.
	 *
	 * @param settings the settings OneConfig holds
	 * @param openOneConfig opens OneConfig's mod list, where this mod's card holds the main toggle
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

	/** Opens OneConfig's mod list, where this mod's card holds the main toggle, if OneConfig is available. */
	public static void openOneConfig() {
		if (openOneConfig != null) {
			openOneConfig.run();
		}
	}
}
