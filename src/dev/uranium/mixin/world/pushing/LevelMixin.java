package dev.uranium.mixin.world.pushing;

import dev.uranium.compat.StandsInFor;
import dev.uranium.world.Pushing;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.LevelEntityGetterAdapter;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@StandsInFor(
   {
         "net.minecraft.world.entity.EntitySelector.pushableBy",
         "net.minecraft.world.level.Level.getEntities",
         "net.minecraft.world.level.entity.EntitySection.getEntities"
   }
)
@Mixin(Level.class)
abstract class LevelMixin {
   @Inject(method = "getPushableEntities", at = @At("HEAD"), cancellable = true)
   private void uranium$search(Entity pusher, AABB box, CallbackInfoReturnable<List<Entity>> cir) {
      Level level = (Level)(Object)this;
      if (level instanceof ServerLevel && level.dragonParts().isEmpty() && level.getEntities() instanceof LevelEntityGetterAdapter<Entity> getter) {
         List<Entity> found = new ArrayList<>();
         Pushing.find(getter.sectionStorage, pusher, box, found);
         cir.setReturnValue(found);
      }
   }
}
