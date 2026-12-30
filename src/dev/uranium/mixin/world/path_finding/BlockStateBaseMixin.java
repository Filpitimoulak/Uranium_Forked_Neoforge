package dev.uranium.mixin.world.path_finding;

import dev.uranium.world.PathKinds;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateBaseMixin implements PathKinds.Known {
   @Unique
   private PathKinds uranium$pathKinds;

   @Override
   public PathKinds uranium$pathKinds() {
      return this.uranium$pathKinds;
   }

   @Override
   public void uranium$pathKinds(PathKinds kinds) {
      this.uranium$pathKinds = kinds;
   }
}
