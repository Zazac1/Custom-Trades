package fr.zazac1.customtrades.mixin;
import fr.zazac1.customtrades.*;

import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.village.poi.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PoiTypes.class)
public interface Sites {
    @Invoker("register")
    static Holder<PoiType> customtrades$register(ResourceKey<PoiType> key,Set<BlockState> states,int max,int range){throw new AssertionError();}
}
