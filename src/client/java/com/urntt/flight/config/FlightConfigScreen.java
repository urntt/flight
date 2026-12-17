package com.urntt.flight.config;

import com.urntt.flight.FlightClient;
import com.urntt.flight.compat.OneConfigBridge;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The configuration screen, built from vanilla widgets. The mode button comes first, then a section for each module
 * with its toggle and options, then the reset and multiplayer rules. The settings can only be edited in custom mode;
 * otherwise they are greyed out and show the values that currently apply. OneConfig mode adds the master toggle on the
 * mod's OneConfig card and a button that opens the mod's OneConfig page, and has no defaults, reset rules, or
 * multiplayer rules, so their widgets are left out there.
 */
public final class FlightConfigScreen extends OptionsSubScreen {
	private static final Component MULTIPLAYER_WARNING = Component.translatable(SettingKeys.MULTIPLAYER_WARNING);

	private final FlightConfig config = FlightClient.config();
	/** The toggle buttons, refreshed when turning an exclusive module on turns others off. */
	private final Map<Module, CycleButton<Boolean>> toggleButtons = new EnumMap<>(Module.class);
	private final Map<Module, CycleButton<Boolean>> singleplayerDefaultButtons = new EnumMap<>(Module.class);
	private final Map<Module, CycleButton<Boolean>> multiplayerDefaultButtons = new EnumMap<>(Module.class);

	public FlightConfigScreen(final @Nullable Screen parent) {
		super(parent, Minecraft.getInstance().options, Component.translatable(SettingKeys.TITLE));
	}

	@Override
	protected void addOptions() {
		if (this.list == null) {
			return;
		}
		ConfigMode mode = this.config.effectiveMode();
		boolean editable = mode == ConfigMode.CUSTOM;
		FlightSettings shown = this.config.effective();

		this.list.addBig(this.createModeButton(mode));
		if (mode == ConfigMode.ONECONFIG) {
			// The master toggle sits on the mod's card in OneConfig, so it is only shown here.
			this.list.addSmall(List.of(
					toggle(SettingKeys.ONECONFIG_TOGGLE, shown.masterEnabled(), false, enabled -> {
					}),
					Button.builder(Component.translatable(SettingKeys.OPEN_ONECONFIG),
							button -> OneConfigBridge.openOneConfig()).build()));
		}

		SceneRules rules = shown.sceneRules();
		for (Module module : Module.values()) {
			this.addModule(module, shown, rules, editable);
		}
		if (rules != null) {
			this.addSceneRules(rules, editable);
		}
	}

	/**
	 * Adds the module's section: its toggle, its options, and, where there are scene rules, the states a reset
	 * restores.
	 */
	private void addModule(final Module module, final FlightSettings shown, final @Nullable SceneRules rules,
			final boolean editable) {
		if (this.list == null) {
			return;
		}
		this.list.addHeader(module.displayName());
		CycleButton<Boolean> toggle = toggle(module.key(), Tooltip.create(description(module.key())),
				shown.toggles().isEnabled(module), editable, enabled -> {
					this.config.setEnabled(module, enabled);
					refresh(this.toggleButtons, this.config.toggles());
				});
		this.toggleButtons.put(module, toggle);
		this.list.addBig(toggle);
		this.addRows(this.moduleOptions(module, shown.options(), editable));
		if (rules == null) {
			return;
		}
		CycleButton<Boolean> singleplayer = toggle(SettingKeys.SINGLEPLAYER_DEFAULT,
				Tooltip.create(Component.translatable(SettingKeys.SINGLEPLAYER_DEFAULT + SettingKeys.DESCRIPTION,
						module.displayName())),
				rules.singleplayerDefaults().isEnabled(module), editable, enabled -> {
					this.config.setSingleplayerDefault(module, enabled);
					refresh(this.singleplayerDefaultButtons, this.config.sceneRules().singleplayerDefaults());
				});
		CycleButton<Boolean> multiplayer = toggle(SettingKeys.MULTIPLAYER_DEFAULT,
				Tooltip.create(Component.translatable(SettingKeys.MULTIPLAYER_DEFAULT + SettingKeys.DESCRIPTION,
						module.displayName())),
				rules.multiplayerDefaults().isEnabled(module), editable, enabled -> {
					this.config.setMultiplayerDefault(module, enabled);
					refresh(this.multiplayerDefaultButtons, this.config.sceneRules().multiplayerDefaults());
				});
		this.singleplayerDefaultButtons.put(module, singleplayer);
		this.multiplayerDefaultButtons.put(module, multiplayer);
		this.list.addSmall(List.of(singleplayer, multiplayer));
	}

	/** The widgets of the module's options: Creative Flight's take off on enable, then the module's speeds. */
	private List<AbstractWidget> moduleOptions(final Module module, final ModuleOptions shown, final boolean editable) {
		List<AbstractWidget> widgets = new ArrayList<>();
		if (module == Module.CREATIVE_FLIGHT) {
			widgets.add(toggle(SettingKeys.TAKE_OFF_ON_ENABLE, shown.takeOffOnEnable(), editable, takeOff ->
					this.config.setOptions(this.config.options().withTakeOffOnEnable(takeOff))));
		}
		for (Speed speed : Speed.values()) {
			if (speed.module() == module) {
				widgets.add(this.slider(speed, shown, editable));
			}
		}
		return widgets;
	}

	/** A slider in {@link Speed#PRECISION} steps that shows the speed with its unit. */
	private AbstractWidget slider(final Speed speed, final ModuleOptions shown, final boolean editable) {
		OptionInstance<Integer> option = new OptionInstance<>(speed.key(),
				OptionInstance.cachedConstantTooltip(description(speed.key())),
				(caption, steps) -> Options.genericValueLabel(caption, speed.format(speed.fromSteps(steps))),
				new OptionInstance.IntRange(0, speed.maxSteps()), speed.toSteps(shown.speed(speed)),
				steps -> this.config.setOptions(this.config.options().withSpeed(speed, speed.fromSteps(steps))));
		AbstractWidget slider = option.createButton(this.options);
		slider.active = editable;
		return slider;
	}

	/** Adds the widgets two per row; an odd last one fills its row. */
	private void addRows(final List<AbstractWidget> widgets) {
		if (this.list == null) {
			return;
		}
		for (int i = 0; i < widgets.size(); i += 2) {
			if (i + 1 < widgets.size()) {
				this.list.addSmall(widgets.subList(i, i + 2));
			} else {
				this.list.addBig(widgets.get(i));
			}
		}
	}

	/** Shows the current state of every module on its button, after turning one on may have turned others off. */
	private static void refresh(final Map<Module, CycleButton<Boolean>> buttons, final ModuleToggles toggles) {
		buttons.forEach((module, button) -> {
			if (button.getValue() != toggles.isEnabled(module)) {
				button.setValue(toggles.isEnabled(module));
			}
		});
	}

	/** Adds the reset rules and the multiplayer rules, which OneConfig mode does not have. */
	private void addSceneRules(final SceneRules rules, final boolean editable) {
		this.addGroup(SettingKeys.SECTION_RESET, List.of(
				toggle(SettingKeys.RESET_ON_WORLD_EXIT, rules.resetOnWorldExit(), editable,
						this.config::setResetOnWorldExit),
				toggle(SettingKeys.RESET_ON_GAME_EXIT, rules.resetOnGameExit(), editable,
						this.config::setResetOnGameExit)));

		CycleButton<MultiplayerMode> multiplayerMode = CycleButton.builder(MultiplayerMode::label, rules.multiplayerMode())
				.withValues(List.of(MultiplayerMode.values()))
				.withTooltip(value -> Tooltip.create(
						CommonComponents.joinLines(value.description(), CommonComponents.EMPTY, MULTIPLAYER_WARNING)))
				.create(Component.translatable(SettingKeys.MULTIPLAYER_MODE),
						(button, value) -> this.config.setMultiplayerMode(value));
		multiplayerMode.active = editable;
		Button servers = Button.builder(Component.translatable(SettingKeys.EDIT_SERVERS),
						button -> this.minecraft.gui.setScreen(new ServerListScreen(this, this.config)))
				.tooltip(Tooltip.create(Component.translatable(SettingKeys.EDIT_SERVERS + SettingKeys.DESCRIPTION)))
				.build();
		servers.active = editable;
		this.addGroup(SettingKeys.SECTION_MULTIPLAYER, List.of(multiplayerMode, servers));
	}

	private CycleButton<ConfigMode> createModeButton(final ConfigMode mode) {
		List<ConfigMode> modes = OneConfigBridge.isAvailable()
				? List.of(ConfigMode.values())
				: List.of(ConfigMode.DISABLED, ConfigMode.CUSTOM);
		boolean oneConfigMissing = this.config.storedMode() == ConfigMode.ONECONFIG && !OneConfigBridge.isAvailable();
		return CycleButton.builder(ConfigMode::label, mode)
				.withValues(modes)
				.withTooltip(value -> Tooltip.create(oneConfigMissing && value == mode
						? Component.translatable(SettingKeys.ONECONFIG_MISSING)
						// OneConfig mode has no multiplayer rules, so it warns like the multiplayer mode does.
						: value == ConfigMode.ONECONFIG
								? CommonComponents.joinLines(value.description(), CommonComponents.EMPTY, MULTIPLAYER_WARNING)
								: value.description()))
				.create(Component.translatable(SettingKeys.MODE), (button, value) -> {
					this.config.setMode(value);
					// The settings below change their values and whether they can be edited, so start over.
					this.minecraft.gui.setScreen(new FlightConfigScreen(this.lastScreen));
				});
	}

	/** Adds a header and the widgets below it: one full-width widget, or two per row. */
	private void addGroup(final String headerKey, final List<AbstractWidget> widgets) {
		if (this.list == null) {
			return;
		}
		this.list.addHeader(Component.translatable(headerKey));
		if (widgets.size() == 1) {
			this.list.addBig(widgets.getFirst());
		} else {
			this.list.addSmall(widgets);
		}
	}

	private static CycleButton<Boolean> toggle(final String key, final boolean value, final boolean editable,
			final Consumer<Boolean> setter) {
		return toggle(key, Tooltip.create(description(key)), value, editable, setter);
	}

	private static CycleButton<Boolean> toggle(final String key, final Tooltip tooltip, final boolean value,
			final boolean editable, final Consumer<Boolean> setter) {
		CycleButton<Boolean> button = CycleButton.onOffBuilder(value)
				.withTooltip(ignored -> tooltip)
				.create(Component.translatable(key), (cycleButton, newValue) -> setter.accept(newValue));
		button.active = editable;
		return button;
	}

	private static Component description(final String key) {
		return Component.translatable(key + SettingKeys.DESCRIPTION);
	}

	/** Shows the screen on top of whatever screen is open. */
	public static void open(final Minecraft minecraft) {
		minecraft.gui.setScreen(new FlightConfigScreen(minecraft.gui.screen()));
	}
}
