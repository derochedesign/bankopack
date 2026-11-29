package dev.bankopack.tweaks.mixin.client;

import com.simibubi.create.content.trains.bogey.AbstractBogeyBlock;
import com.simibubi.create.content.trains.bogey.AbstractBogeyBlockEntity;
import com.simibubi.create.content.trains.bogey.BogeySizes.BogeySize;
import com.simibubi.create.content.trains.bogey.BogeyStyle;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import com.weido.create_bb.data.menu.Entry.StyleEntry;
import com.weido.create_bb.data.menu.Entry.StyleEntryManager;
import com.weido.create_bb.data.menu.Input.LengthScrollInput;
import com.weido.create_bb.data.menu.Input.SizeScrollInput;
import com.weido.create_bb.data.menu.Input.ValveGearScrollInput;
import com.weido.create_bb.data.menu.Input.VariantScrollInput;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks &amp; Bogies' style menu opens on whatever was last saved (Create's standard bogey the first time), not on the
 * bogey being edited, so confirming without touching anything silently changes the bogey. Its selectors are a
 * cascade (Truck/Driver, then valve gear, variant, axles, length, size), so driver styles stay hidden until the type is
 * toggled. When the menu first opens, walk the cascade to the clicked bogey's current style instead.
 */
@Mixin(targets = "com.weido.create_bb.data.menu.BogieStyleSelectionScreen", remap = false)
public abstract class BogieMenuPreselectMixin {
    @Shadow @Final private BlockPos targetPos;
    @Shadow private ScrollInput variantScroll;
    @Shadow private ScrollInput valvegearScroll;
    @Shadow private ScrollInput axleCountScroll;
    @Shadow private ScrollInput sizeScroll;
    @Shadow private ScrollInput lengthScroll;
    @Shadow private StyleEntry.Type currentType;

    @Shadow private void updateValidOptions() { throw new AssertionError(); }
    @Shadow private void updateSelectedBogey() { throw new AssertionError(); }
    @Shadow private void updateSizeSelection() { throw new AssertionError(); }

    @Unique private boolean bankopack$preselected;

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private void bankopack$selectCurrentStyle(CallbackInfo ci) {
        if (bankopack$preselected) return; // init also runs on window resize; keep the player's edits then
        bankopack$preselected = true;
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || !(mc.level.getBlockEntity(targetPos) instanceof AbstractBogeyBlockEntity be)) return;
            BogeyStyle style = be.getStyle();
            StyleEntry entry = StyleEntryManager.getBogeyEntryList().stream()
                .filter(e -> e.bogeyStyle() == style).findFirst().orElse(null);
            if (entry == null) return;
            BlockState state = mc.level.getBlockState(targetPos);
            BogeySize size = state.getBlock() instanceof AbstractBogeyBlock<?> block ? block.getSize() : null;

            currentType = entry.type();
            updateSizeSelection();
            updateValidOptions();
            bankopack$select(valvegearScroll, ((ValveGearScrollInput) valvegearScroll).valveGears, entry.valveGear());
            updateValidOptions();
            bankopack$select(variantScroll, ((VariantScrollInput) variantScroll).variants, entry.variant());
            updateValidOptions();
            axleCountScroll.setState(entry.axleCount());
            updateValidOptions();
            bankopack$select(lengthScroll, ((LengthScrollInput) lengthScroll).bogieLength, entry.length());
            updateValidOptions();
            if (size != null) bankopack$select(sizeScroll, ((SizeScrollInput) sizeScroll).getSizes(), size);
            updateSelectedBogey();
        } catch (RuntimeException ignored) {
            // Leave the menu as Blocks & Bogies set it up.
        }
    }

    @Unique
    private static <T> void bankopack$select(ScrollInput scroll, T[] options, T value) {
        int i = Arrays.asList(options).indexOf(value);
        if (i >= 0) scroll.setState(i);
    }
}
