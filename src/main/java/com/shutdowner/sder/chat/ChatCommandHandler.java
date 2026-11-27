package com.shutdowner.sder.chat;

import com.shutdowner.sder.config.CommandEntry;
import com.shutdowner.sder.config.CommandValidator;
import com.shutdowner.sder.config.SderConfigStore;
import com.shutdowner.sder.exec.PowerShellExecutor;
import com.shutdowner.sder.host.HostDetector;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.ServerChatEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/**
 * Listens for {@code !<command>} chat messages from non-host players on the host's integrated server.
 */
public final class ChatCommandHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChatCommandHandler.class);

    private final SderConfigStore store;

    public ChatCommandHandler(SderConfigStore store) {
        this.store = store;
    }

    public void onServerChat(ServerChatEvent event) {
        ServerPlayer sender = event.getPlayer();
        MinecraftServer server = sender.getServer();

        if (!HostDetector.isIntegratedHostServer(server)) {
            return;
        }
        if (HostDetector.isHost(server, sender)) {
            return;
        }

        Optional<String> cmdNameOpt = CommandValidator.extractTriggerCommandName(event.getRawText());
        if (cmdNameOpt.isEmpty()) {
            return;
        }

        String commandName = cmdNameOpt.get();
        Optional<CommandEntry> entryOpt = store.get(commandName);
        if (entryOpt.isEmpty()) {
            return;
        }

        CommandEntry entry = entryOpt.get();
        LOGGER.info("Player {} triggered !{} ({})", sender.getGameProfile().getName(), commandName, entry.effectType());

        // Schedule after ServerChatEvent finishes so the player's !<command> message appears before any response.
        server.execute(() -> executeEffect(server, sender, commandName, entry));
    }

    private void executeEffect(MinecraftServer server, ServerPlayer sender, String commandName, CommandEntry entry) {
        switch (entry.effectType()) {
            case MESSAGE -> server.getPlayerList().broadcastSystemMessage(Component.literal(entry.params()), false);
            case COMMAND -> {
                CommandSourceStack hostSource = HostDetector.findHostPlayer(server)
                        .map(ServerPlayer::createCommandSourceStack)
                        .orElseGet(server::createCommandSourceStack);
                server.getCommands().performPrefixedCommand(hostSource, entry.params());
            }
            case SYSTEM -> PowerShellExecutor.executeAsync(entry.params()).thenAccept(result -> {
                if (result.exitCode() != 0) {
                    server.execute(() -> sender.sendSystemMessage(Component.literal(
                            "[sder] SYSTEM command !" + commandName + " failed with exit code " + result.exitCode()
                    )));
                }
            });
        }
    }
}
