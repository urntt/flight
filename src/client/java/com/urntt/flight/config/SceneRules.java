package com.urntt.flight.config;

import java.util.List;

/**
 * Where the modules may be active and what a reset restores there. Only the mod's own settings have these rules;
 * OneConfig mode has none, because OneConfig's profiles take their place.
 *
 * @param singleplayerDefaults the modules a reset turns on in singleplayer worlds; it turns the others off
 * @param multiplayerDefaults  the modules a reset turns on on multiplayer servers that the multiplayer mode allows
 * @param resetOnWorldExit     whether every world starts from its default state
 * @param resetOnGameExit      whether the first world after starting the game starts from its default state
 * @param multiplayerMode      on which multiplayer servers the modules may be active
 * @param servers              the server list used by the whitelist and blacklist modes
 */
public record SceneRules(
		ModuleToggles singleplayerDefaults,
		ModuleToggles multiplayerDefaults,
		boolean resetOnWorldExit,
		boolean resetOnGameExit,
		MultiplayerMode multiplayerMode,
		List<String> servers) {
	/** The defaults: every module starts off everywhere, nothing is reset, and every server is ruled out. */
	public static final SceneRules DEFAULTS = new SceneRules(ModuleToggles.NONE, ModuleToggles.NONE, false, false,
			MultiplayerMode.DISABLED, List.of());

	public SceneRules {
		servers = List.copyOf(servers);
	}

	/** The modules a reset turns on in {@code singleplayer} worlds, or on allowed servers otherwise. */
	public ModuleToggles defaults(final boolean singleplayer) {
		return singleplayer ? this.singleplayerDefaults : this.multiplayerDefaults;
	}
}
