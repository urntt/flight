package com.urntt.flight.config;

/**
 * Translation keys of the settings, shared by the configuration screen, the modules, the key bindings, and the
 * OneConfig integration. They are compile-time constants so that OneConfig's option annotations can use them.
 */
public final class SettingKeys {
	private static final String PREFIX = "options.flight.";

	public static final String TITLE = PREFIX + "title";
	public static final String MODE = PREFIX + "mode";
	public static final String ONECONFIG_MISSING = PREFIX + "mode.oneconfig.missing";
	public static final String OPEN_ONECONFIG = PREFIX + "open_oneconfig";
	/** The master toggle on the mod's OneConfig card, shown greyed out in OneConfig mode. */
	public static final String ONECONFIG_TOGGLE = PREFIX + "oneconfig_toggle";

	public static final String SECTION_RESET = PREFIX + "section.reset";
	public static final String SECTION_MULTIPLAYER = PREFIX + "section.multiplayer";

	/** The modules' names, which also name their sections and their toggles. */
	public static final String CREATIVE_FLIGHT = PREFIX + "creative_flight";
	public static final String FREE_FLIGHT = PREFIX + "free_flight";
	public static final String JETPACK = PREFIX + "jetpack";
	public static final String ENTITY_FLIGHT = PREFIX + "entity_flight";

	public static final String TAKE_OFF_ON_ENABLE = CREATIVE_FLIGHT + ".take_off_on_enable";
	public static final String CREATIVE_FLIGHT_SPEED = CREATIVE_FLIGHT + ".speed";
	public static final String FREE_FLIGHT_HORIZONTAL_SPEED = FREE_FLIGHT + ".horizontal_speed";
	public static final String FREE_FLIGHT_VERTICAL_SPEED = FREE_FLIGHT + ".vertical_speed";
	public static final String ENTITY_FLIGHT_HORIZONTAL_SPEED = ENTITY_FLIGHT + ".horizontal_speed";
	public static final String ENTITY_FLIGHT_VERTICAL_SPEED = ENTITY_FLIGHT + ".vertical_speed";
	public static final String ENTITY_FLIGHT_DESCENT_SPEED = ENTITY_FLIGHT + ".descent_speed";

	/** The units of the speed settings' values. */
	public static final String PERCENT = PREFIX + "unit.percent";
	public static final String BLOCKS_PER_SECOND = PREFIX + "unit.blocks_per_second";

	public static final String SINGLEPLAYER_DEFAULT = PREFIX + "singleplayer_default";
	public static final String MULTIPLAYER_DEFAULT = PREFIX + "multiplayer_default";
	public static final String RESET_ON_WORLD_EXIT = PREFIX + "reset_on_world_exit";
	public static final String RESET_ON_GAME_EXIT = PREFIX + "reset_on_game_exit";

	public static final String MULTIPLAYER_MODE = PREFIX + "multiplayer_mode";
	public static final String MULTIPLAYER_WARNING = MULTIPLAYER_MODE + ".warning";
	public static final String EDIT_SERVERS = PREFIX + "edit_servers";

	/** Suffix of the key that describes a setting, shown as its tooltip. */
	public static final String DESCRIPTION = ".description";

	private SettingKeys() {
	}
}
