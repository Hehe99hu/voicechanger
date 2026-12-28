package com.voicechanger.client;

import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;

public class VoicePlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() { return "voiceechangerr"; }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(ClientSoundEvent.class, event -> {
            if (Config.effect.equals("off")) return;
            short[] audio = event.getRawAudio();
            event.setRawAudio(Config.effect.equals("fish") ? Fish.process(audio) : Effects.apply(audio));
        });
    }
}
