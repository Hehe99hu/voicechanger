package com.voicechanger.client;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

/** Fish Audio: speech -> text -> speech with the chosen model. */
final class Fish {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "fish-voice");
        t.setDaemon(true);
        return t;
    });
    private static final ByteArrayOutputStream heard = new ByteArrayOutputStream();
    private static final ConcurrentLinkedQueue<short[]> ready = new ConcurrentLinkedQueue<>();
    private static int quiet;
    private static long last;

    /** Collects your sentence; returns converted audio (or silence) to send instead. */
    static synchronized short[] process(short[] in) {
        double sum = 0;
        for (short s : in) sum += (double) s * s;
        // Don't record while the new voice is playing (avoids loops that burn credits)
        if (!ready.isEmpty()) return ready.poll();
        boolean talking = Math.sqrt(sum / in.length) > 250;
        long now = System.currentTimeMillis();
        boolean gap = now - last > 600;
        last = now;
        if (gap && heard.size() > 0) flush();
        if (talking && heard.size() == 0) say("Fish: listening...");
        if (talking || heard.size() > 0) {
            ByteBuffer b = ByteBuffer.allocate(in.length * 2).order(ByteOrder.LITTLE_ENDIAN);
            for (short s : in) b.putShort(s);
            heard.writeBytes(b.array());
            quiet = talking ? 0 : quiet + 1;
            if (quiet > 35 || heard.size() > 48000 * 2 * 10) flush(); // 0.7 s pause or 10 s
        }
        short[] next = ready.poll();
        return next != null ? next : new short[in.length];
    }

    /** Sends the sentence if push-to-talk was released. */
    static synchronized void tick() {
        if (heard.size() > 0 && System.currentTimeMillis() - last > 600) flush();
    }

    private static void flush() {
        byte[] pcm = heard.toByteArray();
        heard.reset();
        quiet = 0;
        if (pcm.length < 48000) return; // under half a second
        say("Fish: converting...");
        WORKER.submit(() -> {
            try { convert(pcm); }
            catch (Exception e) { say("Fish Audio error: " + e.getMessage()); }
        });
    }

    private static void convert(byte[] pcm) throws Exception {
        String boundary = "vc" + System.nanoTime();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"audio\"; filename=\"a.wav\"\r\n"
                + "Content-Type: audio/wav\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        h.put("RIFF".getBytes()).putInt(36 + pcm.length).put("WAVEfmt ".getBytes()).putInt(16)
         .putShort((short) 1).putShort((short) 1).putInt(48000).putInt(96000)
         .putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(pcm.length);
        body.writeBytes(h.array());
        body.writeBytes(pcm);
        body.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        byte[] reply = send(HttpRequest.newBuilder(URI.create("https://api.fish.audio/v1/asr"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())));
        String text = JsonParser.parseString(new String(reply, StandardCharsets.UTF_8))
                .getAsJsonObject().get("text").getAsString();
        if (text.isBlank()) return;
        say("Fish heard: " + text);

        JsonObject tts = new JsonObject();
        tts.addProperty("text", text);
        tts.addProperty("reference_id", Config.modelId);
        tts.addProperty("format", "pcm");
        tts.addProperty("sample_rate", 24000);
        tts.addProperty("latency", "balanced");
        byte[] audio = send(HttpRequest.newBuilder(URI.create("https://api.fish.audio/v1/tts"))
                .header("Content-Type", "application/json")
                .header("model", "s2.1-pro-free")
                .POST(HttpRequest.BodyPublishers.ofString(tts.toString())));

        ByteBuffer in = ByteBuffer.wrap(audio).order(ByteOrder.LITTLE_ENDIAN);
        while (in.remaining() >= 2) {
            short[] frame = new short[960]; // 20 ms at 48 kHz
            for (int i = 0; i < 960 && in.remaining() >= 2; i += 2) frame[i] = frame[i + 1] = in.getShort();
            ready.add(frame);
        }
    }

    private static byte[] send(HttpRequest.Builder request) throws Exception {
        HttpResponse<byte[]> r = HTTP.send(request.header("Authorization", "Bearer " + Config.apiKey)
                .timeout(java.time.Duration.ofSeconds(30)).build(), HttpResponse.BodyHandlers.ofByteArray());
        if (r.statusCode() != 200) throw new IOException("code " + r.statusCode()
                + (r.statusCode() == 401 ? " (bad key)" : r.statusCode() == 402 ? " (no API credit)" : ""));
        return r.body();
    }

    private static void say(String message) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> { if (mc.player != null) mc.player.sendSystemMessage(Component.literal(message)); });
    }
}
