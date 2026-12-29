// Adapted from Custom Recipe 2.0.0, MIT, 2026 Zazac1.
package fr.zazac1.customtrades.mixin;

import fr.zazac1.customtrades.access.DefaultMaxStackSizeAccess;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the registration-time stack limit available before components are bound. */
@Mixin(Item.class)
public abstract class ItemMixin implements DefaultMaxStackSizeAccess {
    @Unique
    private int customtrades$defaultMaxStackSize = Item.DEFAULT_MAX_STACK_SIZE;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void customtrades$captureDefaultMaxStackSize(Item.Properties properties, CallbackInfo ci) {
        customtrades$defaultMaxStackSize =
                ((DefaultMaxStackSizeAccess) (Object) properties).customtrades$defaultMaxStackSize();
    }

    @Override
    public int customtrades$defaultMaxStackSize() {
        return customtrades$defaultMaxStackSize;
    }
}
