package dev.bankopack.tweaks.mixin.apothic;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Apothic Enchanting library clamps each enchantment's "highest level deposited" to the enchantment's normal
 * configured max level (Power 9 etc.), so depositing an above-max loot book such as Power XV silently turned it into
 * Power IX at best. Cap at the library's own limit (16 basic, 31 ender) instead. Extraction is still limited to the
 * highest level actually deposited and still costs 2^(level-1) points, so this can't create new above-max books.
 */
@Mixin(targets = "dev.shadowsoffire.apothic_enchanting.library.EnchLibraryTile", remap = false)
public abstract class EnchLibraryCapMixin {
    @Shadow @Final protected int maxLevel;

    @Inject(method = "getEnchantmentCap", at = @At("HEAD"), cancellable = true, require = 0)
    private void bankopack$libraryCap(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(this.maxLevel);
    }
}
