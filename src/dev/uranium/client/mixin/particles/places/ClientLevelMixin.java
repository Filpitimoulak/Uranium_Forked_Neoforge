package dev.uranium.client.mixin.particles.places;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.uranium.client.particle.ParticlePlaces;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@StandsInFor(
   {
         "net.minecraft.client.multiplayer.ClientLevel.doAnimateTick",
         "net.minecraft.world.level.block.Block.animateTick",
         "net.minecraft.world.level.LevelReader.getBiome"
   }
)
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
   @Unique
   private @Nullable ParticlePlaces uranium$places;

   @Shadow
   private @Nullable Block getMarkerParticleTarget() {
      throw new AssertionError();
   }

   @WrapMethod(method = "animateTick")
   private void uranium$passOver(int x, int y, int z, Operation<Void> original) {
      ClientLevel level = (ClientLevel)(Object)this;
      if (ParticlePlaces.canLookAt(level)) {
         if (this.uranium$places == null) {
            this.uranium$places = new ParticlePlaces(level);
         }

         this.uranium$places.look(x, y, z, RandomSource.createThreadLocalInstance(), this.getMarkerParticleTarget());
      } else {
         original.call(x, y, z);
      }
   }
}
