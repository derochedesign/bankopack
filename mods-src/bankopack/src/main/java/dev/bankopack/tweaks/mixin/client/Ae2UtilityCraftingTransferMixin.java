package dev.bankopack.tweaks.mixin.client;

import appeng.integration.modules.itemlists.CraftingHelper;
import appeng.menu.me.items.CraftingTermMenu;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * AE2 Utility's JEI "+" for AE2 crafting terminals means to hand vanilla crafting recipes to AE2's own grid filler,
 * which keeps the shaped layout. Its check is {@code recipe instanceof Recipe}, but JEI on 1.21 passes a
 * {@link RecipeHolder}, so every crafting recipe falls through to the generic "pull inputs" path, which sends only a
 * list of ingredients and packs them into the grid in order, ignoring empty slots. Unwrap the holder and use AE2's
 * filler for a normal click. Shift-click (AE2 Utility's amount screen) and the hover preview are left alone.
 */
@Mixin(targets = "com.lhy.ae2utility.jei.Ae2TerminalRecipeTransferHandler", remap = false)
public abstract class Ae2UtilityCraftingTransferMixin {
    @Inject(method = "transferRecipe(Lappeng/menu/me/common/MEStorageMenu;Ljava/lang/Object;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/world/entity/player/Player;ZZ)Lmezz/jei/api/recipe/transfer/IRecipeTransferError;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void bankopack$shapedCraftingTransfer(@org.spongepowered.asm.mixin.injection.Coerce Object container, Object recipe,
            @org.spongepowered.asm.mixin.injection.Coerce Object recipeSlots, @org.spongepowered.asm.mixin.injection.Coerce Object player,
            boolean maxTransfer, boolean doTransfer, CallbackInfoReturnable<Object> cir) {
        if (!doTransfer || maxTransfer) return;
        if (!(container instanceof CraftingTermMenu menu)) return;
        if (!(recipe instanceof RecipeHolder<?> holder) || holder.value().getType() != RecipeType.CRAFTING) return;
        if ("com.lhy.wcwt.menu.WirelessComprehensiveWorkTerminalMenu".equals(container.getClass().getName())) return;
        CraftingHelper.performTransfer(menu, holder.id(), holder.value(), Screen.hasControlDown());
        cir.setReturnValue(null);
    }
}
