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
    /** Корените на думите хващат и слети или леко сгрешени надписи. */
    private static final Pattern[] NAMES = {
            name("energetick[áa]|energetyczna|brennwert|valeur|valor energ[ée]tico", "енерг|energ|энерг|калорийн"),
            name(Label.FAT, "мазнин"), name(Label.SATURATED, "насит|насыщ|киселин|saturat|sturat|ges[äa]ttigt"),
            name(Label.CARBS, "въгле|лехидр|углевод|carbohydr|kohlenhydr"), name(Label.SUGARS, "захар|сахар|sugars|[z3з]a[xh]a[pr]"),
            name(Label.POLYOLS, "полиол|polyol|кои\\p{L}*\\s?пол"), name(Label.FIBRE, "влакнин|волокна|клетчат"), name(Label.PROTEINS, "белт[ъь]|protein|рготе"), name(Label.SALT, "^[^\\p{L}\\d]*[cс][oо0][nлпh](?![\\p{L}])(?=[^\\p{L}]*\\p{L}{0,2}[^\\p{L}]*$)")};
    /** „От които“ без разчетена дума след него: след мазнините са наситените, след въглехидратите захарите и полиолите. */
    private static final Pattern WHICH = Pattern.compile("o[ft]?\\s?which|из\\s?них|в том числе|от\\s?ко|om\\s?ko|davon|(?<!\\p{L})(?:dont|di cui|w tym|z toho|din care)(?!\\p{L})", FLAGS);
    private static final int OF_WHICH = 9;
    private static final Pattern MERGED = Pattern.compile("\\p{L}{4,}[^\\d]*?(\\d{1,3}(?:[.,]\\d{1,2})?)\\s?([gг]?)[^\\p{L}\\d]*$");
    /** „Сол“ е къса дума и често се чете с латински букви: „Con 0,8 g“. */
    private static final Pattern MERGED_SALT = Pattern.compile("^[^\\p{L}\\d]*(?:[cс][oо0][nлпh]|salt|sale|sare|salz|sel|sal)[^\\p{L}\\d]+(\\d{1,2}(?:[.,]\\d{1,3})?)\\s?([gг]?)[^\\p{L}\\d]*$", FLAGS);
    private static final Pattern HEADING = Pattern.compile("^\\D{0,6}\\d{2,4}\\s?(?:ml|мл|m[lл]|м[lл])\\P{L}*$", FLAGS);
    private static final Pattern DAILY = Pattern.compile("8\\s?400|2\\s?000\\s?\\p{L}|400\\s?kj.*2000", FLAGS);
    private static final Pattern NUMBER = Pattern.compile("^[^\\p{L}\\d]{0,3}(\\d{1,4})(?:\\s?[.,]\\s?(\\d{1,3}))?\\s*(\\p{L}{0,4})[^\\p{L}\\d]*$");

    private static final class Place {
        Ocr.Cell cell;
        int type;
        double number;
        String unit = "";
        boolean decimal;
        /** Цифрите, както са прочетени, с точка. */
        String digits = "";
        boolean merged;

        void read(String text, String end) {
            digits = text.replace(',', '.').replace(" ", "");
            decimal = digits.indexOf('.') >= 0;
            number = Double.parseDouble(digits);
            unit = end.toLowerCase(java.util.Locale.ROOT);
        }
        /** Надлъж и напречно на редовете, пренесено до колоната с числа. */
        double along;
        double across;
        double end;
        /** Резултатът от препрочитането на реда, за да не се повтаря. */
        Place[] again;
    }

    private Table() { }

    private static Pattern name(String words, String roots) {
        return Pattern.compile("(?<!\\p{L})(?:" + words + ")(?!\\p{L})" + (roots == null ? "" : "|" + roots), FLAGS);
    }

    private static final int[] SEQUENCE = {ENERGY, FAT, SATURATED, CARBS, SUGARS, FIBRE, PROTEINS, SALT};

    /**
     * Неразчетени надписи между два разчетени: таблицата е в обичайния ред, затова, ако липсващите редове са точно толкова,
     * колкото са неразчетените надписи между тях, те получават имената си по реда (често при извити опаковки).
     */
    private static void guess(List<Place> labels, List<Ocr.Cell> unknown, double ux, double uy, double center, double height) {
        List<Place> known = new ArrayList<>();
        for (Place label : labels) if (order(label.type) >= 0) known.add(label);
        List<Place> added = new ArrayList<>();
        for (int i = 0; i + 1 < known.size(); i++) {
            Place a = known.get(i);
            Place b = known.get(i + 1);
            int gap = order(b.type) - order(a.type) - 1;
            if (gap <= 0 || gap > 4) continue;
            List<Place> between = new ArrayList<>();
            for (Ocr.Cell cell : unknown) {
                double half = cell.width / 2;
                double across = -cell.x * uy + cell.y * ux + half * (cell.uy * ux - cell.ux * uy);
                double along = cell.x * ux + cell.y * uy;
                if (across <= a.across + 0.5 * height || across >= b.across - 0.5 * height || along > center - height) continue;
                Place place = new Place();
                place.cell = cell;
                place.across = across;
                between.add(place);
            }
            Collections.sort(between, (p, q) -> Double.compare(p.across, q.across));
            for (int k = between.size() - 1; k > 0; k--) {
                if (between.get(k).across - between.get(k - 1).across < 0.5 * height) between.remove(k);
            }
            if (between.size() != gap) continue;
            for (int k = 0; k < gap; k++) {
                between.get(k).type = SEQUENCE[order(a.type) + 1 + k];
                added.add(between.get(k));
            }
        }
        if (added.isEmpty()) return;
        labels.addAll(added);
        Collections.sort(labels, (p, q) -> Double.compare(p.across, q.across));
    }

    private static int order(int type) {
        for (int i = 0; i < SEQUENCE.length; i++) if (SEQUENCE[i] == type) return i;
        return -1;
    }

    /** „Захар, сол, чесън“ над таблицата е ред от съставките, щом същото име го има и под енергията. */
    private static boolean outside(Place label, List<Place> labels) {
        Place energy = null;
        for (Place other : labels) if (other.type == ENERGY && energy == null) energy = other;
        String text = label.cell.text;
        boolean list = text.indexOf(',') != text.lastIndexOf(',');
        boolean above = energy != null && label.across < energy.across - 0.5 * energy.cell.height;
        if (!list && !above) return false;
        for (Place other : labels) {
            if (other == label || other.type != label.type || other.across <= label.across) continue;
            boolean row = other.cell.text.indexOf(',') == other.cell.text.lastIndexOf(',');
            if (row && (list || other.across > energy.across)) return true;
        }
        return false;
    }

    /** „2,0“ и „g“ в две парчета: втората част, прочетена като „9“, не е отделно число. */
    private static boolean split(Place part, List<Place> values) {
        if (part.merged || part.decimal || part.digits.length() != 1) return false;
        for (Place value : values) {
            if (value == part || value.merged || value.cell.width < part.cell.width) continue;
            double dx = part.cell.x - value.cell.x;
            double dy = part.cell.y - value.cell.y;
            double along = dx * value.cell.ux + dy * value.cell.uy;
            double across = -dx * value.cell.uy + dy * value.cell.ux;
            double gap = along - (value.cell.width + part.cell.width) / 2;
            if (along > 0 && gap < 0.5 * value.cell.height && Math.abs(across) < 0.5 * value.cell.height) return true;
        }
        return false;
    }

    /** Имената в изречение; по-точните се търсят първи. */
    private static final int[] ORDER = {SATURATED, SUGARS, POLYOLS, FIBRE, PROTEINS, SALT, CARBS, FAT};
    private static final String[] SENTENCE = new String[NAMES.length];
    static {
        SENTENCE[SATURATED] = Label.SATURATED;
        SENTENCE[SUGARS] = Label.SUGARS + "|захар";
        SENTENCE[POLYOLS] = Label.POLYOLS;
        SENTENCE[FIBRE] = Label.FIBRE;
        SENTENCE[PROTEINS] = Label.PROTEINS + "|белт[ъь][цч]ини?|белт[ъь]ци";
        SENTENCE[SALT] = Label.SALT + "|con|coл|cол";
        SENTENCE[CARBS] = Label.CARBS;
        SENTENCE[FAT] = Label.FAT;
    }

    /**
     * Стойностите, изписани в изречение вместо в таблица: „енергийна стойност-1524kJ/367kcal, мазнини-27, 3g, от които…“.
     * Интервал след запетаята и „g“, прочетено като „9“, са обичайни; null, ако текстът не е такъв.
     */
    static double[] sentence(String rows) {
        Matcher start = Label.JOULES.matcher(rows);
        if (!start.find()) return null;
        double energy = Label.energy(rows);
        if (Double.isNaN(energy)) return null;
        String text = rows.substring(start.end()).replace(Ocr.UNCLEAR, ' ').replace('\n', ' ');
        if (text.length() > 700) text = text.substring(0, 700);
        List<Place> labels = new ArrayList<>();
        List<Place> values = new ArrayList<>();
        boolean units = false;
        int nines = 0;
        for (int type : ORDER) {
            Matcher matcher = Pattern.compile("(?<!\\p{L})(?:" + SENTENCE[type] + ")(?!\\p{L})([^\\d]{0,60}?)(\\d{1,3})(?:(?:\\s?[.,:]\\s?|\\s(?=\\d{1,2}\\s?[gгд9]))(\\d{1,3}))?\\s?(гр|gr|[gгд](?!\\p{L}))?", FLAGS).matcher(text);
            while (matcher.find()) {
                // Число след друго име е негово, а не на това.
                boolean other = false;
                for (int name : ORDER) {
                    if (name == type || name == FAT && type == SATURATED) continue;
                    other |= Pattern.compile("(?<!\\p{L})(?:" + SENTENCE[name] + ")(?!\\p{L})", FLAGS).matcher(matcher.group(1)).find();
                }
                boolean saturated = type == FAT && Pattern.compile("(?<!\\p{L})(?:" + SENTENCE[SATURATED] + ")\\s*$", FLAGS).matcher(text.substring(0, matcher.start())).find();
                if (other || saturated) {
                    matcher.region(matcher.start() + 1, text.length());
                    continue;
                }
                Place label = new Place();
                label.type = type;
                labels.add(label);
                Place value = new Place();
                value.read(matcher.group(2) + (matcher.group(3) == null ? "" : "." + matcher.group(3)), matcher.group(4) == null ? "" : matcher.group(4));
                values.add(value);
                units |= isGram(value.unit);
                if (value.digits.length() > 1 && value.digits.endsWith("9")) nines++;
                break;
            }
        }
        if (labels.size() < 4) return null;
        units |= nines >= 3 && nines >= 0.75 * values.size();
        return resolve(labels, values.toArray(new Place[0]), energy, units, new double[1]);
    }

    /** Стойностите по реда на константите, NaN за непрочетените; null, ако не прилича на таблица или сметката не излиза. */
    static double[] read(List<Ocr.Cell> cells, Probe probe) throws Exception {
        List<Place> labels = new ArrayList<>();
        List<Place> values = new ArrayList<>();
        List<Ocr.Cell> unknown = new ArrayList<>();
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
            if (type < 0 && WHICH.matcher(text).find()) type = OF_WHICH;
            if (type < 0) {
                if (text.trim().length() >= 3 && text.length() <= 40 && !text.matches(".*\\d.*")) unknown.add(cell);
                continue;
            }
            // „…мляко, вода, сол, млечни закваски…“ е от съставките, а не ред в таблицата.
            if (type == SALT && text.indexOf(',') >= 0 && text.trim().length() > 12) continue;
            Place label = new Place();
            label.cell = cell;
            label.type = type;
            labels.add(label);
            Matcher merged = (type == SALT ? MERGED_SALT : MERGED).matcher(text);
            if (type != ENERGY && merged.find()) {
                // Числото е залепено за надписа: „киселини 8,4 g“ в едно парче.
                Place end = new Place();
                end.cell = cell;
                end.merged = true;
                end.read(merged.group(1), merged.group(2));
                values.add(end);
            }
            // Късият надпис показва посоката неточно, затова дългите тежат повече.
            ux += cell.ux * cell.width;
            uy += cell.uy * cell.width;
        }
        List<Place> whole = new ArrayList<>();
        for (Place value : values) if (!split(value, values) && !(value.unit.equals("a") && !value.decimal)) whole.add(value);
        values = whole;
        if (labels.size() < 3 || values.size() < 3) return null;
        double length = Math.hypot(ux, uy);
        ux /= length;
        uy /= length;
        // На извита бутилка надписите са наклонени различно от самите редове: дългите редове наоколо показват посоката по-вярно.
        double allX = 0;
        double allY = 0;
        for (Ocr.Cell cell : cells) {
            if (cell.confidence < 0.6 || cell.width < 3 * cell.height || cell.ux * ux + cell.uy * uy < 0.94) continue;
            double weight = cell.width * cell.width / cell.height;
            allX += cell.ux * weight;
            allY += cell.uy * weight;
        }
        length = Math.hypot(allX, allY);
        if (length > 0) {
            ux = allX / length;
            uy = allY / length;
        }
        for (Place value : values) {
            double half = value.merged ? value.cell.width / 2 - value.cell.height : 0;
            value.along = value.cell.x * ux + value.cell.y * uy + half;
            value.across = -value.cell.x * uy + value.cell.y * ux + half * (value.cell.uy * ux - value.cell.ux * uy);
        }
        double[] heights = new double[values.size()];
        for (int i = 0; i < heights.length; i++) heights[i] = values.get(i).cell.height;
        Arrays.sort(heights);
        double height = heights[heights.length / 2];
        List<Place> column = column(labels, values, ux, uy, height);
        if (column == null) return null;
        double center = 0;
        for (Place value : column) center += value.along / column.size();
        // Мери се от десния край на надписа: той е най-близо до числото и наклонът пречи най-малко.
        for (Place label : labels) {
            double half = label.cell.width / 2;
            label.across = -label.cell.x * uy + label.cell.y * ux + half * (label.cell.uy * ux - label.cell.ux * uy);
        }
        Collections.sort(labels, (a, b) -> Double.compare(a.across, b.across));
        guess(labels, unknown, ux, uy, center, height);
        Collections.sort(column, (a, b) -> Double.compare(a.across, b.across));
        // Името може да се повтаря на другите езици под първото: важи най-горното.
        List<Place> rows = new ArrayList<>();
        boolean[] seen = new boolean[NAMES.length];
        boolean[] named = new boolean[NAMES.length + 1];
        for (Place label : labels) named[label.type] = true;
        for (Place label : labels) {
            if (label.type == OF_WHICH) {
                if (seen[FAT] && !seen[CARBS] && !seen[SATURATED]) label.type = SATURATED;
                else if (seen[CARBS] && !seen[PROTEINS] && !seen[SUGARS] && !named[SUGARS]) label.type = SUGARS;
                else if (seen[CARBS] && !seen[PROTEINS] && seen[SUGARS] && !seen[POLYOLS] && named[POLYOLS]) label.type = POLYOLS;
                else continue;
            }
            if (seen[label.type] || outside(label, labels)) continue;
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
        {
            // „2203 kJ / 527 kcal“ в едно парче; при две колони първата е за 100 г.
            double first = Double.MAX_VALUE;
            for (Ocr.Cell cell : cells) {
                // „(8400 kJ / 2000 kcal)“ е препоръчителният дневен прием.
                if (value(cell) != null || DAILY.matcher(cell.text).find()) continue;
                double joules = Label.energy(Label.letters(cell.text));
                double along = cell.x * ux + cell.y * uy;
                if (Double.isNaN(joules) || along > first) continue;
                first = along;
                result[ENERGY] = joules;
            }
        }
        // Двете числа в едно парче вече са проверени едно с друго, затова са по-сигурни от отделните.
        double together = result[ENERGY];
        if (Double.isNaN(together)) energy(rows, column, result, line);
        List<Place> grams = new ArrayList<>();
        for (Place row : rows) if (row.type != ENERGY) grams.add(row);
        boolean units = false;
        for (Place value : values) units |= isGram(value.unit);
        // Когато всяко „g“ е прочетено като „9“, мерна единица не се вижда никъде, но всички числа завършват на 9.
        int nines = 0;
        int plain = 0;
        for (Place value : column) {
            if (value.merged || !value.unit.isEmpty()) continue;
            plain++;
            if (value.digits.length() > 1 && value.digits.endsWith("9")) nines++;
        }
        units |= nines >= 3 && nines >= 0.75 * plain;
        double[] widths = new double[column.size()];
        for (int i = 0; i < widths.length; i++) widths[i] = column.get(i).merged ? 0 : column.get(i).cell.width;
        Arrays.sort(widths);
        // При снимка под ъгъл колоната с числа е леко изместена спрямо надписите: пробват се няколко измествания
        // и печели свързването, при което сметката с енергията излиза.
        double least = Double.MAX_VALUE;
        double[] best = null;
        List<double[]> reads = new ArrayList<>();
        List<Double> totals = new ArrayList<>();
        List<List<Place>> variants = new ArrayList<>();
        variants.add(grams);
        Place last = column.get(column.size() - 1);
        if (!seen[SALT] && seen[PROTEINS] && last.number <= 10) {
            // Солта винаги е последна: пробва се и тя да е последното число, макар че надписът ѝ не е разчетен.
            Place salt = new Place();
            salt.type = SALT;
            salt.across = last.across;
            salt.end = last.across;
            List<Place> more = new ArrayList<>(grams);
            more.add(salt);
            variants.add(more);
        }
        for (List<Place> variant : variants) {
            List<Place[]> tried = new ArrayList<>();
            for (int i = 0; i <= 16; i++) {
                double shift = (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 0.15 * line;
                double[] cost = new double[1];
                Place[] matched = match(variant, column, line, shift, cost);
                boolean known = false;
                for (Place[] old : tried) known |= Arrays.equals(old, matched);
                if (known) continue;
                tried.add(matched.clone());
                for (int k = 0; k < matched.length; k++) {
                    Place row = variant.get(k);
                    Place value = matched[k];
                    // Несигурно цяло число може да е с изгубени знаци след запетаята.
                    boolean weak = value != null && !value.merged && !value.decimal && value.cell.confidence < 0.75;
                    if (value != null && !value.merged && !weak) continue;
                    if (row.again == null) {
                        row.again = new Place[]{probe(weak ? value.across : row.across + shift, weak ? value.across : row.end + shift,
                                center, ux, uy, widths[widths.length / 2], height, probe)};
                    }
                    Place again = row.again[0];
                    if (again != null && (!weak || again.decimal && (int) again.number == (int) value.number)) matched[k] = again;
                }
                double[] total = {1.8 * cost[0] + 0.15 * Math.abs(shift) / line};
                double[] read = resolve(variant, matched, result[ENERGY], units, total);
                if (read != null) {
                    reads.add(read);
                    totals.add(total[0]);
                }
                if (total[0] < least - 1e-9) {
                    least = total[0];
                    best = read;
                }
            }
        }
        if (best == null) return result;
        // При почти еднакво сигурни подреждания по-вярно е това, при което енергията излиза по-точно.
        if (!Double.isNaN(best[ENERGY]) && sound(best) == 2) {
            for (int i = 0; i < reads.size(); i++) {
                double[] other = reads.get(i);
                if (totals.get(i) <= least + 0.5 && sound(other) == 2 && off(other) < off(best) - 0.3) best = other;
            }
        }
        // Под 1 г „белтъци“ без друга сол накрая е самата сол, преместена с ред.
        if (best[PROTEINS] > 0 && best[PROTEINS] < 1 && (Double.isNaN(best[SALT]) || best[SALT] == best[PROTEINS]) && best[ENERGY] > 800) {
            best[SALT] = best[PROTEINS];
            best[PROTEINS] = Double.NaN;
        }
        return best;
    }

    private static boolean isGram(String unit) {
        return unit.equals("g") || unit.equals("г") || unit.equals("д") || unit.equals("гр") || unit.equals("gr");
    }

    /**
     * Възможните стойности на прочетеното число и колко е съмнителна всяка. „54 g“ често се чете като „549“,
     * а запетаята се губи: „84 g“ вместо „8,4 g“.
     */
    private static List<double[]> readings(Place value, boolean grams) {
        List<double[]> readings = new ArrayList<>();
        String digits = value.digits;
        boolean doubtful = grams && value.unit.isEmpty() && digits.length() > 1;
        char end = digits.charAt(digits.length() - 1);
        if (doubtful && "9680".indexOf(end) >= 0) {
            String cut = digits.substring(0, digits.length() - 1);
            if (cut.endsWith(".")) cut = cut.substring(0, cut.length() - 1);
            // „9.69“ е „9,6 g“, но „9.9“ може да е и самото число.
            boolean nine = end == '9' && digits.indexOf('.') != digits.length() - 2;
            number(cut, nine ? 0 : 0.5, readings);
            number(digits, nine ? 0.4 : 0, readings);
        } else number(digits, 0, readings);
        // С ясна мерна единица изгубена запетая е по-малко вероятна.
        if (isGram(value.unit)) for (double[] reading : readings) if (reading[1] >= 1) reading[1] += 0.5;
        Collections.sort(readings, (a, b) -> Double.compare(a[1], b[1]));
        return readings;
    }

    private static void number(String digits, double doubt, List<double[]> readings) {
        boolean decimal = digits.indexOf('.') >= 0;
        double number = Double.parseDouble(digits);
        // „020“ е „0,20“ с изгубена запетая.
        if (!decimal && digits.length() > 1 && digits.charAt(0) == '0') {
            readings.add(new double[]{Double.parseDouble("0." + digits.substring(1)), doubt + 0.2});
            return;
        }
        if (number <= 100) readings.add(new double[]{number, doubt});
        if (!decimal && number >= 10) readings.add(new double[]{number / 10, doubt + 1});
    }

    /** Избира прочитите, при които енергията излиза. В total се добавя колко е съмнителен изборът. */
    private static double[] resolve(List<Place> rows, Place[] matched, double energy, boolean grams, double[] total) {
        List<List<double[]>> choices = new ArrayList<>();
        for (int type = 0; type < NAMES.length; type++) choices.add(new ArrayList<>(Collections.singletonList(new double[]{Double.NaN, 0})));
        for (int i = 0; i < matched.length; i++) {
            if (matched[i] == null) continue;
            List<double[]> readings = readings(matched[i], grams);
            readings.add(new double[]{Double.NaN, 1.6});
            choices.set(rows.get(i).type, readings);
        }
        double[] energies = {energy, energy < 900 ? energy * 4.184 : Double.NaN};
        double[] best = null;
        double least = Double.MAX_VALUE;
        for (int e = 0; e < 2; e++) {
            if (e == 1 && Double.isNaN(energies[1])) break;
            for (double[] fat : choices.get(FAT)) for (double[] carbs : choices.get(CARBS)) for (double[] proteins : choices.get(PROTEINS))
                for (double[] polyols : choices.get(POLYOLS)) for (double[] fibre : choices.get(FIBRE)) {
                    double[] v = new double[NAMES.length];
                    Arrays.fill(v, Double.NaN);
                    v[ENERGY] = energies[e];
                    v[FAT] = fat[0];
                    v[CARBS] = carbs[0];
                    v[PROTEINS] = proteins[0];
                    v[POLYOLS] = polyols[0];
                    v[FIBRE] = fibre[0];
                    double cost = fat[1] + carbs[1] + proteins[1] + polyols[1] + fibre[1];
                    cost += part(choices.get(SATURATED), fat[0], SATURATED, v);
                    cost += part(choices.get(SUGARS), carbs[0] - (Double.isNaN(polyols[0]) ? 0 : polyols[0]), SUGARS, v);
                    cost += part(choices.get(SALT), 100, SALT, v);
                    int sound = sound(v);
                    // Несметнатото е за предпочитане пред грешното, а сметнатото пред двете.
                    cost += sound == 2 ? off(v) : sound == 1 ? 4 : 12;
                    if (cost < least) {
                        least = cost;
                        best = v;
                    }
                }
        }
        total[0] += least;
        return best;
    }

    /** Най-сигурният прочит, който не надвишава цялото. */
    private static double part(List<double[]> choices, double most, int type, double[] v) {
        for (double[] choice : choices) {
            if (choice[0] > most + 0.5) continue;
            v[type] = choice[0];
            return choice[1];
        }
        return 2;
    }

    private static Place value(Ocr.Cell cell) {
        // „100 ml“ е заглавието на колоната, а не стойност.
        if (HEADING.matcher(cell.text.trim()).find()) return null;
        // „8,4 g“ понякога се чете като „8Ag“.
        Matcher matcher = NUMBER.matcher(cell.text.trim().replaceAll("(?<=\\d)[AА](?=\\s?[gг]$)", ",4"));
        if (cell.confidence < 0.55 || !matcher.find()) return null;
        Place value = new Place();
        value.cell = cell;
        value.read(matcher.group(1) + (matcher.group(2) == null ? "" : "." + matcher.group(2)), matcher.group(3));
        return value;
    }

    /** Първата колона с числа вдясно от надписите: тя е за 100 г. */
    private static List<Place> column(List<Place> labels, List<Place> values, double ux, double uy, double height) {
        double start = Double.MAX_VALUE;
        for (Place label : labels) start = Math.min(start, label.cell.x * ux + label.cell.y * uy);
        List<Place> best = null;
        double bestPlace = 0;
        for (Place seed : values) {
            if (seed.merged || seed.along < start) continue;
            List<Place> column = new ArrayList<>();
            double sum = 0;
            for (Place value : values) {
                if (Math.abs(value.along - seed.along) > Math.max(1.2 * height, (value.merged || seed.merged ? 0 : value.cell.width + seed.cell.width) / 2 * 0.8)) continue;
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
            if (value.merged) continue;
            // „2118 k“ се чете и като „21186“.
            if (value.number > 3800 && value.unit.isEmpty() && !value.decimal) value.number = Math.floor(value.number / 10);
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
    private static Place probe(double from, double to, double center, double ux, double uy, double width, double height, Probe probe) throws Exception {
        List<Place> found = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            // Съседният надпис понякога опира в числото: накрая се гледа и по-тясно.
            double wide = width * (i < 10 ? 1.15 : 0.9);
            double across = from + (to - from) * (i % 5) / 4;
            Place value = value(probe.read(center * ux - across * uy, center * uy + across * ux, ux, uy, wide, height * (i < 10 ? 0.85 : 1), i >= 5 && i < 10));
            if (value != null && value.number <= 1000 && (value.unit.isEmpty() || isGram(value.unit))) found.add(value);
        }
        Place best = null;
        for (Place value : found) if (best == null || value.cell.confidence > best.cell.confidence) best = value;
        if (best == null || best.cell.confidence < 0.7) return null;
        // Запетаята се губи по-лесно, отколкото се появява.
        for (Place value : found) {
            if (!best.decimal && value.decimal && (int) value.number == (int) best.number) return value;
        }
        return best;
    }

    /** Колко се разминава сметката: 0 при пълно съвпадение, 1 на границата на допустимото. */
    private static double off(double[] v) {
        return Math.abs(macros(v) - v[ENERGY]) / Math.max(45, 0.04 * v[ENERGY]);
    }

    private static double zero(double value) {
        return Double.isNaN(value) ? 0 : value;
    }

    private static double macros(double[] v) {
        double polyols = Double.isNaN(v[POLYOLS]) ? 0 : v[POLYOLS];
        double fibre = Double.isNaN(v[FIBRE]) ? 0 : v[FIBRE];
        return 37 * v[FAT] + 17 * (v[CARBS] - polyols) + 10 * polyols + 17 * v[PROTEINS] + 8 * fibre;
    }

    /**
     * Наситените са част от мазнините, захарите от въглехидратите, а всичко заедно дава енергията.
     * 2: сметката излиза, 1: липсват числа за проверка, 0: нещо е прочетено грешно.
     */
    static int sound(double[] v) {
        if (v[SATURATED] > v[FAT] + 0.5 || v[SUGARS] > v[CARBS] + 0.5 || v[POLYOLS] > v[CARBS] + 0.5) return 0;
        if (v[FAT] + v[CARBS] + v[PROTEINS] > 102) return 0;
        // И без всички числа прочетените не може да дават повече енергия от посочената: „28 g“ вместо „2,8 g“ захари.
        double least = 37 * Math.max(zero(v[FAT]), zero(v[SATURATED])) + 17 * zero(v[SUGARS]) + 17 * zero(v[PROTEINS]);
        if (least > v[ENERGY] + Math.max(60, 0.06 * v[ENERGY])) return 0;
        double energy = macros(v);
        if (Double.isNaN(energy + v[ENERGY])) return 1;
        return off(v) <= 1 ? 2 : 0;
    }
}
