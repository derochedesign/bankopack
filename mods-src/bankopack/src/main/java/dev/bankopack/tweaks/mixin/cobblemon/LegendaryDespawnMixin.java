package dev.bankopack.tweaks.mixin.cobblemon;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Cobblemon despawns any wild Pokémon 30 s after nobody is within 96 blocks (sooner the farther away, and always
 * after 3 min unless a player is within 32). That loses rare legendaries when a player wanders off briefly.
 * Legendary / mythical / Ultra Beast / paradox Pokémon instead stay while any player is within 128 blocks, for up
 * to 20 minutes; past that, normal rules apply. They're rare enough that this costs nothing.
 */
@Mixin(targets = "com.cobblemon.mod.common.entity.pokemon.CobblemonAgingDespawner", remap = false)
public abstract class LegendaryDespawnMixin {
    @Unique private static final double bankopack$KEEP_DISTANCE = 128.0;
    @Unique private static final int bankopack$KEEP_TICKS = 20 * 60 * 20;
    @Unique private static final Set<String> bankopack$LABELS = Set.of("legendary", "mythical", "ultra_beast", "paradox");
    @Unique private static Method bankopack$getPokemon, bankopack$getSpecies, bankopack$getLabels;
    @Unique private static boolean bankopack$broken;

    @Inject(method = "shouldDespawn(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void bankopack$keepLegendaries(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity.tickCount > bankopack$KEEP_TICKS || !bankopack$isLegendary(entity)) return;
        double max = bankopack$KEEP_DISTANCE * bankopack$KEEP_DISTANCE;
        for (Player p : entity.level().players()) {
            if (!p.isSpectator() && p.distanceToSqr(entity) <= max) {
                cir.setReturnValue(false);
                return;
            }
        }
    }

    @Unique
    private static boolean bankopack$isLegendary(Entity entity) {
        if (bankopack$broken) return false;
        try {
            if (bankopack$getPokemon == null) {
                Class<?> pe = Class.forName("com.cobblemon.mod.common.entity.pokemon.PokemonEntity");
                if (!pe.isInstance(entity)) return false;
                bankopack$getPokemon = pe.getMethod("getPokemon");
                bankopack$getSpecies = bankopack$getPokemon.getReturnType().getMethod("getSpecies");
                bankopack$getLabels = bankopack$getSpecies.getReturnType().getMethod("getLabels");
            }
            if (!bankopack$getPokemon.getDeclaringClass().isInstance(entity)) return false;
            Object pokemon = bankopack$getPokemon.invoke(entity);
            Object species = bankopack$getSpecies.invoke(pokemon);
            Object labels = bankopack$getLabels.invoke(species);
            if (!(labels instanceof Collection<?> c)) return false;
            for (Object l : c) if (l != null && bankopack$LABELS.contains(l.toString())) return true;
            return false;
        } catch (ReflectiveOperationException | RuntimeException e) {
            bankopack$broken = true;
            return false;
        }
    }
}
