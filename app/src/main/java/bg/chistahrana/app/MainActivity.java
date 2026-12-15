package bg.chistahrana.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.mlkit.common.model.RemoteModelManager;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.TranslateRemoteModel;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    static final int GREEN = Color.rgb(31, 122, 77);
    private static final int BACKGROUND = Color.rgb(243, 246, 243);
    static final int TEXT = Color.rgb(28, 45, 38);
    static final int MUTED = Color.rgb(96, 110, 103);
    private static final int AMBER = Color.rgb(201, 130, 0);
    static final int RED = Color.rgb(200, 50, 40);
    private static final int GRAY = Color.rgb(150, 158, 153);

    private static final String FIELDS = "product_name,product_name_bg,product_name_en,brands,lang,ingredients_text,"
            + "ingredients_text_bg,ingredients_text_en,additives_tags,additives_tags_bg,additives_tags_en,allergens_tags,"
            + "traces_tags,ingredients_analysis_tags,nova_group,nutriments,nutrient_levels,image_front_small_url,image_ingredients_url,ingredients,categories_tags";

    private static final Map<String, String> ALLERGENS = new HashMap<>();
    static {
        ALLERGENS.put("en:milk", "мляко");
        ALLERGENS.put("en:gluten", "глутен");
        ALLERGENS.put("en:eggs", "яйца");
        ALLERGENS.put("en:nuts", "ядки");
        ALLERGENS.put("en:peanuts", "фъстъци");
        ALLERGENS.put("en:soybeans", "соя");
        ALLERGENS.put("en:fish", "риба");
        ALLERGENS.put("en:crustaceans", "ракообразни");
        ALLERGENS.put("en:molluscs", "мекотели");
        ALLERGENS.put("en:celery", "целина");
        ALLERGENS.put("en:mustard", "синап");
        ALLERGENS.put("en:sesame-seeds", "сусам");
        ALLERGENS.put("en:lupin", "лупина");
        ALLERGENS.put("en:sulphur-dioxide-and-sulphites", "серен диоксид и сулфити");
    }

    private EditText search;
    private LinearLayout results;
    private final List<Translator> translators = new ArrayList<>();
    /** Номер на последното търсене: закъснели отговори за стар продукт се пренебрегват. */
    private int requestId = 0;
    private String currentBarcode = "";
    private LabelForm form;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        Lang.load(this);
        form = new LabelForm(this, state);
        buildScreen();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        form.save(state);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == LabelForm.CAMERA_PERMISSION) form.permissionResult(results.length > 0 && results[0] == 0);
    }

    @Override
    protected void onDestroy() {
        requestId++;
        closeTranslator();
        super.onDestroy();
    }

    // ---------- Екран ----------

    private void buildScreen() {
        getWindow().setStatusBarColor(GREEN);
        LinearLayout page = column();
        page.setBackgroundColor(BACKGROUND);

        LinearLayout header = column();
        header.setBackgroundColor(GREEN);
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(text("Pure Food", 26, Color.WHITE, true), new LinearLayout.LayoutParams(0, -2, 1));
        Button language = button(Lang.english ? "BG" : "EN", Color.rgb(20, 92, 57), Color.WHITE);
        language.setContentDescription(Lang.english ? "Български" : "English");
        language.setMinWidth(0);
        language.setMinimumWidth(0);
        language.setOnClickListener(v -> {
            Lang.change(this);
            String barcode = currentBarcode;
            buildScreen();
            if (!barcode.isEmpty()) {
                search.setText(barcode);
                loadProduct(barcode);
            }
        });
        titleRow.addView(language, new LinearLayout.LayoutParams(dp(56), dp(48)));
        header.addView(titleRow);
        TextView subtitle = text(Lang.t("Разбери какво съдържа храната ти"), 15, Color.rgb(215, 238, 225), false);
        subtitle.setPadding(0, dp(2), 0, dp(16));
        header.addView(subtitle);
        Button scan = button(Lang.t("Сканирай баркод"), Color.WHITE, GREEN);
        scan.setTextSize(18);
        scan.setOnClickListener(v -> new IntentIntegrator(this)
                .setDesiredBarcodeFormats(IntentIntegrator.PRODUCT_CODE_TYPES)
                .setPrompt(Lang.t("Насочи камерата към баркода"))
                .setBeepEnabled(false)
                .setOrientationLocked(false)
                .initiateScan());
        header.addView(scan, new LinearLayout.LayoutParams(-1, dp(56)));
        page.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        LinearLayout content = column();
        content.setPadding(dp(16), dp(4), dp(16), dp(24));
        scroll.addView(content);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout manual = card(content);
        manual.setOrientation(LinearLayout.HORIZONTAL);
        manual.setGravity(Gravity.CENTER_VERTICAL);
        search = new EditText(this);
        search.setHint(Lang.t("Баркод или име на продукт"));
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setSingleLine(true);
        search.setTextColor(TEXT);
        search.setHintTextColor(MUTED);
        search.setOnEditorActionListener((v, action, event) -> {
            searchTyped();
            return true;
        });
        manual.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        Button find = button(Lang.t("Провери"), GREEN, Color.WHITE);
        LinearLayout.LayoutParams findParams = new LinearLayout.LayoutParams(-2, dp(48));
        findParams.leftMargin = dp(8);
        find.setOnClickListener(v -> searchTyped());
        manual.addView(find, findParams);

        results = column();
        content.addView(results);
        message(Lang.t("Как работи"), Lang.t("Сканирай баркод или потърси продукт по име от цял свят. Ще видиш оценка, хранителни стойности, ")
                + Lang.t("добавки, алергени и съставки на български."));

        page.setOnApplyWindowInsetsListener((v, insets) -> {
            header.setPadding(dp(20) + insets.getSystemWindowInsetLeft(), dp(16) + insets.getSystemWindowInsetTop(),
                    dp(20) + insets.getSystemWindowInsetRight(), dp(20));
            scroll.setPadding(insets.getSystemWindowInsetLeft(), 0, insets.getSystemWindowInsetRight(),
                    insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(page);
        page.requestApplyInsets();
    }

    private void searchTyped() {
        InputMethodManager keyboard = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        keyboard.hideSoftInputFromWindow(search.getWindowToken(), 0);
        loadProduct(search.getText().toString().trim());
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == LabelForm.PHOTO_REQUEST) {
            if (resultCode == RESULT_OK) form.photoTaken();
            return;
        }
        IntentResult scan = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (scan != null && scan.getContents() != null) {
            search.setText(scan.getContents());
            loadProduct(scan.getContents());
        }
    }

    // ---------- Зареждане ----------

    void loadProduct(String barcode) {
        currentBarcode = barcode;
        final int id = ++requestId;
        closeTranslator();
        results.removeAllViews();
        if (!barcode.isEmpty() && !barcode.matches("[\\d ]+")) {
            searchByName(id, barcode);
            return;
        }
        if (!barcode.matches("\\d{8,14}")) {
            message(Lang.t("Невалиден баркод"), Lang.t("Баркодът трябва да съдържа между 8 и 14 цифри."));
            return;
        }
        ProgressBar progress = new ProgressBar(this);
        progress.setIndeterminateTintList(ColorStateList.valueOf(GREEN));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48));
        params.topMargin = dp(32);
        results.addView(progress, params);

        new Thread(() -> {
            try {
                byte[] body = download("https://world.openfoodfacts.org/api/v2/product/" + barcode
                        + ".json?product_type=all&fields=" + FIELDS);
                JSONObject data = body == null ? null : new JSONObject(new String(body, StandardCharsets.UTF_8));
                JSONObject product = Usda.complete(barcode,
                        data == null || data.optInt("status", 0) != 1 ? null : data.optJSONObject("product"));
                onScreen(id, () -> {
                    if (product == null && LabelForm.saved(this, barcode) == null && !form.waitingForPhoto()) {
                        LinearLayout card = message(Lang.t("Продуктът не е намерен"), Lang.t("Баркод ") + barcode + Lang.t(" го няма в Open Food Facts и USDA. ")
                                + Lang.t("Потърси продукта по име в полето горе. Само ако и така го няма, добави данните от опаковката."));
                        addLabelButton(card, Lang.t("Добави от етикета"), null);
                        showWebSearch(new JSONObject());
                    } else {
                        showProduct(id, product == null ? new JSONObject() : product);
                    }
                });
            } catch (Exception e) {
                onScreen(id, () -> {
                    if (LabelForm.saved(this, barcode) != null || form.waitingForPhoto()) showProduct(id, new JSONObject());
                    else message(Lang.t("Няма връзка с базата"), Lang.t("Провери интернет връзката и опитай отново."));
                });
            }
        }).start();
    }

    /** Връща съдържанието или null, ако сървърът отговори, че няма такъв запис. */
    static byte[] download(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(12000);
            connection.setRequestProperty("User-Agent", "PureFood/2.2 (Android)");
            int code = connection.getResponseCode();
            if (code == 404) return null;
            if (code != 200) throw new IOException("HTTP " + code);
            try (InputStream in = connection.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                return out.toByteArray();
            }
        } finally {
            connection.disconnect();
        }
    }

    private void onScreen(int id, Runnable action) {
        runOnUiThread(() -> {
            if (id != requestId) return;
            results.removeAllViews();
            action.run();
        });
    }

    // ---------- Резултат ----------

    private void showProduct(int id, JSONObject p) {
        JSONObject label = LabelForm.saved(this, currentBarcode);
        try {
            if (label != null) LabelForm.apply(p, label);
        } catch (JSONException e) {
            // Показват се данните от базата.
        }
        if (form.waitingForPhoto()) {
            form.open(results, currentBarcode, p);
            return;
        }
        showTitle(id, p);
        try {
            fillEstimate(p);
        } catch (JSONException e) {
            // Остават само реалните данни.
        }
        Score score = score(p);
        if (score.missing.size() == 4 && score.harmful.isEmpty()) {
            message(Lang.t("В базите има само името"), Lang.t("Баркодът е разпознат, но никой още не е въвел съставките му в Open Food Facts и USDA."));
            showWebSearch(p);
            showSimilar(id, p);
            return;
        }
        showScore(score, p);
        showHarmful(score);
        showAllergens(p);
        showNutrients(p);
        showAdditives(p, score);
        showIngredients(id, p);
        TextView source = text(Lang.t("Данни: Open Food Facts (ODbL). Попълват се от доброволци и може да са непълни ")
                + Lang.t("или остарели. При алергия винаги проверявай етикета. Информацията не е медицински съвет."), 12, MUTED, false);
        source.setPadding(dp(4), dp(16), dp(4), 0);
        results.addView(source);
        if (p.optBoolean("from_usda")) {
            TextView usda = text("USDA FoodData Central (fdc.nal.usda.gov)", 12, MUTED, false);
            usda.setPadding(dp(4), dp(4), dp(4), 0);
            results.addView(usda);
        }
    }

    /** Друга разфасовка или сходен продукт с въведени данни; отваря се само по избор на потребителя. */
    private void showSimilar(int id, JSONObject p) {
        LinearLayout place = column();
        results.addView(place);
        LinearLayout last = card(results);
        last.addView(text(Lang.t("Няма подходящ продукт? Остава етикетът на опаковката."), 14, MUTED, false));
        addLabelButton(last, Lang.t("Добави от етикета"), p);
        String name = string(p, "product_name");
        if (name.isEmpty()) return;
        new Thread(() -> {
            try {
                List<ProductSearch.Hit> hits = ProductSearch.find(name, currentBarcode, true);
                runOnUiThread(() -> {
                    if (id == requestId && !hits.isEmpty()) listHits(place, Lang.t("Сходни продукти с данни"),
                            Lang.t("Провери дали е същият продукт: рецептата може да е различна."), hits);
                });
            } catch (Exception ignored) {
                // Без подсказки основният резултат остава.
            }
        }).start();
    }

    /** Много магазини публикуват съставките: потребителят ги копира и ги поставя в приложението. */
    private void showWebSearch(JSONObject p) {
        LinearLayout card = card(results);
        card.addView(heading(Lang.t("Намери съставките без снимка")));
        card.addView(text(Lang.t("1. Отвори търсенето.\n2. Копирай съставките от сайт на магазин или производител.\n3. Върни се и ги постави."), 15, TEXT, false));
        Button web = button(Lang.t("Търси в интернет"), GREEN, Color.WHITE);
        web.setOnClickListener(v -> {
            String words = currentBarcode + " " + string(p, "product_name") + " " + Lang.t("съставки");
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode(words))));
            } catch (android.content.ActivityNotFoundException e) {
                web.setEnabled(false);
            }
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48));
        params.topMargin = dp(12);
        card.addView(web, params);
        addLabelButton(card, Lang.t("Постави съставки"), p);
    }

    private void searchByName(int id, String words) {
        currentBarcode = "";
        message(Lang.t("Търся…"), words);
        new Thread(() -> {
            try {
                List<ProductSearch.Hit> hits = ProductSearch.find(words, "", false);
                onScreen(id, () -> {
                    if (hits.isEmpty()) message(Lang.t("Продуктът не е намерен"), Lang.t("Опитай с по-кратко име или с латински букви."));
                    else listHits(results, Lang.t("Намерени продукти"), Lang.t("Избери продукт от световната база."), hits);
                });
            } catch (Exception e) {
                onScreen(id, () -> message(Lang.t("Няма връзка с базата"), Lang.t("Провери интернет връзката и опитай отново.")));
            }
        }).start();
    }

    private void listHits(LinearLayout parent, String title, String note, List<ProductSearch.Hit> hits) {
        LinearLayout card = card(parent);
        card.addView(heading(title));
        card.addView(text(note, 14, MUTED, false));
        for (ProductSearch.Hit hit : hits) {
            Button open = button(hit.name + (hit.brand.isEmpty() ? "" : "\n" + hit.brand), Color.rgb(226, 240, 232), TEXT);
            open.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            open.setMinHeight(dp(52));
            open.setPadding(dp(14), dp(8), dp(14), dp(8));
            open.setOnClickListener(v -> {
                search.setText(hit.code);
                loadProduct(hit.code);
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.topMargin = dp(8);
            card.addView(open, params);
        }
    }

    private void addLabelButton(LinearLayout card, String label, JSONObject p) {
        Button add = button(label, Color.rgb(226, 240, 232), GREEN);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48));
        params.topMargin = dp(12);
        add.setOnClickListener(v -> form.open(results, currentBarcode, p));
        card.addView(add, params);
    }

    private void showTitle(int id, JSONObject p) {
        LinearLayout card = card(results);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);

        String imageUrl = string(p, "image_front_small_url");
        if (imageUrl.startsWith("https://")) {
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(84), dp(84));
            params.rightMargin = dp(14);
            card.addView(image, params);
            new Thread(() -> {
                try {
                    byte[] bytes = download(imageUrl);
                    if (bytes == null) return;
                    Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    runOnUiThread(() -> {
                        if (id == requestId) image.setImageBitmap(bitmap);
                    });
                } catch (IOException ignored) {
                    // Без снимка резултатът пак е пълен.
                }
            }).start();
        }

        LinearLayout names = column();
        String name = string(p, Lang.english ? "product_name_en" : "product_name_bg");
        if (name.isEmpty()) name = string(p, "product_name");
        names.addView(text(name.isEmpty() ? Lang.t("Продукт ") + currentBarcode : name, 20, TEXT, true));
        String brand = string(p, "brands");
        if (!brand.isEmpty()) names.addView(text(brand, 14, MUTED, false));
        card.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
    }

    /** Липсващите захари, мазнини и сол се пресмятат приблизително от съставките. */
    private static void fillEstimate(JSONObject p) throws JSONException {
        JSONObject values = p.optJSONObject("nutriments");
        if (values == null) values = new JSONObject();
        if (values.has("sugars_100g") && values.has("saturated-fat_100g") && values.has("salt_100g")) return;
        Estimate estimate = Estimate.fromDatabase(p.optJSONArray("ingredients"));
        for (String key : new String[]{"ingredients_text_en", "ingredients_text_bg", "ingredients_text"}) {
            if (!estimate.reliable() && !string(p, key).isEmpty()) estimate = Estimate.fromText(string(p, key));
        }
        if (!estimate.reliable()) return;
        JSONObject levels = p.optJSONObject("nutrient_levels");
        if (levels == null) levels = new JSONObject();
        boolean drink = list(p, "categories_tags").contains("en:beverages");
        String[] keys = {"sugars", "saturated-fat", "salt"};
        double[] amounts = {estimate.sugars, estimate.saturated, estimate.salt};
        for (int i = 0; i < keys.length; i++) {
            if (values.has(keys[i] + "_100g")) continue;
            values.put(keys[i] + "_100g", amounts[i]);
            values.put(keys[i] + "_estimated", true);
            levels.put(keys[i], LabelText.level(keys[i], amounts[i], drink));
        }
        p.put("nutriments", values);
        p.put("nutrient_levels", levels);
        p.put("estimated", true);
    }

    private static Score score(JSONObject p) {
        JSONObject values = p.optJSONObject("nutriments");
        JSONObject levels = p.optJSONObject("nutrient_levels");
        if (values == null) values = new JSONObject();
        if (levels == null) levels = new JSONObject();
        String ingredients = (string(p, "ingredients_text_bg") + " " + string(p, "ingredients_text_en") + " "
                + string(p, "ingredients_text")).trim();
        return new Score(list(p, "additives_tags"), list(p, "ingredients_analysis_tags"), ingredients, p.optInt("nova_group", 0),
                values.optDouble("sugars_100g"), string(levels, "sugars"),
                values.optDouble("saturated-fat_100g"), string(levels, "saturated-fat"),
                values.optDouble("salt_100g"), string(levels, "salt"));
    }

    private static List<String> list(JSONObject p, String key) {
        JSONArray array = p.optJSONArray(key);
        List<String> items = new ArrayList<>();
        for (int i = 0; array != null && i < array.length(); i++) items.add(array.optString(i));
        return items;
    }

    private void showScore(Score score, JSONObject p) {
        LinearLayout card = card(results);
        card.addView(heading(Lang.t("Оценка")));
        if (!score.complete()) {
            card.addView(text(Lang.t("Недостатъчно данни"), 22, GRAY, true));
            card.addView(text(Lang.t("Липсват: ") + join(score.missing) + Lang.t(". Без тях оценката би била подвеждаща."), 14, MUTED, false));
            addLabelButton(card, Lang.t("Добави от етикета"), p);
            return;
        }
        // Продукт с рискова съставка никога не се показва в зелено.
        boolean good = score.value >= 75 && score.harmful.isEmpty();
        int color = good ? GREEN : score.value >= 50 ? AMBER : RED;
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView number = text((p.optBoolean("estimated") ? "≈" : "") + score.value, p.optBoolean("estimated") ? 34 : 40, Color.WHITE, true);
        number.setGravity(Gravity.CENTER);
        number.setBackground(round(color, 48));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(96), dp(96));
        params.rightMargin = dp(16);
        row.addView(number, params);
        LinearLayout words = column();
        words.addView(text(good ? Lang.t("Добър избор") : score.value >= 50 ? Lang.t("Консумирай умерено") : Lang.t("По-добре избягвай"),
                20, color, true));
        words.addView(text(score.value + Lang.t(" от 100 точки"), 14, MUTED, false));
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(row);

        List<Score.Item> reasons = new ArrayList<>(score.harmful);
        reasons.addAll(score.other);
        if (!reasons.isEmpty()) {
            TextView why = text(Lang.t("Защо са отнети точки"), 14, TEXT, true);
            why.setPadding(0, dp(14), 0, dp(4));
            card.addView(why);
        }
        for (Score.Item item : reasons) {
            LinearLayout line = new LinearLayout(this);
            line.setPadding(0, dp(3), 0, dp(3));
            String label = score.other.contains(item) ? item.name + " – " + item.reason : item.name;
            line.addView(text(label, 14, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1));
            line.addView(text("−" + item.points, 14, RED, true));
            card.addView(line);
        }
        TextView note = text(Lang.t("Оценката е по собствена формула на приложението, а не официален стандарт."), 12, MUTED, false);
        note.setPadding(0, dp(8), 0, 0);
        card.addView(note);
        if (p.optBoolean("estimated")) {
            card.addView(text(Lang.t("≈ Липсващите стойности са изчислени приблизително от съставките. За точна оценка въведи числата от опаковката."), 12, MUTED, false));
            if (!p.optBoolean("from_label")) addLabelButton(card, Lang.t("Добави от етикета"), p);
        }
        if (p.optBoolean("from_label")) {
            card.addView(text(Lang.t("Използвани са данни, въведени от теб от опаковката."), 12, MUTED, false));
            addLabelButton(card, Lang.t("Промени данните"), p);
        }
    }

    /** Отделен червен раздел само за рисковите съставки. */
    private void showHarmful(Score score) {
        LinearLayout card = card(results);
        if (score.harmful.isEmpty()) {
            boolean known = !score.missing.contains(Lang.t("съставки"));
            card.addView(heading(Lang.t("Рискови съставки")));
            card.addView(text(known ? Lang.t("Не са открити съставки от нашия списък.") : Lang.t("Няма данни за съставките, не може да се провери."),
                    15, known ? GREEN : TEXT, known));
            return;
        }
        card.setBackground(round(RED, 16));
        TextView title = text(Lang.t("⚠  Вредни и рискови съставки: ") + score.harmful.size(), 18, Color.WHITE, true);
        title.setPadding(0, 0, 0, dp(4));
        card.addView(title);
        for (Score.Item item : score.harmful) {
            TextView name = text(item.name, 16, Color.WHITE, true);
            name.setPadding(0, dp(10), 0, dp(2));
            card.addView(name);
            card.addView(text(item.reason, 14, Color.WHITE, false));
        }
    }

    private void showNutrients(JSONObject p) {
        JSONObject values = p.optJSONObject("nutriments");
        JSONObject levels = p.optJSONObject("nutrient_levels");
        if (values == null) values = new JSONObject();
        if (levels == null) levels = new JSONObject();
        LinearLayout card = card(results);
        card.addView(heading(Lang.t("На 100 г / 100 мл")));
        nutrient(card, Lang.t("Енергия"), values, "energy-kcal_100g", "kcal", "");
        nutrient(card, Lang.t("Мазнини"), values, "fat_100g", Lang.t("г"), string(levels, "fat"));
        nutrient(card, Lang.t("Наситени мазнини"), values, "saturated-fat_100g", Lang.t("г"), string(levels, "saturated-fat"));
        nutrient(card, Lang.t("Захари"), values, "sugars_100g", Lang.t("г"), string(levels, "sugars"));
        nutrient(card, Lang.t("Сол"), values, "salt_100g", Lang.t("г"), string(levels, "salt"));
        nutrient(card, Lang.t("Белтъчини"), values, "proteins_100g", Lang.t("г"), "");
    }

    private void nutrient(LinearLayout card, String name, JSONObject values, String key, String unit, String level) {
        double value = values.optDouble(key);
        boolean missing = Double.isNaN(value);
        String note = "";
        int color = TEXT;
        if (!missing && level.equals("low")) { note = Lang.t("  ниско"); color = GREEN; }
        if (!missing && level.equals("moderate")) { note = Lang.t("  средно"); color = AMBER; }
        if (!missing && level.equals("high")) { note = Lang.t("  високо"); color = RED; }
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, dp(5), 0, dp(5));
        row.addView(text(name, 15, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1));
        boolean estimated = values.optBoolean(key.replace("_100g", "_estimated"));
        String amount = missing ? Lang.t("няма данни") : (estimated ? "≈ " : "") + number(value) + " " + unit + note;
        row.addView(text(amount, 15, missing ? GRAY : color, !missing));
        card.addView(row);
    }

    private void showAllergens(JSONObject p) {
        LinearLayout card = card(results);
        card.addView(heading(Lang.t("Алергени")));
        List<String> contains = allergens(p.optJSONArray("allergens_tags"));
        List<String> traces = allergens(p.optJSONArray("traces_tags"));
        traces.removeAll(contains);
        if (contains.isEmpty()) {
            card.addView(text(Lang.t("Няма въведени данни. Това не означава, че продуктът е без алергени."), 15, TEXT, false));
        } else {
            card.addView(text(Lang.t("Съдържа: ") + join(contains), 15, RED, true));
        }
        if (!traces.isEmpty()) card.addView(text(Lang.t("Може да съдържа следи от: ") + join(traces), 15, AMBER, false));
    }

    private static List<String> allergens(JSONArray tags) {
        List<String> list = new ArrayList<>();
        for (int i = 0; tags != null && i < tags.length(); i++) {
            String tag = tags.optString(i);
            String name = Lang.english ? null : ALLERGENS.get(tag);
            list.add(name != null ? name : tag.replaceFirst("^[a-z]{2}:", "").replace('-', ' '));
        }
        return list;
    }

    private void showAdditives(JSONObject p, Score score) {
        JSONArray tags = p.optJSONArray("additives_tags");
        JSONArray names = p.optJSONArray(Lang.english ? "additives_tags_en" : "additives_tags_bg");
        LinearLayout card = card(results);
        int count = tags == null ? 0 : tags.length();
        card.addView(heading(count == 0 ? Lang.t("Добавки") : Lang.t("Добавки (") + count + ")"));
        if (count == 0) {
            boolean known = !string(p, "ingredients_text").isEmpty();
            card.addView(text(known ? Lang.t("Не са открити добавки в посочените съставки.") : Lang.t("Няма данни."), 15, TEXT, false));
            return;
        }
        for (int i = 0; i < count; i++) {
            boolean repeated = false;
            for (int j = 0; j < count; j++) {
                repeated |= tags.optString(j).matches(Pattern.quote(tags.optString(i)) + "[a-z]+");
            }
            if (repeated) continue;
            String name = names == null ? "" : names.optString(i);
            if (name.isEmpty()) name = tags.optString(i);
            name = name.replaceFirst("^[a-z]{2}:", "");
            if (name.matches("e\\d.*")) name = "E" + name.substring(1);
            Matcher code = Pattern.compile("^en:e(\\d{3,4})").matcher(tags.optString(i));
            boolean harmful = code.find() && score.harmfulNumbers.contains(Integer.parseInt(code.group(1)));
            TextView line = text((harmful ? "⚠  " : "•  ") + name, 15, harmful ? RED : TEXT, harmful);
            line.setPadding(0, dp(3), 0, dp(3));
            card.addView(line);
        }
        card.addView(text(Lang.t("В червено са добавките от списъка с рискови съставки."), 13, MUTED, false));
    }

    // ---------- Съставки и превод ----------

    /** Съставките едновременно на двата езика; липсващият текст се превежда. */
    private void showIngredients(int id, JSONObject p) {
        LinearLayout card = card(results);
        card.addView(heading(Lang.t("Съставки")));
        String language = string(p, "lang");
        String original = string(p, "ingredients_text");
        String bulgarian = string(p, "ingredients_text_bg");
        String english = string(p, "ingredients_text_en");
        if (bulgarian.isEmpty() && language.equals("bg")) bulgarian = original;
        if (english.isEmpty() && language.equals("en")) english = original;
        if (!english.isEmpty()) { language = "en"; original = english; }
        else if (!bulgarian.isEmpty()) { language = "bg"; original = bulgarian; }
        if (original.isEmpty()) {
            card.addView(text(Lang.t("Няма въведени съставки за този продукт."), 15, TEXT, false));
            return;
        }
        TextView first = ingredientBlock(card, Lang.english ? "English" : "Български");
        TextView second = ingredientBlock(card, Lang.english ? "Български" : "English");
        TextView inEnglish = Lang.english ? first : second;
        TextView inBulgarian = Lang.english ? second : first;
        inEnglish.setText(english.isEmpty() ? "…" : clean(english));
        inBulgarian.setText(bulgarian.isEmpty() ? "…" : clean(bulgarian));
        if (!english.isEmpty() && !bulgarian.isEmpty()) return;

        final String shown = clean(original);
        if (english.isEmpty() && bulgarian.isEmpty()) ingredientBlock(card, language.toUpperCase(Locale.ROOT)).setText(shown);
        TextView status = text("", 13, MUTED, false);
        status.setPadding(0, dp(8), 0, 0);
        card.addView(status);
        String source = TranslateLanguage.fromLanguageTag(language);
        if (source == null) {
            status.setText(Lang.t("За този език няма автоматичен превод."));
            return;
        }
        List<String> targets = new ArrayList<>();
        List<TextView> views = new ArrayList<>();
        if (bulgarian.isEmpty()) { targets.add(TranslateLanguage.BULGARIAN); views.add(inBulgarian); }
        if (english.isEmpty()) { targets.add(TranslateLanguage.ENGLISH); views.add(inEnglish); }
        // Английският е вграден в преводача и не се изтегля.
        List<String> models = new ArrayList<>(targets);
        models.add(source);
        models.remove(TranslateLanguage.ENGLISH);
        status.setText(Lang.t("Превежда се…"));
        checkModels(id, models, 0, ready -> {
            if (ready) {
                translate(id, source, targets, shown, views, status);
            } else {
                offerDownload(id, source, targets, shown, views, status, card);
            }
        });
    }

    private TextView ingredientBlock(LinearLayout card, String language) {
        TextView label = text(language, 13, GREEN, true);
        label.setPadding(0, dp(6), 0, dp(2));
        card.addView(label);
        TextView body = text("", 15, TEXT, false);
        body.setLineSpacing(0, 1.2f);
        body.setTextIsSelectable(true);
        card.addView(body);
        return body;
    }

    private interface Ready { void result(boolean ready); }

    private void checkModels(int id, List<String> models, int index, Ready callback) {
        if (index == models.size()) {
            callback.result(true);
            return;
        }
        TranslateRemoteModel model = new TranslateRemoteModel.Builder(models.get(index)).build();
        RemoteModelManager.getInstance().isModelDownloaded(model).addOnCompleteListener(check -> {
            if (id != requestId) return;
            if (check.isSuccessful() && check.getResult()) checkModels(id, models, index + 1, callback);
            else callback.result(false);
        });
    }

    private void offerDownload(int id, String source, List<String> targets, String original, List<TextView> views,
                               TextView status, LinearLayout card) {
        status.setText(Lang.t("За превод е нужен езиков пакет."));
        Button download = button(Lang.t("Преведи съставките"), GREEN, Color.WHITE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48));
        params.topMargin = dp(10);
        card.addView(download, params);
        download.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(Lang.t("Изтегляне на езиков пакет"))
                .setMessage(Lang.t("Еднократно ще се изтеглят около 30 MB за всеки нужен език. По-добре използвай Wi-Fi. ")
                        + Lang.t("След това преводът става на самия телефон."))
                .setNegativeButton(Lang.t("Отказ"), null)
                .setPositiveButton(Lang.t("Изтегли"), (dialog, which) -> {
                    if (id != requestId) return;
                    card.removeView(download);
                    status.setText(Lang.t("Изтегля се езиковият пакет… Първия път може да отнеме няколко минути."));
                    translate(id, source, targets, original, views, status);
                })
                .show());
    }

    private void translate(int id, String source, List<String> targets, String original, List<TextView> views, TextView status) {
        closeTranslator();
        for (int i = 0; i < targets.size(); i++) {
            TextView view = views.get(i);
            Translator current = Translation.getClient(new TranslatorOptions.Builder()
                    .setSourceLanguage(source)
                    .setTargetLanguage(targets.get(i))
                    .build());
            translators.add(current);
            current.downloadModelIfNeeded()
                    .onSuccessTask(done -> current.translate(lowerCapitals(original)))
                    .addOnSuccessListener(translated -> {
                        if (id != requestId) return;
                        view.setText(translated);
                        status.setText(Lang.t("Автоматичен превод с Google Translate, възможни са грешки."));
                    })
                    .addOnFailureListener(error -> {
                        if (id == requestId) status.setText(Lang.t("Преводът не успя. Провери интернет връзката и свободното място, ")
                                + Lang.t("после провери продукта отново."));
                    });
        }
    }

    private void closeTranslator() {
        for (Translator translator : translators) translator.close();
        translators.clear();
    }

    private static String clean(String value) {
        return value.replace("_", "").replaceAll("\\s+", " ").trim();
    }

    /** Алергените често са с главни букви (MILK), а така преводът е по-лош. */
    private static String lowerCapitals(String value) {
        Matcher matcher = Pattern.compile("\\p{Lu}{3,}").matcher(value);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(out, Matcher.quoteReplacement(matcher.group().toLowerCase(Locale.ROOT)));
        }
        return matcher.appendTail(out).toString();
    }

    // ---------- Помощни ----------

    static String string(JSONObject object, String key) {
        return object.isNull(key) ? "" : object.optString(key, "").trim();
    }

    static String number(double value) {
        String text = String.format(Locale.ROOT, "%.2f", value);
        return text.replaceFirst("\\.?0+$", "").replace('.', Lang.english ? '.' : ',');
    }

    private static String join(List<String> items) {
        return String.join(", ", items);
    }

    private LinearLayout message(String title, String body) {
        LinearLayout card = card(results);
        card.addView(heading(title));
        card.addView(text(body, 15, TEXT, false));
        return card;
    }

    int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    LinearLayout card(LinearLayout parent) {
        LinearLayout card = column();
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(round(Color.WHITE, 16));
        card.setElevation(dp(2));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(12);
        parent.addView(card, params);
        return card;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    TextView heading(String value) {
        TextView view = text(value, 16, TEXT, true);
        view.setPadding(0, 0, 0, dp(8));
        return view;
    }

    Button button(String label, int background, int foreground) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTextColor(foreground);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setBackground(round(background, 14));
        button.setPadding(dp(16), 0, dp(16), 0);
        button.setStateListAnimator(null);
        return button;
    }
}
