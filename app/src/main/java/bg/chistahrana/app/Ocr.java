package bg.chistahrana.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

/**
 * Разчита текст от снимка с моделите PP-OCRv5 (Apache 2.0): първият намира редовете, вторият ги чете.
 * Работи с обикновени масиви, без Android, за да може да се проверява и извън телефона.
 */
final class Ocr {
    /** Невронен модел: вход с дадени размери, изход като плосък масив; размерите му се записват в shape. */
    interface Model {
        float[] run(float[] input, long[] inputShape, long[] shape) throws Exception;
    }

    /** Първо се намира къде има текст на умалена снимка, после само там се търси в подходящ размер. */
    private static final int FIRST_SIDE = 1152;
    private static final double CLOSE_HEIGHT = 30;
    private static final double CLOSE_PIXELS = 2200000;
    private static final int LINE_HEIGHT = 48;
    private static final int MAX_LINE_WIDTH = 4800;

    /** Ред от текст: център, посока на писане и размери в пиксели от снимката. */
    private static final class Line {
        /** Над 1 разтегля текста настрани: тясно изписаните запетаи тогава се виждат. */
        double stretch = 1;
        double x;
        double y;
        double ux;
        double uy;
        double width;
        double height;
        /** Място в завъртяната координатна система, в която редовете са хоризонтални. */
        double left;
        double top;
        String text = "";
        double confidence;
        /** Отклонение на реда от правата линия на равни стъпки по дължината му; null при прав ред. */
        double[] bend;
        double bendX;
        double bendY;

        /** Отклонението на разстояние u от средата, според посоката, в която се чете редът. */
        double offset(double u) {
            if (bend == null) return 0;
            double sign = ux * bendX + uy * bendY < 0 ? -1 : 1;
            double place = Math.max(0, Math.min(bend.length - 1, (sign * u / width + 0.5) * bend.length - 0.5));
            int i = Math.min(bend.length - 2, (int) place);
            return sign * (bend[i] + (bend[i + 1] - bend[i]) * (place - i));
        }

        void turn(double x, double y) {
            double side = width;
            width = height;
            height = side;
            ux = x;
            uy = y;
        }
    }

    private final Model detector;
    private final Model cyrillic;
    private final Model latin;
    private final String[] cyrillicLetters;
    private final String[] latinLetters;
    private ExecutorService threads;
    private int[] pixels;
    private int width;
    private int height;

    Ocr(Model detector, Model cyrillic, String[] cyrillicLetters, Model latin, String[] latinLetters) {
        this.detector = detector;
        this.cyrillic = cyrillic;
        this.latin = latin;
        this.cyrillicLetters = cyrillicLetters;
        this.latinLetters = latinLetters;
    }

    /** Казва кога прочетеното дотук съдържа целия списък със съставки, за да не се чете останалото. */
    interface Guide {
        /** Има ли в текста заглавие „Съставки“ на някой език. */
        boolean started(String text);

        /** Има ли заглавие на списък със съставки. */
        boolean ingredients(String text);

        /** Прочетен ли е списъкът докрай. */
        boolean finished(String text);

        /** Колко от петте нужни хранителни стойности са прочетени. */
        int values(Result result);

        /** Има ли на снимката хранителни стойности. */
        boolean nutrition(String text);

        /** Започват ли хранителни стойности, които още не са прочетени. */
        boolean sentence(String text);
    }

    /** Знак пред ред, който е разчетен несигурно. */
    static final char UNCLEAR = '\uFFFD';

    static final class Result {
        /** Текстът по карета, разделени с празен ред. */
        String blocks = "";
        /** Текстът ред по ред през цялата ширина, за таблицата с хранителните стойности. */
        String rows = "";
        /** Всяко прочетено парче с мястото му, за да се свържат числата в таблица с надписите им. */
        final List<Cell> cells = new ArrayList<>();
        /** Хранителните стойности по реда в Table; null, ако няма таблица. */
        double[] table;
    }

    static final class Cell {
        final String text;
        final double confidence;
        /** Център, посока на писане и размери в пиксели от снимката. */
        final double x;
        final double y;
        final double ux;
        final double uy;
        final double width;
        final double height;

        private Cell(Line line) {
            text = line.text;
            confidence = line.confidence;
            x = line.x;
            y = line.y;
            ux = line.ux;
            uy = line.uy;
            width = line.width;
            height = line.height;
        }
    }

    Result read(int[] pixels, int width, int height, Guide guide, ExecutorService threads) throws Exception {
        this.pixels = pixels;
        this.width = width;
        this.height = height;
        this.threads = threads;
        try {
            List<Line> first = detect(0, 0, width, height, Math.min(1, FIRST_SIDE / (double) Math.max(width, height)), false);
            if (sideways(first) && turn()) {
                // Късите числа в таблица се намират по-добре, когато редовете са хоризонтални.
                width = this.width;
                height = this.height;
                first = detect(0, 0, width, height, Math.min(1, FIRST_SIDE / (double) Math.max(width, height)), false);
            }
            List<Line> text = textOnly(first);
            if (text.isEmpty()) text = textOnly(detect(0, 0, width, height, Math.min(1, FIRST_SIDE / (double) Math.max(width, height)), true));
            if (text.isEmpty()) return new Result();
            Attempt best = attempt(text, guide, false);
            best.result.table = Table.read(best.result.cells, this::probe);
            if (best.result.table != null && !best.ingredients) return best.result;
            if (!best.found || best.weak()) {
                // При сянка, отблясък или слаб контраст се опитва още веднъж с изравнена светлина.
                Attempt second = attempt(text, guide, true);
                double[] table = best.result.table;
                if (table == null) table = Table.read(second.result.cells, this::probe);
                if (second.found && !best.found || second.found == best.found && second.amount() > best.amount() * 1.02) best = second;
                best.result.table = table;
            } else if (guide.nutrition(best.result.rows)) {
                int values = guide.values(best.result);
                if (values < 5) {
                    // Съставките са ясни, но в стойностите има пропуски: второто търсене намира други редове.
                    Attempt second = attempt(text, guide, true);
                    second.result.table = Table.read(second.result.cells, this::probe);
                    if (guide.values(second.result) > values) {
                        best.result.table = second.result.table;
                        best.result.rows = second.result.rows;
                        best.result.cells.clear();
                        best.result.cells.addAll(second.result.cells);
                    }
                }
            }
            return best.result;
        } finally {
            this.pixels = null;
        }
    }

    private static boolean sideways(List<Line> lines) {
        double across = 0;
        double along = 0;
        for (Line line : lines) {
            if (line.width < 3 * line.height) continue;
            if (Math.abs(line.uy) > Math.abs(line.ux)) across += line.width;
            else along += line.width;
        }
        return across > 2 * along;
    }

    /** Завърта снимката на 90°; без достатъчно памет тя остава, както е. */
    private boolean turn() {
        int[] turned;
        try {
            turned = new int[pixels.length];
        } catch (OutOfMemoryError e) {
            return false;
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) turned[(width - 1 - x) * height + y] = pixels[y * width + x];
        }
        pixels = turned;
        int side = width;
        width = height;
        height = side;
        return true;
    }

    private static final class Attempt {
        final Result result = new Result();
        /** Редовете от карето със съставките или всички прочетени, ако няма такова. */
        List<Line> lines = new ArrayList<>();
        boolean found;
        /** Има ли заглавие „Съставки“, а не само таблица. */
        boolean ingredients;

        double amount() {
            return Ocr.amount(lines);
        }

        boolean weak() {
            double all = 0;
            for (Line line : lines) all += Math.max(line.text.length(), line.width / line.height);
            return lines.isEmpty() || amount() < 0.6 * all;
        }
    }

    private Attempt attempt(List<Line> rough, Guide guide, boolean evenLight) throws Exception {
        Attempt attempt = new Attempt();
        List<Line> lines = closer(rough, evenLight);
        align(lines);
        int[] block = blocks(lines);
        List<List<List<Line>>> all = new ArrayList<>();
        final List<Double> sizes = new ArrayList<>();
        for (int b = 0; b < block.length; b++) {
            List<Line> own = new ArrayList<>();
            double size = 0;
            for (int i = 0; i < block.length; i++) {
                if (block[i] != b) continue;
                own.add(lines.get(i));
                size += lines.get(i).width / lines.get(i).height;
            }
            if (size < 4) continue;
            int place = 0;
            while (place < sizes.size() && sizes.get(place) >= size) place++;
            sizes.add(place, size);
            all.add(place, rows(own));
        }
        List<Line> seen = new ArrayList<>();
        StringBuilder blocks = new StringBuilder();
        boolean finished = false;
        for (List<List<Line>> rows : all) {
            StringBuilder text = new StringBuilder();
            List<Line> own = new ArrayList<>();
            for (int at = 0; at < rows.size() && !finished; ) {
                // Редовете се четат на малки групи, за да се спре веднага след края на списъка.
                List<Line> group = new ArrayList<>();
                int end = at;
                while (end < rows.size() && group.size() < 4) group.addAll(rows.get(end++));
                recognizeAll(group);
                for (; at < end; at++) {
                    if (text.length() > 0) text.append('\n');
                    text.append(rowText(rows.get(at)));
                }
                own.addAll(group);
                finished = guide.finished(text.toString());
            }
            seen.addAll(own);
            if (blocks.length() > 0) blocks.append("\n\n");
            blocks.append(text);
            if (!attempt.found && guide.started(text.toString())) {
                attempt.found = true;
                attempt.lines = own;
            }
            if (finished) {
                attempt.lines = own;
                break;
            }
            if (seen.size() > 90) break;
        }
        if (finished) {
            // Таблицата с хранителните стойности е от къси редове; чете се, само ако е малка.
            List<Line> rest = new ArrayList<>();
            for (Line line : lines) if (!seen.contains(line) && line.width < 18 * line.height && line.width > 0.8 * line.height) rest.add(line);
            if (rest.size() <= 40) {
                recognizeAll(rest);
                seen.addAll(rest);
            }
            if (guide.sentence(text(seen))) {
                // Стойностите са изписани в изречение: и дългите редове под списъка са нужни.
                List<Line> wide = new ArrayList<>();
                for (Line line : lines) if (!seen.contains(line) && line.width >= 18 * line.height) wide.add(line);
                if (wide.size() <= 20) {
                    recognizeAll(wide);
                    seen.addAll(wide);
                }
            }
        }
        if (!finished && guide.nutrition(text(seen))) {
            // Числата вдясно на таблицата често са отделни малки парчета, особено на извита опаковка.
            List<Line> rest = new ArrayList<>();
            for (Line line : lines) if (!seen.contains(line) && line.width < 8 * line.height && line.width > 0.5 * line.height) rest.add(line);
            if (rest.size() <= 40) {
                recognizeAll(rest);
                seen.addAll(rest);
            }
        }
        if (!attempt.found) attempt.lines = seen;
        attempt.result.blocks = blocks.toString();
        attempt.ingredients = guide.ingredients(attempt.result.blocks);
        StringBuilder table = new StringBuilder();
        for (List<Line> row : rows(seen)) table.append(rowText(row)).append('\n');
        attempt.result.rows = table.toString();
        for (Line line : seen) attempt.result.cells.add(new Cell(line));
        return attempt;
    }

    private Cell probe(double x, double y, double ux, double uy, double width, double height, boolean enhance) throws Exception {
        Line line = new Line();
        line.x = x;
        line.y = y;
        line.ux = ux;
        line.uy = uy;
        line.width = width;
        line.height = height;
        recognize(line, enhance, 0);
        if (line.text.trim().matches("\\d{2}\\s?[gг9]")) {
            // „1,3g“ в тесен шрифт се чете като „13g“: разтеглен, текстът показва запетаята.
            String text = line.text;
            double confidence = line.confidence;
            line.stretch = 1.7;
            recognize(line, enhance, 0);
            String digits = line.text.replaceAll("[^\\d]", "");
            if (!line.text.matches(".*\\d[.,]\\d.*") || !text.replaceAll("[^\\d]", "").startsWith(digits.substring(0, Math.min(2, digits.length())))) {
                line.text = text;
                line.confidence = confidence;
            }
        }
        return new Cell(line);
    }

    private void recognizeAll(List<Line> lines) throws Exception {
        List<Future<?>> tasks = new ArrayList<>();
        for (Line line : lines) {
            tasks.add(threads.submit(() -> {
                recognize(line, false, 0);
                // Под 0,5 обикновено е друга азбука или шарка: второто четене само бави.
                if (line.confidence >= 0.9 || line.confidence < 0.5) return null;
                String text = line.text;
                double confidence = line.confidence;
                recognize(line, true, 0);
                if (line.confidence <= confidence) {
                    line.text = text;
                    line.confidence = confidence;
                }
                return null;
            }));
        }
        for (Future<?> task : tasks) task.get();
    }

    /** Оставя каретата с истински редове: шарка на плат или маса дава само дребни петна. */
    private static List<Line> textOnly(List<Line> lines) {
        for (Line line : lines) {
            line.left = line.x - (Math.abs(line.ux) * line.width + Math.abs(line.uy) * line.height) / 2;
            line.top = line.y - (Math.abs(line.uy) * line.width + Math.abs(line.ux) * line.height) / 2;
        }
        List<Line> text = new ArrayList<>();
        double most = 0;
        for (Line line : lines) most = Math.max(most, line.width / line.height);
        // Всичко, което е близо до дълъг ред, се пази.
        List<Line> longLines = new ArrayList<>();
        for (Line line : lines) if (line.width / line.height >= Math.min(5, most * 0.6)) longLines.add(line);
        // Таблица има къси числа далеч встрани от надписа, затова по дължина се търси до още един обхват на дългите редове.
        double[] from = new double[longLines.size()];
        double[] to = new double[longLines.size()];
        for (int i = 0; i < from.length; i++) {
            Line other = longLines.get(i);
            for (Line line : longLines) {
                double along = (line.x - other.x) * other.ux + (line.y - other.y) * other.uy;
                double half = Math.abs(line.ux * other.ux + line.uy * other.uy) * line.width / 2;
                from[i] = Math.min(from[i], along - half);
                to[i] = Math.max(to[i], along + half);
            }
        }
        for (Line line : lines) {
            for (int i = 0; i < from.length; i++) {
                Line other = longLines.get(i);
                double reach = other.height * 4;
                double dx = line.x - other.x;
                double dy = line.y - other.y;
                double along = dx * other.ux + dy * other.uy;
                double span = line.width > 1.3 * line.height ? to[i] - from[i] : 0;
                boolean close = along > from[i] - reach - span && along < to[i] + reach + span
                        && Math.abs(-dx * other.uy + dy * other.ux) < other.height / 2 + reach;
                if (!close || line.height > 2.5 * other.height || other.height > 2.5 * line.height) continue;
                text.add(line);
                break;
            }
        }
        return text;
    }

    /** Колко текст е разчетен сигурно. */
    private static double amount(List<Line> lines) {
        double sum = 0;
        for (Line line : lines) if (line.confidence >= 0.8) sum += line.text.length() * line.confidence;
        return sum;
    }

    // ---------- Намиране на редовете ----------

    /** Търси още веднъж само в частта с текст, в размер, при който редовете са най-четливи за модела. */
    private List<Line> closer(List<Line> lines, boolean evenLight) throws Exception {
        double[] heights = new double[lines.size()];
        double x0 = width;
        double y0 = height;
        double x1 = 0;
        double y1 = 0;
        for (int i = 0; i < heights.length; i++) {
            Line line = lines.get(i);
            heights[i] = line.height;
            double halfX = (Math.abs(line.ux) * line.width + Math.abs(line.uy) * line.height) / 2 + line.height;
            double halfY = (Math.abs(line.uy) * line.width + Math.abs(line.ux) * line.height) / 2 + line.height;
            x0 = Math.min(x0, line.x - halfX);
            x1 = Math.max(x1, line.x + halfX);
            y0 = Math.min(y0, line.y - halfY);
            y1 = Math.max(y1, line.y + halfY);
        }
        Arrays.sort(heights);
        double before = Math.min(1, FIRST_SIDE / (double) Math.max(width, height));
        int left = (int) Math.max(0, x0);
        int top = (int) Math.max(0, y0);
        int w = (int) Math.min(width, x1) - left;
        int h = (int) Math.min(height, y1) - top;
        double after = Math.min(Math.min(1.6, CLOSE_HEIGHT / heights[heights.length / 3]), Math.sqrt(CLOSE_PIXELS / ((double) w * h)));
        if (!evenLight && after < before * 1.15) return lines;
        List<Line> found = detect(left, top, w, h, Math.max(after, before), evenLight);
        return found.isEmpty() ? lines : found;
    }

    private List<Line> detect(int left, int top, int areaWidth, int areaHeight, double scale, boolean evenLight) throws Exception {
        int w = Math.max(32, (int) Math.round(areaWidth * scale / 32) * 32);
        int h = Math.max(32, (int) Math.round(areaHeight * scale / 32) * 32);
        double stepX = areaWidth / (double) w;
        double stepY = areaHeight / (double) h;
        float[] input = shrink(left, top, w, h, stepX, stepY);
        if (evenLight) evenLight(input, w, h);
        float[] map = detector.run(input, new long[]{1, 3, h, w}, new long[4]);
        List<Line> lines = new ArrayList<>();
        boolean[] seen = new boolean[w * h];
        int[] stack = new int[w * h];
        for (int start = 0; start < w * h; start++) {
            if (seen[start] || map[start] <= 0.3f) continue;
            int count = 1;
            double sum = 0;
            stack[0] = start;
            seen[start] = true;
            // Всички точки от петното остават в stack[0..count).
            for (int i = 0; i < count; i++) {
                int at = stack[i];
                sum += map[at];
                int x = at % w;
                int y = at / w;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx;
                        int ny = y + dy;
                        if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                        int next = ny * w + nx;
                        if (seen[next] || map[next] <= 0.3f) continue;
                        seen[next] = true;
                        stack[count++] = next;
                    }
                }
            }
            if (count < 12 || sum / count < 0.5) continue;
            List<double[]> points = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                int x = stack[i] % w;
                int y = stack[i] / w;
                boolean inside = x > 0 && y > 0 && x < w - 1 && y < h - 1 && map[stack[i] - 1] > 0.3f
                        && map[stack[i] + 1] > 0.3f && map[stack[i] - w] > 0.3f && map[stack[i] + w] > 0.3f;
                if (!inside) points.add(new double[]{left + (x + 0.5) * stepX, top + (y + 0.5) * stepY});
            }
            Line line = box(points);
            if (line == null) continue;
            line.width += stepX;
            line.height += stepY;
            bend(line, stack, count, w, left, top, stepX, stepY);
            // Моделът намира само сърцевината на реда, затова правоъгълникът се разширява.
            double grow = line.width * line.height * 1.6 / (2 * (line.width + line.height));
            line.width += 2 * grow;
            line.height += 2 * grow;
            if (line.height >= 6) lines.add(line);
        }
        return lines;
    }

    /** Бързо намаляване за търсенето на редове: средно от няколко точки за всеки цвят. */
    private float[] shrink(int left, int top, int w, int h, double stepX, double stepY) {
        float[] mean = {0.406f, 0.456f, 0.485f};
        float[] deviation = {0.225f, 0.224f, 0.229f};
        float[] input = new float[3 * w * h];
        int nx = Math.max(2, Math.min(3, (int) Math.round(stepX)));
        int ny = Math.max(2, Math.min(3, (int) Math.round(stepY)));
        int[] columns = new int[w * nx];
        for (int i = 0; i < columns.length; i++) columns[i] = Math.min(width - 1, left + (int) ((i + 0.5) * stepX / nx));
        float part = 1f / (255 * nx * ny);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int blue = 0;
                int green = 0;
                int red = 0;
                for (int j = 0; j < ny; j++) {
                    int row = Math.min(height - 1, top + (int) ((y * ny + j + 0.5) * stepY / ny)) * width;
                    for (int i = 0; i < nx; i++) {
                        int pixel = pixels[row + columns[x * nx + i]];
                        blue += pixel & 255;
                        green += pixel >> 8 & 255;
                        red += pixel >> 16 & 255;
                    }
                }
                int at = y * w + x;
                input[at] = (blue * part - mean[0]) / deviation[0];
                input[w * h + at] = (green * part - mean[1]) / deviation[1];
                input[2 * w * h + at] = (red * part - mean[2]) / deviation[2];
            }
        }
        return input;
    }

    /** Изравнява светлината и контраста спрямо околността на всяка точка. */
    private static void evenLight(float[] input, int w, int h) {
        int radius = Math.max(12, Math.max(w, h) / 40);
        int size = w * h;
        double[] sum = new double[(w + 1) * (h + 1)];
        double[] squares = new double[(w + 1) * (h + 1)];
        for (int y = 0; y < h; y++) {
            double row = 0;
            double rowSquares = 0;
            for (int x = 0; x < w; x++) {
                int at = y * w + x;
                double gray = (input[at] + input[size + at] + input[2 * size + at]) / 3;
                row += gray;
                rowSquares += gray * gray;
                sum[(y + 1) * (w + 1) + x + 1] = sum[y * (w + 1) + x + 1] + row;
                squares[(y + 1) * (w + 1) + x + 1] = squares[y * (w + 1) + x + 1] + rowSquares;
            }
        }
        for (int y = 0; y < h; y++) {
            int y0 = Math.max(0, y - radius) * (w + 1);
            int y1 = Math.min(h, y + radius + 1) * (w + 1);
            for (int x = 0; x < w; x++) {
                int x0 = Math.max(0, x - radius);
                int x1 = Math.min(w, x + radius + 1);
                double count = (x1 - x0) * (double) ((y1 - y0) / (w + 1));
                double mean = (sum[y1 + x1] - sum[y0 + x1] - sum[y1 + x0] + sum[y0 + x0]) / count;
                double square = (squares[y1 + x1] - squares[y0 + x1] - squares[y1 + x0] + squares[y0 + x0]) / count;
                double deviation = Math.sqrt(Math.max(0, square - mean * mean));
                int at = y * w + x;
                double gray = (input[at] + input[size + at] + input[2 * size + at]) / 3;
                float value = (float) Math.max(-2.1, Math.min(2.4, 0.5 + (gray - mean) / (deviation + 0.12)));
                input[at] = input[size + at] = input[2 * size + at] = value;
            }
        }
    }

    /** На огъната опаковка редът е дъга: намира средната му линия и истинската му височина. */
    private static void bend(Line line, int[] stack, int count, int w, int left, int top, double stepX, double stepY) {
        double thick = count * stepX * stepY / line.width;
        int parts = (int) Math.min(40, line.width / (2 * thick));
        if (parts < 4) return;
        double[] sum = new double[parts];
        int[] size = new int[parts];
        for (int i = 0; i < count; i++) {
            double x = left + (stack[i] % w + 0.5) * stepX - line.x;
            double y = top + (stack[i] / w + 0.5) * stepY - line.y;
            int part = (int) Math.max(0, Math.min(parts - 1, ((x * line.ux + y * line.uy) / line.width + 0.5) * parts));
            sum[part] += -x * line.uy + y * line.ux;
            size[part]++;
        }
        double[] middle = new double[parts];
        for (int i = 0; i < parts; i++) {
            if (size[i] == 0) return;
            middle[i] = sum[i] / size[i];
        }
        double[] smooth = new double[parts];
        double least = Double.MAX_VALUE;
        double most = -Double.MAX_VALUE;
        for (int i = 0; i < parts; i++) {
            double before = middle[Math.max(0, i - 1)];
            double after = middle[Math.min(parts - 1, i + 1)];
            smooth[i] = (before + middle[i] + after) / 3;
            least = Math.min(least, smooth[i]);
            most = Math.max(most, smooth[i]);
        }
        if (most - least < 0.15 * thick) return;
        line.bend = smooth;
        line.bendX = line.ux;
        line.bendY = line.uy;
        line.height = Math.min(line.height, thick * 1.1);
    }

    /** Най-малкият правоъгълник около точките; width е дългата му страна. */
    private static Line box(List<double[]> points) {
        List<double[]> hull = hull(points);
        if (hull.size() < 3) return null;
        Line best = null;
        for (int i = 0; i < hull.size(); i++) {
            double[] a = hull.get(i);
            double[] b = hull.get((i + 1) % hull.size());
            double length = Math.hypot(b[0] - a[0], b[1] - a[1]);
            if (length == 0) continue;
            double ux = (b[0] - a[0]) / length;
            double uy = (b[1] - a[1]) / length;
            double minU = Double.MAX_VALUE;
            double maxU = -Double.MAX_VALUE;
            double minV = Double.MAX_VALUE;
            double maxV = -Double.MAX_VALUE;
            for (double[] p : hull) {
                double u = p[0] * ux + p[1] * uy;
                double v = -p[0] * uy + p[1] * ux;
                minU = Math.min(minU, u);
                maxU = Math.max(maxU, u);
                minV = Math.min(minV, v);
                maxV = Math.max(maxV, v);
            }
            if (best != null && (maxU - minU) * (maxV - minV) >= best.width * best.height) continue;
            best = new Line();
            double u = (minU + maxU) / 2;
            double v = (minV + maxV) / 2;
            best.x = u * ux - v * uy;
            best.y = u * uy + v * ux;
            best.width = maxU - minU;
            best.height = maxV - minV;
            best.ux = ux;
            best.uy = uy;
        }
        if (best != null && best.width < best.height) best.turn(-best.uy, best.ux);
        return best;
    }

    private static List<double[]> hull(List<double[]> points) {
        Collections.sort(points, (a, b) -> a[0] != b[0] ? Double.compare(a[0], b[0]) : Double.compare(a[1], b[1]));
        List<double[]> hull = new ArrayList<>();
        for (int pass = 0; pass < 2; pass++) {
            int base = hull.size();
            for (double[] p : points) {
                while (hull.size() >= base + 2) {
                    double[] a = hull.get(hull.size() - 2);
                    double[] b = hull.get(hull.size() - 1);
                    if ((b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0]) > 0) break;
                    hull.remove(hull.size() - 1);
                }
                hull.add(p);
            }
            hull.remove(hull.size() - 1);
            Collections.reverse(points);
        }
        return hull;
    }

    // ---------- Посока на текста ----------

    /** Намира общата посока на редовете, включително при снимка настрани или с главата надолу. */
    private void align(List<Line> lines) throws Exception {
        // Удвоеният ъгъл не зависи от това в коя от двете посоки сочи правоъгълникът.
        double cos = 0;
        double sin = 0;
        for (Line line : lines) {
            double weight = line.width * (line.width / line.height - 1);
            cos += weight * (line.ux * line.ux - line.uy * line.uy);
            sin += weight * 2 * line.ux * line.uy;
        }
        double angle = Math.atan2(sin, cos) / 2;
        double dx = Math.cos(angle);
        double dy = Math.sin(angle);
        for (Line line : lines) {
            // Къс надпис може да е по-висок, отколкото широк.
            if (Math.abs(line.ux * dx + line.uy * dy) < 0.7) line.turn(-line.uy, line.ux);
            if (line.ux * dx + line.uy * dy < 0) {
                line.ux = -line.ux;
                line.uy = -line.uy;
            }
        }
        List<Line> longest = new ArrayList<>(lines);
        Collections.sort(longest, (a, b) -> Double.compare(b.width / b.height, a.width / a.height));
        double forward = 0;
        double backward = 0;
        for (Line line : longest.subList(0, Math.min(3, longest.size()))) {
            // Средната част от реда стига, за да се види накъде е обърнат.
            recognize(line, false, 12);
            forward += line.confidence * line.text.length();
            line.ux = -line.ux;
            line.uy = -line.uy;
            recognize(line, false, 12);
            backward += line.confidence * line.text.length();
            line.ux = -line.ux;
            line.uy = -line.uy;
        }
        if (backward > forward) {
            dx = -dx;
            dy = -dy;
        }
        for (Line line : lines) {
            if (backward > forward) {
                line.ux = -line.ux;
                line.uy = -line.uy;
            }
            line.left = line.x * dx + line.y * dy - line.width / 2;
            line.top = -line.x * dy + line.y * dx - line.height / 2;
        }
    }

    // ---------- Четене ----------

    /** При enhance контрастът се опъва, а ръбовете се изострят. part > 0 чете само средата: толкова височини на реда. */
    private void recognize(Line line, boolean enhance, int part) throws Exception {
        double length = part > 0 ? Math.min(line.width, part * line.height) : line.width;
        int w = (int) Math.max(16, Math.min(MAX_LINE_WIDTH, Math.round(length * LINE_HEIGHT / line.height * line.stretch)));
        double stepX = length / w;
        double stepY = line.height / LINE_HEIGHT;
        double[] bends = new double[w];
        for (int x = 0; x < w; x++) bends[x] = line.offset((x + 0.5 - w / 2.0) * stepX);
        float[] input = new float[3 * LINE_HEIGHT * w];
        float[] color = new float[3];
        for (int y = 0; y < LINE_HEIGHT; y++) {
            for (int x = 0; x < w; x++) {
                double u = (x + 0.5 - w / 2.0) * stepX;
                double v = (y + 0.5 - LINE_HEIGHT / 2.0) * stepY + bends[x];
                sample(line.x + u * line.ux - v * line.uy - 0.5, line.y + u * line.uy + v * line.ux - 0.5,
                        stepX, stepY, line.ux, line.uy, color);
                for (int c = 0; c < 3; c++) input[(c * LINE_HEIGHT + y) * w + x] = color[c] / 127.5f - 1;
            }
        }
        if (enhance) input = enhance(input, w);
        long[] size = {1, 3, LINE_HEIGHT, w};
        decode(line, cyrillic, cyrillicLetters, input, size);
        if (line.text.length() > 5 && !line.text.matches("(?s).*\\p{IsCyrillic}.*")) {
            String text = line.text;
            double confidence = line.confidence;
            decode(line, latin, latinLetters, input, size);
            if (line.confidence < confidence) {
                line.text = text;
                line.confidence = confidence;
            }
        }
    }

    private static float[] enhance(float[] input, int w) {
        int size = LINE_HEIGHT * w;
        float[] gray = new float[size];
        for (int i = 0; i < size; i++) gray[i] = (input[i] + input[size + i] + input[2 * size + i]) / 3;
        float[] sharp = new float[size];
        for (int y = 0; y < LINE_HEIGHT; y++) {
            for (int x = 0; x < w; x++) {
                float sum = 0;
                for (int dy = -2; dy <= 2; dy++) {
                    int row = Math.max(0, Math.min(LINE_HEIGHT - 1, y + dy)) * w;
                    for (int dx = -2; dx <= 2; dx++) sum += gray[row + Math.max(0, Math.min(w - 1, x + dx))];
                }
                sharp[y * w + x] = gray[y * w + x] * 2.2f - sum / 25 * 1.2f;
            }
        }
        // Контрастът се изравнява на участъци, защото по дългия ред светлината се мени.
        float[] output = new float[3 * size];
        int half = 2 * LINE_HEIGHT;
        float[] low = new float[w];
        float[] high = new float[w];
        for (int x = 0; x < w; x++) {
            low[x] = Float.MAX_VALUE;
            high[x] = -Float.MAX_VALUE;
            for (int y = 4; y < LINE_HEIGHT - 4; y++) {
                low[x] = Math.min(low[x], sharp[y * w + x]);
                high[x] = Math.max(high[x], sharp[y * w + x]);
            }
        }
        for (int x = 0; x < w; x++) {
            float least = Float.MAX_VALUE;
            float most = -Float.MAX_VALUE;
            for (int i = Math.max(0, x - half); i < Math.min(w, x + half); i++) {
                least = Math.min(least, low[i]);
                most = Math.max(most, high[i]);
            }
            float range = Math.max(0.15f, most - least);
            for (int y = 0; y < LINE_HEIGHT; y++) {
                float value = Math.max(-1, Math.min(1, (sharp[y * w + x] - least) / range * 2 - 1));
                for (int c = 0; c < 3; c++) output[c * size + y * w + x] = value;
            }
        }
        return output;
    }

    private static void decode(Line line, Model model, String[] letters, float[] input, long[] size) throws Exception {
        long[] shape = new long[3];
        float[] output = model.run(input, size, shape);
        int steps = (int) shape[1];
        int classes = (int) shape[2];
        StringBuilder text = new StringBuilder();
        double sum = 0;
        int count = 0;
        int previous = 0;
        for (int step = 0; step < steps; step++) {
            int best = 0;
            for (int i = 1; i < classes; i++) {
                if (output[step * classes + i] > output[step * classes + best]) best = i;
            }
            // Клас 0 е „няма знак“, последният е интервал.
            if (best != 0 && best != previous) {
                text.append(best <= letters.length ? letters[best - 1] : " ");
                sum += output[step * classes + best];
                count++;
            }
            previous = best;
        }
        line.text = text.toString().trim();
        line.confidence = count == 0 ? 0 : sum / count;
    }

    /** Цветът (B, G, R) в точката; при намаляване осреднява няколко съседни точки. */
    private void sample(double x, double y, double stepX, double stepY, double ux, double uy, float[] color) {
        int nx = Math.max(1, Math.min(4, (int) Math.round(stepX)));
        int ny = Math.max(1, Math.min(4, (int) Math.round(stepY)));
        color[0] = color[1] = color[2] = 0;
        for (int j = 0; j < ny; j++) {
            for (int i = 0; i < nx; i++) {
                double u = ((i + 0.5) / nx - 0.5) * stepX;
                double v = ((j + 0.5) / ny - 0.5) * stepY;
                point(x + u * ux - v * uy, y + u * uy + v * ux, 1f / (nx * ny), color);
            }
        }
    }

    private void point(double x, double y, float weight, float[] color) {
        x = Math.max(0, Math.min(width - 1, x));
        y = Math.max(0, Math.min(height - 1, y));
        int x0 = (int) x;
        int y0 = (int) y;
        int x1 = Math.min(width - 1, x0 + 1);
        int y1 = Math.min(height - 1, y0 + 1);
        float fx = (float) (x - x0);
        float fy = (float) (y - y0);
        add(pixels[y0 * width + x0], weight * (1 - fx) * (1 - fy), color);
        add(pixels[y0 * width + x1], weight * fx * (1 - fy), color);
        add(pixels[y1 * width + x0], weight * (1 - fx) * fy, color);
        add(pixels[y1 * width + x1], weight * fx * fy, color);
    }

    private static void add(int pixel, float weight, float[] color) {
        color[0] += weight * (pixel & 255);
        color[1] += weight * (pixel >> 8 & 255);
        color[2] += weight * (pixel >> 16 & 255);
    }

    // ---------- Подреждане ----------

    /** Събира съседните редове в карета, за да не се смесят две колони. Връща номера на карето за всеки ред. */
    private static int[] blocks(List<Line> lines) {
        Collections.sort(lines, (a, b) -> Double.compare(a.top, b.top));
        int[] block = new int[lines.size()];
        for (int i = 0; i < block.length; i++) block[i] = i;
        for (int i = 0; i < block.length; i++) {
            for (int j = i + 1; j < block.length; j++) {
                if (block[i] == block[j] || !near(lines.get(i), lines.get(j))) continue;
                int from = Math.max(block[i], block[j]);
                int to = Math.min(block[i], block[j]);
                for (int k = 0; k < block.length; k++) if (block[k] == from) block[k] = to;
            }
        }
        gather(lines, block);
        return block;
    }

    /** Подрежда парчетата в редове отгоре надолу и отляво надясно. */
    private static List<List<Line>> rows(List<Line> lines) {
        List<Line> rest = new ArrayList<>(lines);
        Collections.sort(rest, (a, b) -> Double.compare(a.top + a.height / 2, b.top + b.height / 2));
        List<List<Line>> rows = new ArrayList<>();
        while (!rest.isEmpty()) {
            Line first = rest.get(0);
            List<Line> row = new ArrayList<>();
            for (Line line : rest) {
                double middle = line.top + line.height / 2;
                if (line == first || Math.abs(middle - first.top - first.height / 2) < 0.4 * Math.min(line.height, first.height)) row.add(line);
            }
            rest.removeAll(row);
            Collections.sort(row, (x, y) -> Double.compare(x.left, y.left));
            rows.add(row);
        }
        return rows;
    }

    private static String text(List<Line> lines) {
        StringBuilder text = new StringBuilder();
        for (Line line : lines) text.append(line.text).append('\n');
        return text.toString();
    }

    private static String rowText(List<Line> row) {
        StringBuilder text = new StringBuilder();
        for (Line line : row) {
            if (line.text.isEmpty()) continue;
            if (text.length() > 0) text.append(' ');
            if (line.confidence < 0.75) text.append(UNCLEAR);
            text.append(line.text);
        }
        return text.toString();
    }

    /** Връща в карето откъснатите парчета от редове, които лежат вътре в него. Съседната колона е извън границите му. */
    private static void gather(List<Line> lines, int[] block) {
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int a = 0; a < block.length && !changed; a++) {
                double[] big = bounds(lines, block, a);
                if (big == null || big[4] < 2) continue;
                for (int b = 0; b < block.length && !changed; b++) {
                    double[] small = a == b ? null : bounds(lines, block, b);
                    if (small == null || small[4] > big[4] || small[5] > 1.8 * big[5] || big[5] > 1.8 * small[5]) continue;
                    double insideX = Math.min(big[2], small[2]) - Math.max(big[0], small[0]);
                    double insideY = Math.min(big[3], small[3]) - Math.max(big[1], small[1]);
                    // Парче, което само продължава надолу или нагоре, също е от същия текст.
                    if (insideX < 0.8 * (small[2] - small[0]) || insideY < Math.min(0.5 * (small[3] - small[1]), 0.5 * small[5])) continue;
                    for (int i = 0; i < block.length; i++) if (block[i] == b) block[i] = a;
                    changed = true;
                }
            }
        }
    }

    /** Граници на карето, брой редове и средна височина. */
    private static double[] bounds(List<Line> lines, int[] block, int number) {
        double[] bounds = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, 0, 0};
        for (int i = 0; i < block.length; i++) {
            if (block[i] != number) continue;
            Line line = lines.get(i);
            bounds[0] = Math.min(bounds[0], line.left);
            bounds[1] = Math.min(bounds[1], line.top);
            bounds[2] = Math.max(bounds[2], line.left + line.width);
            bounds[3] = Math.max(bounds[3], line.top + line.height);
            bounds[4]++;
            bounds[5] += line.height;
        }
        bounds[5] /= Math.max(1, bounds[4]);
        return bounds[4] == 0 ? null : bounds;
    }

    private static boolean near(Line a, Line b) {
        double small = Math.min(a.height, b.height);
        if (Math.max(a.height, b.height) > 1.8 * small) return false;
        double gapX = Math.max(a.left, b.left) - Math.min(a.left + a.width, b.left + b.width);
        double gapY = Math.max(a.top, b.top) - Math.min(a.top + a.height, b.top + b.height);
        // Правоъгълниците вече са разширени, затова и допрян край значи разстояние: повече от това е друга колона.
        boolean sameRow = gapY < -0.5 * small && gapX < 0;
        boolean below = gapY < 0.6 * small && -gapX > 0.3 * Math.min(a.width, b.width);
        return sameRow || below;
    }
}
