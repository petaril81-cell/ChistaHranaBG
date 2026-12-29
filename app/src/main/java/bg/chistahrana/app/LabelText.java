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
            "серен диоксид|сулфит(?!но)|sulphur dioxide|sulfur dioxide", "метабисулфит|metabisulphite|metabisulfite", "аспартам|aspartame", "фосфорна киселина|phosphoric acid", "дифосфат|diphosphate|pyrophosphate", "трифосфат|triphosphate|tripolyphosphate", "полифосфат|polyphosphate|hexametaphosphate",
            "лецитин|lecithin", "лимонена киселина|citric acid", "натриев (?:би|хидроген)карбонат|сода бикарбонат|sodium bicarbonate|baking soda", "амониев (?:би|хидроген)?карбонат|ammonium (?:bi)?carbonate",
            "аскорбинова киселина|ascorbic acid", "млечна киселина|lactic acid", "калиев сорбат|potassium sorbate", "сорбинова киселина|sorbic acid", "натриев бензоат|sodium benzoate",
            "мононатриев глутамат|monosodium glutamate", "ксантан|xanthan", "гума гуар|гуарова гума|guar gum", "пектин|pectin", "карагенан|carrageenan", "калциев пропионат|calcium propionate", "калциев хлорид|calcium chloride|(?<!\\p{L})[cс][aа][cс][lлi1]\\s?2(?!\\d)",
            "малтитол|maltitol", "сорбитол|sorbitol", "ксилитол|xylitol", "еритритол|erythritol", "ацесулфам|acesulfame", "сукралоза|sucralose", "захарин(?!\\p{L})|saccharin", "стевиол|steviol",
            "моно- ?и ?диглицериди|mono- and diglycerides", "натриеви фосфати|sodium phosphates?", "калциеви фосфати|calcium phosphates?",
            "(?<!\\p{L})blue (?:no\\.? ?)?1(?!\\d)|brilliant blue fcf", "(?<!\\p{L})blue (?:no\\.? ?)?2(?!\\d)|indigo carmine", "(?<!\\p{L})red (?:no\\.? ?)?3(?!\\d)|erythrosine",
            "(?<!\\p{L})green (?:no\\.? ?)?3(?!\\d)|fast green", "citrus red", "калиев бромат|potassium bromate|bromated flour", "пропилпарабен|propylparaben", "метилпарабен|methylparaben",
            "бромирано растително масло|brominated vegetable oil", "азодикарбонамид|azodicarbonamide"};
    private static final int[] CODES = {250, 249, 251, 252, 171, 102, 104, 110, 122, 124, 129, 220, 223, 951, 338, 450, 451, 452,
            322, 330, 500, 503, 300, 270, 202, 200, 211, 621, 415, 412, 440, 407, 282, 509, 965, 420, 967, 968, 950, 955, 954, 960, 471, 339, 341,
            133, 132, 127, 143, 121, 924, 216, 218, 443, 927};

    private static final Pattern INS = Pattern.compile("(?<!\\p{L})ins\\s?(\\d{3,4})(?!\\d)", FLAGS);
    private static final Pattern CLASS = Pattern.compile("(?<!\\p{L})(?:colou?rs?|colou?ring|preservatives?|emulsifiers?|thickeners?|antioxidants?|acidity regulators?|flavou?r enhancers?|stabili[sz]ers?"
            + "|raising agents?|sweeteners?|humectants?|food acids?|mineral salts?|gelling agents?|anti-?caking agents?|firming agents?|glazing agents?|vegetable gums?|acids?)\\s*[(\\[]([^()\\[\\]]{3,80})[)\\]]", FLAGS);

    /** „Може да съдържа следи от…“ не е съставка. */
    private static final String MAYBE = "(?<!\\p{L})(?:може да съдържа|may contain|puede contener|pode conter|peut contenir|pu[oò] contenere|mo[zż]e zawiera[cć]|poate con[tțţ]ine|m[uůú][zž]e obsahovat|m[oô][zž]e obsahova[tť]|mo[zž]e sadr[zž]avati|lahko vsebuje"
            + "|kan inneh[åa]lla|может содержать|може містити|може да содржи)[^.;]{0,120}|(?<!\\p{L})kann [^.;]{0,120}?enthalten|(?<!\\p{L})kan [^.;]{0,120}?bevatten|[^.;,:]{0,120}(?:tartalmazhat|i[cç]erebilir)";

    private LabelText() { }

    /** Маха изрази като "без палмово масло", за да не се отчетат като наличие. */
    static String positive(String text) {
        return Russian.words(text.toLowerCase(Locale.ROOT))
                .replaceAll(MAYBE, " ")
                .replaceAll("(?<!\\p{L})(?:без|no|without|free from|sin|sem|ohne|sans|senza|bez|f[aă]r[aă]|zonder|utan|brez) [^,.;()]*", " ")
                .replaceAll("[^,.;():]*(?<!\\p{L})(?:i[cç]ermez|n[eé]lk[uü]l)(?!\\p{L})", " ");
    }

    static TreeSet<Integer> codes(String text) {
        String value = positive(text);
        TreeSet<Integer> codes = new TreeSet<>();
        Matcher matcher = NUMBER.matcher(value);
        while (matcher.find()) codes.add(Integer.parseInt(matcher.group(1)));
        for (int i = 0; i < NAMES.length; i++) {
            if (Pattern.compile(NAMES[i]).matcher(value).find()) codes.add(CODES[i]);
        }
        Foreign.codes(value, codes);
        // Номерата по Codex (INS) без „E“: „INS 202“ или „Colour (102, 133)“, както в Азия, Австралия, Америка и Африка.
        Matcher ins = INS.matcher(value);
        while (ins.find()) codes.add(Integer.parseInt(ins.group(1)));
        Matcher group = CLASS.matcher(value);
        while (group.find()) {
            Matcher number = Pattern.compile("(?<![\\d.,%])(\\d{3,4})[a-z]?(?![\\d%]|[.,]\\d|\\s?(?:g|mg|ml|%)(?!\\p{L}))").matcher(group.group(1));
            while (number.find()) {
                int code = Integer.parseInt(number.group(1));
                if (code >= 100 && code <= 1599) codes.add(code);
            }
        }
        return codes;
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
