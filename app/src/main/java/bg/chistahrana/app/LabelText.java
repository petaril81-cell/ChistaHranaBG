package bg.chistahrana.app;

import java.util.Locale;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Обработка на текста от етикета. */
final class LabelText {
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    /** Е-номер с латинско E или кирилско Е, напр. "E250", "Е 250", "Е-250". */
    private static final Pattern NUMBER = Pattern.compile("(?<![\\p{L}\\d])[eе]\\s?-?\\s?(\\d{3,4})(?!\\d)", FLAGS);
    private static final String[] NAMES = {
            "нитритна сол|натриев нитрит|sodium nitrite|curing salt", "калиев нитрит|potassium nitrite", "натриев нитрат|sodium nitrate", "калиев нитрат|potassium nitrate|saltpetre|saltpeter", "титанов диоксид|titanium dioxide",
            "тартразин|tartrazine|yellow 5(?!\\d)", "хинолиново жълто|quinoline yellow", "сънсет жълто|sunset yellow|yellow 6(?!\\d)", "кармоизин|азорубин|carmoisine|azorubine", "понсо|ponceau", "алура|allura red|red 40(?!\\d)",
            "серен диоксид|sulphur dioxide|sulfur dioxide", "метабисулфит|metabisulphite|metabisulfite", "аспартам|aspartame", "фосфорна киселина|phosphoric acid", "дифосфат|diphosphate|pyrophosphate", "трифосфат|triphosphate|tripolyphosphate", "полифосфат|polyphosphate|hexametaphosphate"};
    private static final int[] CODES = {250, 249, 251, 252, 171, 102, 104, 110, 122, 124, 129, 220, 223, 951, 338, 450, 451, 452};

    private LabelText() { }

    static boolean cyrillic(String text) {
        return text.replaceAll("[^\\p{IsCyrillic}]", "").length() > text.replaceAll("[^\\p{IsLatin}]", "").length();
    }

    /** Маха изрази като "без палмово масло", за да не се отчетат като наличие. */
    static String positive(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("(?<!\\p{L})(?:без|no|without|free from) [^,.;()]*", " ");
    }

    static TreeSet<Integer> codes(String text) {
        String value = positive(text);
        TreeSet<Integer> codes = new TreeSet<>();
        Matcher matcher = NUMBER.matcher(value);
        while (matcher.find()) codes.add(Integer.parseInt(matcher.group(1)));
        for (int i = 0; i < NAMES.length; i++) {
            if (Pattern.compile(NAMES[i]).matcher(value).find()) codes.add(CODES[i]);
        }
        return codes;
    }

    /** Оставя само частта със съставките от целия разчетен етикет. */
    static String ingredients(String recognized) {
        String text = bulgarianLines(recognized).replaceAll("(?<=\\p{L})-\\s*\\n\\s*(?=\\p{Ll})", "").replaceAll("\\s+", " ").trim();
        // Знакът % често се разчита като 96: "2596" вместо "25%".
        text = text.replaceAll("(?<![eеEЕ]\\s)(?<![\\p{L}\\d.,-])(\\d{1,2}(?:[.,]\\d)?)\\s?96(?!\\d)", "$1%");
        Matcher start = Pattern.compile("(?:съставки|ingredients)\\s*[:;.]?\\s*", FLAGS).matcher(text);
        if (start.find()) text = text.substring(start.end());
        Matcher end = Pattern.compile("(средни )?хранителн[аи] (информация|стойност)|да се съхранява|съхранявай|най-добър до|"
                + "нетно|производител|произведено", FLAGS).matcher(text);
        if (end.find() && end.start() > 20) text = text.substring(0, end.start());
        return text.trim();
    }

    /** При етикет на няколко езика оставя редовете на кирилица. Ако почти няма такива, връща всичко. */
    private static String bulgarianLines(String text) {
        StringBuilder kept = new StringBuilder();
        for (String line : text.split("\\n")) {
            int cyrillic = line.replaceAll("[^\\p{IsCyrillic}]", "").length();
            int latin = line.replaceAll("[^\\p{IsLatin}]", "").length();
            if (cyrillic > latin) kept.append(line).append('\n');
        }
        return kept.length() >= 40 ? kept.toString() : text;
    }

    /** Число от полето, NaN при празно. Хвърля NumberFormatException при невъзможна стойност за 100 г. */
    static double amount(String value) {
        if (value.trim().isEmpty()) return Double.NaN;
        double number = Double.parseDouble(value.trim().replace(',', '.'));
        if (number < 0 || number > 100) throw new NumberFormatException();
        return number;
    }

    /** Ниво по праговете „светофар“ за храни или за напитки. */
    static String level(String nutrient, double amount, boolean drink) {
        double low;
        double high;
        if (nutrient.equals("sugars")) { low = drink ? 2.5 : 5; high = drink ? 11.25 : 22.5; }
        else if (nutrient.equals("salt")) { low = 0.3; high = drink ? 0.75 : 1.5; }
        else { low = drink ? 0.75 : 1.5; high = drink ? 2.5 : 5; }
        return amount > high ? "high" : amount > low ? "moderate" : "low";
    }
}
