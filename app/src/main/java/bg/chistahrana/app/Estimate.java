package bg.chistahrana.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Приблизителни захари, наситени мазнини и сол на 100 г, пресметнати от съставките и техния дял.
 * Стойностите за съставките са закръглени типични стойности. Използва се само когато в базите няма реални данни.
 */
final class Estimate {
    /** Съставка (английско име от Open Food Facts или българска дума), захари, наситени мазнини, сол на 100 г. Първото съвпадение важи. */
    private static final String[] TABLE = {
            "^e\\d 0 0 0",
            "salt$|^salt|sodium-chloride|сол$|^сол-|морска-сол 0 0 100",
            "water$|вода$|^вода 0 0 0",
            "palm-kernel|coconut-oil|coconut-fat|кокосово-масло|кокосова-мазнина 0 82 0",
            "palm|палмов|палмоядк 0 49 0",
            "cocoa-butter|какаово-масло 0 60 0",
            "milkfat|milk-fat|butterfat|butteroil 0 62 0",
            "peanut-butter|hazelnut-paste|nut-paste|фъстъчено-масло|лешников\\p{L}*-(?:паста|крем)|тахан 5 8 0.1",
            "buttermilk 5 0.5 0.2",
            "butter|краве-масло|^масло$ 0.6 52 0.1",
            "margarine|маргарин|майонеза 0.5 25 0.8",
            "cocoa-paste|cocoa-mass|cocoa-liquor|какаова-маса 1 33 0",
            "chocolate|шоколад 50 18 0.1",
            "cocoa|какао 1.5 7 0",
            "skimmed-milk-powder|skim-milk-powder|обезмаслено-сухо-мляко|обезмаслено-мляко-на-прах 52 0.5 1.3",
            "whole-milk-powder 38 17 0.9",
            "whey-protein|milk-protein|casein|(?:суроватъчен|млечен)-протеин|казеин|млечни-протеини 4 1.5 0.8",
            "whey-powder|whey$|lactoserum|whey-solids|суроватка 70 0.7 2",
            "lactose|лактоза 100 0 0",
            "milk-powder|powdered-milk|milk-solids|сухо-мляко|мляко-на-прах 45 8 1.1",
            "condensed-milk|кондензирано-мляко 55 5 0.3",
            "cream-cheese|крема-сирене 3 17 0.8",
            "sour-cream 3.5 12 0.1",
            "ice-cream 20 7 0.2",
            "cream|сметана 3 20 0.1",
            "feta|sirene|brined-cheese|white-cheese|сирене 1 15 3",
            "cheese|mozzarella|cheddar|emmental|gouda|parmesan|кашкавал|извара-пушена|пармезан|моцарела|чедър|ементал|гауда 0.5 18 1.7",
            "skimmed-milk|skim-milk|обезмаслено-мляко 5 0.1 0.1",
            "yogurt|yoghurt|кисело-мляко 4.7 2 0.1",
            "milk|мляко 4.8 2 0.1",
            "maltitol|sorbitol|xylitol|erythritol|isomalt|polyol|sweetener|stevia|sucralose|aspartame|acesulfame|steviol|малтитол|сорбитол|ксилитол|еритритол|подсладител|стевия|сукралоза 0 0 0",
            "maltodextrin|oligofructose|inulin|polydextrose|fibre|fiber|малтодекстрин|инулин|фибри 6 0 0",
            "syrup|molasses|treacle|сироп|меласа 75 0 0.1",
            "honey|^мед$ 80 0 0",
            "sugar-beet 8 0 0.1",
            "sugar|dextrose|fructose|glucose|sucrose|caramel|захар|глюкоза|фруктоза|декстроза 98 0 0",
            "soy-sauce|soya-sauce|соев-сос 2 0 14",
            "hydrolysed|bouillon|stock|broth-powder|yeast-extract 2 0.2 10",
            "olives|маслини 0.5 2 3",
            "olive|зехтин|маслиново 0 14 0",
            "sunflower|rapeseed|canola|corn-oil|maize-oil|soybean-oil|soya-oil|vegetable-oil|vegetable-fat|oil-and-fat|[a-z]-oil$|^oil$|слънчогледов|рапично|растително-масло|растителна-мазнина|растителни-мазнини|растителни-масла|олио 0 12 0",
            "shea|illipe|sal-fat 0 55 0",
            "lard|pork-fat|bacon-fat|beef-fat|tallow|pork-back-fat|animal-fat|сланина|свинска-мас 0 38 0",
            "bacon|pork-belly|pancetta|бекон 0 14 1.5",
            "sausage|salami|ham$|ham-|chorizo|салам|наденица|шунка 0.8 7 2.2",
            "pork-rind|pork-skin|свински-кожи|свинска-кожа 0 9 0.3",
            "pork|lamb|mutton|свинск|агнешк|(?:^|-)овч[еи] 0 5.5 0.2",
            "beef|veal|говежд|телешк 0 5 0.2",
            "chicken-skin|duck|goose 0 9 0.2",
            "chicken|turkey|poultry|rabbit|пилешк|пуешк 0 1.5 0.2",
            "liver 1 1.5 0.2",
            "meat|месо 0 5 0.2",
            "anchov|аншоа 0 2 10",
            "salmon|mackerel|herring|sardine|скумрия|сьомга|херинга|сардин|цаца|пъстърва|сафрид|паламуд|чироз 0 2.5 0.3",
            "fish|tuna|cod|shrimp|prawn|squid|mollusc|seafood|surimi|(?:^|-)риб[аен]|(?:^|-)тон$|треска|хек|пангасиус|скарид|калмар|октопод|миди|сурими 0 0.5 0.6",
            "egg-yolk 0.5 9 0.1",
            "egg-white 0.7 0 0.4",
            "egg|яйц|яйчен 0.7 3 0.35",
            "cashew|brazil-nut 6 8 0",
            "coconut|кокос(?!ов\\p{L}*-вода) 7 35 0.1",
            "hazelnut|almond|walnut|pistachio|pecan|^nut|лешни|бадем|орех|шамфъстък|кашу|(?:^|-)ядки 4.5 5 0",
            "peanut|фъстъ 5 7 0",
            "sesame|sunflower-seed|pumpkin-seed|linseed|flax|chia|seed|сусам|семена|семки|(?:^|-)мак$|(?:^|-)чия(?:-|$)|слънчоглед$|(?:^|-)лен$|слънчогледови-ядки 1 6 0",
            "raisin|dried-fruit|date$|dates|prune|dried-apricot|dried-cranberr|dried-fig|sultana|currant|стафиди|фурми|сушен.*(?:кайси|слив|смокин|плод|вишн|боровинк)|кайси 55 0.2 0",
            "jam|marmalade|конфитюр|мармалад|сладко-от 55 0 0",
            "juice-from-concentrate|lemon-juice|lime-juice|лимонов-сок|сок-от-лимон|доматен-сок 5 0 0",
            "juice-concentrate|concentrated|fruit-concentrate 55 0 0",
            "tomato-paste|tomato-puree|tomato-concentrate|доматено-пюре|доматена-паста 10 0.1 0.2",
            "juice 10 0 0",
            "strawberr|raspberr|blueberr|cherr|apple|pear|peach|apricot|orange|banana|mango|pineapple|grape|lemon|fruit|berr|plum|fig|kiwi|ягод|малин|ябълк|портокал|плодов|плодове|вишн|череш|прасков|боровинк|къпин|банан|лимон|грозде|круш|кокосова-вода|(?:^|-)слив|манго|ананас|(?:^|-)киви|(?:^|-)диня|пъпеш|(?:^|-)нар(?:-|$)|(?:^|-)дюл|смокин|арония|касис|мандарин|грейпфрут|мушмул|шипк|бъз|(?:^|-)сок(?:-|$)|нектар|пюре-от 11 0 0",
            "flour|starch|semolina|bran|oat|wheat|rye|barley|rice|corn|maize|bulgur|buckwheat|millet|spelt|quinoa|couscous|gluten|malt|cereal|grain|farina|брашно|нишесте|грис|овесен|пшениц|царевич|царевиц|ориз|глутен|ечемик|ечемичен|(?:^|-)ръж|лимец|елда|просо|булгур|кускус|киноа|трици|житн|(?:^|-)жито|корнфлейкс|мюсли 1.2 0.4 0",
            "pasta|noodle|bread|biscuit|cracker|rusk|макарон|спагети|(?:^|-)фиде|(?:^|-)паста$|тестен|(?:^|-)тесто|(?:^|-)хляб|галета|бисквит|сухар|вафл|(?:^|-)кори 3 1 0.6",
            "soy|soya|lentil|chickpea|bean|pea$|peas|lupin|соя|соев|нахут|леща|фасул|(?:^|-)боб(?:-|$)|(?:^|-)грах|(?:^|-)бакла|тофу|лупина 3 0.8 0",
            "potato|картоф 1 0.1 0",
            "ketchup|кетчуп 20 0 2",
            "tomato|домат 2.6 0 0",
            "pepper$|peppers|paprika|aubergine|eggplant|carrot|onion|garlic|cabbage|cucumber|spinach|courgette|zucchini|broccoli|celery|leek|beet|pumpkin|mushroom|vegetable|lettuce|parsley|kale|squash|пипер|чушк|капия|патладжан|морков|лук|чесън|зеленчу|гъби|краставич|камби|корнишон|тиквич|(?:^|-)тикв|карфиол|броколи|(?:^|-)зеле(?:$|-)|спанак|марул|(?:^|-)салата|айсберг|рукола|целина|репичк|ряпа|цвекло|аспержи|артишок|(?:^|-)бамя|коприва|лапад|киселец|пащърнак|праз|гулия|водорасл|печурк|манатарк|кладниц|(?:^|-)гъба|туршия|авокадо|сладка-царевица 4 0 0.05",
            "mustard|горчица|синап 2 0.2 2",
            "vinegar|оцет 0.5 0 0",
            "spice|herb|flavour|flavor|aroma|ferment|culture|rennet|enzyme|yeast|lecithin|emulsifier|stabilis|thicken|acid|raising|colour|antioxidant|preservative|vanill|vitamin|mineral|calcium|iron|pectin|gelatin|gum|agar|carrageenan|coffee|tea|caffeine|carbon-dioxide|condiment|cinnamon|pepper|extract|smoke|bicarbonate|carbonate|phosphate|citrate|protein|подправ|аромат|закваска|мая|емулгатор|лецитин|набухвател|бикарбонат|консервант|стабилизатор|регулатор|киселина|пектин|ванил|екстракт|оцветител|антиоксидант|витамин|копър|магданоз|босилек|риган|мащерка|розмарин|джоджен|девесил|чубрица|кимион|канела|карамфил|дафинов|кориандър|куркума|джинджифил|къри|индийско-орехче|шарена-сол|хрян|чили|люта|билк|чай|кафе|пушек|(?:^|-)дим|калций|желязо|цинк|магнези|желатин|агар|гума|карагенан|ксантан|натрий|натриев|калиев|калциев|амониев|нишадър|сода|сгъстител|овкусител|ензим|култур|въглероден-диоксид|карбонат|фосфат|нитрит|цитрат|протеин|белтъ|кофеин|таурин|млечнокисел|колаген|пиперин|соев-лецитин 0.5 0.3 0.2"
    };
    private static final List<Pattern> NAMES = new ArrayList<>();
    private static final List<double[]> VALUES = new ArrayList<>();
    static {
        for (String line : TABLE) {
            String[] parts = line.split(" ");
            NAMES.add(Pattern.compile(parts[0]));
            VALUES.add(new double[]{Double.parseDouble(parts[1]), Double.parseDouble(parts[2]), Double.parseDouble(parts[3])});
        }
    }

    private static final Pattern SMALL = Pattern.compile("^e\\d|емулгатор|лецитин|набухвател|аромат|консервант|антиоксидант|регулатор|стабилизатор|"
            + "оцветител|овкусител|сгъстител|ванил|emulsif|lecithin|raising|flavour|flavor|preservative|antioxidant|acidity|stabili|colour|thicken");
    private static final Pattern SALTY = Pattern.compile("месо|сирене|кашкавал|маслин|туршия|кисели краставич|риба|meat|pork|beef|cheese|olives|pickle|bacon|salami|fish|soy sauce",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern FIZZY = Pattern.compile("въглероден диоксид|carbon dioxide|carbonated",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    double sugars;
    double saturated;
    double salt;
    private double known;
    private double total;

    private Estimate() { }

    /** Достатъчно ли от продукта е от познати съставки. */
    boolean reliable() {
        return total >= 60 && known / total >= 0.8;
    }

    /** Етикет от снимка: стига и половината да е позната, но тогава оценката е само приблизителна. */
    boolean usable() {
        return total >= 60 && known / total >= 0.5;
    }

    /** Колко от продукта е от познати съставки. */
    double share() {
        return total <= 0 ? 0 : known / total;
    }

    private boolean add(String name, double percent) {
        total += percent;
        for (int i = 0; i < NAMES.size(); i++) {
            if (!NAMES.get(i).matcher(name).find()) continue;
            double[] value = VALUES.get(i);
            sugars += percent * value[0] / 100;
            saturated += percent * value[1] / 100;
            salt += percent * value[2] / 100;
            known += percent;
            return true;
        }
        return false;
    }

    /** От съставките с приблизителен процент, които дава Open Food Facts. */
    static Estimate fromDatabase(JSONArray ingredients) {
        Estimate estimate = new Estimate();
        estimate.walk(ingredients);
        return estimate;
    }

    private void walk(JSONArray ingredients) {
        for (int i = 0; ingredients != null && i < ingredients.length(); i++) {
            JSONObject item = ingredients.optJSONObject(i);
            if (item == null) continue;
            double percent = item.optDouble("percent_estimate", 0);
            JSONArray parts = item.optJSONArray("ingredients");
            double inside = 0;
            for (int j = 0; parts != null && j < parts.length(); j++) {
                JSONObject part = parts.optJSONObject(j);
                if (part != null) inside += part.optDouble("percent_estimate", 0);
            }
            if (inside > 0 && inside >= percent * 0.5) walk(parts);
            else add(key(item.optString("id").replaceFirst("^[a-z]{2}:", "")), percent);
        }
    }

    /** От текст: посочените проценти се спазват, а останалото се разпределя по реда на изброяване. */
    static Estimate fromText(String text) {
        return fromText(Russian.words(text), true);
    }

    /** whole е false за частите на подправка: там солта може да е и половината. */
    private static Estimate fromText(String text, boolean whole) {
        Estimate estimate = new Estimate();
        String list = balanced(text.replaceAll("(?i)(може да съдържа|may contain).*", "").replaceAll("[(\\[]\\s*(\\d{1,2}(?:[.,]\\d+)?\\s*%)\\s*[)\\]]", " $1 "));
        List<String> items = split(list);
        double[] percents = new double[items.size()];
        double given = 0;
        int open = 0;
        for (int i = 0; i < percents.length; i++) {
            // Процентът след скоба или в края се отнася за цялата съставка.
            Matcher matcher = Pattern.compile("(\\d{1,2}(?:[.,]\\d+)?)\\s*%").matcher(outside(items.get(i)));
            percents[i] = matcher.find() ? Double.parseDouble(matcher.group(1).replace(',', '.')) : -1;
            if (percents[i] >= 0) given += percents[i]; else open++;
        }
        double rest = Math.max(0, 100 - given);
        boolean salty = SALTY.matcher(list).find();
        // В газираните напитки почти всичко е вода.
        if (whole && percents.length > 2 && percents[0] < 0 && FIZZY.matcher(list).find() && key(items.get(0)).matches(".*(?:вода|water)")) {
            percents[0] = Math.min(rest, 88);
            rest -= percents[0];
            open--;
        }
        int main = -1;
        double above = 100;
        for (int i = 0; i < percents.length; i++) {
            if (percents[i] < 0) {
                // Съставките са подредени по количество: не повече от предходната и не по-малко от следващата посочена.
                double next = 0;
                for (int j = i + 1; j < percents.length && next == 0; j++) next = Math.max(0, percents[j]);
                double share = open == 1 ? rest : Math.max(rest / 2, next);
                percents[i] = Math.min(Math.min(share, above), rest);
                double most = whole ? most(key(items.get(i).split("\\(")[0]), salty) : 100;
                percents[i] = Math.min(percents[i], most);
                if (main < 0 && most == 100) main = i;
                rest -= percents[i];
                open--;
            }
            above = percents[i];
        }
        // Неразпределеното е от основната съставка.
        if (main >= 0 && rest > 0) percents[main] += rest;
        for (int i = 0; i < percents.length; i++) estimate.addText(items.get(i), percents[i]);
        return estimate;
    }

    /** Добавки, сол и подправки се слагат в малки количества, дори когато са малко след основните съставки. */
    private static double most(String name, boolean salty) {
        if (SMALL.matcher(name).find()) return 1;
        if (name.matches("(?:[\\p{L}]+-)?(?:сол|salt)")) return salty ? 2.8 : 1.2;
        return name.matches("(?:подправк|spice|seasoning).*") ? 6 : 100;
    }

    /** Съставна съставка, напр. „крем (захар, палмово масло)“, се разделя на частите си. */
    private void addText(String item, double percent) {
        int start = item.indexOf('(');
        int end = item.lastIndexOf(')');
        if (start > 0 && end > start && item.substring(start, end).indexOf(',') < 0) {
            // „растителна мазнина (палмова)“: видът е в скобите.
            add(key(item.replace('(', ' ').replace(')', ' ')), percent);
            return;
        }
        if (start > 0 && end > start && item.substring(start, end).indexOf(',') > 0) {
            Estimate parts = fromText(item.substring(start + 1, end), !key(item.substring(0, start)).matches("(?:подправк|spice|seasoning).*"));
            if (parts.total > 0 && parts.known / parts.total >= 0.5) {
                double share = percent / Math.max(100, parts.total);
                sugars += parts.sugars * share;
                saturated += parts.saturated * share;
                salt += parts.salt * share;
                known += percent * parts.known / parts.total;
                total += percent;
                return;
            }
        }
        add(key(item), percent);
    }

    /** Текстът извън скобите. */
    private static String outside(String item) {
        StringBuilder text = new StringBuilder();
        int depth = 0;
        for (char c : item.toCharArray()) {
            if (c == '(') depth++;
            else if (c == ')') depth--;
            else if (depth == 0) text.append(c);
        }
        return text.toString();
    }

    /** Маха скобите без двойка: една неразчетена скоба иначе би сляла целия списък в една съставка. */
    private static String balanced(String text) {
        char[] chars = text.replace('[', '(').replace(']', ')').replace('{', '(').replace('}', ')').toCharArray();
        List<Integer> open = new ArrayList<>();
        for (int i = 0; i < chars.length; i++) {
            if (chars[i] == '(') open.add(i);
            if (chars[i] != ')') continue;
            if (open.isEmpty()) chars[i] = ' ';
            else open.remove(open.size() - 1);
        }
        for (int i : open) chars[i] = ' ';
        return new String(chars);
    }

    private static List<String> split(String text) {
        List<String> items = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i <= text.length(); i++) {
            char c = i == text.length() ? ';' : text.charAt(i);
            if (c == '(' || c == '[') depth++;
            if (c == ')' || c == ']') depth = Math.max(0, depth - 1);
            boolean decimal = c == ',' && i > 0 && i + 1 < text.length()
                    && Character.isDigit(text.charAt(i - 1)) && Character.isDigit(text.charAt(i + 1));
            if (i == text.length() || (depth == 0 && !decimal && (c == ',' || c == ';' || c == '.' && i + 1 < text.length() && text.charAt(i + 1) == ' ' && i - start > 3))) {
                String item = text.substring(start, i).trim();
                if (item.matches(".*\\p{L}{2}.*")) items.add(item);
                start = i + 1;
            }
        }
        return items;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("\\([^)]*\\)|\\d+(?:[.,]\\d+)?\\s*%|[*_.\"]", " ")
                .replace("е-", "e").replaceAll("^\\s*е(?=\\s?\\d)", "e").trim().replaceAll("[\\s:]+", "-");
    }
}
