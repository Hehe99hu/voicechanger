package com.voicechanger.client;

import java.util.UUID;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.audiochannel.ClientStaticAudioChannel;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;

public class VoicePlugin implements VoicechatPlugin {
    private ClientStaticAudioChannel self;

    @Override
    public String getPluginId() { return "voiceechangerr"; }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(ClientSoundEvent.class, event -> {
            Config.frames++;
            short[] audio = event.getRawAudio();
            if (Config.effect.equals("fish")) audio = Fish.process(audio);
            else if (!Config.effect.equals("off")) audio = Effects.apply(audio);
            event.setRawAudio(audio);
            if (Config.hearSelf) {
                if (self == null) self = event.getVoicechat().createStaticAudioChannel(UUID.randomUUID());
                self.play(audio);
            }
        });
    }
}
