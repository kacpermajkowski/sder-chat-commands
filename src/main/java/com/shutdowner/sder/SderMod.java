package com.shutdowner.sder;

import com.shutdowner.sder.chat.ChatCommandHandler;
import com.shutdowner.sder.command.SderCommand;
import com.shutdowner.sder.config.SderConfigStore;
import com.shutdowner.sder.host.HostDetector;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

@Mod(SderMod.MOD_ID)
public class SderMod {
    public static final String MOD_ID = "sder";
    private static final Logger LOGGER = LoggerFactory.getLogger(SderMod.class);

    private final SderConfigStore configStore;
    private final ChatCommandHandler chatCommandHandler;

    public SderMod(IEventBus modEventBus, ModContainer modContainer) {
        Path configPath = FMLPaths.CONFIGDIR.get().resolve("sder.json");
        this.configStore = new SderConfigStore(configPath);
        this.configStore.load();
        this.chatCommandHandler = new ChatCommandHandler(this.configStore);

        NeoForge.EVENT_BUS.addListener(this::onServerStarting);
        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(this.chatCommandHandler::onServerChat);

        LOGGER.info("Initialized {} with local host config at {}", MOD_ID, configPath);
    }

    private void onServerStarting(ServerStartingEvent event) {
        if (HostDetector.isIntegratedHostServer(event.getServer())) {
            configStore.load();
        }
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        SderCommand.register(event.getDispatcher(), configStore);
    }
}
