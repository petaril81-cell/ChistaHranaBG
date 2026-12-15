package bg.chistahrana.app;

/** Подготвя снимка за разчитане: изравнява светлината и изостря буквите. */
final class Enhance {
    private Enhance() { }

    /** Приема и връща пиксели ARGB; резултатът е черно-бял. */
    static int[] apply(int[] pixels, int width, int height) {
        float[] gray = new float[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            gray[i] = ((p >> 16 & 255) * 299 + (p >> 8 & 255) * 587 + (p & 255) * 114) / 1000f;
        }
        int side = Math.max(width, height);
        float[] light = blur(gray, width, height, Math.max(8, side / 38));
        for (int i = 0; i < gray.length; i++) gray[i] = Math.min(255, gray[i] / Math.max(1, light[i]) * 200);
        int radius = Math.max(1, side / 260);
        float[] soft = blur(blur(gray, width, height, radius), width, height, radius);
        int[] result = new int[pixels.length];
        for (int i = 0; i < gray.length; i++) {
            int v = Math.max(0, Math.min(255, Math.round(gray[i] + 2.5f * (gray[i] - soft[i]))));
            result[i] = 0xFF000000 | v << 16 | v << 8 | v;
        }
        return result;
    }

    /** Средна стойност в квадрат около всеки пиксел. */
    private static float[] blur(float[] source, int width, int height, int radius) {
        float[] rows = new float[source.length];
        for (int y = 0; y < height; y++) line(source, rows, y * width, 1, width, radius);
        float[] result = new float[source.length];
        for (int x = 0; x < width; x++) line(rows, result, x, width, height, radius);
        return result;
    }

    private static void line(float[] from, float[] to, int start, int step, int length, int radius) {
        double sum = 0;
        int count = 0;
        for (int i = 0; i < Math.min(radius, length); i++) { sum += from[start + i * step]; count++; }
        for (int i = 0; i < length; i++) {
            if (i + radius < length) { sum += from[start + (i + radius) * step]; count++; }
            if (i - radius - 1 >= 0) { sum -= from[start + (i - radius - 1) * step]; count--; }
            to[start + i * step] = (float) (sum / count);
        }
    }
}
