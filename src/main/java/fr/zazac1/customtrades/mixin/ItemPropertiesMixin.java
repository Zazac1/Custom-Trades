// Adapted from Custom Recipe 2.0.0, MIT, 2026 Zazac1.
package fr.zazac1.customtrades.mixin;

import fr.zazac1.customtrades.access.DefaultMaxStackSizeAccess;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Remembers MAX_STACK_SIZE while vanilla and modded items are being registered. */
@Mixin(Item.Properties.class)
public abstract class ItemPropertiesMixin implements DefaultMaxStackSizeAccess {
    @Unique
    private int customtrades$defaultMaxStackSize = Item.DEFAULT_MAX_STACK_SIZE;

    @Inject(method = "component", at = @At("HEAD"))
    private <T> void customtrades$captureMaxStackSize(
            DataComponentType<T> type, T value, CallbackInfoReturnable<Item.Properties> cir) {
        if (type == DataComponents.MAX_STACK_SIZE && value instanceof Integer maxStackSize) {
            customtrades$defaultMaxStackSize = maxStackSize;
        }
    }

    @Override
    public int customtrades$defaultMaxStackSize() {
        return customtrades$defaultMaxStackSize;
    }
}
