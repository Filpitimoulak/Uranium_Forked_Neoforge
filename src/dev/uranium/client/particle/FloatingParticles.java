package dev.uranium.client.particle;

/** On the game's list of what the air is like in each place. */
public interface FloatingParticles {
   /** False when a mod lets something else than the biome decide where particles like ash and spores float. */
   boolean uranium$onlyBiomesDecide();
}
