package fr.zazac1.customtrades.mixin.client;
import fr.zazac1.customtrades.client.TradesClient;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(Villager.class)
abstract class Names {
    @Inject(method="getTypeName",at=@At("RETURN"),cancellable=true)
    private void customtrades$name(CallbackInfoReturnable<Component> c){
        String label=TradesClient.name((Villager)(Object)this);
        if(label!=null)c.setReturnValue(Component.literal(label));
    }
}
