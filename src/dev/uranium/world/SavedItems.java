package dev.uranium.world;

import com.mojang.serialization.DynamicOps;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Items of chests, barrels and hoppers when a chunk is saved. The game sends each stack through its codecs, on the server's thread.
 * A stack without anything special on it is only a slot, a name and a count. Its name is taken from what the codec wrote the first time, so that every item goes through the codec once.
 */
public final class SavedItems {
   private static final ConcurrentHashMap<Item, StringTag> NAMES = new ConcurrentHashMap<>();
   private static boolean on = true;

   private SavedItems() {
   }

   /** Only a measurement in one game changes it, between two ticks. */
   public static void use(boolean on) {
      SavedItems.on = on;
   }

   private static boolean plain(DynamicOps<?> ops, ItemStackWithSlot item) {
      ItemStack stack = item.stack();
      return on
         && (ops == NbtOps.INSTANCE || ops.getClass() == RegistryOps.class)
         && item.slot() >= 0
         && item.slot() <= 255
         && !stack.isEmpty()
         && stack.getCount() <= 99
         && stack.getComponentsPatch().isEmpty();
   }

   /** Null: the codec has to do it. */
   public static @Nullable Tag of(DynamicOps<?> ops, ItemStackWithSlot item) {
      if (!plain(ops, item)) {
         return null;
      }

      StringTag name = NAMES.get(item.stack().getItem());
      if (name == null) {
         return null;
      }

      CompoundTag tag = new CompoundTag();
      tag.putByte("Slot", (byte)item.slot());
      tag.put("id", name);
      tag.putInt("count", item.stack().getCount());
      return tag;
   }

   /** What the codec wrote, without a fault. */
   public static void learn(DynamicOps<?> ops, ItemStackWithSlot item, Tag written) {
      if (written instanceof CompoundTag tag && tag.size() == 3 && tag.get("id") instanceof StringTag name && plain(ops, item)) {
         CompoundTag same = new CompoundTag();
         same.putByte("Slot", (byte)item.slot());
         same.put("id", name);
         same.putInt("count", item.stack().getCount());
         if (same.equals(tag)) {
            NAMES.putIfAbsent(item.stack().getItem(), name);
         }
      }
   }
}
