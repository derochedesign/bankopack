package dev.bankopack.tweaks.mixin.aether;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Aether (and Deep Aether) dungeon Treasure Chests hold the boss reward, but they're the Aether's own block, so Lootr
 * never converts them and only the first player to open one gets the loot. The dungeon key still unlocks the chest as
 * usual; the first time anyone opens an unlocked chest that still has its reward table, swap it for a Lootr chest with
 * the same table and seed and open that instead, so every player gets their own copy of the reward. Chests that were
 * already looted (no table left) are left alone, as is everything when Lootr isn't installed.
 */
@Mixin(targets = "com.aetherteam.aether.block.dungeon.TreasureChestBlock", remap = false)
public abstract class TreasureChestBlockMixin {
    private static final ResourceLocation LOOTR_CHEST = ResourceLocation.fromNamespaceAndPath("lootr", "lootr_chest");

    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void bankopack$instancedReward(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
                                           CallbackInfoReturnable<InteractionResult> cir) {
        if (!(level instanceof ServerLevel)) return;
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof TreasureChestAccess access) || !(be instanceof RandomizableContainer chest)) return;
        if (access.bankopack$getLocked()) return;
        ResourceKey<LootTable> table = chest.getLootTable();
        if (table == null) return;
        Block lootr = BuiltInRegistries.BLOCK.get(LOOTR_CHEST);
        if (lootr == Blocks.AIR) return;

        long seed = chest.getLootTableSeed();
        chest.setLootTable(null);
        BlockState replacement = lootr.defaultBlockState();
        for (Property<?> property : state.getProperties()) {
            if (replacement.hasProperty(property)) replacement = bankopack$copy(state, replacement, property);
        }
        level.setBlock(pos, replacement, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof RandomizableContainer lootrChest) {
            lootrChest.setLootTable(table, seed);
            lootrChest.setChanged();
        }
        cir.setReturnValue(level.getBlockState(pos).useWithoutItem(level, player, hit));
    }

    private static <T extends Comparable<T>> BlockState bankopack$copy(BlockState from, BlockState to, Property<T> property) {
        return to.setValue(property, from.getValue(property));
    }
}
