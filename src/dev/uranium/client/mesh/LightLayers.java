package dev.uranium.client.mesh;

import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.BlockLightEngine;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.SkyLightEngine;
import net.minecraft.world.level.lighting.LayerLightEventListener.DummyLightLayerEventListener;
import net.minecraft.world.level.lighting.SkyLightSectionStorage.SkyDataLayerStorageMap;
import org.jspecify.annotations.Nullable;

final class LightLayers {
   private static final DataLayer DARK = new DataLayer(0);
   private static final DataLayer BRIGHT = new DataLayer(15);

   private LightLayers() {
   }

   static @Nullable DataLayer find(LayerLightEventListener light, int x, int y, int z) {
      if (light == DummyLightLayerEventListener.INSTANCE) {
         return DARK;
      }

      long section = SectionPos.asLong(x, y, z);
      if (light.getClass() == BlockLightEngine.class) {
         DataLayerStorageMap<?> sections = ((BlockLightEngine)light).storage.visibleSectionData;
         DataLayer layer = sections.getLayer(section);
         return layer != null ? layer : DARK;
      }

      if (light.getClass() != SkyLightEngine.class) {
         return null;
      }

      SkyDataLayerStorageMap sections = ((SkyLightEngine)light).storage.visibleSectionData;
      int top = sections.topSections.get(SectionPos.getZeroNode(section));
      return top != sections.currentLowestY && y < top ? sections.getLayer(section) : BRIGHT;
   }
}
