package com.standarts.character;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.standarts.modes.ModeManager;
import com.standarts.net.FxPayload;
import com.standarts.stand.StandManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Character roster, per-player selection (saved in config/standarts-characters.json), the /character commands and sync to the client menu.
 *
 * Commands: /character list | menu | select <id> | info <id> | clear
 */
public final class Characters {
    public static final List<CharacterDef> ALL = new ArrayList<>();
    private static final Map<UUID, String> SELECTED = new HashMap<>();

    static {
        ALL.add(new CharacterDef("digital_world", "Digital World", "\u300cDigital World\u300d", "OraOraDaze Pots (JB)", "Close-Range / Adaptive", 0xFF8C1A,
            "Retro-tech + tactical hardware. Overwrites real-world rules with the mechanics of any game the user knows well.",
            new String[]{
                "Digital World: The Game (B) - copy Sonic, Mario or Saitama",
                "Indiv Barrage (E), Nice Guts... (T), stand M1 (click)",
                "Game Items (Y) - materialize items, costs food",
                "Insert Coin (I) - 10m game zone for 15s",
                "Weaknesses: signal lag, hunger penalty"},
            true,
            new CharacterDef.Hooks() {
                @Override public void onSelect(ServerPlayer p) { p.sendSystemMessage(Component.literal("Press G to summon Digital World")); }
                @Override public void onDeselect(ServerPlayer p) { StandManager.remove(p); ModeManager.select(p, 0); }
            }));
        ALL.add(new CharacterDef("slot_2", "OC Slot 2", "???", "your friend's OC", "Coming soon", 0x888888,
            "Placeholder for the next OC. Add another CharacterDef in Characters.java to make it playable.",
            new String[0], false, new CharacterDef.Hooks() { }));
    }

    public static CharacterDef get(String id) {
        for (CharacterDef c : ALL) if (c.id().equals(id)) return c;
        return null;
    }

    public static int indexOf(String id) {
        for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).id().equals(id)) return i;
        return -1;
    }

    public static List<String> ids() {
        List<String> out = new ArrayList<>();
        for (CharacterDef c : ALL) out.add(c.id());
        return out;
    }

    public static CharacterDef selected(ServerPlayer p) {
        String id = SELECTED.get(p.getUUID());
        return id == null ? null : get(id);
    }

    public static boolean isSelected(ServerPlayer p, String id) { return id.equals(SELECTED.get(p.getUUID())); }

    /** From the menu: index into ALL. */
    public static void select(ServerPlayer p, int index) {
        if (index < 0 || index >= ALL.size()) return;
        select(p, ALL.get(index));
    }

    public static void select(ServerPlayer p, CharacterDef c) {
        if (!c.ready()) { p.sendSystemMessage(Component.literal(c.name() + " isn't playable yet")); return; }
        CharacterDef old = selected(p);
        if (old == c) { p.sendSystemMessage(Component.literal("You already are " + c.name())); return; }
        if (old != null) old.hooks().onDeselect(p);
        SELECTED.put(p.getUUID(), c.id());
        save();
        sync(p);
        p.sendSystemMessage(Component.literal("Character: " + c.name() + " (" + c.user() + ")"));
        c.hooks().onSelect(p);
    }

    public static void clear(ServerPlayer p) {
        CharacterDef old = selected(p);
        if (old != null) old.hooks().onDeselect(p);
        SELECTED.remove(p.getUUID());
        save();
        sync(p);
        p.sendSystemMessage(Component.literal("Character cleared"));
    }

    /** Tells the client which character is active (for the menu checkmark). 0 = none, else index + 1. */
    public static void sync(ServerPlayer p) {
        CharacterDef c = selected(p);
        ServerPlayNetworking.send(p, new FxPayload(8, c == null ? 0 : indexOf(c.id()) + 1));
    }

    // ---------------- commands ----------------
    private static final SuggestionProvider<CommandSourceStack> IDS = (ctx, builder) -> SharedSuggestionProvider.suggest(ids(), builder);

    public static void register() {
        load();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.getPlayer()));
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, environment) -> dispatcher.register(
            Commands.literal("character")
                .then(Commands.literal("list").executes(c -> list(c.getSource())))
                .then(Commands.literal("menu").executes(c -> {
                    ServerPlayNetworking.send(c.getSource().getPlayerOrException(), new FxPayload(7, 0));
                    return 1;
                }))
                .then(Commands.literal("clear").executes(c -> { clear(c.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("select").then(Commands.argument("id", StringArgumentType.word()).suggests(IDS)
                    .executes(c -> pick(c.getSource(), StringArgumentType.getString(c, "id")))))
                .then(Commands.literal("info").then(Commands.argument("id", StringArgumentType.word()).suggests(IDS)
                    .executes(c -> info(c.getSource(), StringArgumentType.getString(c, "id")))))));
    }

    private static int list(CommandSourceStack src) {
        for (CharacterDef c : ALL)
            src.sendSuccess(() -> Component.literal("- " + c.id() + ": " + c.name() + " (" + c.user() + ")" + (c.ready() ? "" : " [coming soon]")), false);
        return ALL.size();
    }

    private static int pick(CommandSourceStack src, String id) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        CharacterDef c = get(id);
        if (c == null) { src.sendFailure(Component.literal("Unknown character: " + id + " (try /character list)")); return 0; }
        select(src.getPlayerOrException(), c);
        return 1;
    }

    private static int info(CommandSourceStack src, String id) {
        CharacterDef c = get(id);
        if (c == null) { src.sendFailure(Component.literal("Unknown character: " + id)); return 0; }
        src.sendSuccess(() -> Component.literal(c.name() + " - stand " + c.standName() + ", user " + c.user() + ", " + c.type()), false);
        src.sendSuccess(() -> Component.literal(c.blurb()), false);
        for (String a : c.abilities()) src.sendSuccess(() -> Component.literal(" * " + a), false);
        return 1;
    }

    // ---------------- persistence ----------------
    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("standarts-characters.json"); }

    private static void load() {
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            JsonObject o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
            for (var e : o.entrySet()) SELECTED.put(UUID.fromString(e.getKey()), e.getValue().getAsString());
        } catch (Exception ignored) { }
    }

    private static void save() {
        try {
            JsonObject o = new JsonObject();
            SELECTED.forEach((k, v) -> o.addProperty(k.toString(), v));
            Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(o));
        } catch (Exception ignored) { }
    }
}
