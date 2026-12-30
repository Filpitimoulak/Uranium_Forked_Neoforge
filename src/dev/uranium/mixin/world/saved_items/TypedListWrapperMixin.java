package dev.uranium.mixin.world.saved_items;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import dev.uranium.compat.StandsInFor;
import dev.uranium.world.SavedItems;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.ItemStackWithSlot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A stack without anything special doesn't go through the codecs, so a mod that changes what they write has to switch this off. They are built when their classes start, partly in lambdas there. */
@StandsInFor(
   {
         "net.minecraft.world.item.ItemStack.<clinit>",
         "net.minecraft.world.item.ItemStack.static",
         "net.minecraft.world.ItemStackWithSlot.<clinit>",
         "net.minecraft.world.ItemStackWithSlot.static"
   }
)
@Mixin(targets = "net.minecraft.world.level.storage.TagValueOutput$TypedListWrapper")
abstract class TypedListWrapperMixin<T> {
   @Shadow
   @Final
   private DynamicOps<Tag> ops;
   @Shadow
   @Final
   private Codec<T> codec;
   @Shadow
   @Final
   private ListTag output;
   @Unique
   private int uranium$before;

   @Inject(method = "add", at = @At("HEAD"), cancellable = true)
   private void uranium$plainItem(T value, CallbackInfo ci) {
      if (value instanceof ItemStackWithSlot item && (Object)this.codec == ItemStackWithSlot.CODEC) {
         Tag tag = SavedItems.of(this.ops, item);
         if (tag != null) {
            this.output.add(tag);
            ci.cancel();
         } else {
            this.uranium$before = this.output.size();
         }
      }
   }

   @Inject(method = "add", at = @At("RETURN"))
   private void uranium$learn(T value, CallbackInfo ci) {
      if (value instanceof ItemStackWithSlot item && (Object)this.codec == ItemStackWithSlot.CODEC && this.output.size() == this.uranium$before + 1) {
         SavedItems.learn(this.ops, item, this.output.get(this.uranium$before));
      }
   }
}
