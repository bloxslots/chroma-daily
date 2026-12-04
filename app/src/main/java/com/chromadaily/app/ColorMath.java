package com.chromadaily.app;

import java.util.Random;

/** Pure-Java game logic: daily colors, HSB conversion, perceptual scoring. No Android imports. */
public final class ColorMath {
    private ColorMath() {}

    public static final int ROUNDS = 5;

    /** Same five colors for every player on a given puzzle number. */
    public static int[] dailyColors(long puzzleNumber) {
        Random r = new Random(puzzleNumber * 7919L + 104729L);
        return randomColors(r);
    }

    public static int[] randomColors(Random r) {
        int[] out = new int[ROUNDS];
        for (int i = 0; i < ROUNDS; i++) {
            float h = r.nextFloat() * 360f;
            float s = 0.30f + r.nextFloat() * 0.70f;
            float b = 0.30f + r.nextFloat() * 0.70f;
            out[i] = hsbToRgb(h, s, b);
        }
        return out;
    }

    /** h in [0,360), s and b in [0,1]. Returns 0xRRGGBB. */
    public static int hsbToRgb(float h, float s, float b) {
        h = ((h % 360f) + 360f) % 360f;
        float c = b * s;
        float x = c * (1 - Math.abs((h / 60f) % 2 - 1));
        float m = b - c;
        float r, g, bl;
        if (h < 60)       { r = c; g = x; bl = 0; }
        else if (h < 120) { r = x; g = c; bl = 0; }
        else if (h < 180) { r = 0; g = c; bl = x; }
        else if (h < 240) { r = 0; g = x; bl = c; }
        else if (h < 300) { r = x; g = 0; bl = c; }
        else              { r = c; g = 0; bl = x; }
        int R = Math.round((r + m) * 255), G = Math.round((g + m) * 255), B = Math.round((bl + m) * 255);
        return (R << 16) | (G << 8) | B;
    }

    private static double lin(double c) {
        c /= 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double f(double t) {
        return t > 216.0 / 24389.0 ? Math.cbrt(t) : (24389.0 / 27.0 * t + 16) / 116.0;
    }

    /** sRGB -> CIELAB (D65). */
    public static double[] toLab(int rgb) {
        double r = lin((rgb >> 16) & 255), g = lin((rgb >> 8) & 255), b = lin(rgb & 255);
        double x = (r * 0.4124 + g * 0.3576 + b * 0.1805) / 0.95047;
        double y = (r * 0.2126 + g * 0.7152 + b * 0.0722);
        double z = (r * 0.0193 + g * 0.1192 + b * 0.9505) / 1.08883;
        double fx = f(x), fy = f(y), fz = f(z);
        return new double[]{116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)};
    }

    /** Perceptual distance (CIE76 delta E). ~2.3 is "just noticeable". */
    public static double deltaE(int a, int b) {
        double[] p = toLab(a), q = toLab(b);
        double dl = p[0] - q[0], da = p[1] - q[1], db = p[2] - q[2];
        return Math.sqrt(dl * dl + da * da + db * db);
    }

    /** Score 0.0–10.0 with one decimal. Generous near-misses, harsh big misses. */
    public static double score(int target, int guess) {
        double d = deltaE(target, guess);
        double k = d / 22.0;
        double s = 10.0 / (1.0 + k * k);
        return Math.round(s * 10.0) / 10.0;
    }

    public static String emoji(double s) {
        if (s >= 9.0) return "🟩"; // green square
        if (s >= 7.0) return "🟨"; // yellow square
        if (s >= 5.0) return "🟧"; // orange square
        return "🟥";               // red square
    }

    public static String remark(double s) {
        if (s >= 9.5) return "Pixel-perfect.";
        if (s >= 9.0) return "Uncanny.";
        if (s >= 8.0) return "Sharp eye.";
        if (s >= 7.0) return "Pretty close.";
        if (s >= 5.0) return "In the neighborhood.";
        if (s >= 3.0) return "Hmm, a different vibe.";
        return "Were you blinking?";
    }

    public static String finalRemark(double total) {
        if (total >= 45) return "Human colorimeter. Screenshot this.";
        if (total >= 40) return "Elite color memory.";
        if (total >= 33) return "Better than most.";
        if (total >= 25) return "Solid. Tomorrow's yours.";
        return "Your eyes owe you an apology.";
    }

    /** Black or white text, whichever reads better on this background. */
    public static int contrastText(int rgb) {
        return toLab(rgb)[0] > 62 ? 0xFF111111 : 0xFFFFFFFF;
    }
}
