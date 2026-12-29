package fr.zazac1.customtrades.mixin;
import fr.zazac1.customtrades.*;

import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
abstract class NewOffers {
    @Inject(method="updateTrades",at=@At("RETURN"))
    private void customtrades$append(ServerLevel level,CallbackInfo ci){
        Villager v=(Villager)(Object)this;
        var book=Trades.active;
        var job=book.jobs.get(Trades.profession(v));
        if(job==null)return;
        for(var r:job.rows){
            if(!r.enabled||!r.source.isEmpty()||r.level!=v.getVillagerData().level())continue;
            var offer=r.make(book,level.registryAccess());
            var offers=v.getOffers();
            if(offers.stream().noneMatch(o->ItemStack.matches(o.getBaseCostA(),offer.getBaseCostA()) &&
                    ItemStack.matches(o.getCostB(),offer.getCostB())&&ItemStack.matches(o.getResult(),offer.getResult())))
                offers.add(offer);
        }
    }
}
