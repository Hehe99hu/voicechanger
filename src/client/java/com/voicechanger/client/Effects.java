package com.voicechanger.client;

/** Offline voices on 48 kHz mono frames. Pitch and tone (formants) change separately. */
final class Effects {
    static final String[] VOICES = {"girl", "woman", "kid", "deep", "giant", "demon", "robot", "alien", "custom"};
    private static final int N = 32768;
    private static final float[] in = new float[N], out = new float[N];
    private static long written, inMark = 1024;
    private static double outMark = 1024, robot;
    private static int period = 320;

    static short[] apply(short[] frame) {
        double pitch = 1, tone = 1;
        switch (Config.effect) {
            case "girl" -> { pitch = 1.65; tone = 1.18; }
            case "woman" -> { pitch = 1.45; tone = 1.12; }
            case "egirl" -> { pitch = 1.75; tone = 1.2; }
            case "verity" -> { pitch = 1.35; tone = 1.05; }
            case "kid" -> { pitch = 1.8; tone = 1.32; }
            case "deep" -> { pitch = 0.75; tone = 0.9; }
            case "giant" -> { pitch = 0.65; tone = 0.75; }
            case "demon" -> { pitch = 0.55; tone = 0.8; }
            case "alien" -> { pitch = 1.3; tone = 0.75; }
            case "custom" -> { pitch = Config.pitch; tone = Config.tone; }
            default -> {}
        }
        for (short s : frame) in[(int) (written++ % N)] = s;

        // Pitch-synchronous grains: spacing sets pitch, resampling sets tone
        while (inMark + 2 * 700 < written) {
            period = findPeriod(inMark);
            while (outMark <= inMark + period / 2.0) {
                int half = (int) (period / tone);
                double gainFix = Math.min(1.5, (period / pitch) / half);
                for (int i = -half; i < half; i++) {
                    double pos = inMark + i * tone;
                    long a = (long) Math.floor(pos);
                    if (a < 0) continue;
                    double v = at(a) + (at(a + 1) - at(a)) * (pos - a);
                    double window = 0.5 + 0.5 * Math.cos(Math.PI * i / half);
                    long target = (long) outMark + i;
                    if (target >= 0) out[(int) (target % N)] += (float) (v * window * gainFix);
                }
                outMark += period / pitch;
            }
            inMark += period;
        }

        short[] result = new short[frame.length];
        long start = written - frame.length - 2880; // 60 ms delay
        for (int i = 0; i < result.length; i++) {
            if (start + i < 0) continue;
            int j = (int) ((start + i) % N);
            double s = out[j];
            out[j] = 0;
            if (Config.effect.equals("robot") || Config.effect.equals("alien")) {
                robot += 2 * Math.PI * (Config.effect.equals("robot") ? 60 : 25) / 48000;
                s *= Config.effect.equals("robot") ? Math.sin(robot) * 1.5 : 1 + 0.6 * Math.sin(robot);
            }
            result[i] = (short) Math.max(-32768, Math.min(32767, s));
        }
        return result;
    }

    private static float at(long i) { return in[(int) (i % N)]; }

    /** Length of one voice cycle (80-400 Hz), by autocorrelation. */
    private static int findPeriod(long center) {
        int best = period;
        double bestScore = 0.3;
        long start = Math.max(0, center - 500);
        for (int lag = 120; lag <= 600; lag += 2) {
            double xy = 0, xx = 0, yy = 0;
            for (int i = 0; i < 600; i += 3) {
                double x = at(start + i), y = at(start + i + lag);
                xy += x * y; xx += x * x; yy += y * y;
            }
            double score = xy / Math.sqrt(xx * yy + 1) - lag * 0.0001;
            if (score > bestScore) { bestScore = score; best = lag; }
        }
        return best;
    }
}
