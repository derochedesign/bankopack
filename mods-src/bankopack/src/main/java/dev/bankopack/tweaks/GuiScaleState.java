package dev.bankopack.tweaks;

/** Client-side: the GUI scale {@code Minecraft.resizeDisplay} last applied (NaN before the first resize). */
public final class GuiScaleState {
    public static volatile double applied = Double.NaN;

    private GuiScaleState() {}
}
