package bg.chistahrana.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

/** Език на приложението. Текстовете в кода са на български, тук е английският им вариант, а останалите са в assets/lang. */
final class Lang {
    /** Кодовете и имената, както ги пише самият език. */
    static final String[] CODES = {"bg", "en", "es", "de", "pl", "pt", "it", "ru", "ar", "zh", "ja", "hi"};
    static final String[] NAMES = {"Български", "English", "Español", "Deutsch", "Polski", "Português", "Italiano", "Русский", "العربية", "中文", "日本語", "हिन्दी"};
    static String code = "bg";
    private static final Map<String, String> ENGLISH = new HashMap<>();
    private static Map<String, String> other = new HashMap<>();

    private Lang() { }

    /** Първия път следва езика на телефона. */
    static void load(Context context) {
        SharedPreferences settings = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
        String phone = Locale.getDefault().getLanguage();
        String wanted = Arrays.asList(CODES).contains(phone) ? phone : "en";
        // До версия 5.0 се пазеше само дали е английски.
        if (settings.contains("english")) wanted = settings.getBoolean("english", false) ? "en" : "bg";
        use(context, settings.getString("language", wanted));
    }

    static void change(Context context, String language) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", language).apply();
        use(context, language);
    }

    private static void use(Context context, String language) {
        code = language;
        other = new HashMap<>();
        if (language.equals("bg") || language.equals("en")) return;
        try (InputStream in = context.getAssets().open("lang/" + language + ".json")) {
            JSONObject texts = new JSONObject(new String(LabelReader.bytes(in), StandardCharsets.UTF_8));
            for (Iterator<String> keys = texts.keys(); keys.hasNext(); ) {
                String key = keys.next();
                other.put(key, texts.getString(key));
            }
        } catch (IOException | JSONException e) {
            // Без превода остава английският текст.
        }
    }

    static boolean bulgarian() {
        return code.equals("bg");
    }

    /** Арабският се пише отдясно наляво. */
    static boolean rightToLeft() {
        return code.equals("ar");
    }

    /** Десетичният знак е запетая в тези езици. */
    static boolean comma() {
        return "bg es de pl pt it ru".contains(code);
    }

    static String t(String bulgarian) {
        if (bulgarian()) return bulgarian;
        String translated = other.get(bulgarian);
        if (translated == null) translated = ENGLISH.get(bulgarian);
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
        ENGLISH.put("✓ Няма открити рискови съставки", "✓ No ingredients of concern found");
        ENGLISH.put("⚠ Рискови съставки", "⚠ Ingredients of concern");
        ENGLISH.put("На телефона няма приложение за камера.", "This phone has no camera app.");
        ENGLISH.put("Чета съставките…", "Reading the ingredients…");
        ENGLISH.put("Снимката не се чете добре", "The photo is hard to read");
        ENGLISH.put("Снимай само съставките: отблизо, на светло, без отблясъци и изчакай камерата да фокусира.", "Photograph only the ingredients: up close, in good light, without glare, and wait for the camera to focus.");
        ENGLISH.put("Снимай съставките", "Photograph the ingredients");
        ENGLISH.put("Този продукт го няма в базите", "This product is not in the databases");
        ENGLISH.put("Снимай съставките на опаковката и ще го оценя веднага. Следващия път е нужен само баркодът.", "Photograph the ingredients on the pack to get a score right away. Next time the barcode is enough.");
        ENGLISH.put("Съставките в базата не са ясни", "The ingredients in the database are unclear");
        ENGLISH.put("Прочетено от снимка, но част от текста не е ясна. Може да има пропуснати рискови съставки, сравни с опаковката.", "Read from a photo, but part of the text is unclear. Ingredients of concern may be missing, compare it with the pack.");
        ENGLISH.put("Прочетено от снимка. Ако нещо не съвпада с опаковката, снимай пак.", "Read from a photo. If something does not match the pack, take the photo again.");
        ENGLISH.put("Не разпознах достатъчно съставки", "Not enough ingredients recognised");
        ENGLISH.put("Грешка при четенето", "Reading error");
        ENGLISH.put("Прочетох:", "I read:");
        ENGLISH.put("Прочетено от снимка, но някои съставки не са разпознати. Оценката е само приблизителна, сравни с опаковката.", "Read from a photo, but some ingredients were not recognised. The score is only approximate, compare it with the pack.");
        ENGLISH.put("Назад към продукта", "Back to the product");
        ENGLISH.put("Върни съставките от базата", "Use the database ingredients again");
        ENGLISH.put("Съставките са от база данни. Ако на опаковката пише друго, снимай ги и ще преизчисля оценката.", "These ingredients come from a database. If the pack says something else, photograph them to recalculate the score.");
        ENGLISH.put("Снимай съставките, за да проверя и за рискови добавки.", "Photograph the ingredients so additives of concern can be checked too.");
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
        ENGLISH.put("Оценка за рискови съставки", "Ingredients of concern score");
        ENGLISH.put("Най-малко 51 от 100, защото има съставка с висок риск", "At least 51 out of 100, because of a high-risk ingredient");
        ENGLISH.put("Добавки (Е-номера)", "Additives (E-numbers)");
        ENGLISH.put("няма я в нашия списък", "not in our list");
        ENGLISH.put("Червено: рискова. Жълто: съмнителна или в големи количества. Синьо: без известен проблем при обичайна употреба.", "Red: risky. Yellow: questionable or only in large amounts. Blue: no known problem in normal use.");
        ENGLISH.put("Полезност", "Nutritional quality");
        ENGLISH.put("Няма данни за калории, белтъчини и другите стойности. Снимай таблицата „Хранителна информация“ и ще я сметна.", "No data on calories, protein and the other values. Photograph the nutrition table to calculate it.");
        ENGLISH.put("За оценката липсва само:", "Only this is missing for the score:");
        ENGLISH.put("Снимай таблицата пак, останалото вече е запазено.", "Photograph the table again, the rest is already saved.");
        ENGLISH.put("Препоръчвана храна", "Recommended food");
        ENGLISH.put("препоръчвана храна", "recommended food");
        ENGLISH.put("Препоръчвана храна: +10 точки, най-много до 100. Получават ги ферментиралото мляко, бобовите, пълнозърнестите, ядките, рибата, плодовете и зеленчуците без добавена захар и без много сол. Бонусът е избор на приложението, не е част от алгоритъма.", "Recommended food: +10 points, up to 100 at most. It goes to fermented milk, legumes, whole grains, nuts, fish, fruit and vegetables without added sugar or much salt. The bonus is this app's choice and not part of the algorithm.");
        ENGLISH.put("Оценките са мнение", "The scores are an opinion");
        ENGLISH.put("Оценките изразяват мнението на Pure Food, изчислено по един и същ метод за всички продукти. Те не са твърдение, че продуктът е опасен, некачествен или незаконен. Съставките в него може да са разрешени в твоята държава.", "The scores express the opinion of Pure Food, calculated with the same method for every product. They do not claim that a product is dangerous, of poor quality or illegal. Its ingredients may be permitted in your country.");
        ENGLISH.put("Имената и марките принадлежат на собствениците си и се показват само за да се разпознае продуктът. Приложението не е свързано с производителите, не е одобрено от тях и не получава пари за оценките.", "Names and brands belong to their owners and are shown only to identify the product. The app is not affiliated with or endorsed by the manufacturers and receives no money for scores.");
        ENGLISH.put("Данните може да са грешни или остарели, а производителят може да е сменил състава. Винаги важи етикетът на опаковката.", "The data may be wrong or out of date, and the manufacturer may have changed the recipe. The label on the pack always takes precedence.");
        ENGLISH.put("Съобщи за грешка", "Report an error");
        ENGLISH.put("Условия за ползване", "Terms of use");
        ENGLISH.put("Оценката е мнение по наш метод, а не твърдение, че продуктът е опасен.", "The score is an opinion based on our method, not a claim that the product is dangerous.");
        ENGLISH.put("Био производство", "Organic");
        ENGLISH.put("био производство", "organic");
        ENGLISH.put("Био производство: +10 точки, най-много до 100. Бонусът е избор на приложението, не е част от алгоритъма.",
                "Organic: +10 points, up to 100 at most. The bonus is this app's own choice, not part of the algorithm.");
        ENGLISH.put("Камерата не е разрешена", "The camera is not allowed");
        ENGLISH.put("За да снимаш опаковката, отвори настройките → Разрешения → Камера и я разреши.", "To photograph the pack, open settings → Permissions → Camera and allow it.");
        ENGLISH.put("Отвори настройките", "Open settings");
        ENGLISH.put("Чета таблицата…", "Reading the table…");
        ENGLISH.put("Таблицата не се чете добре", "The table is hard to read");
        ENGLISH.put("Снимай само хранителната информация на 100 г: отблизо, на светло и без отблясъци. Трябва да се виждат и думите, и числата.", "Photograph only the nutrition facts per 100 g: up close, in good light and without glare. Both the words and the numbers must be visible.");
        ENGLISH.put("Снимай таблицата", "Photograph the nutrition table");
        ENGLISH.put("Плюс:", "Plus:");
        ENGLISH.put("Минус:", "Minus:");
        ENGLISH.put("По хранителните стойности за 100 г.", "Based on the nutrition facts per 100 g.");
        ENGLISH.put("Фибрите не са посочени.", "Fibre is not stated.");
        ENGLISH.put("Как е оценено?", "How is this scored?");
        ENGLISH.put("Начало, преди минусите и плюсовете", "Start, before minuses and pluses");
        ENGLISH.put("Калории", "Calories");
        ENGLISH.put("Подсладители", "Sweeteners");
        ENGLISH.put("Белтъчини", "Protein");
        ENGLISH.put("Фибри", "Fibre");
        ENGLISH.put("Плодове и зеленчуци", "Fruit and vegetables");
        ENGLISH.put("За този продукт е взета готовата оценка от базата.", "This product uses the ready-made grade from the database.");
        ENGLISH.put("По-високото число е по-добре", "A higher number is better");
        ENGLISH.put("По-ниското число е по-добре", "A lower number is better");
        ENGLISH.put("Всеки продукт започва от", "Every product starts at");
        ENGLISH.put("Съставка с висок риск: най-малко", "High-risk ingredient: at least");
        ENGLISH.put("Крайна оценка", "Final score");
        ENGLISH.put("0 е най-добре, 100 е най-зле. Над 50: по-добре избягвай. До 50: консумирай умерено. Добър избор е до 25, ако няма рискови съставки и нищо не добавя 10 или повече точки. Над 1 г сол на 100 г: консумирай умерено.",
                "0 is best, 100 is worst. Above 50: better avoid. Up to 50: eat in moderation. Good choice is up to 25, if there are no ingredients of concern and nothing adds 10 or more points. Over 1 g of salt per 100 g: eat in moderation.");
        ENGLISH.put("Колко се добавя: трансмазнини 40, титанов диоксид 30, нитрити 25, преработено месо 25, много сол 15, нитрати 15, много наситени мазнини 15, много захар 10, палмово масло 10, синтетични оцветители 10, сулфити 10, ултрапреработена храна 10, фосфати 7, сорбати 5, аспартам 5. При средно количество сол, мазнини или захар се добавя половината. Сборът не минава 100.",
                "Points added: trans fats 40, titanium dioxide 30, nitrites 25, processed meat 25, high salt 15, nitrates 15, high saturated fat 15, high sugar 10, palm oil 10, synthetic colours 10, sulphites 10, ultra-processed food 10, phosphates 7, sorbates 5, aspartame 5. Medium amounts of salt, fat or sugar add half. The total never exceeds 100.");
        ENGLISH.put("Точките са избор на приложението според известния риск, не са официален стандарт.", "The points are this app's own choice based on known risk, not an official standard.");
        ENGLISH.put("Калориите, захарите, наситените мазнини и солта свалят оценката. Белтъчините, фибрите, плодовете и зеленчуците я вдигат.",
                "Calories, sugars, saturated fat and salt lower the score. Protein, fibre, fruit and vegetables raise it.");
        ENGLISH.put("100 е най-добре, 0 е най-зле: от 65 нагоре е добре, от 45 до 64 е средно, под 45 е слабо.", "100 is best, 0 is worst: 65 and up is good, 45 to 64 is average, below 45 is poor.");
        ENGLISH.put("Поверителност и източници", "Privacy and sources");
        ENGLISH.put("Поверителност", "Privacy");
        ENGLISH.put("Снимките се четат само на телефона и не се изпращат никъде. Снимани продукти се пазят на телефона, докато не изтриеш приложението.",
                "Photos are read only on the phone and are never sent anywhere. Photographed products stay on the phone until you delete the app.");
        ENGLISH.put("При сканиране баркодът се изпраща до Open Food Facts, а при американски и канадски продукти и до USDA, за да се намерят данните. Няма регистрация, реклами и проследяване от нас.",
                "When you scan, the barcode is sent to Open Food Facts, and for US and Canadian products also to USDA, to find the data. There is no sign-up, no ads and no tracking by us.");
        ENGLISH.put("За превод на съставките се ползва Google ML Kit. Преводът става на телефона, но езикът се тегли от Google, който може да събира технически данни за работата на услугата.",
                "Google ML Kit translates the ingredients. Translation happens on the phone, but the language is downloaded from Google, which may collect technical data about how the service works.");
        ENGLISH.put("Цялата политика за поверителност", "Full privacy policy");
        ENGLISH.put("Източници", "Sources");
        ENGLISH.put("Данните за продуктите са от Open Food Facts, по лиценза Open Database License, а снимките им по CC BY-SA. Допълват се от USDA FoodData Central.",
                "Product data comes from Open Food Facts under the Open Database License, and their photos under CC BY-SA. USDA FoodData Central fills some gaps.");
        ENGLISH.put("Полезността се смята по собствена формула, която стъпва на публичен европейски алгоритъм от 2023 г. с наши промени. Приложението не е свързано с авторите му и не е одобрено от тях. Точките за рисковите съставки са избор на приложението според становища на EFSA, IARC и СЗО.",
                "Nutritional quality uses our own formula, based on a public European algorithm from 2023 with changes of our own. This app is not affiliated with or endorsed by its authors. The points for ingredients of concern are this app's own choice, informed by EFSA, IARC and WHO opinions.");
        ENGLISH.put("Текстът се чете с PP-OCRv5 и ONNX Runtime, баркодът със ZXing.", "Text is read with PP-OCRv5 and ONNX Runtime, barcodes with ZXing.");
        ENGLISH.put("Не е медицински съвет", "Not medical advice");
        ENGLISH.put("Оценките са ориентировъчни и може да съдържат грешки. Приложението не поставя диагнози и не замества лекар или диетолог. При алергия, заболяване или бременност винаги чети етикета и питай лекар.",
                "The scores are a guide and may contain mistakes. The app does not diagnose and does not replace a doctor or dietitian. If you have an allergy, an illness or are pregnant, always read the label and ask a doctor.");
        ENGLISH.put("Затвори", "Close");
        ENGLISH.put("Водата получава 100.", "Water gets 100.");
        ENGLISH.put("Защо започва от 68: толкова получава напитка без нито един минус. Нагоре я вдигат белтъчините, фибрите и плодовете. Само водата получава 100.",
                "Why it starts at 68: that is what a drink with no minuses gets. Protein, fibre and fruit raise it. Only water gets 100.");
        ENGLISH.put("Защо започва от 80, а не от 100: толкова получава храна без нито един минус. До 100 я вдигат белтъчините, фибрите, плодовете и зеленчуците.",
                "Why it starts at 80 and not 100: that is what a food with no minuses gets. Protein, fibre, fruit and vegetables raise it up to 100.");
        ENGLISH.put("Защо белтъчините вдигат малко: при толкова много минуси те помагат само донякъде.", "Why protein helps only a little: with this many minuses it counts only in part.");
    }
}
