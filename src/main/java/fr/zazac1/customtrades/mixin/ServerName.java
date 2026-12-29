package fr.zazac1.customtrades.mixin;

import fr.zazac1.customtrades.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Villager.class)
abstract class ServerName {
    @Inject(method="getTypeName",at=@At("RETURN"),cancellable=true)
    private void customtrades$serverName(CallbackInfoReturnable<Component> result){
        var v=(Villager)(Object)this;
        if(v.level().isClientSide())return;
        var job=Trades.active.jobs.get(Trades.profession(v));
        if(job!=null&&Library.CUSTOM.contains(job.id))result.setReturnValue(Component.literal(job.name));
    }
}
