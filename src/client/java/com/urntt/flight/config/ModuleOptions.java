package com.urntt.flight.config;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * The modules' options besides their toggles. The canonical constructor gives every {@link Speed} a value, clamped to
 * its range and rounded to its precision, so every source of values (the config file, the configuration screen, and
 * OneConfig) yields the same values.
 *
 * @param takeOffOnEnable whether Creative Flight starts a flight when it is turned on during play
 * @param speeds          the value of every speed setting
 */
public record ModuleOptions(boolean takeOffOnEnable, Map<Speed, Double> speeds) {
	public static final ModuleOptions DEFAULTS = new ModuleOptions(false, Map.of());

	/** Missing speeds take their defaults. */
	public ModuleOptions {
		Map<Speed, Double> normalized = new EnumMap<>(Speed.class);
		for (Speed speed : Speed.values()) {
			Double value = speeds.get(speed);
			normalized.put(speed, speed.normalize(value == null ? speed.defaultValue() : value));
		}
		speeds = Collections.unmodifiableMap(normalized);
	}

	public double speed(final Speed speed) {
		return this.speeds.get(speed);
	}

	public ModuleOptions withTakeOffOnEnable(final boolean takeOffOnEnable) {
		return new ModuleOptions(takeOffOnEnable, this.speeds);
	}

	/**
	 * The options after {@code notches} notches of the scroll wheel adjust {@code module}'s speeds, up for positive
	 * ones; see {@link Speed#scrollSteps()}. Speeds the scroll wheel leaves alone keep their values.
	 */
	public ModuleOptions scrolled(final Module module, final int notches) {
		Map<Speed, Double> next = new EnumMap<>(this.speeds);
		for (Speed speed : Speed.scrollable(module)) {
			next.put(speed, speed.scrolled(this.speed(speed), notches));
		}
		return new ModuleOptions(this.takeOffOnEnable, next);
	}

	public ModuleOptions withSpeed(final Speed speed, final double value) {
		Map<Speed, Double> next = new EnumMap<>(this.speeds);
		next.put(speed, value);
		return new ModuleOptions(this.takeOffOnEnable, next);
	}
}
