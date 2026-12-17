package com.urntt.flight.gametest;

import com.urntt.flight.compat.OneConfigBridge;
import com.urntt.flight.config.Module;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.Property;
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI;

/**
 * Works OneConfig's settings for the mod the way a player does on OneConfig's screens: through the properties of its
 * config tree, which the mod's card and page show. It is the only test class that references OneConfig classes, so
 * only call it while OneConfig is installed. Run it on the client thread.
 */
final class OneConfigTestSupport {
	private OneConfigTestSupport() {
	}

	/** Switches the master toggle, as clicking the name bar of the mod's card in OneConfig's mod list does. */
	static void setMasterEnabled(final boolean enabled) {
		set(OneConfigBridge.ENABLED_PROPERTY, enabled);
	}

	/** Switches {@code module}'s toggle, as its switch on the mod's OneConfig page does. */
	static void setToggle(final Module module, final boolean enabled) {
		set(OneConfigBridge.toggleProperty(module), enabled);
	}

	/** Opens OneConfig's mod list, which shows the mod's card. */
	static void openModList() {
		OneConfigUI.open();
	}

	/** Changes a property and saves, as closing OneConfig's screen would. */
	private static void set(final String id, final boolean value) {
		Config config = (Config) OneConfigBridge.settings().orElseThrow();
		Property<?> property = config.getTree().getProp(id);
		if (property == null) {
			throw new AssertionError("OneConfig should have a property " + id + " for the mod");
		}
		property.setAs(value);
		config.save();
	}
}
