package dev.uranium.mixin.world.packing;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.Strategy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A section of one block or one biome has a storage without bits. For saving the game unpacks it into 4,096 zeros, looks at each of them and finds one entry and no numbers.
 * That is given back at once here. A section that has bits goes the game's way, also if only one block is left in it.
 */
@Mixin(PalettedContainer.class)
abstract class PalettedContainerMixin<T> {
   @Shadow
   private volatile PalettedContainer.Data<T> data;

   @Shadow
   public abstract void acquire();

   @Shadow
   public abstract void release();

   @Inject(method = "pack", at = @At("HEAD"), cancellable = true)
   private void uranium$packOne(Strategy<T> strategy, CallbackInfoReturnable<PalettedContainerRO.PackedData<T>> cir) {
      if (this.data.storage().getBits() != 0) {
         return;
      }

      this.acquire();

      try {
         PalettedContainer.Data<T> data = this.data;
         if (data.storage().getBits() == 0) {
            // An empty list fails here as it does in the game. The game's list can be changed too.
            T only = data.palette().valueFor(0);
            List<T> entries = new ArrayList<>(1);
            entries.add(only);
            cir.setReturnValue(new PalettedContainerRO.PackedData<>(entries, Optional.empty(), 0));
         }
      } finally {
         this.release();
      }
   }
}
