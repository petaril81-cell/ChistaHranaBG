package bg.chistahrana.app;

import android.content.Context;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Език на приложението: български или английски. Текстовете в кода са на български, тук е английският им вариант. */
final class Lang {
    static boolean english;
    private static final Map<String, String> ENGLISH = new HashMap<>();

    private Lang() { }

    /** Първия път следва езика на телефона. */
    static void load(Context context) {
        boolean phone = !Locale.getDefault().getLanguage().equals("bg");
        english = context.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("english", phone);
    }

    static void change(Context context) {
        english = !english;
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean("english", english).apply();
    }

    static String t(String bulgarian) {
        String translated = english ? ENGLISH.get(bulgarian) : null;
        return translated == null ? bulgarian : translated;
    }

    static {
        ENGLISH.put("Сканирай баркод", "Scan barcode");
        ENGLISH.put("Насочи камерата към баркода", "Point the camera at the barcode");
        ENGLISH.put("Добър избор", "Good choice");
        ENGLISH.put("Консумирай умерено", "Eat in moderation");
        ENGLISH.put("По-добре избягвай", "Better avoid");
        ENGLISH.put("Наситени мазнини", "Saturated fat");
        ENGLISH.put("Захари", "Sugars");
        ENGLISH.put("Сол", "Salt");
        ENGLISH.put("Съставки", "Ingredients");
        ENGLISH.put("Титанов диоксид", "Titanium dioxide");
        ENGLISH.put("Забранен като добавка в храните в ЕС от 2022 г. EFSA не изключва увреждане на ДНК.", "Banned as a food additive in the EU since 2022. EFSA could not rule out DNA damage.");
        ENGLISH.put("Нитрити", "Nitrites");
        ENGLISH.put("Могат да образуват нитрозамини, някои от които причиняват рак.", "Can form nitrosamines, some of which cause cancer.");
        ENGLISH.put("Нитрати", "Nitrates");
        ENGLISH.put("Могат да се превърнат в нитрити и да образуват нитрозамини.", "Can turn into nitrites and form nitrosamines.");
        ENGLISH.put("Синтетични оцветители", "Synthetic colours");
        ENGLISH.put("В ЕС етикетът трябва да предупреждава за възможен неблагоприятен ефект върху ", "In the EU the label must warn of a possible adverse effect on ");
        ENGLISH.put("активността и вниманието при децата.", "activity and attention in children.");
        ENGLISH.put("Сулфити", "Sulphites");
        ENGLISH.put("EFSA вижда възможен риск при висока консумация. Могат да предизвикат реакция при чувствителни хора.", "EFSA sees a possible concern for high consumers. Can cause reactions in sensitive people.");
        ENGLISH.put("Фосфати", "Phosphates");
        ENGLISH.put("Общият прием с храната може да надхвърли безопасното ниво, особено при деца. ", "Total intake from food may exceed the safe level, especially in children. ");
        ENGLISH.put("Рискови при бъбречно заболяване.", "Risky for people with kidney disease.");
        ENGLISH.put("Аспартам", "Aspartame");
        ENGLISH.put("IARC го определя като „възможно канцерогенен“ при ограничени доказателства. ", "IARC lists it as “possibly carcinogenic” on limited evidence. ");
        ENGLISH.put("СЗО го приема за безопасен до 40 мг на кг тегло дневно.", "The WHO food additives committee considers up to 40 mg per kg of body weight a day safe.");
        ENGLISH.put("Частично хидрогенирани мазнини", "Partially hydrogenated fats");
        ENGLISH.put("Източник на трансмазнини, които повишават риска от сърдечни болести.", "A source of trans fats, which raise the risk of heart disease.");
        ENGLISH.put("Палмово масло", "Palm oil");
        ENGLISH.put("Богато на наситени мазнини. При рафиниране може да се образуват вредни замърсители ", "High in saturated fat. Refining can create harmful contaminants ");
        ENGLISH.put("(глицидилови естери).", "(glycidyl esters).");
        ENGLISH.put("Ултрапреработена храна", "Ultra-processed food");
        ENGLISH.put("NOVA група 4", "NOVA group 4");
        ENGLISH.put("високо съдържание", "high");
        ENGLISH.put("средно съдържание", "medium");
        ENGLISH.put("Няма интернет връзка. Опитай отново.", "No internet connection. Try again.");
        ENGLISH.put("Данни: Open Food Facts и USDA, може да са непълни. При алергия гледай етикета. Оценката е ориентировъчна, не е медицински съвет.", "Data: Open Food Facts and USDA, may be incomplete. If you have an allergy, check the label. The score is a guide, not medical advice.");
        ENGLISH.put("от 0 до 100", "out of 100");
        ENGLISH.put("Съставките не са въведени в базата.", "The ingredients are not in the database.");
        ENGLISH.put("✓ Няма открити вредни съставки", "✓ No harmful ingredients found");
        ENGLISH.put("⚠ Вредно в този продукт", "⚠ Harmful in this product");
        ENGLISH.put("На телефона няма приложение за камера.", "This phone has no camera app.");
        ENGLISH.put("Чета съставките…", "Reading the ingredients…");
        ENGLISH.put("Снимката не се чете добре", "The photo is hard to read");
        ENGLISH.put("Снимай само съставките: отблизо, на светло, без отблясъци и изчакай камерата да фокусира.", "Photograph only the ingredients: up close, in good light, without glare, and wait for the camera to focus.");
        ENGLISH.put("Снимай съставките", "Photograph the ingredients");
        ENGLISH.put("Този продукт го няма в базите", "This product is not in the databases");
        ENGLISH.put("Снимай съставките на опаковката и ще го оценя веднага. Следващия път е нужен само баркодът.", "Photograph the ingredients on the pack to get a score right away. Next time the barcode is enough.");
        ENGLISH.put("Съставките в базата не са ясни", "The ingredients in the database are unclear");
        ENGLISH.put("Прочетено от снимка, но част от текста не е ясна. Може да има пропуснати вредни съставки, сравни с опаковката.", "Read from a photo, but part of the text is unclear. Harmful ingredients may be missing, compare it with the pack.");
        ENGLISH.put("Прочетено от снимка. Ако нещо не съвпада с опаковката, снимай пак.", "Read from a photo. If something does not match the pack, take the photo again.");
        ENGLISH.put("Не разпознах достатъчно съставки", "Not enough ingredients recognised");
        ENGLISH.put("Грешка при четенето", "Reading error");
        ENGLISH.put("Прочетох:", "I read:");
        ENGLISH.put("Прочетено от снимка, но някои съставки не са разпознати. Оценката е само приблизителна, сравни с опаковката.", "Read from a photo, but some ingredients were not recognised. The score is only approximate, compare it with the pack.");
        ENGLISH.put("Назад към продукта", "Back to the product");
        ENGLISH.put("Върни съставките от базата", "Use the database ingredients again");
        ENGLISH.put("Съставките са от база данни. Ако на опаковката пише друго, снимай ги и ще преизчисля оценката.", "These ingredients come from a database. If the pack says something else, photograph them to recalculate the score.");
        ENGLISH.put("Снимай съставките, за да проверя и за вредни добавки.", "Photograph the ingredients so harmful additives can be checked too.");
        ENGLISH.put("Снимай пак", "Take another photo");
        ENGLISH.put("Сорбати", "Sorbates");
        ENGLISH.put("В голямо френско наблюдение са свързани с повече случаи на рак. Не е доказано, че са причината.", "Linked to more cancer cases in a large French cohort. They are not proven to be the cause.");
        ENGLISH.put("Преработено месо", "Processed meat");
        ENGLISH.put("Според IARC редовната консумация причинява рак на дебелото черво; рискът расте с количеството.", "According to IARC, eating it regularly causes colorectal cancer; the risk grows with the amount.");
        ENGLISH.put("белтъчини", "protein");
        ENGLISH.put("фибри", "fibre");
        ENGLISH.put("плодове и зеленчуци", "fruit and vegetables");
        ENGLISH.put("захар", "sugar");
        ENGLISH.put("наситени мазнини", "saturated fat");
        ENGLISH.put("сол", "salt");
        ENGLISH.put("калории", "calories");
        ENGLISH.put("подсладители", "sweeteners");
        ENGLISH.put("Оценка за вредни съставки", "Harmful ingredients score");
        ENGLISH.put("Най-много 49 от 100, защото има съставка с висок риск", "At most 49 out of 100, because of a high-risk ingredient");
        ENGLISH.put("Добавки (Е-номера)", "Additives (E-numbers)");
        ENGLISH.put("няма я в нашия списък", "not in our list");
        ENGLISH.put("Червено: рискова. Оранжево: съмнителна или в големи количества. Зелено: без известен проблем при обичайна употреба.", "Red: risky. Orange: questionable or only in large amounts. Green: no known problem in normal use.");
        ENGLISH.put("Полезност", "Nutritional quality");
        ENGLISH.put("Няма данни за калории, белтъчини и другите стойности. Снимай таблицата „Хранителна информация“ и ще я сметна.", "No data on calories, protein and the other values. Photograph the nutrition table to calculate it.");
        ENGLISH.put("Чета таблицата…", "Reading the table…");
        ENGLISH.put("Таблицата не се чете добре", "The table is hard to read");
        ENGLISH.put("Снимай само хранителната информация на 100 г: отблизо, на светло и без отблясъци. Трябва да се виждат и думите, и числата.", "Photograph only the nutrition facts per 100 g: up close, in good light and without glare. Both the words and the numbers must be visible.");
        ENGLISH.put("Снимай таблицата", "Photograph the nutrition table");
        ENGLISH.put("Плюс:", "Plus:");
        ENGLISH.put("Минус:", "Minus:");
        ENGLISH.put("От 0 до 100, по формулата на Nutri-Score за 100 г.", "0 to 100, based on the Nutri-Score formula per 100 g.");
        ENGLISH.put("Фибрите не са посочени.", "Fibre is not stated.");
        ENGLISH.put("Как е оценено?", "How is this scored?");
        ENGLISH.put("най-много", "max");
        ENGLISH.put("Калории", "Calories");
        ENGLISH.put("Подсладители", "Sweeteners");
        ENGLISH.put("Белтъчини", "Protein");
        ENGLISH.put("Фибри", "Fibre");
        ENGLISH.put("Плодове и зеленчуци", "Fruit and vegetables");
        ENGLISH.put("За този продукт е взета готовата оценка Nutri-Score от базата.", "This product uses the ready-made Nutri-Score grade from the database.");
        ENGLISH.put("Общо точки:", "Total points:");
        ENGLISH.put("Колкото по-малко, толкова по-добре.", "Fewer is better.");
        ENGLISH.put("За напитки: до 2 е добре, от 3 до 6 е средно, над 6 е слабо.", "For drinks: up to 2 is good, 3 to 6 is average, above 6 is poor.");
        ENGLISH.put("До 2 е добре, от 3 до 10 е средно, над 10 е слабо.", "Up to 2 is good, 3 to 10 is average, above 10 is poor.");
        ENGLISH.put("Белтъчините не се броят, когато минусите са 11 или повече.", "Protein does not count when the negative points are 11 or more.");
    }
}
