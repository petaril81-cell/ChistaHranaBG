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
        ENGLISH.put("Разбери какво съдържа храната ти", "Know what is in your food");
        ENGLISH.put("Сканирай баркод", "Scan barcode");
        ENGLISH.put("Насочи камерата към баркода", "Point the camera at the barcode");
        ENGLISH.put("Провери", "Check");
        ENGLISH.put("Как работи", "How it works");
        ENGLISH.put("добавки, алергени и съставки на български.", "additives, allergens, and ingredients in Bulgarian and English.");
        ENGLISH.put("Невалиден баркод", "Invalid barcode");
        ENGLISH.put("Баркодът трябва да съдържа между 8 и 14 цифри.", "The barcode must have 8 to 14 digits.");
        ENGLISH.put("Продуктът не е намерен", "Product not found");
        ENGLISH.put("Баркод ", "Barcode ");
        ENGLISH.put("Добави от етикета", "Add from label");
        ENGLISH.put("Няма връзка с базата", "Cannot reach the database");
        ENGLISH.put("Провери интернет връзката и опитай отново.", "Check your internet connection and try again.");
        ENGLISH.put("Данни: Open Food Facts (ODbL). Попълват се от доброволци и може да са непълни ", "Data: Open Food Facts (ODbL), entered by volunteers; may be incomplete ");
        ENGLISH.put("или остарели. При алергия винаги проверявай етикета. Информацията не е медицински съвет.", "or out of date. If you have an allergy, always check the label. This is not medical advice.");
        ENGLISH.put("Продукт ", "Product ");
        ENGLISH.put("Оценка", "Score");
        ENGLISH.put("Недостатъчно данни", "Not enough data");
        ENGLISH.put("Липсват: ", "Missing: ");
        ENGLISH.put(". Без тях оценката би била подвеждаща.", ". A score without them would be misleading.");
        ENGLISH.put("Добър избор", "Good choice");
        ENGLISH.put("Консумирай умерено", "Eat in moderation");
        ENGLISH.put("По-добре избягвай", "Better avoid");
        ENGLISH.put(" от 100 точки", " out of 100 points");
        ENGLISH.put("Защо са отнети точки", "Why points were taken off");
        ENGLISH.put("Оценката е по собствена формула на приложението, а не официален стандарт.", "The score uses this app's own formula, not an official standard.");
        ENGLISH.put("Използвани са данни, въведени от теб от опаковката.", "Includes details you entered from the package.");
        ENGLISH.put("Промени данните", "Edit details");
        ENGLISH.put("съставки", "ingredients");
        ENGLISH.put("Рискови съставки", "Risky ingredients");
        ENGLISH.put("Не са открити съставки от нашия списък.", "No ingredients from our list were found.");
        ENGLISH.put("Няма данни за съставките, не може да се провери.", "No ingredient data, so this cannot be checked.");
        ENGLISH.put("⚠  Вредни и рискови съставки: ", "⚠  Harmful and risky ingredients: ");
        ENGLISH.put("На 100 г / 100 мл", "Per 100 g / 100 ml");
        ENGLISH.put("Енергия", "Energy");
        ENGLISH.put("Мазнини", "Fat");
        ENGLISH.put("г", "g");
        ENGLISH.put("Наситени мазнини", "Saturated fat");
        ENGLISH.put("Захари", "Sugars");
        ENGLISH.put("Сол", "Salt");
        ENGLISH.put("Белтъчини", "Protein");
        ENGLISH.put("  ниско", "  low");
        ENGLISH.put("  средно", "  medium");
        ENGLISH.put("  високо", "  high");
        ENGLISH.put("няма данни", "no data");
        ENGLISH.put("Алергени", "Allergens");
        ENGLISH.put("Няма въведени данни. Това не означава, че продуктът е без алергени.", "No data entered. This does not mean the product is allergen-free.");
        ENGLISH.put("Съдържа: ", "Contains: ");
        ENGLISH.put("Може да съдържа следи от: ", "May contain traces of: ");
        ENGLISH.put("Добавки", "Additives");
        ENGLISH.put("Добавки (", "Additives (");
        ENGLISH.put("Не са открити добавки в посочените съставки.", "No additives found in the listed ingredients.");
        ENGLISH.put("Няма данни.", "No data.");
        ENGLISH.put("В червено са добавките от списъка с рискови съставки.", "Additives from the risky ingredients list are in red.");
        ENGLISH.put("Съставки", "Ingredients");
        ENGLISH.put("Няма въведени съставки за този продукт.", "No ingredients entered for this product.");
        ENGLISH.put("За този език няма автоматичен превод.", "Automatic translation is not available for this language.");
        ENGLISH.put("Превежда се…", "Translating…");
        ENGLISH.put("Изтегляне на езиков пакет", "Download language pack");
        ENGLISH.put("За превод е нужен езиков пакет.", "A language pack is needed to translate.");
        ENGLISH.put("Преведи съставките", "Translate ingredients");
        ENGLISH.put("Еднократно ще се изтеглят около 30 MB за всеки нужен език. По-добре използвай Wi-Fi. ", "This downloads about 30 MB once for each language needed. Wi-Fi is recommended. ");
        ENGLISH.put("След това преводът става на самия телефон.", "After that, translation happens on your phone.");
        ENGLISH.put("Отказ", "Cancel");
        ENGLISH.put("Изтегли", "Download");
        ENGLISH.put("Изтегля се езиковият пакет… Първия път може да отнеме няколко минути.", "Downloading the language pack… The first time can take a few minutes.");
        ENGLISH.put("Автоматичен превод с Google Translate, възможни са грешки.", "Machine translation by Google Translate; may contain errors.");
        ENGLISH.put("Преводът не успя. Провери интернет връзката и свободното място, ", "Translation failed. Check your internet connection and free space, ");
        ENGLISH.put("после провери продукта отново.", "then check the product again.");
        ENGLISH.put("1. Съставки", "1. Ingredients");
        ENGLISH.put("Снимай само частта със съставките, отблизо и на светло. После провери текста и го поправи, ако има грешки.", "Photograph only the ingredients, in Bulgarian or English, up close and in good light. Then check the text and fix any errors.");
        ENGLISH.put("Снимай съставките", "Photograph ingredients");
        ENGLISH.put("Прочети снимката от базата", "Read the photo from the database");
        ENGLISH.put("Или напиши съставките тук", "Or type the ingredients here");
        ENGLISH.put("2. На 100 г или 100 мл", "2. Per 100 g or 100 ml");
        ENGLISH.put("Наситени мазнини, г", "Saturated fat, g");
        ENGLISH.put("Захари, г", "Sugars, g");
        ENGLISH.put("Сол, г", "Salt, g");
        ENGLISH.put("Това е напитка", "This is a drink");
        ENGLISH.put("Покажи резултата", "Show result");
        ENGLISH.put("Добави съставките или поне едно число от таблицата.", "Add the ingredients or at least one number from the table.");
        ENGLISH.put("Провери числата: трябва да са между 0 и 100, например 12,5.", "Check the numbers: they must be between 0 and 100, for example 12.5.");
        ENGLISH.put("Данните не можаха да се запазят.", "The details could not be saved.");
        ENGLISH.put("Не е намерено приложение за камера.", "No camera app found.");
        ENGLISH.put("Без достъп до камерата можеш да напишеш съставките ръчно.", "Without camera access you can type the ingredients instead.");
        ENGLISH.put("Отварям снимката…", "Opening the photo…");
        ENGLISH.put("Снимката не можа да се отвори. Опитай отново.", "The photo could not be opened. Try again.");
        ENGLISH.put("Избери бутона, за да снимаш отново.", "Tap the button to take another photo.");
        ENGLISH.put("Разчитам текста… Първия път се изтеглят и езикови файлове (6 MB).", "Reading the text… The first time also downloads language files (6 MB).");
        ENGLISH.put("Снимката не можа да се разчете. Провери интернет връзката и опитай отново.", "The photo could not be read. Check your internet connection and try again.");
        ENGLISH.put("Готово. Сравни текста с опаковката, особено Е-номерата.", "Done. Compare the text with the package, especially the E-numbers.");
        ENGLISH.put("Разчети избраното", "Read selection");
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
        ENGLISH.put("Завърти", "Rotate");
        ENGLISH.put("Завърти снимката, докато текстът застане изправен. После остави в рамката само съставките.", "Rotate the photo until the text is upright. Then keep only the ingredients in the frame.");
        ENGLISH.put("Снимката не е достатъчно ясна и текстът би бил грешен. Снимай пак на фокус или използвай Google Lens: ", "The photo is not clear enough and the text would be wrong. Take it again in focus or use Google Lens: ");
        ENGLISH.put("Постави текста", "Paste text");
        ENGLISH.put("Баркод или име на продукт", "Barcode or product name");
        ENGLISH.put("Сканирай баркод или потърси продукт по име от цял свят. Ще видиш оценка, хранителни стойности, ", "Scan a barcode or search products worldwide by name. You will see a score, nutrition facts, ");
        ENGLISH.put(" го няма в Open Food Facts и USDA. ", " is not in Open Food Facts or USDA. ");
        ENGLISH.put("Потърси продукта по име в полето горе. Само ако и така го няма, добави данните от опаковката.", "Search for the product by name in the field above. Only if it is not there either, add the details from the package.");
        ENGLISH.put("В базите има само името", "The databases only have the name");
        ENGLISH.put("Баркодът е разпознат, но никой още не е въвел съставките му в Open Food Facts и USDA.", "The barcode was recognized, but nobody has entered its ingredients in Open Food Facts or USDA yet.");
        ENGLISH.put("Няма подходящ продукт? Остава етикетът на опаковката.", "No match? The package label is the remaining option.");
        ENGLISH.put("Сходни продукти с данни", "Similar products with data");
        ENGLISH.put("Провери дали е същият продукт: рецептата може да е различна.", "Check that it is the same product: the recipe may differ.");
        ENGLISH.put("Търся…", "Searching…");
        ENGLISH.put("Опитай с по-кратко име или с латински букви.", "Try a shorter name or Latin letters.");
        ENGLISH.put("Намерени продукти", "Products found");
        ENGLISH.put("Избери продукт от световната база.", "Choose a product from the world database.");
        ENGLISH.put("≈ Липсващите стойности са изчислени приблизително от съставките. За точна оценка въведи числата от опаковката.", "≈ Missing values are estimated from the ingredients. For an exact score, enter the numbers from the package.");
        ENGLISH.put("Намери съставките без снимка", "Find the ingredients without a photo");
        ENGLISH.put("1. Отвори търсенето.\n2. Копирай съставките от сайт на магазин или производител.\n3. Върни се и ги постави.", "1. Open the search.\n2. Copy the ingredients from a store or maker website.\n3. Come back and paste them.");
        ENGLISH.put("Търси в интернет", "Search the web");
        ENGLISH.put("Постави съставки", "Paste ingredients");
        ENGLISH.put("Google Lens (най-точно)", "Google Lens (most accurate)");
        ENGLISH.put("В Google Lens избери текста и го копирай. После се върни тук и натисни „Постави текста“.", "In Google Lens, select the text and copy it. Then come back here and tap “Paste text”.");
        ENGLISH.put("Няма копиран текст. Първо копирай съставките от Google Lens или от сайт.", "No copied text. First copy the ingredients from Google Lens or a website.");
        ENGLISH.put("По желание препиши числата от опаковката за точна оценка. Без тях приложението ги изчислява приблизително от съставките.", "Optionally copy the numbers from the package for an exact score. Without them the app estimates them from the ingredients.");
        ENGLISH.put("снимай отново и избери „Google Lens“.", "take the photo again and choose “Google Lens”.");
    }
}
