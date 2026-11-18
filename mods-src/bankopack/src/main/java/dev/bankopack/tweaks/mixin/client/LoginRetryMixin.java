package dev.bankopack.tweaks.mixin.client;

import com.mojang.authlib.exceptions.AuthenticationException;
import com.mojang.authlib.exceptions.AuthenticationUnavailableException;
import com.mojang.authlib.minecraft.MinecraftSessionService;
import com.mojang.logging.LogUtils;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Mojang's session server intermittently answers the join check with an HTML
 * "Service unavailable" page. authlib can't parse it and vanilla shows the whole
 * page as the disconnect reason (pushing the Back button off screen). Retry
 * transient failures a few times (this runs on the IO pool, not the render
 * thread), and if it still fails report it as "authentication servers down".
 */
@Mixin(ClientHandshakePacketListenerImpl.class)
public abstract class LoginRetryMixin {
    @Unique private static final Logger bankopack$LOG = LogUtils.getLogger();
    @Unique private static final int bankopack$ATTEMPTS = 5;

    @Redirect(
        method = "authenticateServer",
        at = @At(value = "INVOKE", target = "Lcom/mojang/authlib/minecraft/MinecraftSessionService;joinServer(Ljava/util/UUID;Ljava/lang/String;Ljava/lang/String;)V"),
        require = 0
    )
    private void bankopack$joinWithRetry(MinecraftSessionService service, UUID profileId, String token, String serverId)
        throws AuthenticationException {
        for (int attempt = 1; ; attempt++) {
            try {
                service.joinServer(profileId, token, serverId);
                return;
            } catch (AuthenticationException e) {
                // Only plain/unavailable failures are transient; invalid session, banned, etc. are real answers.
                boolean transientFailure = e.getClass() == AuthenticationException.class
                    || e instanceof AuthenticationUnavailableException;
                if (!transientFailure) throw e;
                bankopack$LOG.warn("Session server join failed (attempt {}/{}): {}", attempt, bankopack$ATTEMPTS,
                    bankopack$shorten(e.getMessage()));
                if (attempt >= bankopack$ATTEMPTS) {
                    throw bankopack$looksLikeHtml(e.getMessage()) ? new AuthenticationUnavailableException(e) : e;
                }
                try {
                    Thread.sleep(1000L * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }

    @Unique
    private static boolean bankopack$looksLikeHtml(String s) {
        if (s == null) return false;
        String l = s.toLowerCase();
        return l.contains("<html") || l.contains("<!doctype");
    }

    @Unique
    private static String bankopack$shorten(String s) {
        if (s == null) return "null";
        String one = s.replaceAll("\\s+", " ");
        return one.length() > 300 ? one.substring(0, 300) + "..." : one;
    }
}
