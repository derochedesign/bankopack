package dev.bankopack.tweaks.mixin.ae2;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Lifts AE2's hard 63-type clamp so the scaled limits from {@link BasicStorageCellMixin} take effect. */
@Mixin(targets = "appeng.me.cells.BasicCellInventory", remap = false)
public abstract class BasicCellInventoryMixin {
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 63), require = 0)
    private int bankopack$liftTypeCap(int original) {
        return 1023;
    }
}
