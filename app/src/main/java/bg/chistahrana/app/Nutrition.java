package bg.chistahrana.app;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Собствена оценка на хранителните качества за 100 г или 100 мл в скала 0–100. Стъпва на публичния алгоритъм Nutri-Score 2023
 * с разлики: солта до 1 г тежи наполовина, препоръчваните храни получават бонус, при много минуси белтъчините се броят до 2 точки вместо никак, фибрите имат още две стъпала (8,5 и 10 г),
 * има бонус за био, а превръщането в 0–100 е на приложението. Изчислява се само от истински стойности, не от приблизителни.
 */
final class Nutrition {
    private static final int ORGANIC = 10;
    /** За храните, които препоръките за хранене насърчават, ако са без добавена захар, много сол и вредни добавки. */
    private static final int ADVISED = 10;
    private static final double[] ENERGY = {335, 670, 1005, 1340, 1675, 2010, 2345, 2680, 3015, 3350};
    private static final double[] SUGARS = {3.4, 6.8, 10, 14, 17, 20, 24, 27, 31, 34, 37, 41, 44, 48, 51};
    private static final double[] PROTEINS = {2.4, 4.8, 7.2, 9.6, 12, 14, 17};
    private static final double[] FIBRE = {3.0, 4.1, 5.2, 6.3, 7.4, 8.5, 10};
    private static final double[] DRINK_ENERGY = {30, 90, 150, 210, 240, 270, 300, 330, 360, 390};
    private static final double[] DRINK_SUGARS = {0.5, 2, 3.5, 5, 6, 7, 8, 9, 10, 11};
    private static final double[] DRINK_PROTEINS = {1.2, 1.5, 1.8, 2.1, 2.4, 2.7, 3.0};
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern RED_MEAT = Pattern.compile("свинск|говежд|телешк|агнешк|pork|beef|veal|lamb", FLAGS);
    private static final Pattern CHEESE = Pattern.compile("сирене|кашкавал|cheese", FLAGS);
    private static final Pattern DAIRY_DRINK = Pattern.compile("(?<!\\p{L})(?:айр[яа]н|ayran|кефир|kefir|прясно мляко)", FLAGS);
    private static final String FIRST = "^[\\s\"„*(]*(?:(?:продукт|съставки|ingredients|organic|био|сушен\\p{L}*|печен\\p{L}*|сурови?|варен\\p{L}*|бял\\p{L}*|червен\\p{L}*|зелен\\p{L}*|жълт\\p{L}*|dried|cooked|roasted|raw|red|green|white|yellow|black|whole|\\d+\\s?%)[\\s:]+)*";
    private static final Pattern FERMENTED = Pattern.compile("айр[яа]н|ayran|кефир|kefir|кисело мляко|йогурт|yog[hğ]?urt|jog(?:h)?urt|yaourt|skyr|скир", FLAGS);
    private static final Pattern FERMENTED_TAGS = Pattern.compile("en:(?:yogurts|plain-yogurts|kefir|ayrans?|fermented-milk-drinks|greek-style-yogurts|skyrs)(?=[,\\]])");
    /** Първата съставка е най-много: тя решава каква е храната. */
    private static final Pattern GOOD_FIRST = Pattern.compile(FIRST + "(?:леща|нахут|боб(?!\\p{L})|фасул|грах|соя(?!\\p{L})|соеви зърна|lentils?|chickpeas?|(?:kidney |navy |pinto |broad |soya? ?)?beans?(?!\\p{L})|peas?(?!\\p{L})"
            + "|пълнозърнест|овес(?:ени (?:ядки|трици))?(?!\\p{L})|елда|киноа|кафяв ориз|лимец|whole ?grain|whole ?(?:meal )?(?:wheat|rye|oat|spelt)|(?:rolled )?oat(?: ?flakes|s|meal)|wheat (?:whole|grain)|brown rice|quinoa|buckwheat"
            + "|бадем|лешни|орех|кашу|шам ?фъстък|фъстъ(?:ци|к)(?!\\p{L})|almonds?|hazelnuts?|walnuts?|cashews?|pistachios?|peanuts?|ленено семе|слънчогледови? семк|тиквени? семк|чия|flax ?seeds?|linseeds?|chia|sunflower seeds?|pumpkin seeds?"
            + "|сьомга|скумрия|сардин|херинга|пъстърва|цаца|риба тон|хамсия|аншоа|salmon|mackerel|sardines?|herring|trout|sprats?|tuna|anchov|(?:ябълк|круш|банан|портокал|мандарин|ягод|малин|боровинк|череш|вишн|кайси|прасков|слив|грозд|домат|морков|спанак|броколи|зеле|краставиц|тиквичк|тикв|чушк|пипер|цвекло|карфиол|авокадо|лук|целин)\\p{L}{0,2}(?!\\p{L})(?! (?:сок|пюре от))|(?:apple|pear|banana|orange|strawberr|raspberr|blueberr|cherr|apricot|peach|plum|grape|tomato|carrot|spinach|broccoli|cabbage|cucumber|courgette|zucchini|pumpkin|pepper|beetroot|cauliflower|avocado|onion)(?:y|ies|es|s)?(?!\\p{L})(?! juice))", FLAGS);
    private static final Pattern GOOD_TAGS = Pattern.compile("en:(?:legumes|pulses|lentils|chickpeas|whole-grain-breads|wholemeal-breads|rolled-oats|oat-flakes|nuts|fishes|fatty-fishes|sardines|mackerels|salmons|vegetables|fresh-vegetables|frozen-vegetables|fresh-fruits|fruits)(?=[,\\]])");
    private static final Pattern NOT_PLAIN = Pattern.compile("en:(?:cheeses|desserts|snacks|salty-snacks|sweet-snacks|chocolates|confectioneries|biscuits|fruit-juices|jams|spreads|sauces|plant-based-milk|chips|crisps|prepared)", FLAGS);
    private static final Pattern ADDED_SUGAR = Pattern.compile("захар(?!о?(?:зам|ин))|сироп|глюкоз|фруктоз|декстроз|малтоз|меласа|sugar|syrup|glucose|fructose|dextrose|maltodextrin|малтодекстрин|honey|(?<!\\p{L})мед(?!\\p{L})|concentrate", FLAGS);
    private static final Pattern FATS = Pattern.compile("en:(?:fats|vegetable-oils|vegetable-fats|olive-oils|butters|creams|nuts|seeds|nuts-and-their-products)(?=[,\\]])");

    /** Един ред от сметката: с колко стойността сваля или вдига оценката. */
    static final class Part {
        final String name;
        final String amount;
        /** Точките по Nutri-Score; не се показват, защото при тях по-малкото е по-добро. */
        private final int points;
        private final boolean plus;
        /** Промяната в оценката 0–100. */
        int change;

        private Part(String name, String amount, int points, boolean plus) {
            this.name = Lang.t(name);
            this.amount = amount;
            this.points = points;
            this.plus = plus;
        }
    }

    int value;
    /** Взета е готовата буква от базата. */
    private boolean ready;
    private boolean drink;
    /** Оценката преди минусите и плюсовете; смислена е само ако има parts. */
    int start;
    /** Празно, ако оценката идва от готовата буква в базата. */
    final List<Part> parts = new ArrayList<>();
    /** Белтъчините помагат само донякъде, защото минусите са твърде много. */
    boolean proteinIgnored;
    private boolean organic;
    private boolean advised;
    final List<String> good = new ArrayList<>();
    final List<String> bad = new ArrayList<>();
    /** Няма данни за фибрите: оценката може да е малко по-ниска от истинската. */
    final boolean noFibre;

    private Nutrition(int value, boolean noFibre) {
        this.value = value;
        this.noFibre = noFibre;
    }

    /** Над 2,5 г сол на 100 мл няма в напитка: в базата или на снимката е сбъркана запетаята. */
    static boolean wrongSalt(double salt, List<String> categories, String name) {
        return salt > 100 || salt > 2.5 && saltyDrink(categories, name);
    }

    /** Напитка, в която може да има сол, дори когато в базата не е отбелязана като напитка. */
    static boolean saltyDrink(List<String> categories, String name) {
        return categories.contains("en:beverages") || categories.contains("en:dairy-drinks") || DAIRY_DRINK.matcher(name).find();
    }

    /** Връща null, ако няма достатъчно данни. */
    static Nutrition of(JSONObject values, List<String> categories, String name, String ingredients, String grade, boolean organic) {
        Nutrition result = of(values, categories, name, ingredients, grade);
        if (result != null && advised(values, categories, name, ingredients, result.drink)) {
            // Бонусът е избор на приложението, не е част от публичния алгоритъм.
            if (result.ready) result.start = result.value;
            Part part = new Part("Препоръчвана храна", "", 0, true);
            part.change = Math.min(100, result.value + ADVISED) - result.value;
            result.value += part.change;
            result.parts.add(part);
            result.good.add(0, Lang.t("препоръчвана храна"));
            result.advised = true;
        }
        if (result == null || !organic) return result;
        // Био бонусът е избор на приложението, не е част от Nutri-Score.
        if (result.ready && result.parts.isEmpty()) result.start = result.value;
        Part part = new Part("Био производство", "", 0, true);
        part.change = Math.min(100, result.value + ORGANIC) - result.value;
        result.value += part.change;
        result.parts.add(part);
        result.good.add(Lang.t("био производство"));
        result.organic = true;
        return result;
    }

    private static boolean fermented(String tags, String name) {
        return (FERMENTED_TAGS.matcher(tags).find() || FERMENTED.matcher(name).find()) && !tags.contains("en:cheeses") && !tags.contains("plant-based");
    }

    /** Ферментирало мляко, бобови, пълнозърнести, ядки, риба, плодове и зеленчуци без добавена захар, много сол и вредни добавки. */
    private static boolean advised(JSONObject values, List<String> categories, String name, String ingredients, boolean drink) {
        double sugars = values.optDouble("sugars_100g");
        double salt = values.optDouble("salt_100g");
        double saturated = values.optDouble("saturated-fat_100g");
        if (drink || Double.isNaN(sugars + salt + saturated) || salt > 1.2 || saturated > 10) return false;
        String tags = categories.toString();
        if (NOT_PLAIN.matcher(tags).find()) return false;
        if (ADDED_SUGAR.matcher(LabelText.positive(ingredients)).find() && sugars > 3) return false;
        for (Additives.Entry entry : Additives.find(new ArrayList<>(), ingredients)) {
            if (entry.code.matches("E(?:171|249|25[0-2]|95[0-57]|959|96[0-2]|969)")) return false;
        }
        if (ingredients.toLowerCase(Locale.ROOT).matches("(?s).*(?:палмов|palm oil|palm fat|хидрогенир|hydrogenated).*")) return false;
        if (fermented(tags, name)) return sugars <= 6 && saturated <= 7;
        return GOOD_FIRST.matcher(ingredients.trim()).find() || GOOD_TAGS.matcher(tags).find();
    }

    private static Nutrition of(JSONObject values, List<String> categories, String name, String ingredients, String grade) {
        double energy = values.optDouble("energy-kj_100g", values.optDouble("energy-kcal_100g") * 4.184);
        double sugars = values.optDouble("sugars_100g");
        double saturated = values.optDouble("saturated-fat_100g");
        double salt = values.optDouble("salt_100g");
        double proteins = values.optDouble("proteins_100g");
        double fibre = values.optDouble("fiber_100g");
        String tags = categories.toString();
        boolean missing = Double.isNaN(energy + sugars + saturated + salt + proteins);
        // За мазнини и ядки формулата е друга; там се ползва готовата буква от базата.
        if (missing || energy > 3000 || FATS.matcher(tags).find()) {
            int place = grade.length() == 1 ? "abcde".indexOf(grade) : -1;
            if (place < 0) return null;
            Nutrition letter = new Nutrition(new int[]{90, 72, 55, 33, 11}[place], false);
            letter.ready = true;
            return letter;
        }
        // Айрянът и кефирът без захар се оценяват като киселото мляко, а не като напитките, които се сравняват с вода.
        boolean drink = categories.contains("en:beverages") && !(fermented(tags, name) && sugars <= 6 && !ADDED_SUGAR.matcher(ingredients).find());
        double fruit = values.optDouble("fruits-vegetables-legumes-estimate-from-ingredients_100g", 0);
        int energyPoints = points(energy, drink ? DRINK_ENERGY : ENERGY);
        int sugarPoints = points(sugars, drink ? DRINK_SUGARS : SUGARS);
        int fatPoints = steps(saturated, 1, 10);
        // До 1 г сол се брои наполовина; над това всеки грам тежи изцяло.
        int saltPoints = steps(salt <= 1 ? salt / 2 : salt - 0.5, 0.2, 20);
        int proteinPoints = points(proteins, drink ? DRINK_PROTEINS : PROTEINS);
        if (RED_MEAT.matcher(ingredients).find()) proteinPoints = Math.min(2, proteinPoints);
        int fibrePoints = Double.isNaN(fibre) ? 0 : points(fibre, FIBRE);
        int fruitPoints = drink ? fruit > 80 ? 6 : fruit > 60 ? 4 : fruit > 40 ? 2 : 0 : fruit > 80 ? 5 : fruit > 60 ? 2 : fruit > 40 ? 1 : 0;
        int negative = energyPoints + sugarPoints + fatPoints + saltPoints;
        boolean sweetener = false;
        for (Additives.Entry entry : Additives.find(new ArrayList<>(), ingredients)) {
            sweetener |= entry.code.matches("E(?:95[0-57]|959|96[0-2]|969)");
        }
        if (drink && sweetener) negative += 4;
        boolean cheese = tags.contains("en:cheeses") || CHEESE.matcher(name).find();
        boolean countProtein = drink || negative < 11 || cheese;
        int allProtein = proteinPoints;
        if (!countProtein) proteinPoints = Math.min(2, proteinPoints);
        int score = negative - fibrePoints - fruitPoints - proteinPoints;
        // Границите са тези между буквите A–E; водата е единствената напитка с най-висока оценка.
        boolean water = drink && energy <= 4 && score <= 0;
        Nutrition result = new Nutrition(water ? 100 : value(score, drink), Double.isNaN(fibre));
        result.proteinIgnored = proteinPoints < allProtein;
        result.parts.add(new Part("Калории", Math.round(energy / 4.184) + " kcal", energyPoints, false));
        result.parts.add(new Part("Захари", grams(sugars), sugarPoints, false));
        result.parts.add(new Part("Наситени мазнини", grams(saturated), fatPoints, false));
        result.parts.add(new Part("Сол", grams(salt), saltPoints, false));
        if (drink && sweetener) result.parts.add(new Part("Подсладители", "", 4, false));
        result.parts.add(new Part("Белтъчини", grams(proteins), proteinPoints, true));
        if (!Double.isNaN(fibre)) result.parts.add(new Part("Фибри", grams(fibre), fibrePoints, true));
        if (fruitPoints > 0) result.parts.add(new Part("Плодове и зеленчуци", Math.round(fruit) + "%", fruitPoints, true));
        int lowest = water ? 100 : value(negative, drink);
        result.drink = drink;
        result.start = water ? 100 : value(0, drink);
        result.share(lowest - result.start, false);
        result.share(result.value - lowest, true);
        if (countProtein && proteinPoints >= 4) result.good.add(Lang.t("белтъчини"));
        if (fibrePoints >= 2) result.good.add(Lang.t("фибри"));
        if (fruitPoints > 0) result.good.add(Lang.t("плодове и зеленчуци"));
        if (sugarPoints >= 5) result.bad.add(Lang.t("захар"));
        if (fatPoints >= 5) result.bad.add(Lang.t("наситени мазнини"));
        if (saltPoints >= 5) result.bad.add(Lang.t("сол"));
        if (energyPoints >= 5) result.bad.add(Lang.t("калории"));
        if (drink && sweetener) result.bad.add(Lang.t("подсладители"));
        return result;
    }

    /** Разделя промяната между стойностите според точките им, така че сборът да е точно оценката. */
    private void share(int change, boolean plus) {
        int all = 0;
        for (Part part : parts) if (part.plus == plus) all += part.points;
        int points = 0;
        int given = 0;
        for (Part part : parts) {
            if (part.plus != plus || part.points == 0) continue;
            points += part.points;
            int until = (int) Math.round(change * (double) points / all);
            part.change = until - given;
            given = until;
        }
    }

    private static int value(int score, boolean drink) {
        return (int) Math.round(drink ? scale(score, new double[]{-7, 2, 6, 9, 20}, new double[]{80, 65, 45, 22, 0})
                : scale(score, new double[]{-10, 0, 2, 10, 18, 40}, new double[]{100, 80, 65, 45, 22, 0}));
    }

    /** Какво означава оценката, с думи. */
    String summary() {
        String extra = advised ? "\n\n" + Lang.t("Препоръчвана храна: +10 точки, най-много до 100. Получават ги ферментиралото мляко, бобовите, пълнозърнестите, ядките, рибата, плодовете и зеленчуците без добавена захар и без много сол. Бонусът е избор на приложението, не е част от алгоритъма.") : "";
        String bonus = extra + (organic ? "\n\n" + Lang.t("Био производство: +10 точки, най-много до 100. Бонусът е избор на приложението, не е част от алгоритъма.") : "");
        if (ready) return Lang.t("За този продукт е взета готовата оценка от базата.") + bonus;
        return Lang.t("Калориите, захарите, наситените мазнини и солта свалят оценката. Белтъчините, фибрите, плодовете и зеленчуците я вдигат.") + " "
                + Lang.t("100 е най-добре, 0 е най-зле: от 65 нагоре е добре, от 45 до 64 е средно, под 45 е слабо.")
                + "\n\n" + Lang.t(start == 100 ? "Водата получава 100."
                : drink ? "Защо започва от 68: толкова получава напитка без нито един минус. Нагоре я вдигат белтъчините, фибрите и плодовете. Само водата получава 100."
                : "Защо започва от 80, а не от 100: толкова получава храна без нито един минус. До 100 я вдигат белтъчините, фибрите, плодовете и зеленчуците.")
                + (proteinIgnored ? "\n\n" + Lang.t("Защо белтъчините вдигат малко: при толкова много минуси те помагат само донякъде.") : "") + bonus;
    }

    private static String grams(double value) {
        String text = String.format(Locale.ROOT, "%.2f", value).replaceAll("\\.?0+$", "");
        return (Lang.comma() ? text.replace('.', ',') : text) + (Lang.bulgarian() ? " г" : " g");
    }

    private static int points(double amount, double[] limits) {
        int points = 0;
        while (points < limits.length && amount > limits[points]) points++;
        return points;
    }

    private static int steps(double amount, double step, int most) {
        int points = 0;
        while (points < most && amount > (points + 1) * step + 1e-9) points++;
        return points;
    }

    private static double scale(double score, double[] from, double[] to) {
        if (score <= from[0]) return to[0];
        for (int i = 1; i < from.length; i++) {
            if (score <= from[i]) return to[i - 1] + (to[i] - to[i - 1]) * (score - from[i - 1]) / (from[i] - from[i - 1]);
        }
        return to[to.length - 1];
    }
}
