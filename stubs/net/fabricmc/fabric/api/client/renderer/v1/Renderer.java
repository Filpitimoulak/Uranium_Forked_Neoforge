package net.fabricmc.fabric.api.client.renderer.v1;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;

/** Only for compiling, never in the jar: the part of Fabric API (Apache-2.0) that Uranium asks, with the names it has there. */
public interface Renderer {
   static Renderer get() {
      throw new UnsupportedOperationException();
   }

   QuadEmitter quadEmitter(Consumer<? super MutableQuadView> consumer);
}
