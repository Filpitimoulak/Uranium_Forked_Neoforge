package dev.uranium.client.chunk;

import java.util.Arrays;

public abstract class NearestTaskQueue<T> {
   private static final int REBUILDS_IN_A_ROW = 2;
   private static final double REFRESH_DISTANCE_SQR = 1.0;
   private static final int MIN_ADDS_BEFORE_SWEEP = 512;
   private final NearestTaskQueue<T>.Heap firstBuilds = new NearestTaskQueue.Heap();
   private final NearestTaskQueue<T>.Heap rebuilds = new NearestTaskQueue.Heap();
   private int rebuildQuota = 2;
   private long nextOrder;
   private int addsUntilSweep = 512;
   private double x;
   private double y;
   private double z;
   private volatile int size;

   protected abstract boolean isCancelled(T var1);

   protected abstract boolean isRebuild(T var1);

   protected abstract double distanceSqr(T var1, double var2, double var4, double var6);

   protected abstract void cancel(T var1);

   public final synchronized void add(T task) {
      NearestTaskQueue<T>.Heap heap = this.isRebuild(task) ? this.rebuilds : this.firstBuilds;
      heap.push(this.distanceSqr(task, this.x, this.y, this.z), this.nextOrder++, task);
      if (--this.addsUntilSweep <= 0) {
         this.refresh();
      }

      this.updateSize();
   }

   public final synchronized T poll(double cameraX, double cameraY, double cameraZ) {
      double dx = cameraX - this.x;
      double dy = cameraY - this.y;
      double dz = cameraZ - this.z;
      if (dx * dx + dy * dy + dz * dz >= 1.0) {
         this.x = cameraX;
         this.y = cameraY;
         this.z = cameraZ;
         this.refresh();
      }

      this.firstBuilds.dropCancelledTop();
      this.rebuilds.dropCancelledTop();
      T result;
      if (this.rebuilds.size != 0 && (this.firstBuilds.size == 0 || this.rebuildQuota > 0 && this.rebuilds.keys[0] < this.firstBuilds.keys[0])) {
         this.rebuildQuota--;
         result = (T)this.rebuilds.pop();
      } else {
         this.rebuildQuota = 2;
         result = (T)this.firstBuilds.pop();
      }

      this.updateSize();
      return result;
   }

   public final int size() {
      return this.size;
   }

   public final synchronized void clear() {
      this.firstBuilds.cancelAll();
      this.rebuilds.cancelAll();
      this.addsUntilSweep = 512;
      this.updateSize();
   }

   private void refresh() {
      this.firstBuilds.refresh();
      this.rebuilds.refresh();
      this.addsUntilSweep = Math.max(512, this.firstBuilds.size + this.rebuilds.size);
   }

   private void updateSize() {
      this.size = this.firstBuilds.size + this.rebuilds.size;
   }

   private final class Heap {
      private double[] keys = new double[64];
      private long[] orders = new long[64];
      private Object[] tasks = new Object[64];
      private int size;

      private T task(int index) {
         return (T)this.tasks[index];
      }

      private boolean isBefore(double key, long order, int index) {
         return key < this.keys[index] || key == this.keys[index] && order < this.orders[index];
      }

      private void set(int index, double key, long order, Object task) {
         this.keys[index] = key;
         this.orders[index] = order;
         this.tasks[index] = task;
      }

      private void push(double key, long order, T task) {
         if (this.size == this.keys.length) {
            int capacity = this.size * 2;
            this.keys = Arrays.copyOf(this.keys, capacity);
            this.orders = Arrays.copyOf(this.orders, capacity);
            this.tasks = Arrays.copyOf(this.tasks, capacity);
         }

         int index = this.size++;

         while (index > 0) {
            int parent = index - 1 >>> 1;
            if (!this.isBefore(key, order, parent)) {
               break;
            }

            this.set(index, this.keys[parent], this.orders[parent], this.tasks[parent]);
            index = parent;
         }

         this.set(index, key, order, task);
      }

      private T pop() {
         if (this.size == 0) {
            return null;
         }

         T top = (T)this.task(0);
         int last = --this.size;
         double key = this.keys[last];
         long order = this.orders[last];
         Object task = this.tasks[last];
         this.tasks[last] = null;
         if (last > 0) {
            this.sink(0, key, order, task);
         }

         return top;
      }

      private void sink(int index, double key, long order, Object task) {
         int half = this.size >>> 1;

         while (index < half) {
            int child = 2 * index + 1;
            int right = child + 1;
            if (right < this.size && this.isBefore(this.keys[right], this.orders[right], child)) {
               child = right;
            }

            if (this.isBefore(key, order, child)) {
               break;
            }

            this.set(index, this.keys[child], this.orders[child], this.tasks[child]);
            index = child;
         }

         this.set(index, key, order, task);
      }

      private void dropCancelledTop() {
         while (this.size > 0 && NearestTaskQueue.this.isCancelled((T)this.task(0))) {
            this.pop();
         }
      }

      private void refresh() {
         NearestTaskQueue<T> queue = NearestTaskQueue.this;
         int kept = 0;

         for (int i = 0; i < this.size; i++) {
            T task = (T)this.task(i);
            if (!queue.isCancelled(task)) {
               this.set(kept++, queue.distanceSqr(task, queue.x, queue.y, queue.z), this.orders[i], task);
            }
         }

         Arrays.fill(this.tasks, kept, this.size, null);
         this.size = kept;

         for (int i = (kept >>> 1) - 1; i >= 0; i--) {
            this.sink(i, this.keys[i], this.orders[i], this.tasks[i]);
         }
      }

      private void cancelAll() {
         for (int i = 0; i < this.size; i++) {
            NearestTaskQueue.this.cancel((T)this.task(i));
            this.tasks[i] = null;
         }

         this.size = 0;
      }
   }
}
