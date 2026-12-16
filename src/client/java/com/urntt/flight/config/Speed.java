package com.urntt.flight.config;

import net.minecraft.network.chat.Component;

/**
 * The modules' speed settings. Where vanilla has a matching speed, a setting is a multiple of it; otherwise it is an
 * absolute speed in blocks per second. Every speed ranges from zero to its unit's maximum in steps of
 * {@link #PRECISION}.
 */
public enum Speed {
	/** Creative Flight's horizontal and vertical speed, as a multiple of vanilla flight. */
	CREATIVE_FLIGHT(Module.CREATIVE_FLIGHT, SettingKeys.CREATIVE_FLIGHT_SPEED, Unit.MULTIPLE, 1.0),
	/**
	 * Free Flight's horizontal speed. It is set directly, so it has no vanilla speed to scale; its default is about
	 * that of vanilla Creative flight without sprinting, 10.9 blocks per second.
	 */
	FREE_FLIGHT_HORIZONTAL(Module.FREE_FLIGHT, SettingKeys.FREE_FLIGHT_HORIZONTAL_SPEED, Unit.BLOCKS_PER_SECOND, 11.0),
	/** Free Flight's speed up and down; its default is that of vanilla Creative flight, 7.5 blocks per second. */
	FREE_FLIGHT_VERTICAL(Module.FREE_FLIGHT, SettingKeys.FREE_FLIGHT_VERTICAL_SPEED, Unit.BLOCKS_PER_SECOND, 7.5),
	/** Entity Flight's horizontal speed; vehicles have no common vanilla speed to scale, and boats have none. */
	ENTITY_FLIGHT_HORIZONTAL(Module.ENTITY_FLIGHT, SettingKeys.ENTITY_FLIGHT_HORIZONTAL_SPEED, Unit.BLOCKS_PER_SECOND,
			10.0),
	/** Entity Flight's speed while a vehicle key is held. */
	ENTITY_FLIGHT_VERTICAL(Module.ENTITY_FLIGHT, SettingKeys.ENTITY_FLIGHT_VERTICAL_SPEED, Unit.BLOCKS_PER_SECOND, 5.0),
	/** How fast the vehicle sinks while no vehicle key is held; zero hovers. */
	ENTITY_FLIGHT_DESCENT(Module.ENTITY_FLIGHT, SettingKeys.ENTITY_FLIGHT_DESCENT_SPEED, Unit.BLOCKS_PER_SECOND, 0.0);

	/** The largest multiple of a vanilla speed, as in OneConfig's annotations. */
	public static final float MAX_MULTIPLE = 4.0F;
	/** The largest absolute speed, in blocks per second. */
	public static final float MAX_BLOCKS_PER_SECOND = 50.0F;
	/** The step every speed is rounded to: 10% for multiples, 0.1 blocks per second for absolute speeds. */
	public static final float PRECISION = 0.1F;
	/** Steps per unit, the inverse of {@link #PRECISION}, which rounds without floating-point residue. */
	private static final int STEPS_PER_UNIT = 10;
	private static final double TICKS_PER_SECOND = 20.0;

	private final Module module;
	private final String key;
	private final Unit unit;
	private final double defaultValue;

	Speed(final Module module, final String key, final Unit unit, final double defaultValue) {
		this.module = module;
		this.key = key;
		this.unit = unit;
		this.defaultValue = defaultValue;
	}

	/** The module the speed belongs to. */
	public Module module() {
		return this.module;
	}

	/** The translation key of the setting's name; with {@link SettingKeys#DESCRIPTION}, of its description. */
	public String key() {
		return this.key;
	}

	public Unit unit() {
		return this.unit;
	}

	public double defaultValue() {
		return this.defaultValue;
	}

	public double max() {
		return this.unit == Unit.MULTIPLE ? MAX_MULTIPLE : MAX_BLOCKS_PER_SECOND;
	}

	/** The number of {@link #PRECISION} steps from zero to {@link #max()}. */
	public int maxSteps() {
		return (int) Math.round(this.max() * STEPS_PER_UNIT);
	}

	/** Clamps {@code value} to the range and rounds it to {@link #PRECISION}; not a number becomes zero. */
	public double normalize(final double value) {
		return fromSteps(toSteps(value));
	}

	/** The value as a whole number of {@link #PRECISION} steps, clamped to the range. */
	public int toSteps(final double value) {
		return Double.isNaN(value) ? 0 : (int) Math.clamp(Math.round(value * STEPS_PER_UNIT), 0, this.maxSteps());
	}

	/** The value in blocks per tick, for an absolute speed. */
	public static double perTick(final double blocksPerSecond) {
		return blocksPerSecond / TICKS_PER_SECOND;
	}

	public double fromSteps(final int steps) {
		return (double) Math.clamp(steps, 0, this.maxSteps()) / STEPS_PER_UNIT;
	}

	/** The value with its unit, for example "150%" or "10.5 blocks/s". */
	public Component format(final double value) {
		return this.unit == Unit.MULTIPLE
				? Component.translatable(SettingKeys.PERCENT, Math.round(value * 100))
				: Component.translatable(SettingKeys.BLOCKS_PER_SECOND, "%.1f".formatted(value));
	}

	public enum Unit {
		/** A multiple of a vanilla speed, shown as a percentage. */
		MULTIPLE,
		/** An absolute speed in blocks per second. */
		BLOCKS_PER_SECOND
	}
}
