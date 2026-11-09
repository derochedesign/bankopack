package dev.bankopack.tweaks.mixin.ae2;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every AE2 item cell holds at most 63 types regardless of size, so large cells are only worth it for bulk stacks and
 * lose to Tom's Simple Storage for unique gear. Scale the item cells' type limit with their size, doubling every 16x
 * (1k 63, 4k 106, 16k 178, 64k 300, 256k 504) and charge each type 8 bytes, like the 1k cell, so a big cell can
 * actually fill those slots. Fluid cells (18 types) and other cell kinds are left alone.
 * <p>
 * Cell contents travel with the cell item to clients, so the limit stays in the low thousands rather than unbounded.
 */
@Mixin(targets = "appeng.items.storage.BasicStorageCell", remap = false)
public abstract class BasicStorageCellMixin {
    private static final int VANILLA_ITEM_TYPES = 63;

    @Shadow @Final protected int totalBytes;
    @Shadow @Final protected int totalTypes;

    @Inject(method = "getTotalTypes", at = @At("HEAD"), cancellable = true, require = 0)
    private void bankopack$scaleTypes(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (totalTypes == VANILLA_ITEM_TYPES) cir.setReturnValue(bankopack$scaledTypes(totalBytes));
    }

    @Inject(method = "getBytesPerType", at = @At("HEAD"), cancellable = true, require = 0)
    private void bankopack$flatTypeCost(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (totalTypes == VANILLA_ITEM_TYPES) cir.setReturnValue(8);
    }

    private static int bankopack$scaledTypes(int bytes) {
        return (int) Math.round(VANILLA_ITEM_TYPES * Math.pow(bytes / 1024.0, 0.375));
    }
}
