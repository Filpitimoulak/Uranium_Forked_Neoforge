package dev.uranium.client.terrain;

import dev.uranium.client.compat.Axiom;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Queue;
import java.util.function.Consumer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.SectionOcclusionGraph.GraphStorage;
import net.minecraft.client.renderer.SectionOcclusionGraph.Node;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

public final class SectionSearch {
   private static final Direction[] DIRECTIONS = Direction.values();
   private static final int[] X = new int[]{0, 0, 0, 0, -1, 1};
   private static final int[] Y = new int[]{-1, 1, 0, 0, 0, 0};
   private static final int[] Z = new int[]{0, 0, -1, 1, 0, 0};
   private static final int NEAR = SectionPos.blockToSectionCoord(60);
   private static final double STRIDE = Math.ceil(Math.sqrt(3.0) * 16.0);
   private final RenderSection[] sections;
   private final Node[] nodes;
   private final int middleX;
   private final int middleZ;
   private final int gridX;
   private final int gridZ;
   private final int radius;
   private final int width;
   private final int low;
   private final int height;
   private final int minY;
   private final int maxY;
   private final Vec3 camera;
   private final int centerX;
   private final int centerY;
   private final int centerZ;
   private final Vector3d spot = new Vector3d();
   private final Vector3d stride = new Vector3d();

   private SectionSearch(ViewArea area, RenderSection[] sections, GraphStorage storage, Vec3 camera, int cameraX, int cameraY, int cameraZ) {
      this.sections = sections;
      this.nodes = storage.sectionToNodeMap.nodes;
      SectionPos middle = area.getCameraSectionPos();
      this.radius = area.getViewDistance();
      this.width = this.radius * 2 + 1;
      this.low = area.minSectionY();
      this.height = area.sectionCount();
      this.middleX = middle.x();
      this.middleZ = middle.z();
      this.gridX = Math.floorMod(this.middleX, this.width);
      this.gridZ = Math.floorMod(this.middleZ, this.width);
      this.minY = area.minY();
      this.maxY = area.maxY();
      this.camera = camera;
      this.centerX = SectionPos.sectionToBlockCoord(cameraX, 8);
      this.centerY = SectionPos.sectionToBlockCoord(cameraY, 8);
      this.centerZ = SectionPos.sectionToBlockCoord(cameraZ, 8);
   }

   public static RenderSection[] sections(ViewArea area) {
      RenderSection[] sections = new RenderSection[area.size()];
      area.getSections().forEach(section -> sections[section.index] = section);
      return sections;
   }

   private int index(int x, int y, int z) {
      int gridX = x - this.middleX;
      int gridY = y - this.low;
      int gridZ = z - this.middleZ;
      if (gridX >= -this.radius && gridX <= this.radius && gridZ >= -this.radius && gridZ <= this.radius && gridY >= 0 && gridY < this.height) {
         gridX += this.gridX;
         gridZ += this.gridZ;
         gridX += gridX < 0 ? this.width : (gridX >= this.width ? -this.width : 0);
         gridZ += gridZ < 0 ? this.width : (gridZ >= this.width ? -this.width : 0);
         return (gridZ * this.height + gridY) * this.width + gridX;
      } else {
         return -1;
      }
   }

   public static void run(
      ViewArea area,
      RenderSection[] sections,
      GraphStorage storage,
      Vec3 camera,
      Queue<Node> queue,
      boolean smart,
      Consumer<RenderSection> onAdded,
      LongOpenHashSet emptySections,
      LongOpenHashSet loadedChunks
   ) {
      if (!queue.isEmpty()) {
         int cameraX = SectionPos.posToSectionCoord(camera.x);
         int cameraY = SectionPos.posToSectionCoord(camera.y);
         int cameraZ = SectionPos.posToSectionCoord(camera.z);
         int view = area.getViewDistance();
         SectionSearch search = new SectionSearch(area, sections, storage, camera, cameraX, cameraY, cameraZ);
         Node[] nodes = search.nodes;
         long lastChunk = ChunkPos.INVALID_CHUNK_POS;
         boolean lastLoaded = false;

         Node node;
         while ((node = queue.poll()) != null) {
            RenderSection section = node.section;
            long key = section.getSectionNode();
            long chunk = ChunkPos.fromSectionNode(key);
            if (chunk != lastChunk) {
               lastChunk = chunk;
               lastLoaded = loadedChunks.contains(chunk);
            }

            if (!lastLoaded) {
               ((LongList)storage.sectionsWaitingForChunkLoads.computeIfAbsent(chunk, c -> new LongArrayList())).add(key);
            } else {
               if (!emptySections.contains(key)) {
                  if (storage.sectionTree.add(section)) {
                     onAdded.accept(section);
                  }
               } else if (section.sectionMesh.compareAndSet(CompiledSectionMesh.UNCOMPILED, CompiledSectionMesh.EMPTY)) {
                  section.updateUploadTime();
               }

               int x = SectionPos.x(key);
               int y = SectionPos.y(key);
               int z = SectionPos.z(key);
               boolean far = smart && (Math.abs(x - cameraX) > NEAR || Math.abs(y - cameraY) > NEAR || Math.abs(z - cameraZ) > NEAR);
               SectionMesh mesh = smart && node.sourceDirections != 0 ? Axiom.meshOf(section) : null;
               int asked = 0;
               int free = 0;

               for (int to = 0; to < 6; to++) {
                  if (!smart || (node.directions & 1 << (to ^ 1)) == 0) {
                     int nextX = x + X[to];
                     int nextY = y + Y[to];
                     int nextZ = z + Z[to];
                     if (Math.abs(cameraY - nextY) <= view
                        && ChunkTrackingView.isInViewDistance(cameraX, cameraZ, view, nextX, nextZ)
                        && (mesh == null || passes(mesh, node.sourceDirections, to))) {
                        int index = search.index(nextX, nextY, nextZ);
                        if (index >= 0) {
                           if (far) {
                              int axis = 1 << (to >> 1);
                              if ((asked & axis) == 0) {
                                 asked |= axis;
                                 if (search.isInSight(x << 4, y << 4, z << 4, to >> 1)) {
                                    free |= axis;
                                 }
                              }

                              if ((free & axis) == 0) {
                                 continue;
                              }
                           }

                           Node known = nodes[index];
                           if (known != null) {
                              known.sourceDirections |= (byte)(1 << to);
                           } else {
                              RenderSection next = sections[index];
                              if (next.getSectionNode() == SectionPos.asLong(nextX, nextY, nextZ)) {
                                 Node added = new Node(next, DIRECTIONS[to], node.step + 1);
                                 added.directions = (byte)(node.directions | 1 << to);
                                 queue.add(added);
                                 nodes[index] = added;
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean passes(SectionMesh mesh, int from, int to) {
      for (int i = 0; i < 6; i++) {
         if ((from & 1 << i) != 0 && mesh.facesCanSeeEachother(DIRECTIONS[i ^ 1], DIRECTIONS[to])) {
            return true;
         }
      }

      return false;
   }

   private boolean isInSight(int x, int y, int z, int axis) {
      boolean highX = axis == 2 ? this.centerX > x : this.centerX < x;
      boolean highY = axis == 0 ? this.centerY > y : this.centerY < y;
      boolean highZ = axis == 1 ? this.centerZ > z : this.centerZ < z;
      Vec3 camera = this.camera;
      Vector3d spot = this.spot.set(x + (highX ? 16 : 0), y + (highY ? 16 : 0), z + (highZ ? 16 : 0));
      Vector3d stride = this.stride.set(camera.x, camera.y, camera.z).sub(spot).normalize().mul(STRIDE);

      while (spot.distanceSquared(camera.x, camera.y, camera.z) > 3600.0) {
         spot.add(stride);
         if (!(spot.y > this.maxY) && !(spot.y < this.minY)) {
            int index = this.index(Mth.floor(spot.x) >> 4, Mth.floor(spot.y) >> 4, Mth.floor(spot.z) >> 4);
            if (index >= 0 && this.nodes[index] != null) {
               continue;
            }

            return false;
         }

         return true;
      }

      return true;
   }
}
