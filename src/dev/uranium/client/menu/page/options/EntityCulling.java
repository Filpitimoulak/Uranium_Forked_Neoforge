package dev.uranium.client.menu.page.options;

import dev.uranium.Uranium;
import java.lang.reflect.Field;
import org.jspecify.annotations.Nullable;

/** The main switch of the mod EntityCulling. */
final class EntityCulling {
	private static final String ID = "entityculling";

	private final Object mod;
	private final Object config;
	/** On means that it does nothing. */
	private final Field skip;

	private EntityCulling() throws ReflectiveOperationException {
		this.mod = Class.forName("dev.tr7zw.entityculling.EntityCullingModBase").getField("instance").get(null);
		this.config = this.mod.getClass().getField("config").get(this.mod);
		this.skip = this.config.getClass().getField("skipEntityCulling");
		this.skip.getBoolean(this.config);
		this.mod.getClass().getMethod("writeConfig");
	}

	static @Nullable EntityCulling find() {
		return OtherMods.ask(ID, EntityCulling::new);
	}

	boolean isOn() {
		try {
			return !this.skip.getBoolean(this.config);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	void set(boolean on) {
		try {
			this.skip.setBoolean(this.config, !on);
			this.mod.getClass().getMethod("writeConfig").invoke(this.mod);
		} catch (ReflectiveOperationException e) {
			Uranium.LOGGER.warn("Could not save the settings of EntityCulling", e);
		}
	}
}
