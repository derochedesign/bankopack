package dev.bankopack.tweaks.world;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import com.mojang.brigadier.context.CommandContext;
import dev.bankopack.tweaks.BankopackTweaks;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * {@code /restart}: lets players restart the server by majority vote when no op is around. A vote runs for 60
 * seconds and passes once more than half of the players online have voted yes (so a lone player can restart on
 * their own); the server then counts down 15 seconds and stops. Docker's restart policy brings it back up, running
 * the packwiz update on the way, and {@link ShutdownWatchdog} makes sure the JVM actually exits. Failed votes have a
 * 10 minute cooldown. Ops can skip the vote with {@code /restart now} and stop a countdown with {@code /restart cancel}.
 */
public final class VoteRestart {
    private static final int VOTE_TICKS = 60 * 20;
    private static final int COUNTDOWN_TICKS = 15 * 20;
    private static final int COOLDOWN_TICKS = 10 * 60 * 20;

    private static final Set<UUID> yes = new HashSet<>();
    private static int voteTicksLeft = -1;
    private static int countdownTicksLeft = -1;
    private static int cooldownTicksLeft = 0;

    private VoteRestart() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(VoteRestart::registerCommands);
        NeoForge.EVENT_BUS.addListener(VoteRestart::tick);
    }

    private static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("restart")
            .executes(VoteRestart::vote)
            .then(Commands.literal("yes").executes(VoteRestart::vote))
            .then(Commands.literal("now").requires(s -> s.hasPermission(2)).executes(ctx -> {
                startCountdown(ctx.getSource().getServer(), ctx.getSource().getTextName() + " is restarting the server");
                return 1;
            }))
            .then(Commands.literal("cancel").requires(s -> s.hasPermission(2)).executes(ctx -> {
                if (countdownTicksLeft < 0 && voteTicksLeft < 0) {
                    ctx.getSource().sendFailure(Component.literal("No restart vote or countdown is running."));
                    return 0;
                }
                reset();
                broadcast(ctx.getSource().getServer(), Component.literal(
                    "Restart cancelled by " + ctx.getSource().getTextName() + ".").withStyle(ChatFormatting.YELLOW));
                return 1;
            })));
    }

    private static int vote(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayer();
        MinecraftServer server = source.getServer();
        if (player == null) {
            source.sendFailure(Component.literal("Only players can vote; use /restart now to restart directly."));
            return 0;
        }
        if (countdownTicksLeft >= 0) {
            source.sendFailure(Component.literal("The server is already restarting."));
            return 0;
        }
        if (voteTicksLeft < 0) {
            if (cooldownTicksLeft > 0) {
                source.sendFailure(Component.literal("A restart vote failed recently; try again in "
                    + minutes(cooldownTicksLeft) + "."));
                return 0;
            }
            voteTicksLeft = VOTE_TICKS;
            yes.add(player.getUUID());
            BankopackTweaks.LOGGER.info("{} started a restart vote", player.getGameProfile().getName());
            MutableComponent message = Component.literal("⟳ " + player.getGameProfile().getName()
                + " wants to restart the server. ").withStyle(ChatFormatting.GOLD);
            if (server.getPlayerCount() > 1) {
                message.append(Component.literal("[Vote yes]").withStyle(style -> style
                    .withColor(ChatFormatting.GREEN).withBold(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/restart yes"))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Vote to restart")))))
                    .append(Component.literal(" or type /restart yes (" + needed(server) + " of "
                        + server.getPlayerCount() + " needed, 60s)").withStyle(ChatFormatting.GRAY));
            }
            broadcast(server, message);
        } else if (!yes.add(player.getUUID())) {
            source.sendFailure(Component.literal("You've already voted."));
            return 0;
        } else {
            broadcast(server, Component.literal("⟳ " + player.getGameProfile().getName() + " voted to restart ("
                + votes(server) + "/" + needed(server) + ")").withStyle(ChatFormatting.GOLD));
        }
        checkVote(server);
        return 1;
    }

    private static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (cooldownTicksLeft > 0) cooldownTicksLeft--;
        if (voteTicksLeft >= 0) {
            checkVote(server); // players leaving can change the outcome
            if (voteTicksLeft >= 0 && --voteTicksLeft < 0) {
                yes.clear();
                cooldownTicksLeft = COOLDOWN_TICKS;
                broadcast(server, Component.literal("Restart vote failed.").withStyle(ChatFormatting.YELLOW));
            }
        }
        if (countdownTicksLeft >= 0) {
            int seconds = (countdownTicksLeft + 19) / 20;
            if (countdownTicksLeft % 20 == 0 && (seconds == 10 || seconds == 5 || (seconds <= 3 && seconds > 0))) {
                broadcast(server, Component.literal("Restarting in " + seconds + "...").withStyle(ChatFormatting.RED));
            }
            if (--countdownTicksLeft < 0) {
                BankopackTweaks.LOGGER.info("Restarting the server after a vote/restart command");
                server.halt(false);
            }
        }
    }

    private static void checkVote(MinecraftServer server) {
        if (voteTicksLeft >= 0 && votes(server) >= needed(server)) {
            startCountdown(server, "Vote passed");
        }
    }

    private static void startCountdown(MinecraftServer server, String reason) {
        if (countdownTicksLeft >= 0) return;
        reset();
        countdownTicksLeft = COUNTDOWN_TICKS;
        broadcast(server, Component.literal("⟳ " + reason + ": the server will restart in 15 seconds and be back in"
            + " about a minute.").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
    }

    private static void reset() {
        yes.clear();
        voteTicksLeft = -1;
        countdownTicksLeft = -1;
    }

    /** Yes votes from players who are still online. */
    private static int votes(MinecraftServer server) {
        return (int) yes.stream().filter(id -> server.getPlayerList().getPlayer(id) != null).count();
    }

    /** More than half of the players online. */
    private static int needed(MinecraftServer server) {
        return server.getPlayerCount() / 2 + 1;
    }

    private static String minutes(int ticks) {
        int m = (ticks + 1199) / 1200;
        return m + (m == 1 ? " minute" : " minutes");
    }

    private static void broadcast(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }
}
