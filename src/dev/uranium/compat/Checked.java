package dev.uranium.compat;

import java.util.List;
import org.jspecify.annotations.Nullable;

record Checked(String module, String mod, String mixin, @Nullable String needs, String why) {
   private static final String AXIOM = "com.moulberry.axiom.render.ChunkRenderOverrider.isOverridingSection(III)Z";
   private static final String FUSION = "Its own models, and faces with its special colour number, are left to Fabric API's renderer and so to Fusion.";
   private static final String MOBS = "Both write the same vertices faster. Uranium comes first, and Sodium gets whatever Uranium leaves over.";
   private static final String COUNTS = "Sections are counted again when the ground is done, and it listens to that too.";
   static final List<Checked> ALL = List.of(
      new Checked(
         "entities.kept_states",
         "fabric-rendering-v1",
         "LivingEntityRendererMixin",
         null,
         "It only decides whether an item on the head is drawn as armor. States are only kept for animals with nothing on the head."
      ),
      new Checked(
         "terrain.draw_lists",
         "axiom",
         "MixinLevelRendererWithoutSodium",
         "com.moulberry.axiom.render.ChunkRenderOverrider.isOverridingSection(III)Z",
         "Uranium asks Axiom which sections it draws itself."
      ),
      new Checked(
         "terrain.section_search",
         "axiom",
         "MixinSectionOcclusionGraphWithoutSodium",
         "com.moulberry.axiom.render.ChunkRenderOverrider.isOverridingSection(III)Z",
         "Uranium asks Axiom which sections it draws itself."
      ),
      new Checked(
         "chunks.biome_colors",
         "fabric-rendering-v1",
         "ClientLevelMixin",
         null,
         "Colours that the game doesn't know are left to the game, and so to Fabric API."
      ),
      new Checked(
         "entities.model_vertices",
         "sodium",
         "ModelPartMixin",
         null,
         "Both write the same vertices faster. Uranium comes first, and Sodium gets whatever Uranium leaves over."
      ),
      new Checked(
         "entities.model_vertices",
         "sodium",
         "CubeMixin",
         null,
         "Both write the same vertices faster. Uranium comes first, and Sodium gets whatever Uranium leaves over."
      ),
      new Checked(
         "entities.late_models",
         "sodium",
         "ModelPartMixin",
         null,
         "Both write the same vertices faster. Uranium comes first, and Sodium gets whatever Uranium leaves over."
      ),
      new Checked(
         "entities.late_models",
         "sodium",
         "CubeMixin",
         null,
         "Both write the same vertices faster. Uranium comes first, and Sodium gets whatever Uranium leaves over."
      ),
      new Checked(
         "entities.late_poses",
         "sodium",
         "ModelPartMixin",
         null,
         "Both write the same vertices faster. Uranium comes first, and Sodium gets whatever Uranium leaves over."
      ),
      new Checked(
         "entities.late_poses",
         "sodium",
         "CubeMixin",
         null,
         "Both write the same vertices faster. Uranium comes first, and Sodium gets whatever Uranium leaves over."
      ),
      new Checked(
         "chunks.fabric_blocks",
         "fusion",
         "AltModelBlockRendererImplMixin",
         null,
         "Its own models, and faces with its special colour number, are left to Fabric API's renderer and so to Fusion."
      ),
      new Checked(
         "chunks.fabric_blocks",
         "fusion",
         "TerrainAltModelBlockRendererImplMixin",
         null,
         "Its own models, and faces with its special colour number, are left to Fabric API's renderer and so to Fusion."
      ),
      new Checked(
         "chunks.quad_lookup",
         "fabric-renderer-indigo",
         "SectionBufferBuilderMixin",
         null,
         "It numbers the faces by itself, and there too the same face keeps its number until the mesh is done. Uranium only remembers the numbers it gives."
      ),
      new Checked(
         "generation.templates",
         "modernfix",
         "StructureManagerMixin",
         null,
         "Uranium's way repairs a fault that can stop the making of a world for good. It asks the game's own loading for each building and only keeps the answer itself, "
            + "so what is passed over is where buildings are kept. Wrong if ModernFix ever changes there which building one gets, or repairs that waiting itself: then the part has to go off."
      ),
      new Checked(
         "chunks.meshing",
         "modernfix",
         "RebuildTaskMixin",
         null,
         "Not checked: what ModernFix does at the call that Uranium leaves out there isn't known. It has been left out in every version so far, "
            + "and what the part is worth beside ModernFix isn't measured. Once both are known, this either gets a real reason or goes."
      ),
      new Checked("chunks.unpacking", "lithium", "LevelChunkSectionMixin", null, "Sections are still read by the game's method, only earlier."),
      new Checked("chunks.unpacking", "scalablelux", "ChunkAccessMixin", null, "Chunks that have no light sources don't get any."),
      new Checked(
         "world.chunk_search",
         "modernfix",
         "ServerChunkCacheMixin",
         null,
         "It steps in when other threads ask for chunks. Those always go through the game's method."
      ),
      new Checked(
         "generation.block_columns",
         "fabric-block-api-v1",
         "LevelChunkSectionMixin",
         null,
         "Sections are counted again when the ground is done, and it listens to that too."
      ),
      new Checked(
         "generation.block_columns",
         "lithium",
         "LevelChunkSectionMixin",
         null,
         "Sections are counted again when the ground is done, and it listens to that too."
      ),
      new Checked(
         "generation.block_columns",
         "entityculling",
         "LevelChunkSectionMixin",
         null,
         "Sections are counted again when the ground is done, and it listens to that too."
      )
   );

   boolean covers(String module, String mod, String mixin) {
      return this.module.equals(module) && this.mod.equals(mod) && mixin.substring(mixin.lastIndexOf(46) + 1).equals(this.mixin);
   }
}
