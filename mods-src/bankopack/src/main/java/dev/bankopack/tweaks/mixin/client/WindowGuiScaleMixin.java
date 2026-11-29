package dev.bankopack.tweaks.mixin.client;

import com.mojang.blaze3d.platform.Window;
import dev.bankopack.tweaks.GuiScaleState;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Some book screens (Immersive Engineering's manual, Patchouli) briefly switch the window to their own GUI scale and
 * then "restore" it by recomputing the whole-number scale from the GUI Scale option rather than reading the current
 * value, which drops a fractional scale set by {@link GuiScaleMixin} until the next resize. Any such restore of the
 * vanilla whole-number scale is turned back into the scale actually in effect.
 */
@Mixin(Window.class)
public abstract class WindowGuiScaleMixin {
    @ModifyVariable(method = "setGuiScale", at = @At("HEAD"), argsOnly = true)
    private double bankopack$keepFractionalScale(double scale) {
        double applied = GuiScaleState.applied;
        if (Double.isNaN(applied) || scale == applied) return scale;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.options == null) return scale;
        int vanilla = ((Window) (Object) this).calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode());
        return scale == vanilla ? applied : scale;
    }
}
