package com.voicechanger.client;

import java.lang.reflect.Proxy;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.dialog.DialogConnectionAccess;
import net.minecraft.client.gui.screens.dialog.DialogScreens;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.*;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.dialog.input.TextInput;

final class Menus {
    static void main() {
        List<ActionButton> buttons = new ArrayList<>();
        for (String e : new String[]{"off", "deep", "high", "robot", "radio", "echo", "fish"})
            buttons.add(button((e.equals(Config.effect) ? "> " : "") + e.toUpperCase(Locale.ROOT), e));
        buttons.add(button("Hear myself: " + (Config.hearSelf ? "ON" : "OFF"), "hear"));
        buttons.add(button("Refresh", "back"));
        buttons.add(button("Fish Audio settings", "settings"));
        show("Voice Changer", "Current: " + Config.effect + " | Mic frames: " + Config.frames, List.of(), buttons);
    }

    private static void settings() {
        show("Fish Audio", "The key is hidden after saving. Leave it empty to keep the old one.", List.of(
                new Input("key", new TextInput(250, Component.literal("API key"), true, "", 128, Optional.empty())),
                new Input("model", new TextInput(250, Component.literal("Model ID"), true, Config.modelId, 64, Optional.empty()))
        ), List.of(button("Save", "save"), button("Back", "back")));
    }

    private static ActionButton button(String label, String id) {
        return new ActionButton(new CommonButtonData(Component.literal(label), 150),
                Optional.of(new CustomAll(Voiceechangerr_id(id), Optional.empty())));
    }

    private static Identifier Voiceechangerr_id(String path) {
        return Identifier.fromNamespaceAndPath("voiceechangerr", path);
    }

    private static void show(String title, String text, List<Input> inputs, List<ActionButton> buttons) {
        CommonDialogData data = new CommonDialogData(Component.literal(title), Optional.empty(), true, false,
                DialogAction.NONE, List.<DialogBody>of(new PlainMessage(Component.literal(text), 300)), inputs);
        Dialog dialog = new MultiActionDialog(data, buttons, Optional.of(new ActionButton(
                new CommonButtonData(Component.literal("Close"), 150),
                Optional.of(new CustomAll(Voiceechangerr_id("close"), Optional.empty())))), 2);

        // Proxy: handles button clicks on the client, nothing is sent to the server
        DialogConnectionAccess access = (DialogConnectionAccess) Proxy.newProxyInstance(
                DialogConnectionAccess.class.getClassLoader(), new Class<?>[]{DialogConnectionAccess.class},
                (proxy, method, args) -> {
                    if (args != null && args.length > 0 && args[0] instanceof Identifier id) {
                        CompoundTag values = args.length > 1 && args[1] instanceof Optional<?> o
                                && o.orElse(null) instanceof CompoundTag tag ? tag : new CompoundTag();
                        Minecraft.getInstance().execute(() -> click(id.getPath(), values));
                    }
                    if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
                    if (method.getName().equals("equals")) return proxy == args[0];
                    if (method.getName().equals("toString")) return "VoiceMenu";
                    if (method.getReturnType() == boolean.class) return false;
                    return null;
                });
        Minecraft.getInstance().setScreen(DialogScreens.createFromData(dialog, null, access));
    }

    private static void click(String id, CompoundTag values) {
        switch (id) {
            case "settings" -> settings();
            case "back" -> main();
            case "hear" -> { Config.hearSelf = !Config.hearSelf; main(); }
            case "close" -> Minecraft.getInstance().setScreen(null);
            case "save" -> {
                String key = values.getStringOr("key", "").trim();
                if (!key.isEmpty()) Config.apiKey = key;
                Config.modelId = values.getStringOr("model", "").trim();
                Config.save();
                main();
            }
            default -> {
                if (id.equals("fish") && (Config.apiKey.isEmpty() || Config.modelId.isEmpty())) { settings(); return; }
                Config.effect = id;
                Config.save();
                main();
            }
        }
    }
}
