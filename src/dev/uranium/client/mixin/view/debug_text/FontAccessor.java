package dev.uranium.client.mixin.view.debug_text;

import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Font.class)
public interface FontAccessor {
   @Accessor("provider")
   Font.Provider uranium$provider();
}
