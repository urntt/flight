package com.urntt.flight.config;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Which modules are on: the current toggles, or the state a reset restores in a scene. At most one
 * {@linkplain Module#isExclusive() exclusive} module is on. Given several, for example from a hand-edited file, the
 * first in declaration order is kept.
 *
 * @param enabled the modules that are on
 */
public record ModuleToggles(Set<Module> enabled) {
	/** Every module off. */
	public static final ModuleToggles NONE = new ModuleToggles(Set.of());

	public ModuleToggles {
		EnumSet<Module> normalized = EnumSet.noneOf(Module.class);
		boolean exclusiveOn = false;
		for (Module module : Module.values()) {
			if (!enabled.contains(module) || (module.isExclusive() && exclusiveOn)) {
				continue;
			}
			exclusiveOn |= module.isExclusive();
			normalized.add(module);
		}
		enabled = Collections.unmodifiableSet(normalized);
	}

	public static ModuleToggles of(final Module... modules) {
		return new ModuleToggles(Set.copyOf(List.of(modules)));
	}

	public boolean isEnabled(final Module module) {
		return this.enabled.contains(module);
	}

	/**
	 * Returns these toggles with {@code module} switched. Turning an exclusive module on turns the other exclusive
	 * modules off.
	 */
	public ModuleToggles with(final Module module, final boolean on) {
		Collection<Module> next = EnumSet.noneOf(Module.class);
		next.addAll(this.enabled);
		if (on) {
			if (module.isExclusive()) {
				next.removeIf(Module::isExclusive);
			}
			next.add(module);
		} else {
			next.remove(module);
		}
		return new ModuleToggles(Set.copyOf(next));
	}
}
