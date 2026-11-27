package com.shutdowner.sder.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.shutdowner.sder.config.CommandEntry;
import com.shutdowner.sder.config.CommandValidator;
import com.shutdowner.sder.config.EffectType;
import com.shutdowner.sder.config.SderConfigStore;
import com.shutdowner.sder.host.HostDetector;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

/**
 * Registers the host-only {@code /sder} command tree.
 */
public final class SderCommand {
    private static final Logger LOGGER = LoggerFactory.getLogger(SderCommand.class);

    private static final SuggestionProvider<CommandSourceStack> EFFECT_TYPE_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(
                    Arrays.stream(EffectType.values()).map(Enum::name),
                    builder
            );

    private SderCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, SderConfigStore store) {
        SuggestionProvider<CommandSourceStack> existingCommandSuggestions =
                (context, builder) -> SharedSuggestionProvider.suggest(store.list().keySet(), builder);

        dispatcher.register(
                Commands.literal("sder")
                        .requires(HostDetector::isHostSource)
                        .then(Commands.literal("list")
                                .executes(ctx -> executeList(ctx, store)))
                        .then(Commands.literal("set")
                                .then(Commands.argument("command_name", StringArgumentType.word())
                                        .then(Commands.argument("effect_type", StringArgumentType.word())
                                                .suggests(EFFECT_TYPE_SUGGESTIONS)
                                                .then(Commands.argument("effect_params", StringArgumentType.greedyString())
                                                        .executes(ctx -> executeSet(ctx, store))))))
                        .then(Commands.literal("unset")
                                .then(Commands.argument("command_name", StringArgumentType.word())
                                        .suggests(existingCommandSuggestions)
                                        .executes(ctx -> executeUnset(ctx, store))))
        );
    }

    private static int executeList(CommandContext<CommandSourceStack> ctx, SderConfigStore store) {
        if (!HostDetector.isHostSource(ctx.getSource())) {
            ctx.getSource().sendFailure(Component.literal("Only the world host can manage /sder commands."));
            return 0;
        }
        Map<String, CommandEntry> entries = store.list();
        if (entries.isEmpty()) {
            ctx.getSource().sendSuccess(
                    () -> Component.literal("No custom chat commands configured.").withStyle(ChatFormatting.GRAY),
                    false
            );
            return 1;
        }

        ctx.getSource().sendSuccess(
                () -> Component.literal("Configured commands (" + entries.size() + "):").withStyle(ChatFormatting.GOLD),
                false
        );
        for (Map.Entry<String, CommandEntry> entry : entries.entrySet()) {
            String name = entry.getKey();
            CommandEntry def = entry.getValue();
            ctx.getSource().sendSuccess(
                    () -> Component.literal("!")
                            .withStyle(ChatFormatting.YELLOW)
                            .append(Component.literal(name).withStyle(ChatFormatting.AQUA))
                            .append(Component.literal(" [" + def.effectType().name() + "] ").withStyle(ChatFormatting.GREEN))
                            .append(Component.literal("-> " + def.params()).withStyle(ChatFormatting.WHITE)),
                    false
            );
        }
        return entries.size();
    }

    private static int executeSet(CommandContext<CommandSourceStack> ctx, SderConfigStore store) {
        if (!HostDetector.isHostSource(ctx.getSource())) {
            ctx.getSource().sendFailure(Component.literal("Only the world host can manage /sder commands."));
            return 0;
        }

        String commandName = StringArgumentType.getString(ctx, "command_name");
        if (!CommandValidator.isValidCommandName(commandName)) {
            ctx.getSource().sendFailure(Component.literal(
                    "Invalid command name '" + commandName + "'. Use only lowercase letters (a-z) and hyphens (-) with no whitespace."
            ));
            return 0;
        }

        String rawType = StringArgumentType.getString(ctx, "effect_type");
        Optional<EffectType> effectTypeOpt = EffectType.parse(rawType);
        if (effectTypeOpt.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal(
                    "Invalid effect type '" + rawType + "'. Expected SYSTEM, MESSAGE, or COMMAND."
            ));
            return 0;
        }

        String effectParams = StringArgumentType.getString(ctx, "effect_params");
        if (effectParams.isBlank()) {
            ctx.getSource().sendFailure(Component.literal("Effect params cannot be empty."));
            return 0;
        }

        EffectType effectType = effectTypeOpt.get();
        try {
            boolean existed = store.set(commandName, effectType, effectParams);
            String action = existed ? "Updated" : "Added";
            ctx.getSource().sendSuccess(
                    () -> Component.literal(action + " command !" + commandName + " [" + effectType.name() + "]: " + effectParams)
                            .withStyle(ChatFormatting.GREEN),
                    false
            );
            return 1;
        } catch (IOException ex) {
            LOGGER.error("Failed to save sder command '{}'", commandName, ex);
            ctx.getSource().sendFailure(Component.literal("Failed to save local config: " + ex.getMessage()));
            return 0;
        }
    }

    private static int executeUnset(CommandContext<CommandSourceStack> ctx, SderConfigStore store) {
        if (!HostDetector.isHostSource(ctx.getSource())) {
            ctx.getSource().sendFailure(Component.literal("Only the world host can manage /sder commands."));
            return 0;
        }

        String commandName = StringArgumentType.getString(ctx, "command_name");
        try {
            boolean removed = store.unset(commandName);
            if (!removed) {
                ctx.getSource().sendFailure(Component.literal("Command !" + commandName + " does not exist."));
                return 0;
            }
            ctx.getSource().sendSuccess(
                    () -> Component.literal("Removed command !" + commandName + ".").withStyle(ChatFormatting.YELLOW),
                    false
            );
            return 1;
        } catch (IOException ex) {
            LOGGER.error("Failed to remove sder command '{}'", commandName, ex);
            ctx.getSource().sendFailure(Component.literal("Failed to update local config: " + ex.getMessage()));
            return 0;
        }
    }
}
