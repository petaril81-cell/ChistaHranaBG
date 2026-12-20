package bg.chistahrana.app;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Намира съставките и хранителните стойности в текста, разчетен от снимка на опаковка. */
final class Label {
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    /** Как започва списъкът със съставки и на кой език е. По-предните се предпочитат. */
    private static final String[][] STARTS = {
            {"bg", "съставки(?:те)?|състав"}, {"en", "ingredients"}, {"de", "zutaten"}, {"fr", "ingr[ée]dients"}, {"es", "ingredientes"},
            {"it", "ingredienti"}, {"ro", "ingrediente"}, {"pl", "sk[łl]adniki"}, {"cs", "slo[žz]en[íi]"}, {"sk", "zlo[žz]enie"},
            {"hu", "[öo]sszetev[őo]k"}, {"hr", "sastojci"}, {"sl", "sestavine"}, {"nl", "ingredi[ëe]nten"}, {"sv", "ingredienser"},
            {"tr", "[iİ]çindekiler"}, {"mk", "состојки"}, {"ru", "состав"}, {"uk", "склад"}};
    private static final Pattern END = Pattern.compile(("може да съдържа|съдържа следи|възможно е да съдържа|да се съхранява|да\\s*се\\s*с\\p{L}{0,4}ран|съхранява(?:й|не)|"
            + "(?:средн\\p{L}+ )?хранителн\\p{L}+ (?:информация|стойност|състав)|най.?добър|годен до|срок на годност|нетно|нето |произве(?:ден|жда)|"
            + "производител|вносител|дистрибутор|may contain|nutrition|store in|keep in|best before|net w|produced|manufactured|distributed|"
            + "kann spuren|n[äa]hrwert|peut contenir|valeurs nutri|puede contener|informaci[óo]n nutri|pu[òo] contenere|valori nutri|poate con[țt]ine|"
            + "mo[żz]e zawiera[ćc]|warto[śs][ćc] od[żz]yw|m[ůu][žz]e obsahovat|m[ôo][žz]e obsahova[ťt]|v[ýy][žz]ivov|может содержать|пищевая ценность|продукти от тях|"
            // Три алергена подред са от „може да съдържа следи от…“, дори началото да не се чете.
            + "(?:(?:яйца|фъстъци|ядки|сусам|лупина?|синап|горчица|целина|соя|мляко)[, ]+(?:и )?){2}(?:яйца|фъстъци|ядки|сусам|лупина?|синап|горчица|целина)|\\p{IsGreek}{4,}").replace(" ", "\\s+"), FLAGS);
    /** Имената на стойностите в таблицата на различни езици. */
    static final String SUGARS = "захари|sugars?|zucker|sucres|az[úu]cares|zuccheri|zaharuri|cukry|cukrov|šećeri|шеќери|сахара?|сахаров";
    static final String SATURATED = "наситени|saturates?|saturated|ges[äa]ttigte|satur[ée]s|saturadas|saturi|saturate|satura[țt]i|nasycone|nasycen[ée]|nas[ýy]ten[ée]|zasi[ćc]ene|заситени|насыщенны[ехй]|насыщенных";
    static final String SALT = "сол|salt|salz|sel|sal|sale|sare|s[óo]l|s[ůu]l|so[ľl]|соль|соли";
    static final String PROTEINS = "белтъчини|белтъци|протеини?|proteins?|eiwei[ßs]+|prot[ée]ines|prote[íi]nas|proteine|proteiny|bia[łl]ko|b[íi]lkoviny|bielkoviny|proteini|белковини|белки|белок|белков";
    static final String FIBRE = "влакнини|фибри|fib(?:re|er)s?|ballaststoffe|b[łl]onnik|vl[áa]knina|fibra|пищевые волокна|клетчатка";
    static final String FAT = "мазнини|fat|fats|fett|tuky|tłuszcz|gr[ăa]simi|mati[èe]res grasses|grasas|grassi|masti|масти|жиры|жир|жиров";
    static final String CARBS = "въглехидрати|въгле|carbohydrates?|kohlenhydrate|w[ęe]glowodany|sacharidy|glucides?|carboidrati|hidratos|јаглехидрати|углеводы|углеводов";
    static final String POLYOLS = "полиоли|polyols?|poliole|polyole|mehrwertige";
    private static final String[] VALUES = {SUGARS, SATURATED, SALT, PROTEINS, FIBRE, FAT, CARBS, POLYOLS, "kj|kcal|енергия|energy|energie|energia|энергетическая|калорийность|ккал|кдж"};
    /** Производител, телефон, сайт и дълги номера, попаднали между съставките. */
    private static final Pattern NOISE = Pattern.compile("(?<!\\p{L})\\p{L}*(?:зведен|извед)\\p{L}*\\s+в\\s+българия\\.?|(?:produced|made)\\s+in\\s+bulgaria\\.?|"
            + "(?:тел|tel|phone|факс|fax)\\s*[.:]+\\s*[+\\d][\\d\\s/()-]{5,},?|\\+359[\\d\\s/()-]{6,},?|(?:https?://)?www\\.[\\w.-]+|"
            + "[\\w.-]+@[\\w.-]+|(?<![\\d,.])\\d[\\d ]{8,}\\d(?![\\d,.%])|"
            // Отпечатаните дата, час и партида. Числата в списъка са проценти, грамове или Е-номера.
            + "(?<![\\d,.])(?:\\d{1,4}[\\s./]+){0,3}\\d{2}:\\d{2}(?::\\d{2})?(?!\\d)|(?<![\\d,.])\\d{1,2}[./]\\d{1,2}[./]\\d{2,4}(?!\\d)|"
            + "(?<![\\p{L}\\d,.:-])(?<![eеi]\\s)\\d{4,}(?!\\d|[,.]\\d|\\s?(?:%|\\p{L}{1,2}(?!\\p{L})))", FLAGS);
    /** Чести думи от съставките: в тях се поправят една-две сгрешени букви. */
    private static final String[] WORDS = ("съставки растителна растително растителни мазнина мазнини палмова палмово палмов палмоядкова хидрогенирана хидрогенирани "
            + "частично слънчогледово рапично пшенично брашно царевично царевична нишесте захар глюкозен глюкозо фруктозен сироп декстроза малтодекстрин "
            + "суроватка обезмаслено пълномаслено пълномаслена мляко сухо прах какао какаова какаово маса шоколад лешници фъстъци фъстъчена бадеми "
            + "емулгатор емулгатори лецитин лецитини соев соева слънчогледов набухвател набухватели бикарбонат амониев натриев калиев стабилизатор "
            + "стабилизатори консервант консерванти антиоксидант антиоксиданти нитрит нитрат сорбат бензоат оцветител оцветители аромат аромати ароматизант "
            + "подправки регулатор киселинност киселина лимонена аскорбинова сгъстител сгъстители овкусител подсладител подсладители аспартам "
            + "малтитол сорбитол свинско телешко говеждо пилешко пуешко месо сланина протеин глутен екстракт яйца яйчен белтъчини наситени захари "
            + "подправка ароматизанти калциев калциеви динатриев тринатриев киселинността овкусители свински пилешки говежди стартерна").split(" ");
    private static final String LATIN = "ABCEHKMOPTXYaceopxykmuTbHB";
    private static final String CYRILLIC = "АВСЕНКМОРТХУасеорхукмиТьНВ";

    /** Код на контролния орган (BG-BIO-07, DE-ÖKO-001) или изречението за биологично земеделие: без сертификат са забранени в ЕС. */
    private static final Pattern ORGANIC = Pattern.compile("(?<!\\p{L})\\p{L}{2}\\s?-\\s?(?:bio|био|öko|oko|eko|eco|org)\\s?-\\s?\\d{2,3}(?!\\d)|"
            + "биологично\\s+(?:земеделие|производство)|organic\\s+(?:farming|agriculture|production)|(?:ökologische|biologische)[mnr]?\\s+(?:landbau|anbau|landwirtschaft)|"
            + "agriculture\\s+biologique|agricoltura\\s+biologica|agricultura\\s+ecol[óo]gica|agricultur[ăa]\\s+ecologic[ăa]", FLAGS);

    private static final Pattern CHEESE = Pattern.compile("(?<!\\p{L})(?:кашкавал|сирене|cheese)(?!\\p{L})", FLAGS);

    /** Руски текст: две и повече букви, които ги няма в българския, или заглавието „Состав“. */
    private static final Pattern FOREIGN = Pattern.compile("[ыэё](?s:.*)[ыэё]|[їєґ](?s:.*)[їєґ]|(?:і(?s:.*)){4}|[ѓќљњџѕј](?s:.*)[ѓќљњџѕј]|(?<!\\p{L})состав(?!\\p{L})", FLAGS);
    private static final Pattern WEAK_END = Pattern.compile("^(?:най|годен|срок|нет|произв|вносител|дистрибутор|best|net|produced|manufactured|distributed)", FLAGS);
    private static final Pattern BULGARIAN = Pattern.compile("(?<!\\p{L})(?:съставки(?:те)?|състав)(?!\\p{L})\\s*[:;.]?\\s*", FLAGS);
    private static final Pattern ANY = any();
    private static final Pattern TABLE = Pattern.compile("енергийна|хранителна информация|nutrition|\\d\\s*(?:kj|kcal|ккал)", FLAGS);

    /** Спира четенето, щом българският списък е прочетен докрай. */
    static final Ocr.Guide GUIDE = new Ocr.Guide() {
        @Override
        public boolean started(String text) {
            return ANY.matcher(letters(text)).find() || TABLE.matcher(text).find();
        }

        @Override
        public boolean ingredients(String text) {
            return ANY.matcher(letters(text)).find();
        }

        @Override
        public boolean finished(String text) {
            String fixed = letters(text);
            Matcher start = BULGARIAN.matcher(fixed);
            if (!start.find() || fixed.length() <= start.end() + 10) return false;
            String list = fixed.substring(start.end());
            return end(list) >= 0 || foreign(list) < list.length();
        }

        @Override
        public int values(Ocr.Result result) {
            return new Label(result).values();
        }

        @Override
        public boolean nutrition(String text) {
            String fixed = letters(text);
            int names = 0;
            for (String name : new String[]{FAT, SATURATED, CARBS, PROTEINS}) {
                if (Pattern.compile("(?<!\\p{L})(?:" + name + ")(?!\\p{L})", FLAGS).matcher(fixed).find()) names++;
            }
            return names >= 2;
        }

        @Override
        public boolean sentence(String text) {
            String fixed = letters(text);
            if (!TABLE.matcher(fixed).find() && !Pattern.compile("хранителн", FLAGS).matcher(fixed).find()) return false;
            if (Double.isNaN(energy(fixed))) return true;
            for (String name : new String[]{SATURATED, SUGARS, PROTEINS}) {
                if (!Pattern.compile("(?<!\\p{L})(?:" + name + ")(?!\\p{L})", FLAGS).matcher(fixed).find()) return true;
            }
            return false;
        }
    };

    /** Къде свършва списъкът; -1, ако краят не се вижда. Надпис насред ред без точка преди него е от съседна колона. */
    private static int end(String list) {
        Matcher matcher = END.matcher(list);
        for (int from = Math.min(10, list.length()); matcher.find(from); from = matcher.end()) {
            int before = matcher.start() - 1;
            while (before >= 0 && (list.charAt(before) == ' ' || list.charAt(before) == Ocr.UNCLEAR)) before--;
            if (before < 0 || ".;:!*)\n".indexOf(list.charAt(before)) >= 0 || !WEAK_END.matcher(matcher.group()).find()) return matcher.start();
        }
        return -1;
    }

    /** Къде след българския списък започва текст на латиница; дължината на текста, ако няма такъв. */
    private static int foreign(String list) {
        int place = 0;
        for (String line : list.split("\\n")) {
            int latin = line.replaceAll("[^\\p{IsLatin}]", "").length();
            int cyrillic = line.replaceAll("[^\\p{IsCyrillic}]", "").length();
            if (place > 0 && latin > 14 && latin > 2 * cyrillic) return place;
            place += line.length() + 1;
        }
        return list.length();
    }

    private static Pattern any() {
        StringBuilder names = new StringBuilder();
        for (String[] start : STARTS) names.append(names.length() == 0 ? "" : "|").append(start[1]);
        return Pattern.compile("(?<!\\p{L})(?:" + names + ")(?!\\p{L})", FLAGS);
    }

    /** Списъкът със съставки; празен, ако няма такъв. */
    String ingredients = "";
    String language = "bg";
    /** Колко реда са неясни и дали списъкът изглежда прекъснат. */
    int unclear;
    int lines;
    /** Намерена ли е думата „Съставки“. */
    boolean titled;
    boolean drink;
    /** Сирене или кашкавал: при тях белтъчините винаги се броят в полезността. */
    boolean cheese;
    final boolean organic;
    /** Целият прочетен текст, ред по ред. */
    final String all;
    double sugars = Double.NaN;
    double saturated = Double.NaN;
    double salt = Double.NaN;
    /** Енергия в kJ, белтъчини и фибри на 100 г, за оценката на хранителните качества. */
    double energy = Double.NaN;
    double proteins = Double.NaN;
    double fibre = Double.NaN;

    Label(Ocr.Result recognized) {
        String rows = letters(recognized.rows);
        organic = ORGANIC.matcher(rows).find() || ORGANIC.matcher(letters(recognized.blocks)).find();
        all = rows.replace(String.valueOf(Ocr.UNCLEAR), "").replaceAll("\\s+", " ").trim();
        double[] text = {energy(rows), amount(rows, FAT), amount(rows, SATURATED), amount(rows, CARBS), amount(rows, SUGARS),
                amount(rows, POLYOLS), amount(rows, FIBRE), amount(rows, PROTEINS), amount(rows, SALT)};
        double[] values = better(recognized.table, text);
        double[] sentence = Table.sentence(rows);
        if (sentence != null && Table.sound(sentence) > (values == null ? 0 : Table.sound(values))) values = sentence;
        if (values != null) {
            energy = values[Table.ENERGY];
            sugars = values[Table.SUGARS];
            saturated = values[Table.SATURATED];
            salt = values[Table.SALT];
            proteins = values[Table.PROTEINS];
            fibre = values[Table.FIBRE];
        }
        drink = Pattern.compile("100\\s?(?:мл|ml)(?!\\p{L})", FLAGS).matcher(rows).find();

        String best = "";
        for (String[] start : STARTS) {
            // След думата трябва да има двоеточие или нов ред, за да не се хване от изречение.
            Pattern title = Pattern.compile("(?<!\\p{L})(?:" + start[1] + ")(?!\\p{L})\\s*[:;.]?\\s*", FLAGS);
            for (String block : letters(recognized.blocks).split("\\n\\n")) {
                Matcher matcher = title.matcher(block);
                if (!matcher.find()) continue;
                String found = block.substring(matcher.end());
                if (found.length() > best.length()) {
                    best = found;
                    // Неяснотата е отбелязана пред реда, в който е заглавието.
                    int line = block.lastIndexOf('\n', matcher.start()) + 1;
                    if (block.charAt(line) == Ocr.UNCLEAR) best = Ocr.UNCLEAR + best;
                }
            }
            if (best.length() >= 15) {
                language = start[0];
                titled = true;
                break;
            }
            best = "";
        }
        if (!titled) {
            // Заглавие със сгрешена буква, напр. „Съставни“ или „Смставки“.
            Pattern title = Pattern.compile("(?<!\\p{L})с\\p{L}{1,2}тав\\p{L}{0,4}\\s*[:;.]?\\s*", FLAGS);
            for (String block : letters(recognized.blocks).split("\\n\\n")) {
                Matcher matcher = title.matcher(block);
                if (!matcher.find() || block.length() - matcher.end() <= Math.max(14, best.length())) continue;
                int line = block.lastIndexOf('\n', matcher.start()) + 1;
                best = (block.charAt(line) == Ocr.UNCLEAR ? String.valueOf(Ocr.UNCLEAR) : "") + block.substring(matcher.end());
                titled = true;
            }
        }
        if (!titled) {
            for (String block : letters(recognized.blocks).split("\\n\\n")) if (block.length() > best.length()) best = block;
            language = best.matches("(?s).*\\p{IsCyrillic}.*") ? "bg" : "en";
        }
        // Надписи от съседната колона, които не са край на списъка.
        best = NOISE.matcher(best).replaceAll(" ").replaceAll("\\(\\s*\\(", "(");
        if (language.equals("bg")) best = best.substring(0, Math.min(best.length(), foreign(best)));
        int end = end(best);
        boolean complete = end >= 0;
        if (complete) best = best.substring(0, end);
        for (String line : best.split("\\n")) {
            if (line.trim().isEmpty()) continue;
            lines++;
            if (line.indexOf(Ocr.UNCLEAR) >= 0) unclear++;
        }
        // Букви, които ги няма в българския.
        if (language.equals("bg")) best = best.replace('ы', 'ъ').replace('э', 'е');
        best = best.replace(String.valueOf(Ocr.UNCLEAR), "").replaceAll("(?<=\\p{L})-\\s*\\n\\s*(?=\\p{Ll})", "").replaceAll("\\s+", " ").replaceAll(" (?=[,;)])", "").trim();
        if (!complete && (best.endsWith(",") || best.endsWith("-") || best.endsWith(":")
                || count(best, '(') > count(best, ')'))) unclear++;
        // Изгубен край на реда: „соев лецити“, „ка прах“.
        // Речникът и правописът са български и биха „поправили“ руските думи: „сахар“ в „захар“.
        boolean slavic = language.equals("ru") || language.equals("uk");
        if (!slavic) best = correct(best.replaceAll("ь(?![оО])(?=\\p{L})", "ъ"));
        ingredients = best.replaceAll("(?<!\\p{L})([Лл])ецити(?!\\p{L})", "$1ецитин").replaceAll("(?<!\\p{L})ка прах(?!\\p{L})", "какао прах");
        // Овалният знак на мандрата (BG и номер) попада след списъка.
        ingredients = ingredients.replaceAll("\\s+[BВ]G$", "");
        cheese = CHEESE.matcher(all).find() && Pattern.compile("^[^,.;]{0,40}(?:мляко|milk)", FLAGS).matcher(ingredients).find();
    }

    /** Избира четенето, при което сметката с енергията излиза; null, ако и двете са с видима грешка. */
    private static double[] better(double[] table, double[] text) {
        int first = table == null ? 0 : Table.sound(table);
        int second = Table.sound(text);
        if (first == 0 && second == 0) return null;
        return first > second || first == second && count(table) >= count(text) ? table : text;
    }

    private static int count(double[] values) {
        int count = 0;
        for (double value : values) if (!Double.isNaN(value)) count++;
        return count;
    }

    /** Колко от стойностите в таблицата са прочетени. */
    int values() {
        int count = 0;
        for (double value : new double[]{energy, sugars, saturated, salt, proteins}) if (!Double.isNaN(value)) count++;
        return count;
    }

    /** „kJ“ с латински или кирилски букви; „Ј“ понякога е сръбската буква. */
    static final Pattern JOULES = Pattern.compile("(?<![\\d.,])(\\d{1,2}\\s\\d{3}|\\d{2,4})(?:[.,]\\d)?\\s*(?:[kк]?\\s?[jј](?!\\p{L})|кдж)", FLAGS);

    static double energy(String rows) {
        Matcher joules = JOULES.matcher(rows);
        double value = Double.NaN;
        if (joules.find()) value = Double.parseDouble(joules.group(1).replaceAll("\\s", ""));
        else {
            Matcher calories = Pattern.compile("(?<![\\d.,])(\\d{1,3})(?:[.,]\\d)?\\s*(?:[kк][cсk][aа][lл1i]|ккал)", FLAGS).matcher(rows);
            if (calories.find()) value = Double.parseDouble(calories.group(1)) * 4.184;
        }
        return value <= 3800 ? value : Double.NaN;
    }

    /** Ако много от редовете са неясни, оценката би била подвеждаща. Без заглавие „Съставки“ се иска по-ясен текст. */
    boolean clear() {
        return ingredients.length() >= 10 && unclear * (titled ? 2 : 4) <= lines;
    }

    private static int count(String text, char c) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) if (text.charAt(i) == c) count++;
        return count;
    }

    /** Поправя смесени латински и кирилски букви в една дума. */
    static String letters(String text) {
        boolean foreign = FOREIGN.matcher(text).find();
        Matcher word = Pattern.compile("\\p{L}+").matcher(text);
        StringBuffer out = new StringBuffer();
        while (word.find()) {
            String value = word.group();
            if (value.matches(".*\\p{IsCyrillic}.*") && value.matches(".*\\p{IsLatin}.*")) {
                // Ако всички кирилски букви имат латински двойник, а обратното не е вярно, думата е латинска.
                String latin = swap(value, CYRILLIC, LATIN);
                String cyrillic = swap(value, LATIN, CYRILLIC);
                value = latin.matches("\\p{IsLatin}+") && !cyrillic.matches("\\p{IsCyrillic}+") ? latin : cyrillic;
            }
            // В българския „ь“ стои само пред „о“.
            if (!foreign) value = value.replaceAll("ь(?![оО])(?=\\p{L})", "ъ");
            word.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        word.appendTail(out);
        // Е-номер със сгрешени знаци: "£102", "Е25О", "ЕЗЗ0".
        Matcher number = Pattern.compile("(?<![\\p{L}\\d])([EЕeе£€])\\s?([0-9OОoоЗзSsБбIl|]{3})(?![\\p{L}\\d]{2})").matcher(out.toString());
        out = new StringBuffer();
        while (number.find()) {
            String digits = number.group(2);
            String fixed = digits.replaceAll("[OОoо]", "0").replaceAll("[Зз]", "3").replaceAll("[Ss]", "5").replaceAll("[Бб]", "6").replaceAll("[Il|]", "1");
            boolean likely = digits.replaceAll("\\D", "").length() >= 2;
            number.appendReplacement(out, Matcher.quoteReplacement(likely ? "E" + fixed : number.group()));
        }
        number.appendTail(out);
        // "З9%" с кирилско З.
        out = new StringBuffer(out.toString().replaceAll("(?<![\\p{L}\\d])[Зз](\\d?(?:[.,]\\d+)?\\s?%)", "3$1"));
        // Знакът % понякога се разчита като 96: "2596" вместо "25%".
        return out.toString().replaceAll("(?<![eеEЕ]\\s)(?<![\\p{L}\\d.,-])(\\d{1,2}(?:[.,]\\d)?)\\s?96(?!\\d)", "$1%");
    }

    private static String swap(String value, String from, String to) {
        StringBuilder swapped = new StringBuilder();
        for (char c : value.toCharArray()) {
            int i = from.indexOf(c);
            swapped.append(i < 0 ? c : to.charAt(i));
        }
        return swapped.toString();
    }

    private static String correct(String text) {
        Matcher word = Pattern.compile("\\p{IsCyrillic}{5,}").matcher(text);
        StringBuffer out = new StringBuffer();
        while (word.find()) {
            String value = word.group().toLowerCase(Locale.ROOT);
            String closest = null;
            int least = value.length() >= 8 ? 3 : 2;
            String whole = value;
            for (String known : WORDS) {
                if (known.equals(value)) {
                    closest = null;
                    break;
                }
                int distance = Math.abs(known.length() - value.length()) >= least || known.length() < 5 ? least : distance(known, value);
                // Различен само край е друга форма на думата, а не грешка.
                if (distance < least && !known.startsWith(whole) && !whole.startsWith(known) && !(value.startsWith(known.substring(0, known.length() - 2)) && value.matches(".*[аоиеят]"))) {
                    least = distance;
                    closest = known;
                }
            }
            word.appendReplacement(out, closest == null ? word.group() : closest);
        }
        word.appendTail(out);
        return out.toString();
    }

    private static int distance(String a, String b) {
        int[] row = new int[b.length() + 1];
        for (int j = 0; j < row.length; j++) row[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int corner = row[0];
            row[0] = i;
            for (int j = 1; j < row.length; j++) {
                int above = row[j];
                row[j] = Math.min(Math.min(row[j], row[j - 1]) + 1, corner + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                corner = above;
            }
        }
        return row[b.length()];
    }

    /**
     * Първото число в грамове след името; NaN, ако липсва или е невъзможно. Между тях може да е същото име на други езици
     * („Protein/Белтъчини/Białko: 5,1 g“), но не и името на друга стойност.
     */
    private static double amount(String rows, String name) {
        Matcher matcher = Pattern.compile("(?<!\\p{L})(?:" + name + ")(?!\\p{L})([^\\d]{0,110}?)(\\d{1,2}(?:[.,]\\d{1,3})?)\\s*(?:г|g|д|гр)(?!\\p{L})", FLAGS).matcher(rows);
        while (matcher.find()) {
            String between = matcher.group(1);
            boolean other = false;
            for (String value : VALUES) {
                other |= !value.equals(name) && Pattern.compile("(?<!\\p{L})(?:" + value + ")(?!\\p{L})", FLAGS).matcher(between).find();
            }
            if (other) continue;
            String number = matcher.group(2).replace(',', '.');
            // "045" е "0,45" с изгубена запетая.
            if (number.matches("0\\d.*")) continue;
            return Double.parseDouble(number);
        }
        return Double.NaN;
    }
}
