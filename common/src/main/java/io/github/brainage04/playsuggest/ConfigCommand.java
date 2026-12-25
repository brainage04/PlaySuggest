package io.github.brainage04.playsuggest;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class ConfigCommand {
    private static final String HOST = "host";
    private static final String CODE = "code";
    private static final String NAME = "name";

    private ConfigCommand() {}

    public static <S> LiteralArgumentBuilder<S> create() {
        final Command<S> showAll =
                context ->
                        reply(
                                Component.empty()
                                        .append(serversLine())
                                        .append("\n")
                                        .append(queuesLine()));
        final Command<S> reload =
                context -> change(UnaryOperator.identity()) ? showAll.run(context) : 0;
        return ConfigCommand.<S>literal(PlaySuggest.MOD_ID)
                .then(
                        ConfigCommand.<S>shown("config", showAll)
                                .then(servers())
                                .then(queues())
                                .then(ConfigCommand.<S>literal("reload").executes(reload)));
    }

    private static <S> LiteralArgumentBuilder<S> servers() {
        final Command<S> add =
                editServers(
                        (servers, host) -> {
                            if (!servers.contains(host)) {
                                servers.add(host);
                            }
                        });
        final Command<S> remove = editServers(List::remove);
        return ConfigCommand.<S>shown("servers", context -> showServers())
                .then(ConfigCommand.<S>literal("add").then(rest(HOST, add)))
                .then(ConfigCommand.<S>literal("remove").then(rest(HOST, remove)));
    }

    private static <S> LiteralArgumentBuilder<S> queues() {
        final Command<S> set =
                context -> {
                    final String code = text(context, CODE);
                    final String name = text(context, NAME);
                    if (!PlayCatalogue.isValidEntry(code, name)) {
                        replyError("A code uses only a-z, 0-9 and _.");
                        return 0;
                    }
                    return change(settings -> settings.withQueue(code, name)) ? showQueues() : 0;
                };
        final Command<S> remove =
                context ->
                        change(settings -> settings.withoutQueue(text(context, CODE)))
                                ? showQueues()
                                : 0;
        return ConfigCommand.<S>shown("queues", context -> showQueues())
                .then(
                        ConfigCommand.<S>literal("set")
                                .then(ConfigCommand.<S>code().then(rest(NAME, set))))
                .then(
                        ConfigCommand.<S>literal("remove")
                                .then(ConfigCommand.<S>code().executes(remove)));
    }

    private static <S> Command<S> editServers(final BiConsumer<List<String>, String> edit) {
        return context ->
                change(
                                settings ->
                                        settings.withServers(
                                                servers ->
                                                        edit.accept(servers, text(context, HOST))))
                        ? showServers()
                        : 0;
    }

    private static boolean change(final UnaryOperator<PlaySuggestSettings> edit) {
        try {
            PlaySuggest.change(edit);
            return true;
        } catch (IOException failure) {
            PlaySuggest.LOGGER.warn(
                    "Could not change the settings: {}", PlaySuggestSettings.oneLine(failure));
            replyError(
                    "config/playsuggest.json could not be read or saved, so nothing changed."
                            + " The log says why.");
            return false;
        }
    }

    private static int showServers() {
        return reply(serversLine());
    }

    private static int showQueues() {
        return reply(queuesLine());
    }

    private static Component serversLine() {
        return line("servers", String.join(", ", PlaySuggest.settings().servers()));
    }

    private static Component queuesLine() {
        final Map<String, String> queues = PlaySuggest.settings().queues();
        return line(
                "queues",
                queues.entrySet().stream()
                        .map(queue -> queue.getValue() + " (" + queue.getKey() + ")")
                        .collect(Collectors.joining(", ")));
    }

    private static Component line(final String key, final String value) {
        return Component.empty()
                .append(
                        Component.translatable("config." + PlaySuggest.MOD_ID + "." + key)
                                .append(": ")
                                .withStyle(ChatFormatting.GRAY))
                .append(
                        Component.literal(value.isEmpty() ? "none" : value)
                                .withStyle(ChatFormatting.WHITE));
    }

    private static <S> LiteralArgumentBuilder<S> shown(final String name, final Command<S> show) {
        return ConfigCommand.<S>literal(name)
                .executes(show)
                .then(ConfigCommand.<S>literal("status").executes(show));
    }

    private static <S> LiteralArgumentBuilder<S> literal(final String name) {
        return LiteralArgumentBuilder.literal(name);
    }

    private static <S> RequiredArgumentBuilder<S, String> code() {
        return RequiredArgumentBuilder.argument(CODE, StringArgumentType.word());
    }

    private static <S> RequiredArgumentBuilder<S, String> rest(
            final String name, final Command<S> command) {
        return RequiredArgumentBuilder.<S, String>argument(name, StringArgumentType.greedyString())
                .executes(command);
    }

    private static String text(final CommandContext<?> context, final String argument) {
        return StringArgumentType.getString(context, argument);
    }

    private static void replyError(final String text) {
        reply(Component.literal(text).withStyle(ChatFormatting.RED));
    }

    private static int reply(final Component text) {
        Minecraft.getInstance()
                .gui
                .hud
                .getChat()
                .addClientSystemMessage(
                        Component.empty()
                                .append(
                                        Component.literal("[" + PlaySuggest.MOD_NAME + "] ")
                                                .withStyle(ChatFormatting.GRAY))
                                .append(text));
        return Command.SINGLE_SUCCESS;
    }
}
