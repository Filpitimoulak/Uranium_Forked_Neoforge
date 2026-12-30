package dev.uranium.client.terrain;

/** Added to vanilla's per-frame GPU data. Both stores exist once vanilla has been asked to write to them. */
public interface DynamicGpuDataStorages {
	RawStorage uranium$sectionStorage();

	RawStorage uranium$commandStorage();
}
