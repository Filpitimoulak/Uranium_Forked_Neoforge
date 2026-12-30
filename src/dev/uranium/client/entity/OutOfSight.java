package dev.uranium.client.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.SectionOcclusionGraph.GraphState;
import net.minecraft.client.renderer.SectionOcclusionGraph.Node;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.AABB;

public final class OutOfSight {
   private static final double MARGIN = 1.0;

   private OutOfSight() {
   }

   public static boolean isHidden(AABB box, double cameraX, double cameraY, double cameraZ) {
      LevelRenderer renderer = Minecraft.getInstance().levelRenderer;
      ViewArea area = renderer.viewArea();
      GraphState graph = renderer.sectionOcclusionGraph().currentGraph.get();
      if (area != null && graph != null) {
         Node[] reached = graph.storage().sectionToNodeMap.nodes;
         int maxX = SectionPos.posToSectionCoord(box.maxX + 1.0);
         int maxY = SectionPos.posToSectionCoord(box.maxY + 1.0);
         int maxZ = SectionPos.posToSectionCoord(box.maxZ + 1.0);

         for (int x = SectionPos.posToSectionCoord(box.minX - 1.0); x <= maxX; x++) {
            for (int z = SectionPos.posToSectionCoord(box.minZ - 1.0); z <= maxZ; z++) {
               for (int y = SectionPos.posToSectionCoord(box.minY - 1.0); y <= maxY; y++) {
                  RenderSection section = area.getSections().getValue(x, y, z);
                  if (section == null || section.index >= reached.length || reached[section.index] != null) {
                     return false;
                  }
               }
            }
         }

         return !((OutOfSight.Search)renderer.sectionOcclusionGraph()).uranium$isBehind(cameraX, cameraY, cameraZ)
            && graph == renderer.sectionOcclusionGraph().currentGraph.get();
      } else {
         return false;
      }
   }

   public interface Search {
      boolean uranium$isBehind(double cameraX, double cameraY, double cameraZ);
   }
}
