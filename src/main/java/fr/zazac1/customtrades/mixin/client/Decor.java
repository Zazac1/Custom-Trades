package fr.zazac1.customtrades.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
@Mixin(Screen.class)
public interface Decor {
    @Accessor("renderables") java.util.List<Renderable> customtrades$renderables();
}
