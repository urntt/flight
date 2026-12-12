package com.urntt.flight.compat.oneconfig;

import com.urntt.flight.compat.OneConfigBridge;
import com.urntt.flight.config.FlightConfigScreen;
import net.minecraft.client.Minecraft;
import org.polyfrost.oneconfig.api.config.v1.ConfigEntrypoint;
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI;

/**
 * OneConfig's {@code oneconfig:config} entrypoint. OneConfig only calls it when it is installed, so this package is
 * the only place that may reference OneConfig classes.
 */
public final class OneConfigIntegration implements ConfigEntrypoint {
	@Override
	public void registerConfigs(final Context context) {
		FlightOneConfig config = context.register(new FlightOneConfig());
		// The mod's own screen holds the mode button, so OneConfig links to it.
		context.originalScreen(() -> FlightConfigScreen.open(Minecraft.getInstance()));

		// The main toggle is the only setting and sits on the mod's card, so the mod's own page in OneConfig is empty:
		// open the mod list instead.
		OneConfigBridge.register(() -> config, OneConfigUI::open);
	}
}
