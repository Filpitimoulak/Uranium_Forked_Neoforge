package dev.uranium.client.terrain;

import dev.uranium.client.timer.PassTimers;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.IndexType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class DrawCollector {
   static final int COMMAND_SIZE = 20;
   private static final ChunkSectionLayer[] LAYERS = ChunkSectionLayer.values();
   private static final int FULLY_VISIBLE = Float.floatToRawIntBits(1.0F);
   private static final long VISIBILITY = 12L;
   private static final int MANY_BUFFERS = 64;
   private static final AtomicInteger EPOCHS = new AtomicInteger();
   private static final Comparator<DrawCollector.Group> NEAREST_FIRST = Comparator.comparingInt(DrawCollector.Group::firstSection);
   private final int sectionSize;
   private final NativeScratch commands = new NativeScratch();
   private final DrawCollector.GroupList[] groups = new DrawCollector.GroupList[LAYERS.length];
   private int commandCount;
   private int largestSharedIndexCount;
   private final DrawCollector.Numbering numbering;
   private int epoch;
   private int[][] records = new int[1024][];
   private DrawCollector.Lists lists = new DrawCollector.Lists();
   private DrawCollector.Lists last = new DrawCollector.Lists();
   private boolean usable;
   private int changes;
   private int[] viewpoint = new int[6];
   private int[] newViewpoint = new int[6];
   private long fadeDuration;
   private boolean farthestFirst;
   private boolean patchable;
   private final ListChanges listChanges = new ListChanges();
   private boolean patched;

   DrawCollector(int sectionSize) {
      this(sectionSize, new DrawCollector.Numbering());
   }

   DrawCollector(int sectionSize, DrawCollector.Numbering numbering) {
      this.sectionSize = sectionSize;
      this.numbering = numbering;
      Arrays.setAll(this.groups, i -> new DrawCollector.GroupList());
   }

   long sections() {
      return this.lists.sections.address();
   }

   int sectionCount() {
      return this.lists.sectionCount;
   }

   long commands() {
      return this.commands.address();
   }

   int commandCount() {
      return this.commandCount;
   }

   /** If the section at this place of the list has any command. */
   boolean draws(int place) {
      return this.lists.starts[place] != this.lists.starts[place + 1];
   }

   int largestSharedIndexCount() {
      return this.largestSharedIndexCount;
   }

   boolean wasPatched() {
      return this.patched;
   }

   void forget() {
      this.usable = false;
      this.lists.forget();
      this.last.forget();
      Arrays.fill(this.records, null);
      ChangeLog.MESHES.forget();
      this.numbering.begin();
   }

   boolean update(Object[] visible, int count, Vec3 camera, long now, long fadeDuration, boolean farthestFirst, DrawCollector.Source source) {
      int changes = ChangeLog.MESHES.next();
      FaceGroups.steps(camera, this.newViewpoint);
      boolean similar = this.usable
         && this.epoch == this.numbering.epoch
         && farthestFirst == this.farthestFirst
         && fadeDuration == this.fadeDuration
         && Arrays.equals(this.viewpoint, this.newViewpoint);
      if (similar && changes == this.changes && this.lists.fadingCount == 0 && this.lists.isMadeFrom(visible, count)) {
         return false;
      }

      this.patched = similar && this.patchable && this.patch(visible, count, camera, now, changes, source);
      if (!this.patched) {
         if (PassTimers.ON) {
            PassTimers.drawListsMadeAnew();
         }

         if (this.numbering.buffers.size() > 64) {
            this.numbering.begin();
         }

         this.epoch = this.numbering.epoch;
         this.farthestFirst = farthestFirst;
         this.fadeDuration = fadeDuration;
         int[] viewpoint = this.viewpoint;
         this.viewpoint = this.newViewpoint;
         this.newViewpoint = viewpoint;
         this.makeAnew(visible, count, camera, now, source);
      }

      this.usable = true;
      this.changes = changes;
      this.updateFading(now);
      this.sortGroups();
      this.writeCommands();
      return true;
   }

   private void makeAnew(Object[] visible, int count, Vec3 camera, long now, DrawCollector.Source source) {
      DrawCollector.Lists lists = this.lists;
      lists.begin(visible, count);
      this.lookUp(lists.madeFrom, count, source);

      for (DrawCollector.GroupList list : this.groups) {
         list.size = 0;
      }

      this.largestSharedIndexCount = 0;
      lists.sections.ensure((long)count * LAYERS.length * this.sectionSize);

      for (int i = 0; i < count; i++) {
         int[] record = this.records[i];
         this.startSection(lists, i);
         if (record != DrawRecord.NOTHING) {
            this.add(lists, i, record, camera, now, true);
         }
      }

      this.startSection(lists, count);
      Arrays.fill(this.records, 0, count, null);
      this.patchable = true;

      for (ChunkSectionLayer layer : LAYERS) {
         this.patchable = this.patchable & (!this.farthestFirst || !layer.translucent() || this.groups[layer.ordinal()].size <= 1);
      }
   }

   private void lookUp(Object[] sections, int count, DrawCollector.Source source) {
      if (count > this.records.length) {
         this.records = new int[sections.length][];
      }

      int[][] records = this.records;

      for (int i = 0; i < count; i++) {
         records[i] = this.recordOf((RenderSection)sections[i], source);
      }
   }

   private int[] recordOf(RenderSection section, DrawCollector.Source source) {
      if (!(section.getSectionMesh() instanceof CompiledSectionMesh mesh)) {
         return DrawRecord.NOTHING;
      } else {
         int[] record = ((SectionDrawCache)mesh).uranium$record();
         if (record == null || record != DrawRecord.NOTHING && record[0] != this.epoch) {
            record = this.resolve(section, mesh, source);
         }

         return record;
      }
   }

   private int[] resolve(RenderSection section, SectionMesh mesh, DrawCollector.Source source) {
      List<SectionLayerDraw> draws = source.drawsOf(mesh);
      int[] record = DrawRecord.NOTHING;
      if (!draws.isEmpty()) {
         int[] numbers = new int[draws.size()];

         for (int i = 0; i < numbers.length; i++) {
            numbers[i] = this.numbering.number(draws.get(i));
         }

         BlockPos origin = section.getRenderOrigin();
         record = DrawRecord.pack(this.epoch, origin.getX(), origin.getY(), origin.getZ(), draws, numbers);
      }

      ((SectionDrawCache)mesh).uranium$setRecord(record);
      return record;
   }

   private void startSection(DrawCollector.Lists lists, int place) {
      lists.starts[place] = lists.sectionCount;

      for (DrawCollector.GroupList list : this.groups) {
         for (int i = 0; i < list.size; i++) {
            list.groups.get(i).start(place);
         }
      }
   }

   private boolean add(DrawCollector.Lists lists, int place, int[] record, Vec3 camera, long now, boolean newGroups) {
      int visibility = Float.floatToRawIntBits(((RenderSection)lists.madeFrom[place]).getVisibility(now, this.fadeDuration));
      if (visibility != FULLY_VISIBLE) {
         lists.fading[lists.fadingCount++] = place;
      }

      int sectionSize = this.sectionSize;
      int count = lists.sectionCount;
      long out = lists.sections.address() + (long)count * sectionSize;
      int x = record[1];
      int y = record[2];
      int z = record[3];
      byte[] stretches = FaceGroups.stretches(FaceGroups.seenFrom(camera.x - x, camera.y - y, camera.z - z));
      long xy = x & 4294967295L | (long)y << 32;
      long zAndVisibility = z & 4294967295L | (long)visibility << 32;

      for (int at = 4; at < record.length; count++) {
         int kind = record[at + 0];
         MemoryUtil.memPutLong(out, xy);
         MemoryUtil.memPutLong(out + 8L, zAndVisibility);
         MemoryUtil.memPutLong(out + 16L, record[at + 2] & 4294967295L | (long)record[at + 3] << 32);
         out += sectionSize;
         int indexCount = record[at + 4];
         if ((kind & 8) == 0 && indexCount > this.largestSharedIndexCount) {
            this.largestSharedIndexCount = indexCount;
         }

         int layer = kind & 3;
         DrawCollector.Group group = this.groups[layer].groupFor(record[at + 1], this.farthestFirst && LAYERS[layer].translucent(), newGroups ? place : -1);
         if (group == null) {
            return false;
         }

         if ((kind & 4) == 0) {
            group.add(indexCount, record[at + 5], count);
            at += 6;
         } else {
            int starts = at + 6;

            for (int stretch = 0; stretch < stretches.length; stretch += 2) {
               int first = record[starts + stretches[stretch]];
               int faces = record[starts + stretches[stretch + 1]] - first;
               if (faces > 0) {
                  group.add(faces * 6, first * 6, count);
               }
            }

            at = starts + 7 + 1;
         }
      }

      lists.sectionCount = count;
      return true;
   }

   private boolean patch(Object[] visible, int count, final Vec3 camera, final long now, int changes, final DrawCollector.Source source) {
      final DrawCollector.Lists last = this.lists;
      if (changes - this.changes > 48) {
         return false;
      }

      this.listChanges.clear();

      for (int number = this.changes; number != changes; number++) {
         Object section = ChangeLog.MESHES.get(number);
         if (section == ChangeLog.UNKNOWN) {
            return false;
         }

         this.listChanges.addChanged(ListChanges.find(last.madeFrom, section, 0, last.count));
      }

      final DrawCollector.Lists lists = this.last;
      lists.begin(visible, count);
      lists.sections.ensure((long)(last.sectionCount + 48 * LAYERS.length) * this.sectionSize);

      for (DrawCollector.GroupList list : this.groups) {
         list.beginPatch(lists.starts.length);
      }

      boolean done = this.listChanges.tell(last.madeFrom, last.count, lists.madeFrom, count, new ListChanges.Target() {
         @Override
         public void keep(int from, int to, int countx) {
            DrawCollector.this.copy(last, from, lists, to, countx);
         }

         @Override
         public boolean add(int to) {
            int[] record = DrawCollector.this.recordOf((RenderSection)lists.madeFrom[to], source);
            DrawCollector.this.startSection(lists, to);
            return record == DrawRecord.NOTHING || DrawCollector.this.add(lists, to, record, camera, now, false);
         }
      });
      if (done) {
         this.startSection(lists, count);
         this.lists = lists;
         this.last = last;
      }

      return done;
   }

   private void copy(DrawCollector.Lists last, int from, DrawCollector.Lists lists, int to, int count) {
      int first = last.starts[from];
      int end = last.starts[from + count];
      int shift = lists.sectionCount - first;
      MemoryUtil.memCopy(
         last.sections.address() + (long)first * this.sectionSize,
         lists.sections.address() + (long)lists.sectionCount * this.sectionSize,
         (long)(end - first) * this.sectionSize
      );

      for (int i = 0; i < count; i++) {
         lists.starts[to + i] = last.starts[from + i] + shift;
      }

      lists.sectionCount += end - first;

      for (DrawCollector.GroupList list : this.groups) {
         for (int i = 0; i < list.size; i++) {
            list.groups.get(i).copy(from, to, count, shift);
         }
      }

      for (int i = 0; i < last.fadingCount; i++) {
         int place = last.fading[i] - from;
         if (place >= 0 && place < count) {
            lists.fading[lists.fadingCount++] = place + to;
         }
      }
   }

   private void updateFading(long now) {
      DrawCollector.Lists lists = this.lists;
      int fading = 0;

      for (int i = 0; i < lists.fadingCount; i++) {
         int place = lists.fading[i];
         int visibility = Float.floatToRawIntBits(((RenderSection)lists.madeFrom[place]).getVisibility(now, this.fadeDuration));

         for (int section = lists.starts[place]; section < lists.starts[place + 1]; section++) {
            MemoryUtil.memPutInt(lists.sections.address() + (long)section * this.sectionSize + 12L, visibility);
         }

         if (visibility != FULLY_VISIBLE) {
            lists.fading[fading++] = place;
         }
      }

      lists.fadingCount = fading;
   }

   // The buffer with the nearest section first, as if the list had been made anew.
   private void sortGroups() {
      for (ChunkSectionLayer layer : LAYERS) {
         DrawCollector.GroupList list = this.groups[layer.ordinal()];
         if (list.size > 1 && !(this.farthestFirst && layer.translucent())) {
            list.groups.subList(0, list.size).sort(NEAREST_FIRST);
         }
      }
   }

   private void writeCommands() {
      this.commandCount = 0;

      for (DrawCollector.GroupList list : this.groups) {
         for (int i = 0; i < list.size; i++) {
            this.commandCount = this.commandCount + list.groups.get(i).size;
         }
      }

      long out = this.commands.ensure(this.commandCount * 20L);

      for (ChunkSectionLayer layer : LAYERS) {
         DrawCollector.GroupList list = this.groups[layer.ordinal()];
         boolean reversed = this.farthestFirst && layer.translucent();

         for (int i = 0; i < list.size; i++) {
            out = list.groups.get(reversed ? list.size - 1 - i : i).write(out, reversed);
         }
      }
   }

   void forEachCall(DrawCollector.Calls calls) {
      for (ChunkSectionLayer layer : LAYERS) {
         DrawCollector.GroupList list = this.groups[layer.ordinal()];
         boolean reversed = this.farthestFirst && layer.translucent();

         for (int i = 0; i < list.size; i++) {
            DrawCollector.Group group = list.groups.get(reversed ? list.size - 1 - i : i);
            if (group.size > 0) {
               DrawCollector.Buffers buffers = this.numbering.buffers.get(group.buffers);
               calls.call(layer, buffers.vertices, buffers.indices, buffers.indexType, group.size);
            }
         }
      }
   }

   /**
    * The same commands in another order: first those of the solid and cutout layers without the sections marked as hidden, then water as always, then the
    * hidden ones. Everything hidden is drawn zero times until the card says otherwise.
    * Targets, three for each section (solid, cutout, water): number of the first command * 8 + how many, 0 without any.
    */
   void split(boolean[] hidden, int[] targets, NativeScratch out, DrawCollector.Calls seen, DrawCollector.Calls rest) {
      long address = out.ensure(Math.max(this.commandCount, 1) * 20L);
      Arrays.fill(targets, 0, this.lists.count * 3, 0);
      int at = 0;

      for (int part = 0; part < 3; part++) {
         for (ChunkSectionLayer layer : LAYERS) {
            if (layer.translucent() == (part == 1)) {
               DrawCollector.GroupList list = this.groups[layer.ordinal()];
               boolean reversed = this.farthestFirst && layer.translucent();

               for (int i = 0; i < list.size; i++) {
                  DrawCollector.Group group = list.groups.get(reversed ? list.size - 1 - i : i);
                  int first = at;
                  int count = this.lists.count;

                  for (int n = 0; n < count; n++) {
                     int place = reversed ? count - 1 - n : n;
                     int from = group.starts[place];
                     int to = group.starts[place + 1];
                     if (from != to && (part == 1 || hidden[place] == (part == 2))) {
                        if (hidden[place]) {
                           targets[place * 3 + layer.ordinal()] = at << 3 | to - from;
                        }

                        for (int draw = from; draw < to; draw++) {
                           int source = (reversed ? to - 1 - (draw - from) : draw) * 3;
                           long command = address + at++ * 20L;
                           MemoryUtil.memPutInt(command, group.draws[source]);
                           MemoryUtil.memPutInt(command + 4L, hidden[place] ? 0 : 1);
                           MemoryUtil.memPutInt(command + 8L, group.draws[source + 1]);
                           MemoryUtil.memPutInt(command + 12L, 0);
                           MemoryUtil.memPutInt(command + 16L, group.draws[source + 2]);
                        }
                     }
                  }

                  if (at != first) {
                     DrawCollector.Buffers buffers = this.numbering.buffers.get(group.buffers);
                     (part == 2 ? rest : seen).call(layer, buffers.vertices, buffers.indices, buffers.indexType, at - first);
                  }
               }
            }
         }
      }
   }

   private record Buffers(GpuBuffer vertices, @Nullable GpuBuffer indices, @Nullable IndexType indexType) {
      private boolean are(SectionLayerDraw draw) {
         return this.vertices == draw.vertexBuffer() && this.indices == draw.indexBuffer() && this.indexType == draw.indexType();
      }
   }

   interface Calls {
      void call(ChunkSectionLayer var1, GpuBuffer var2, @Nullable GpuBuffer var3, @Nullable IndexType var4, int var5);
   }

   private static final class Group {
      private static final int NUMBERS = 3;
      private int buffers;
      private int[] draws = new int[768];
      private int size;
      private int[] starts = new int[1025];
      private int[] lastDraws = new int[768];
      private int[] lastStarts = new int[1025];

      private int firstSection() {
         return this.size == 0 ? Integer.MAX_VALUE : this.draws[2];
      }

      private void start(int place) {
         if (place >= this.starts.length) {
            this.starts = Arrays.copyOf(this.starts, Math.max(place + 1, this.starts.length * 2));
         }

         this.starts[place] = this.size;
      }

      private void add(int indexCount, int firstIndex, int section) {
         int at = this.size++ * 3;
         if (at == this.draws.length) {
            this.draws = Arrays.copyOf(this.draws, at * 2);
         }

         this.draws[at] = indexCount;
         this.draws[at + 1] = firstIndex;
         this.draws[at + 2] = section;
      }

      private void beginPatch(int places) {
         int[] draws = this.lastDraws;
         int[] starts = this.lastStarts;
         this.lastDraws = this.draws;
         this.lastStarts = this.starts;
         this.draws = draws.length < this.lastDraws.length ? new int[this.lastDraws.length] : draws;
         this.starts = starts.length < places ? new int[places] : starts;
         this.size = 0;
      }

      private void copy(int from, int to, int count, int shift) {
         int first = this.lastStarts[from];
         int end = this.lastStarts[from + count];
         int moved = this.size - first;

         for (int i = 0; i < count; i++) {
            this.starts[to + i] = this.lastStarts[from + i] + moved;
         }

         int length = (end - first) * 3;
         int at = this.size * 3;
         if (at + length > this.draws.length) {
            this.draws = Arrays.copyOf(this.draws, Math.max(at + length, this.draws.length + this.draws.length / 6 * 3));
         }

         System.arraycopy(this.lastDraws, first * 3, this.draws, at, length);
         if (shift != 0) {
            for (int i = at + 2; i < at + length; i += 3) {
               this.draws[i] = this.draws[i] + shift;
            }
         }

         this.size += end - first;
      }

      private long write(long out, boolean reversed) {
         int step = reversed ? -3 : 3;
         int at = reversed ? (this.size - 1) * 3 : 0;
         int i = 0;

         while (i < this.size) {
            MemoryUtil.memPutInt(out, this.draws[at]);
            MemoryUtil.memPutInt(out + 4L, 1);
            MemoryUtil.memPutInt(out + 8L, this.draws[at + 1]);
            MemoryUtil.memPutInt(out + 12L, 0);
            MemoryUtil.memPutInt(out + 16L, this.draws[at + 2]);
            i++;
            at += step;
            out += 20L;
         }

         return out;
      }
   }

   private static final class GroupList {
      private final List<DrawCollector.Group> groups = new ArrayList<>();
      private int size;

      private DrawCollector.@Nullable Group groupFor(int buffers, boolean consecutiveOnly, int place) {
         int oldest = consecutiveOnly ? Math.max(0, this.size - 1) : 0;

         for (int i = this.size - 1; i >= oldest; i--) {
            DrawCollector.Group group = this.groups.get(i);
            if (group.buffers == buffers) {
               return group;
            }
         }

         if (place < 0) {
            return null;
         }

         if (this.size == this.groups.size()) {
            this.groups.add(new DrawCollector.Group());
         }

         DrawCollector.Group group = this.groups.get(this.size++);
         group.buffers = buffers;
         group.size = 0;
         group.start(place);
         Arrays.fill(group.starts, 0, place, 0);
         return group;
      }

      private void beginPatch(int places) {
         for (int i = 0; i < this.size; i++) {
            this.groups.get(i).beginPatch(places);
         }
      }
   }

   private static final class Lists {
      private final NativeScratch sections = new NativeScratch();
      private int sectionCount;
      private Object[] madeFrom = new Object[1024];
      private int count;
      private int[] starts = new int[1025];
      private int[] fading = new int[1024];
      private int fadingCount;

      private void begin(Object[] visible, int count) {
         if (count > this.madeFrom.length) {
            int size = Math.max(count, this.madeFrom.length * 2);
            this.madeFrom = new Object[size];
            this.starts = new int[size + 1];
            this.fading = new int[size];
         } else if (count < this.count) {
            Arrays.fill(this.madeFrom, count, this.count, null);
         }

         System.arraycopy(visible, 0, this.madeFrom, 0, count);
         this.count = count;
         this.sectionCount = 0;
         this.fadingCount = 0;
      }

      private boolean isMadeFrom(Object[] visible, int count) {
         if (count != this.count) {
            return false;
         }

         Object[] madeFrom = this.madeFrom;

         for (int i = 0; i < count; i++) {
            if (visible[i] != madeFrom[i]) {
               return false;
            }
         }

         return true;
      }

      private void forget() {
         Arrays.fill(this.madeFrom, null);
         this.count = 0;
         this.sectionCount = 0;
         this.fadingCount = 0;
      }
   }

   static final class Numbering {
      private int epoch = DrawCollector.EPOCHS.incrementAndGet();
      private final List<DrawCollector.Buffers> buffers = new ArrayList<>();

      private void begin() {
         this.buffers.clear();
         this.epoch = DrawCollector.EPOCHS.incrementAndGet();
      }

      private int number(SectionLayerDraw draw) {
         for (int i = this.buffers.size() - 1; i >= 0; i--) {
            if (this.buffers.get(i).are(draw)) {
               return i;
            }
         }

         this.buffers.add(new DrawCollector.Buffers(draw.vertexBuffer(), draw.indexBuffer(), draw.indexType()));
         return this.buffers.size() - 1;
      }
   }

   interface Source {
      List<SectionLayerDraw> drawsOf(SectionMesh var1);
   }
}
