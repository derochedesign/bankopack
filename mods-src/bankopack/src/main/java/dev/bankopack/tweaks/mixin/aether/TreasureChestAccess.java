package dev.bankopack.tweaks.mixin.aether;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "com.aetherteam.aether.blockentity.TreasureChestBlockEntity", remap = false)
public interface TreasureChestAccess {
    @Invoker(value = "getLocked", remap = false)
    boolean bankopack$getLocked();
}
