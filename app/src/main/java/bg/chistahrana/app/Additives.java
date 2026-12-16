package bg.chistahrana.app;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Оценка за всяка добавка: r рискова (добавя поне 10 точки вредност), y съмнителна, g без известен проблем при обичайна употреба.
 * Подредбата е на приложението, по становищата на EFSA и IARC и наблюдението NutriNet-Santé; не е официален списък.
 */
final class Additives {
    static final class Entry {
        final String code;
        /** r, y, g или ?, ако добавката не е в списъка. */
        final char level;
        final String name;

        Entry(String code, char level, String name) {
            this.code = code;
            this.level = level;
            this.name = name;
        }
    }

    private static final String[] TABLE = {
            "100 g Куркумин|Curcumin", "101 g Рибофлавин|Riboflavin", "102 r Тартразин|Tartrazine", "104 r Хинолиново жълто|Quinoline yellow",
            "110 r Сънсет жълто|Sunset yellow", "120 y Кармин|Carmine", "122 r Азорубин|Azorubine", "123 y Амарант|Amaranth", "124 r Понсо 4R|Ponceau 4R",
            "127 y Еритрозин|Erythrosine", "129 r Алура червено|Allura red", "131 y Патентно синьо|Patent blue", "132 y Индиготин|Indigotine",
            "133 y Брилянтно синьо|Brilliant blue", "140 g Хлорофили|Chlorophylls", "141 g Медни хлорофили|Copper chlorophylls", "142 y Зелено S|Green S",
            "150a g Обикновен карамел|Plain caramel", "150b y Карамел|Caramel", "150c y Амониев карамел|Ammonia caramel",
            "150d y Сулфитно-амониев карамел|Sulphite ammonia caramel", "150 y Карамел|Caramel", "151 y Брилянтно черно|Brilliant black", "155 y Кафяво HT|Brown HT",
            "160a g Каротини|Carotenes", "160b y Анато|Annatto", "160c g Екстракт от пипер|Paprika extract", "160d g Ликопен|Lycopene", "160 g Каротеноиди|Carotenoids",
            "161b g Лутеин|Lutein", "162 g Червено цвекло|Beetroot red", "163 g Антоциани|Anthocyanins", "170 g Калциев карбонат|Calcium carbonate",
            "171 r Титанов диоксид|Titanium dioxide", "172 y Железни оксиди|Iron oxides", "173 y Алуминий|Aluminium",
            "200 y Сорбинова киселина|Sorbic acid", "202 y Калиев сорбат|Potassium sorbate", "210 y Бензоена киселина|Benzoic acid",
            "211 y Натриев бензоат|Sodium benzoate", "212 y Калиев бензоат|Potassium benzoate", "220 r Серен диоксид|Sulphur dioxide", "221 r Натриев сулфит|Sodium sulphite",
            "222 r Натриев бисулфит|Sodium bisulphite", "223 r Натриев метабисулфит|Sodium metabisulphite", "224 r Калиев метабисулфит|Potassium metabisulphite",
            "226 r Калциев сулфит|Calcium sulphite", "227 r Калциев бисулфит|Calcium bisulphite", "228 r Калиев бисулфит|Potassium bisulphite",
            "249 r Калиев нитрит|Potassium nitrite", "250 r Натриев нитрит|Sodium nitrite", "251 r Натриев нитрат|Sodium nitrate", "252 r Калиев нитрат|Potassium nitrate",
            "260 g Оцетна киселина|Acetic acid", "261 g Калиеви ацетати|Potassium acetates", "262 g Натриеви ацетати|Sodium acetates", "263 g Калциев ацетат|Calcium acetate",
            "270 g Млечна киселина|Lactic acid", "280 g Пропионова киселина|Propionic acid", "281 g Натриев пропионат|Sodium propionate",
            "282 g Калциев пропионат|Calcium propionate", "290 g Въглероден диоксид|Carbon dioxide", "296 g Ябълчена киселина|Malic acid",
            "300 g Аскорбинова киселина (витамин C)|Ascorbic acid (vitamin C)", "301 g Натриев аскорбат|Sodium ascorbate", "304 g Аскорбилпалмитат|Ascorbyl palmitate",
            "306 g Токофероли (витамин E)|Tocopherols (vitamin E)", "307 g Алфа-токоферол|Alpha-tocopherol", "310 y Пропилгалат|Propyl gallate",
            "316 g Натриев ериторбат|Sodium erythorbate", "319 y TBHQ|TBHQ", "320 y BHA|BHA", "321 y BHT|BHT", "322 g Лецитини|Lecithins",
            "325 g Натриев лактат|Sodium lactate", "326 g Калиев лактат|Potassium lactate", "327 g Калциев лактат|Calcium lactate", "330 g Лимонена киселина|Citric acid",
            "331 g Натриеви цитрати|Sodium citrates", "332 g Калиеви цитрати|Potassium citrates", "333 g Калциеви цитрати|Calcium citrates", "334 g Винена киселина|Tartaric acid",
            "338 y Фосфорна киселина|Phosphoric acid", "339 y Натриеви фосфати|Sodium phosphates", "340 y Калиеви фосфати|Potassium phosphates",
            "341 y Калциеви фосфати|Calcium phosphates", "343 y Магнезиеви фосфати|Magnesium phosphates", "385 y ЕДТА|EDTA",
            "400 g Алгинова киселина|Alginic acid", "401 g Натриев алгинат|Sodium alginate", "406 g Агар|Agar", "407 y Карагенан|Carrageenan", "410 g Гума от рожков|Locust bean gum",
            "412 g Гума гуар|Guar gum", "414 g Гума арабика|Gum arabic", "415 g Ксантанова гума|Xanthan gum", "418 g Гелан|Gellan gum",
            "420 y Сорбитол|Sorbitol", "421 y Манитол|Mannitol", "422 g Глицерол|Glycerol", "433 y Полисорбат 80|Polysorbate 80", "435 y Полисорбат 60|Polysorbate 60",
            "440 g Пектини|Pectins", "450 y Дифосфати|Diphosphates", "451 y Трифосфати|Triphosphates", "452 y Полифосфати|Polyphosphates", "460 g Целулоза|Cellulose",
            "461 g Метилцелулоза|Methyl cellulose", "464 g Хидроксипропилметилцелулоза|HPMC", "466 y Карбоксиметилцелулоза|Carboxymethyl cellulose",
            "470 g Соли на мастни киселини|Fatty acid salts", "471 y Моно- и диглицериди|Mono- and diglycerides", "472 y Естери на моноглицериди|Monoglyceride esters",
            "475 y Полиглицеролови естери|Polyglycerol esters", "476 y Полиглицерол полирицинолеат|PGPR", "481 y Натриев стеароиллактилат|Sodium stearoyl lactylate",
            "500 g Натриеви карбонати (сода)|Sodium carbonates", "501 g Калиеви карбонати|Potassium carbonates", "503 g Амониеви карбонати|Ammonium carbonates",
            "504 g Магнезиеви карбонати|Magnesium carbonates", "508 g Калиев хлорид|Potassium chloride", "509 g Калциев хлорид|Calcium chloride",
            "516 g Калциев сулфат|Calcium sulphate", "524 g Натриев хидроксид|Sodium hydroxide", "535 g Натриев фероцианид|Sodium ferrocyanide",
            "536 g Калиев фероцианид|Potassium ferrocyanide", "551 y Силициев диоксид|Silicon dioxide", "575 g Глюконо-делта-лактон|Glucono delta-lactone",
            "620 y Глутаминова киселина|Glutamic acid", "621 y Мононатриев глутамат|Monosodium glutamate", "627 g Динатриев гуанилат|Disodium guanylate",
            "631 g Динатриев инозинат|Disodium inosinate", "635 g Динатриеви рибонуклеотиди|Disodium ribonucleotides", "901 g Пчелен восък|Beeswax",
            "903 g Карнаубски восък|Carnauba wax", "904 g Шеллак|Shellac", "920 g L-цистеин|L-cysteine", "938 g Аргон|Argon", "941 g Азот|Nitrogen",
            "950 y Ацесулфам K|Acesulfame K", "951 y Аспартам|Aspartame", "952 y Цикламати|Cyclamates", "953 y Изомалт|Isomalt", "954 y Захарин|Saccharin",
            "955 y Сукралоза|Sucralose", "960 y Стевиолови гликозиди|Steviol glycosides", "962 y Аспартам-ацесулфам|Aspartame-acesulfame", "965 y Малтитол|Maltitol",
            "966 y Лактитол|Lactitol", "967 y Ксилитол|Xylitol", "968 y Еритритол|Erythritol", "1442 g Модифицирано нишесте|Modified starch",
            "1404 g Модифицирано нишесте|Modified starch", "1412 g Модифицирано нишесте|Modified starch", "1414 g Модифицирано нишесте|Modified starch",
            "1420 g Модифицирано нишесте|Modified starch", "1422 g Модифицирано нишесте|Modified starch", "1450 g Модифицирано нишесте|Modified starch"};
    private static final Map<String, String> BY_CODE = new HashMap<>();
    static {
        for (String line : TABLE) BY_CODE.put(line.substring(0, line.indexOf(' ')), line.substring(line.indexOf(' ') + 1));
    }
    /** Е-номер с буква накрая, напр. E150d или Е472е. */
    private static final Pattern LETTER = Pattern.compile("(?<![\\p{L}\\d])[eе]\\s?-?\\s?(\\d{3,4})\\s?([a-eавсде])(?![\\p{L}\\d])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private Additives() { }

    /** Добавките в продукта: първо рисковите, после съмнителните и останалите. */
    static List<Entry> find(List<String> tags, String ingredients) {
        TreeSet<Integer> numbers = LabelText.codes(ingredients);
        Map<Integer, String> letters = new HashMap<>();
        Matcher tag = Pattern.compile("en:e(\\d{3,4})([a-e]?)").matcher(tags.toString());
        while (tag.find()) {
            numbers.add(Integer.parseInt(tag.group(1)));
            if (!tag.group(2).isEmpty()) letters.put(Integer.parseInt(tag.group(1)), tag.group(2));
        }
        Matcher letter = LETTER.matcher(LabelText.positive(ingredients));
        while (letter.find()) {
            int i = "авсде".indexOf(letter.group(2).toLowerCase(Locale.ROOT));
            letters.put(Integer.parseInt(letter.group(1)), i < 0 ? letter.group(2).toLowerCase(Locale.ROOT) : "abcde".substring(i, i + 1));
        }
        Map<String, Entry> sorted = new TreeMap<>();
        for (int number : numbers) {
            String code = letters.containsKey(number) ? number + letters.get(number) : String.valueOf(number);
            String line = BY_CODE.containsKey(code) ? BY_CODE.get(code) : BY_CODE.get(String.valueOf(number));
            char level = line == null ? '?' : line.charAt(0);
            String name = line == null ? "" : line.substring(2).split("\\|")[Lang.bulgarian() ? 0 : 1];
            sorted.put("ryg?".indexOf(level) + String.format(Locale.ROOT, "%04d", number), new Entry("E" + code, level, name));
        }
        return new ArrayList<>(sorted.values());
    }
}
