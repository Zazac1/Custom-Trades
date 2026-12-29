package fr.zazac1.customtrades.mixin;
import fr.zazac1.customtrades.*;

import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillagerProfession.class)
abstract class Jobs {
    @Inject(method="heldJobSite",at=@At("RETURN"),cancellable=true)
    private void customtrades$held(CallbackInfoReturnable<Predicate<Holder<PoiType>>> c){
        c.setReturnValue(c.getReturnValue().and(Trades::allowsOriginal).or(h->Trades.accepts((VillagerProfession)(Object)this,h,false)));
    }
    @Inject(method="acquirableJobSite",at=@At("RETURN"),cancellable=true)
    private void customtrades$seek(CallbackInfoReturnable<Predicate<Holder<PoiType>>> c){
        c.setReturnValue(c.getReturnValue().and(Trades::allowsOriginal).or(h->Trades.accepts((VillagerProfession)(Object)this,h,true)));
    }
}
