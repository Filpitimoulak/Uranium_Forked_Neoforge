package dev.uranium.client.terrain;

import net.minecraft.client.RotatingSectionStorage.Node;
import net.minecraft.client.RotatingSectionStorage.Value;
import net.minecraft.core.SectionPos;

public final class SectionGrid {
   private SectionGrid() {
   }

   public static <T extends Value> void move(Node<T>[] nodes, SectionPos from, SectionPos to, int radius, int minY, int height) {
      int width = radius * 2 + 1;
      int oldX = from.x() - radius;
      int oldZ = from.z() - radius;
      int newX = to.x() - radius;
      int newZ = to.z() - radius;

      for (int gridX = 0; gridX < width; gridX++) {
         int x = newX + Math.floorMod(gridX - newX, width);
         boolean sameX = x == oldX + Math.floorMod(gridX - oldX, width);

         for (int gridZ = 0; gridZ < width; gridZ++) {
            int z = newZ + Math.floorMod(gridZ - newZ, width);
            if (!sameX || z != oldZ + Math.floorMod(gridZ - oldZ, width)) {
               for (int gridY = 0; gridY < height; gridY++) {
                  nodes[(gridZ * height + gridY) * width + gridX].value().setSectionNode(SectionPos.asLong(x, minY + gridY, z));
               }
            }
         }
      }
   }
}
