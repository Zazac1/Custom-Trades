package fr.zazac1.customtrades.mixin.client;

import fr.zazac1.customtrades.client.Skins;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Holder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillagerProfessionLayer.class)
abstract class SkinLayer {
    @Inject(method="getIdentifier(Ljava/lang/String;Lnet/minecraft/core/Holder;)Lnet/minecraft/resources/Identifier;",at=@At("RETURN"),cancellable=true)
    private void customtrades$layer(String kind,Holder<?> holder,CallbackInfoReturnable<Identifier> ci){
        if(!"profession".equals(kind)||!ci.getReturnValue().getPath().contains("entity/villager/"))return;
        Identifier skin=Skins.lookup(holder.unwrapKey().orElseThrow().identifier().toString());
        if(skin!=null)ci.setReturnValue(skin);
    }
}
