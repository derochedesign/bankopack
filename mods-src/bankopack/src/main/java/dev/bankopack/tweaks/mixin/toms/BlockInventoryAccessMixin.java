package dev.bankopack.tweaks.mixin.toms;

import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Tom's Storage keeps a NeoForge capability cache per connected inventory and reads it on every tick. When part of a
 * cable network sits in a force-loaded chunk next to unloaded ones, a cache can go invalid before Tom's notices, and
 * NeoForge throws "Do not call getCapability on an invalid cache", crashing the server (seen from an inventory hopper).
 * Treat an invalid cache as "no inventory right now" instead; Tom's re-creates the cache when the block loads again.
 */
@Mixin(targets = "com.tom.storagemod.inventory.PlatformInventoryAccess$BlockInventoryAccess", remap = false)
public abstract class BlockInventoryAccessMixin {
    @Redirect(method = {"get()Lnet/neoforged/neoforge/items/IItemHandler;", "exists"},
            at = @At(value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/capabilities/BlockCapabilityCache;getCapability()Ljava/lang/Object;"),
            require = 0)
    private Object bankopack$safeGetCapability(BlockCapabilityCache<?, ?> cache) {
        try {
            return cache.getCapability();
        } catch (IllegalStateException e) {
            return null;
        }
    }
}
