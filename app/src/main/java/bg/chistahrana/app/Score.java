package bg.chistahrana.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Вредност 0–100, като 0 е най-добре: започва от 0 и добавя точки за рискови съставки, захар, сол, наситени мазнини и
 * ултрапреработка. Тежестите са избор на приложението, не официален стандарт.
 * Алергените не добавят точки: те са опасни само за хората с алергия и се показват отделно.
 */
final class Score {
    static final class Item {
        final String name;
        final String reason;
        final int points;

        Item(String name, String reason, int points) {
            this.name = name;
            this.reason = reason;
            this.points = points;
        }
    }

    /** Намерени рискови съставки. */
    final List<Item> harmful = new ArrayList<>();
    /** Останалите причини за добавени точки. */
    final List<Item> other = new ArrayList<>();
    int value = 0;
    /** Оценката е вдигната до 51 заради съставка с най-висок риск. */
    boolean capped;
    /** Над 1 г сол: не се препоръчва без уговорка, дори когато точките са малко. */
    private final boolean salty;

    /** Без рискови съставки и без нито една сериозна добавка. */
    boolean good() {
        if (value > 25 || !harmful.isEmpty() || salty) return false;
        for (Item item : other) if (item.points >= 10) return false;
        return true;
    }

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern MEAT = Pattern.compile("свинск|говежд|телешк|пилешк|пуешк|агнешк|(?<!\\p{L})месо|сланина|pork|beef|veal|chicken|turkey|\\bmeat|\\bham\\b|bacon", FLAGS);
    private static final Pattern PROCESSED = Pattern.compile("салам|луканк|наден|шунк|бекон|кренвирш|суджук|пастърм|филе елена|salami|sausage|\\bhams?\\b|bacon|frankfurter|"
            + "hot.?dog|prosciutto|chorizo|mortadella|en:prepared-meats|en:cured-meats", FLAGS);
    private static final Pattern MEATLESS = Pattern.compile("веган|вегетариан|без месо|vegan|vegetarian|meat-analogue|plant-based-meat", FLAGS);

    Score(List<String> additives, List<String> analysis, String ingredients, int nova,
          double sugars, String sugarLevel, double saturated, String saturatedLevel, double salt, String saltLevel, String product) {
        salty = salt > 1;
        TreeSet<Integer> numbers = LabelText.codes(ingredients);
        Pattern code = Pattern.compile("^en:e(\\d{3,4})");
        for (String tag : additives) {
            Matcher matcher = code.matcher(tag);
            if (matcher.find()) numbers.add(Integer.parseInt(matcher.group(1)));
        }
        boolean nitrites = numbers.contains(249) || numbers.contains(250);
        group(numbers, 30, Lang.t("Титанов диоксид"), Lang.t("Забранен като добавка в храните в ЕС от 2022 г. EFSA не изключва увреждане на ДНК."), 171);
        // Нитритите и нитратите имат един и същ риск и се броят веднъж.
        if (nitrites) group(numbers, 25, Lang.t("Нитрити"), Lang.t("Могат да образуват нитрозамини, някои от които причиняват рак."), 249, 250, 251, 252);
        else group(numbers, 15, Lang.t("Нитрати"), Lang.t("Могат да се превърнат в нитрити и да образуват нитрозамини."), 251, 252);
        group(numbers, 10, Lang.t("Синтетични оцветители"), Lang.t("В ЕС етикетът трябва да предупреждава за възможен неблагоприятен ефект върху ")
                + Lang.t("активността и вниманието при децата."), 102, 104, 110, 122, 124, 129);
        group(numbers, 10, Lang.t("Сулфити"), Lang.t("EFSA вижда възможен риск при висока консумация. Могат да предизвикат реакция при чувствителни хора."),
                220, 221, 222, 223, 224, 225, 226, 227, 228);
        group(numbers, 7, Lang.t("Фосфати"), Lang.t("Общият прием с храната може да надхвърли безопасното ниво, особено при деца. ")
                + Lang.t("Рискови при бъбречно заболяване."), 338, 339, 340, 341, 343, 450, 451, 452);
        group(numbers, 5, Lang.t("Сорбати"), Lang.t("В голямо френско наблюдение са свързани с повече случаи на рак. Не е доказано, че са причината."), 200, 202);
        group(numbers, 5, Lang.t("Аспартам"), Lang.t("IARC го определя като „възможно канцерогенен“ при ограничени доказателства. ")
                + Lang.t("СЗО го приема за безопасен до 40 мг на кг тегло дневно."), 951, 962);

        String text = LabelText.positive(ingredients);
        boolean trans = Pattern.compile("partially hydrogenated|частично хидрогениран").matcher(text).find() || Foreign.trans(text);
        if (trans) {
            add(harmful, Lang.t("Частично хидрогенирани мазнини"), Lang.t("Източник на трансмазнини, които повишават риска от сърдечни болести."), 40);
        }
        boolean palm = analysis.contains("en:palm-oil");
        if (!palm && !analysis.contains("en:palm-oil-free")) {
            palm = Pattern.compile("(?<!hearts? of )\\bpalm(?:a|e|ier|öl|fett|kern\\w*|ist\\w*|ov\\w*|ow\\w*|olie)?\\b(?! sugar)|палмов|палмоядков").matcher(text).find() || Foreign.palm(text);
        }
        if (palm) {
            add(harmful, Lang.t("Палмово масло"), Lang.t("Богато на наситени мазнини. При рафиниране може да се образуват вредни замърсители ")
                    + Lang.t("(глицидилови естери)."), 10);
        }
        boolean meat = MEAT.matcher(text).find() || Foreign.meat(text);
        boolean cured = nitrites || numbers.contains(251) || numbers.contains(252);
        boolean named = PROCESSED.matcher(product).find() && (meat || ingredients.isEmpty());
        if ((meat && cured || named) && !MEATLESS.matcher(product).find()) {
            add(harmful, Lang.t("Преработено месо"), Lang.t("Според IARC редовната консумация причинява рак на дебелото черво; рискът расте с количеството."), 25);
        }

        nutrient(Lang.t("Захари"), sugars, sugarLevel, 5, 22.5, 10);
        nutrient(Lang.t("Наситени мазнини"), saturated, saturatedLevel, 1.5, 5, 15);
        nutrient(Lang.t("Сол"), salt, saltLevel, 0.3, 1.5, 15);
        if (nova == 4) add(other, Lang.t("Ултрапреработена храна"), Lang.t("NOVA група 4"), 10);
        value = Math.min(100, value);
        capped = value < 51 && (nitrites || trans || numbers.contains(171));
        if (capped) value = 51;
    }

    private void group(TreeSet<Integer> found, int points, String name, String reason, int... codes) {
        StringBuilder label = new StringBuilder();
        for (int number : codes) {
            if (!found.contains(number)) continue;
            label.append(label.length() == 0 ? "" : ", ").append('E').append(number);
        }
        if (label.length() > 0) add(harmful, name + " (" + label + ")", reason, points);
    }

    /** Нивото от Open Food Facts отчита и дали продуктът е напитка. Ако липсва, се ползват праговете за храни. */
    private void nutrient(String name, double amount, String level, double low, double high, int points) {
        if (Double.isNaN(amount)) return;
        if (level.isEmpty()) level = amount > high ? "high" : amount > low ? "moderate" : "low";
        if (level.equals("high")) add(other, name, Lang.t("високо съдържание"), points);
        if (level.equals("moderate")) add(other, name, Lang.t("средно съдържание"), Math.max(1, points / 2));
    }

    private void add(List<Item> list, String name, String reason, int points) {
        list.add(new Item(name, reason, points));
        value += points;
    }
}
