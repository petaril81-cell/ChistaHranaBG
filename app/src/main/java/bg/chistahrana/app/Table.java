package bg.chistahrana.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Чете таблицата с хранителните стойности по местата на надписите и числата. Надписът може да е на няколко езика и реда,
 * а снимката да е под ъгъл. Накрая проверява дали съставът отговаря на посочената енергия.
 */
final class Table {
    static final int ENERGY = 0;
    static final int FAT = 1;
    static final int SATURATED = 2;
    static final int CARBS = 3;
    static final int SUGARS = 4;
    static final int POLYOLS = 5;
    static final int FIBRE = 6;
    static final int PROTEINS = 7;
    static final int SALT = 8;

    /** Препрочита място от снимката. */
    interface Probe {
        Ocr.Cell read(double x, double y, double ux, double uy, double width, double height, boolean enhance) throws Exception;
    }

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern[] NAMES = {
            name("енергийна|енергия|energy|energie|energia|energetick[áa]|energetyczna|brennwert|valeur|valor energ[ée]tico"),
            name(Label.FAT), name(Label.SATURATED),
            name(Label.CARBS), name(Label.SUGARS),
            name(Label.POLYOLS), name(Label.FIBRE), name(Label.PROTEINS), name(Label.SALT)};
    private static final Pattern NUMBER = Pattern.compile("^[^\\p{L}\\d]{0,3}(\\d{1,4})(?:\\s?[.,]\\s?(\\d{1,3}))?\\s*(\\p{L}{0,4})[^\\p{L}\\d]*$");

    private static final class Place {
        Ocr.Cell cell;
        int type;
        double number;
        String unit = "";
        boolean decimal;
        /** Надлъж и напречно на редовете, пренесено до колоната с числа. */
        double along;
        double across;
        double end;
    }

    private Table() { }

    private static Pattern name(String words) {
        return Pattern.compile("(?<!\\p{L})(?:" + words + ")(?!\\p{L})", FLAGS);
    }

    /** Стойностите по реда на константите, NaN за непрочетените; null, ако не прилича на таблица или сметката не излиза. */
    static double[] read(List<Ocr.Cell> cells, Probe probe) throws Exception {
        List<Place> labels = new ArrayList<>();
        List<Place> values = new ArrayList<>();
        double ux = 0;
        double uy = 0;
        for (Ocr.Cell cell : cells) {
            Place value = value(cell);
            if (value != null) {
                values.add(value);
                continue;
            }
            String text = Label.letters(cell.text);
            int type = -1;
            // „от които наситени“ съдържа и думата за мазнини, затова по-точните имена са с предимство.
            for (int i : new int[]{SATURATED, SUGARS, POLYOLS, FIBRE, PROTEINS, SALT, CARBS, FAT, ENERGY}) {
                if (NAMES[i].matcher(text).find()) {
                    type = i;
                    break;
                }
            }
            if (type < 0) continue;
            Place label = new Place();
            label.cell = cell;
            label.type = type;
            labels.add(label);
            // Късият надпис показва посоката неточно, затова дългите тежат повече.
            ux += cell.ux * cell.width;
            uy += cell.uy * cell.width;
        }
        if (labels.size() < 3 || values.size() < 3) return null;
        double length = Math.hypot(ux, uy);
        ux /= length;
        uy /= length;
        double[] heights = new double[values.size()];
        for (int i = 0; i < heights.length; i++) {
            Place value = values.get(i);
            heights[i] = value.cell.height;
            value.along = value.cell.x * ux + value.cell.y * uy;
        }
        nines(values);
        Arrays.sort(heights);
        double height = heights[heights.length / 2];
        List<Place> column = column(labels, values, ux, uy, height);
        if (column == null) return null;
        double center = 0;
        for (Place value : column) center += value.along / column.size();
        for (Place value : column) value.across = -value.cell.x * uy + value.cell.y * ux;
        for (Place label : labels) label.across = -label.cell.x * uy + label.cell.y * ux;
        Collections.sort(labels, (a, b) -> Double.compare(a.across, b.across));
        Collections.sort(column, (a, b) -> Double.compare(a.across, b.across));
        // Името може да се повтаря на другите езици под първото: важи най-горното.
        List<Place> rows = new ArrayList<>();
        boolean[] seen = new boolean[NAMES.length];
        for (Place label : labels) {
            if (seen[label.type]) continue;
            seen[label.type] = true;
            rows.add(label);
        }
        double line = height * 0.75;
        for (int i = 0; i < rows.size(); i++) {
            double next = i + 1 < rows.size() ? rows.get(i + 1).across - line : rows.get(i).across + line;
            rows.get(i).end = Math.max(rows.get(i).across, Math.min(next, rows.get(i).across + 3 * line));
        }
        double[] result = new double[NAMES.length];
        Arrays.fill(result, Double.NaN);
        energy(rows, column, result, line);
        if (Double.isNaN(result[ENERGY])) {
            // „2203 kJ / 527 kcal“ в едно парче; при две колони първата е за 100 г.
            double first = Double.MAX_VALUE;
            for (Ocr.Cell cell : cells) {
                double joules = Label.energy(Label.letters(cell.text));
                double along = cell.x * ux + cell.y * uy;
                if (Double.isNaN(joules) || along > first) continue;
                first = along;
                result[ENERGY] = joules;
            }
        }
        List<Place> grams = new ArrayList<>();
        for (Place row : rows) if (row.type != ENERGY) grams.add(row);
        // При снимка под ъгъл колоната с числа е леко изместена спрямо надписите: търси се най-доброто изместване.
        Place[] matched = null;
        double shift = 0;
        double least = Double.MAX_VALUE;
        for (int i = 0; i <= 16; i++) {
            double tried = (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 0.15 * line;
            double[] cost = new double[1];
            Place[] result1 = match(grams, column, line, tried, cost);
            double total = cost[0] + 0.15 * Math.abs(tried) / line;
            if (total < least - 1e-9) {
                least = total;
                matched = result1;
                shift = tried;
            }
        }
        for (Place row : rows) {
            row.across += shift;
            row.end += shift;
        }
        double[] widths = new double[column.size()];
        for (int i = 0; i < widths.length; i++) widths[i] = column.get(i).cell.width;
        Arrays.sort(widths);
        for (int i = 0; i < matched.length; i++) {
            Place row = grams.get(i);
            Place value = matched[i] != null ? matched[i] : probe(row, center, ux, uy, widths[widths.length / 2], height, probe);
            if (value == null) continue;
            double most = row.type == SATURATED ? result[FAT] : row.type == SUGARS || row.type == POLYOLS ? result[CARBS] : 100;
            if (Double.isNaN(most)) most = 100;
            // Изгубена запетая: „84“ при наситени не може да е повече от всички мазнини.
            if (value.number > most + 0.5 && !value.decimal && value.number / 10 <= most) value.number /= 10;
            if (value.number <= most + 0.5) result[row.type] = value.number;
        }
        // Солта винаги е последна: число след белтъците без разчетен надпис е тя.
        Place last = column.get(column.size() - 1);
        if (Double.isNaN(result[SALT]) && !Double.isNaN(result[PROTEINS]) && last.number <= 30 && !Arrays.asList(matched).contains(last)) result[SALT] = last.number;
        return result;
    }

    private static Place value(Ocr.Cell cell) {
        Matcher matcher = NUMBER.matcher(cell.text.trim());
        if (cell.confidence < 0.6 || !matcher.find()) return null;
        Place value = new Place();
        value.cell = cell;
        value.decimal = matcher.group(2) != null;
        value.number = Double.parseDouble(matcher.group(1) + (value.decimal ? "." + matcher.group(2) : ""));
        value.unit = matcher.group(3).toLowerCase(java.util.Locale.ROOT);
        return value;
    }

    /** „9,6 g“ понякога се чете като „9,69“: ако другите числа имат g, последната деветка е тя. */
    private static void nines(List<Place> values) {
        int units = values.size() == 1 ? 2 : 0;
        for (Place value : values) if (value.unit.equals("g") || value.unit.equals("г") || value.unit.equals("д")) units++;
        if (units < 2) return;
        for (Place value : values) {
            if (!value.unit.isEmpty()) continue;
            Matcher nine = Pattern.compile("(\\d+[.,]\\d+|\\d{2,3})\\s?9\\D*$").matcher(value.cell.text);
            if (nine.find() && (value.decimal || value.number > 100 && value.number < 1000)) value.number = Double.parseDouble(nine.group(1).replace(',', '.'));
        }
    }

    /** Първата колона с числа вдясно от надписите: тя е за 100 г. */
    private static List<Place> column(List<Place> labels, List<Place> values, double ux, double uy, double height) {
        double start = Double.MAX_VALUE;
        for (Place label : labels) start = Math.min(start, label.cell.x * ux + label.cell.y * uy);
        List<Place> best = null;
        double bestPlace = 0;
        for (Place seed : values) {
            if (seed.along < start) continue;
            List<Place> column = new ArrayList<>();
            double sum = 0;
            for (Place value : values) {
                if (Math.abs(value.along - seed.along) > Math.max(1.2 * height, (value.cell.width + seed.cell.width) / 2 * 0.8)) continue;
                column.add(value);
                sum += value.along;
            }
            double place = sum / column.size();
            if (column.size() < 3) continue;
            if (best == null || place < bestPlace - 2 * height || Math.abs(place - bestPlace) <= 2 * height && column.size() > best.size()) {
                best = column;
                bestPlace = place;
            }
        }
        return best;
    }

    private static void energy(List<Place> rows, List<Place> column, double[] result, double line) {
        Place row = null;
        for (Place candidate : rows) if (candidate.type == ENERGY) row = candidate;
        double joules = Double.NaN;
        double calories = Double.NaN;
        for (Place value : new ArrayList<>(column)) {
            boolean calorie = value.unit.startsWith("kc") || value.unit.startsWith("кк") || value.unit.startsWith("кс");
            boolean joule = value.unit.endsWith("j") || value.unit.equals("кдж") || value.unit.equals("kl") || value.unit.equals("ki");
            boolean near = row != null && value.across > row.across - line && value.across < row.end + line && value.number > 100 && !value.decimal;
            if (!calorie && !joule && !near) continue;
            column.remove(value);
            if (calorie) calories = value.number;
            else if (joule || Double.isNaN(joules)) joules = value.number;
            else {
                calories = Math.min(joules, value.number);
                joules = Math.max(joules, value.number);
            }
        }
        if (Double.isNaN(joules)) joules = calories * 4.184;
        // Двете числа се проверяват взаимно.
        if (!Double.isNaN(calories) && Math.abs(joules / calories - 4.184) > 0.25) joules = Double.NaN;
        if (joules <= 3800) result[ENERGY] = joules;
    }

    /** Свързва надписите с числата отгоре надолу, без кръстосване и с най-малко разминаване. */
    private static Place[] match(List<Place> rows, List<Place> column, double line, double shift, double[] least) {
        int n = rows.size();
        int m = column.size();
        double[][] cost = new double[n + 1][m + 1];
        int[][] step = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) {
            for (int j = 0; j <= m; j++) {
                if (i == 0 && j == 0) continue;
                cost[i][j] = Double.MAX_VALUE;
                if (i > 0 && cost[i - 1][j] + 1.1 < cost[i][j]) {
                    cost[i][j] = cost[i - 1][j] + 1.1;
                    step[i][j] = 1;
                }
                if (j > 0 && cost[i][j - 1] + 0.7 < cost[i][j]) {
                    cost[i][j] = cost[i][j - 1] + 0.7;
                    step[i][j] = 2;
                }
                if (i > 0 && j > 0) {
                    Place row = rows.get(i - 1);
                    double y = column.get(j - 1).across - shift;
                    double away = Math.max(0, Math.max(row.across - y, y - row.end)) / line;
                    // При равни условия печели числото срещу самия надпис.
                    double total = cost[i - 1][j - 1] + (away > 0.7 ? 10 : 1.3 * away) + 0.1 * Math.abs(y - (row.across + row.end) / 2) / line;
                    if (total < cost[i][j]) {
                        cost[i][j] = total;
                        step[i][j] = 3;
                    }
                }
            }
        }
        least[0] = cost[n][m];
        Place[] matched = new Place[n];
        for (int i = n, j = m; i > 0 || j > 0; ) {
            if (step[i][j] == 3) matched[--i] = column.get(--j);
            else if (step[i][j] == 1) i--;
            else j--;
        }
        return matched;
    }

    /** Числото е слято с друг текст или пропуснато: препрочита се само мястото му в колоната. */
    private static Place probe(Place row, double center, double ux, double uy, double width, double height, Probe probe) throws Exception {
        Place best = null;
        for (int i = 0; i < 10; i++) {
            double across = row.across + (row.end - row.across) * (i % 5) / 4;
            Place value = value(probe.read(center * ux - across * uy, center * uy + across * ux, ux, uy, width * 1.15, height * 0.85, i >= 5));
            if (value != null) nines(Arrays.asList(value));
            if (value == null || !value.unit.isEmpty() && "gгдg9".indexOf(value.unit.charAt(0)) < 0) continue;
            if (best == null || value.cell.confidence > best.cell.confidence) best = value;
        }
        return best != null && best.cell.confidence >= 0.7 ? best : null;
    }

    /**
     * Наситените са част от мазнините, захарите от въглехидратите, а всичко заедно дава енергията.
     * 2: сметката излиза, 1: липсват числа за проверка, 0: нещо е прочетено грешно.
     */
    static int sound(double[] v) {
        if (v[SATURATED] > v[FAT] + 0.5 || v[SUGARS] > v[CARBS] + 0.5 || v[POLYOLS] > v[CARBS] + 0.5) return 0;
        double polyols = Double.isNaN(v[POLYOLS]) ? 0 : v[POLYOLS];
        double fibre = Double.isNaN(v[FIBRE]) ? 0 : v[FIBRE];
        double sum = v[FAT] + v[CARBS] + v[PROTEINS];
        if (sum > 102) return 0;
        double energy = 37 * v[FAT] + 17 * (v[CARBS] - polyols) + 10 * polyols + 17 * v[PROTEINS] + 8 * fibre;
        if (Double.isNaN(energy + v[ENERGY])) return 1;
        return Math.abs(energy - v[ENERGY]) <= Math.max(45, 0.04 * v[ENERGY]) ? 2 : 0;
    }
}
