package com.makethesound.client;

import java.util.Arrays;

/** Compares loudness shape, tone colour and length. Returns 0 to 100. */
public final class Scorer {
    private static final int POINTS = 48, SLICES = 6, BANDS = 16, WINDOW = 1024;

    public static double score(float[] target, float[] mine) {
        float[] a = trim(target), b = trim(mine);
        if (a.length == 0 || b.length == 0 || peak(mine) < 0.03f) return 0;
        double shape = cosine(envelope(a), envelope(b));
        double tone = cosine(spectrum(a), spectrum(b));
        double length = Math.min(a.length, b.length) / (double) Math.max(a.length, b.length);
        double s = 0.4 * clamp((shape - 0.5) / 0.45) + 0.4 * clamp((tone - 0.4) / 0.5)
                + 0.2 * clamp(length / 0.8);
        return 100 * s;
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static float peak(float[] s) {
        float p = 0;
        for (float v : s) p = Math.max(p, Math.abs(v));
        return p;
    }

    /** Cuts leading and trailing silence, relative to the loudest point. */
    static float[] trim(float[] s) {
        float limit = peak(s) * 0.1f;
        if (limit <= 0) return new float[0];
        int start = 0, end = s.length;
        while (start < end && Math.abs(s[start]) < limit) start++;
        while (end > start && Math.abs(s[end - 1]) < limit) end--;
        return Arrays.copyOfRange(s, start, end);
    }

    private static double[] envelope(float[] s) {
        double[] e = new double[POINTS];
        for (int i = 0; i < POINTS; i++) {
            int from = (int) ((long) i * s.length / POINTS);
            int to = Math.max(from + 1, (int) ((long) (i + 1) * s.length / POINTS));
            double sum = 0;
            for (int j = from; j < to && j < s.length; j++) sum += s[j] * s[j];
            e[i] = Math.sqrt(sum / (to - from));
        }
        return e;
    }

    /** Log-spaced Goertzel band levels for a few slices of the sound. */
    private static double[] spectrum(float[] s) {
        double[] out = new double[SLICES * BANDS];
        for (int slice = 0; slice < SLICES; slice++) {
            int centre = (int) ((slice + 0.5) * s.length / SLICES);
            int from = Math.max(0, centre - WINDOW / 2);
            double max = 1e-9;
            for (int band = 0; band < BANDS; band++) {
                double freq = 100 * Math.pow(80, band / (BANDS - 1.0));
                double coeff = 2 * Math.cos(2 * Math.PI * freq / Audio.RATE), q1 = 0, q2 = 0;
                for (int i = 0; i < WINDOW && from + i < s.length; i++) {
                    double hann = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / (WINDOW - 1));
                    double q0 = coeff * q1 - q2 + s[from + i] * hann;
                    q2 = q1;
                    q1 = q0;
                }
                double mag = Math.sqrt(Math.max(0, q1 * q1 + q2 * q2 - coeff * q1 * q2));
                out[slice * BANDS + band] = mag;
                max = Math.max(max, mag);
            }
            for (int band = 0; band < BANDS; band++) {
                out[slice * BANDS + band] = Math.sqrt(out[slice * BANDS + band] / max);
            }
        }
        return out;
    }

    private static double cosine(double[] a, double[] b) {
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        return na == 0 || nb == 0 ? 0 : dot / Math.sqrt(na * nb);
    }
}
