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
            "нитритна сол|натриев нитрит", "калиев нитрит", "натриев нитрат", "калиев нитрат", "титанов диоксид",
            "тартразин", "хинолиново жълто", "сънсет жълто", "кармоизин|азорубин", "понсо", "алура",
            "серен диоксид", "метабисулфит", "аспартам", "фосфорна киселина", "дифосфат", "трифосфат", "полифосфат"};
    private static final int[] CODES = {250, 249, 251, 252, 171, 102, 104, 110, 122, 124, 129, 220, 223, 951, 338, 450, 451, 452};

    private LabelText() { }

    /** Маха изрази като "без палмово масло", за да не се отчетат като наличие. */
    static String positive(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("(?<!\\p{L})без [^,.;()]*", " ");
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
        String text = recognized.replaceAll("(?<=\\p{L})-\\s*\\n\\s*(?=\\p{Ll})", "").replaceAll("\\s+", " ").trim();
        Matcher start = Pattern.compile("съставки\\s*[:;.]?\\s*", FLAGS).matcher(text);
        if (start.find()) text = text.substring(start.end());
        Matcher end = Pattern.compile("(средни )?хранителн[аи] (информация|стойност)|да се съхранява|съхранявай|най-добър до|"
                + "нетно|производител|произведено", FLAGS).matcher(text);
        if (end.find() && end.start() > 20) text = text.substring(0, end.start());
        return text.trim();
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
