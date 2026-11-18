package dev.bankopack.tweaks.mixin.client;

import com.mojang.logging.LogUtils;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps huge disconnect reasons (e.g. a whole HTML error page) from pushing the
 * Back button off screen: HTML is reduced to its page title, anything else very
 * long is truncated (full text goes to latest.log). Also lets Esc leave the
 * screen, back to where the player came from.
 */
@Mixin(DisconnectedScreen.class)
public abstract class DisconnectedScreenMixin extends Screen {
    @Unique private static final Logger bankopack$LOG = LogUtils.getLogger();
    @Unique private static final int bankopack$MAX = 400;
    @Unique private static final Pattern bankopack$TITLE =
        Pattern.compile("<title>\\s*(.*?)\\s*</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    @Shadow @Final private Screen parent;
    @Shadow @Final private DisconnectionDetails details;

    protected DisconnectedScreenMixin(Component title) {
        super(title);
    }

    @Redirect(
        method = {"init", "getNarrationMessage"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/network/DisconnectionDetails;reason()Lnet/minecraft/network/chat/Component;"),
        require = 0
    )
    private Component bankopack$shortReason(DisconnectionDetails details) {
        Component reason = details.reason();
        if (reason == null) return null;
        String text = reason.getString();
        String lower = text.toLowerCase();
        boolean html = lower.contains("<html") || lower.contains("<!doctype");
        if (!html && text.length() <= bankopack$MAX) return reason;

        String shortText;
        if (html) {
            Matcher m = bankopack$TITLE.matcher(text);
            String title = m.find() ? m.group(1).replaceAll("\\s+", " ") : "unknown error page";
            String prefix = text.substring(0, lower.indexOf('<')).trim();
            shortText = (prefix.isEmpty() ? "" : prefix + " ") + "[web error page: " + title + "]";
            if (shortText.length() > bankopack$MAX) shortText = shortText.substring(0, bankopack$MAX) + "...";
        } else {
            shortText = text.substring(0, bankopack$MAX) + "...";
        }
        return Component.literal(shortText + "\n\nThis is usually Mojang's login servers having a hiccup; try again in a moment."
            + "\n(Full message in logs/latest.log)");
    }

    @Inject(method = "init", at = @At("HEAD"), require = 0)
    private void bankopack$logLongReason(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        // Log once per screen open (init also runs on resize, which is fine).
        if (this.details == null || this.details.reason() == null) return;
        String text = this.details.reason().getString();
        if (text.length() > bankopack$MAX) bankopack$LOG.warn("Long disconnect reason (shortened on screen):\n{}", text);
    }

    @Inject(method = "shouldCloseOnEsc", at = @At("HEAD"), cancellable = true, require = 0)
    private void bankopack$allowEsc(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }
}
