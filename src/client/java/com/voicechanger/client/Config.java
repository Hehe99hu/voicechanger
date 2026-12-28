package com.voicechanger.client;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.file.*;
import java.util.Properties;

public final class Config {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("voiceechangerr.properties");
    public static volatile String effect = "off", apiKey = "", modelId = "";

    public static volatile boolean hearSelf;
    static volatile int frames;

    public static volatile float pitch = 1.3f, tone = 1.1f;

    static void load() {
        if (!Files.exists(FILE)) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(FILE)) {
            p.load(r);
            effect = p.getProperty("effect", "off");
            apiKey = p.getProperty("apiKey", "");
            modelId = p.getProperty("modelId", "");
            pitch = Float.parseFloat(p.getProperty("pitch", "1.3"));
            tone = Float.parseFloat(p.getProperty("tone", "1.1"));
        } catch (IOException ignored) {}
    }

    static void save() {
        Properties p = new Properties();
        p.setProperty("effect", effect);
        p.setProperty("apiKey", apiKey);
        p.setProperty("modelId", modelId);
        p.setProperty("pitch", Float.toString(pitch));
        p.setProperty("tone", Float.toString(tone));
        try (Writer w = Files.newBufferedWriter(FILE)) { p.store(w, "Keep private: contains your API key"); }
        catch (IOException ignored) {}
    }
}
