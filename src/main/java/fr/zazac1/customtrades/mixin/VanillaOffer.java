package fr.zazac1.customtrades.mixin;
import fr.zazac1.customtrades.*;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillagerTrade.class)
abstract class VanillaOffer {
    @Inject(method="getOffer",at=@At("RETURN"),cancellable=true)
    private void customtrades$replace(LootContext ctx,CallbackInfoReturnable<MerchantOffer> ci){
        if(ci.getReturnValue()==null||!(ctx.getOptional(LootContextParams.THIS_ENTITY) instanceof Villager v))return;
        var book=Trades.active;
        var job=book.jobs.get(Trades.profession(v));
        if(job==null)return;
        var access=ctx.getLevel().registryAccess();
        var key=access.lookupOrThrow(Registries.VILLAGER_TRADE).getKey((VillagerTrade)(Object)this);
        if(key==null)return;
        for(var r:job.rows)if(r.level==v.getVillagerData().level()&&r.source.equals(key.toString())){
            ci.setReturnValue(r.enabled?r.make(book,access):null);
            return;
        }
    }
}
