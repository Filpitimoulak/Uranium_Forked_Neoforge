package dev.uranium.mixin.generation.fixed_trees;

import dev.uranium.generation.trees.FixedTrees;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess;
import net.minecraft.world.level.storage.WorldData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
   @Shadow
   @Final
   protected LevelStorageAccess storageSource;
   @Shadow
   @Final
   protected WorldData worldData;

   @Inject(method = "createLevels", at = @At("HEAD"))
   private void uranium$open(CallbackInfo ci) {
      FixedTrees.open(this.storageSource.getLevelPath(LevelResource.ROOT).normalize(), !this.worldData.overworldData().isInitialized());
   }

   @Inject(method = "stopServer", at = @At("RETURN"))
   private void uranium$close(CallbackInfo ci) {
      FixedTrees.close();
   }
}
