package com.voicechanger.client;

/** Offline effects on 48 kHz mono frames. */
final class Effects {
    private static final short[] ring = new short[48000];
    private static int write;
    private static double phase, robot;

    static short[] apply(short[] in) {
        String e = Config.effect;
        short[] out = new short[in.length];
        for (int i = 0; i < in.length; i++) {
            ring[write] = in[i];
            double s = in[i];
            switch (e) {
                case "deep" -> s = shift(0.72);
                case "high" -> s = shift(1.45);
                case "robot" -> { robot += 2 * Math.PI * 60 / 48000; s *= Math.sin(robot) * 1.5; }
                case "radio" -> s = Math.max(-6000, Math.min(6000, (in[i] - ring[(write + 47992) % 48000]) * 4));
                case "echo" -> s = in[i] + 0.45 * ring[(write + 36000) % 48000];
                default -> {}
            }
            out[i] = (short) Math.max(-32768, Math.min(32767, s));
            write = (write + 1) % ring.length;
        }
        return out;
    }

    /** Pitch shift: two cross-faded read heads over a short delay. */
    private static double shift(double ratio) {
        int window = 2048;
        phase = (phase + (1 - ratio) + window) % window;
        double sum = 0;
        for (int head = 0; head < 2; head++) {
            double delay = (phase + head * window / 2.0) % window;
            double gain = 1 - Math.abs(2 * delay / window - 1);
            sum += gain * ring[(write - (int) delay + ring.length) % ring.length];
        }
        return sum;
    }
}
