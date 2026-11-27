package com.shutdowner.sder.host;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * Identifies the player hosting an integrated/Essential world and distinguishes them from joined friends
 * and dedicated servers.
 */
public final class HostDetector {
    private HostDetector() {
    }

    /**
     * Returns true when running on an integrated server (how Essential hosts singleplayer worlds for friends),
     * and false on dedicated servers.
     */
    public static boolean isIntegratedHostServer(MinecraftServer server) {
        return server != null && server.isSingleplayer();
    }

    /**
     * Returns true if {@code player} is the host owning the integrated/Essential world.
     */
    public static boolean isHost(MinecraftServer server, ServerPlayer player) {
        if (player == null || !isIntegratedHostServer(server)) {
            return false;
        }
        return server.isSingleplayerOwner(player.getGameProfile());
    }

    /**
     * Predicate for Brigadier {@code .requires(...)} on {@code /sder}: only the host player may access it.
     */
    public static boolean isHostSource(CommandSourceStack source) {
        if (source == null) {
            return false;
        }
        ServerPlayer player = source.getPlayer();
        return isHost(source.getServer(), player);
    }

    /**
     * Finds the online host player on the integrated server, if currently connected.
     */
    public static Optional<ServerPlayer> findHostPlayer(MinecraftServer server) {
        if (!isIntegratedHostServer(server)) {
            return Optional.empty();
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (isHost(server, player)) {
                return Optional.of(player);
            }
        }
        return Optional.empty();
    }
}
