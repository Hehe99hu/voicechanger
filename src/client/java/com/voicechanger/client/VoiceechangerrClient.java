package com.voicechanger.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class VoiceechangerrClient implements ClientModInitializer {
    private static boolean open;

    @Override
    public void onInitializeClient() {
        Config.load();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
                dispatcher.register(ClientCommands.literal("vc").executes(context -> {
                    open = true;
                    return 1;
                })));
        // Open next tick, after the chat screen has closed
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Fish.tick();
            if (open) { open = false; Menus.main(); }
        });
    }
}
