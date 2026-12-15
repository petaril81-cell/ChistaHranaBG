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

    private static final String FIELDS = "product_name,product_name_bg,brands,lang,ingredients_text,"
            + "ingredients_text_bg,ingredients_text_en,additives_tags,additives_tags_bg,allergens_tags,"
            + "traces_tags,ingredients_analysis_tags,nova_group,nutriments,nutrient_levels,image_front_small_url,image_ingredients_url";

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
    private Translator translator;
    /** Номер на последното търсене: закъснели отговори за стар продукт се пренебрегват. */
    private int requestId = 0;
    private String currentBarcode = "";
    private LabelForm form;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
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
        header.addView(text("Чиста Храна BG", 26, Color.WHITE, true));
        TextView subtitle = text("Разбери какво съдържа храната ти", 15, Color.rgb(215, 238, 225), false);
        subtitle.setPadding(0, dp(2), 0, dp(16));
        header.addView(subtitle);
        Button scan = button("Сканирай баркод", Color.WHITE, GREEN);
        scan.setTextSize(18);
        scan.setOnClickListener(v -> new IntentIntegrator(this)
                .setDesiredBarcodeFormats(IntentIntegrator.PRODUCT_CODE_TYPES)
                .setPrompt("Насочи камерата към баркода")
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
        search.setHint("Или въведи баркод");
        search.setInputType(InputType.TYPE_CLASS_NUMBER);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setSingleLine(true);
        search.setTextColor(TEXT);
        search.setHintTextColor(MUTED);
        search.setOnEditorActionListener((v, action, event) -> {
            searchTyped();
            return true;
        });
        manual.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        Button find = button("Провери", GREEN, Color.WHITE);
        LinearLayout.LayoutParams findParams = new LinearLayout.LayoutParams(-2, dp(48));
        findParams.leftMargin = dp(8);
        find.setOnClickListener(v -> searchTyped());
        manual.addView(find, findParams);

        results = column();
        content.addView(results);
        message("Как работи", "Сканирай баркода на продукт, за да видиш оценка, хранителни стойности, "
                + "добавки, алергени и съставки на български.");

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
        if (!barcode.matches("\\d{8,14}")) {
            message("Невалиден баркод", "Баркодът трябва да съдържа между 8 и 14 цифри.");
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
                        + ".json?fields=" + FIELDS);
                JSONObject data = body == null ? null : new JSONObject(new String(body, StandardCharsets.UTF_8));
                JSONObject product = data == null || data.optInt("status", 0) != 1 ? null : data.optJSONObject("product");
                onScreen(id, () -> {
                    if (product == null && LabelForm.saved(this, barcode) == null && !form.waitingForPhoto()) {
                        LinearLayout card = message("Продуктът не е намерен", "Баркод " + barcode + " го няма в Open Food Facts. "
                                + "Можеш да добавиш данните от опаковката.");
                        addLabelButton(card, "Добави от етикета", null);
                    } else {
                        showProduct(id, product == null ? new JSONObject() : product);
                    }
                });
            } catch (Exception e) {
                onScreen(id, () -> {
                    if (LabelForm.saved(this, barcode) != null || form.waitingForPhoto()) showProduct(id, new JSONObject());
                    else message("Няма връзка с базата", "Провери интернет връзката и опитай отново.");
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
            connection.setRequestProperty("User-Agent", "ChistaHranaBG/1.2 (Android)");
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
        Score score = score(p);
        if (score.missing.size() == 4 && score.harmful.isEmpty()) {
            LinearLayout card = message("Още няма данни за този продукт", "В базата има само име или снимка. Вземи опаковката и добави "
                    + "съставките и таблицата, за да видиш оценката и рисковите съставки.");
            addLabelButton(card, "Добави от етикета", p);
            return;
        }
        showScore(score, p);
        showHarmful(score);
        showAllergens(p);
        showNutrients(p);
        showAdditives(p, score);
        showIngredients(id, p);
        TextView source = text("Данни: Open Food Facts (ODbL). Попълват се от доброволци и може да са непълни "
                + "или остарели. При алергия винаги проверявай етикета. Информацията не е медицински съвет.", 12, MUTED, false);
        source.setPadding(dp(4), dp(16), dp(4), 0);
        results.addView(source);
    }

    private void addLabelButton(LinearLayout card, String label, JSONObject p) {
        Button add = button(label, GREEN, Color.WHITE);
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
        String name = string(p, "product_name_bg");
        if (name.isEmpty()) name = string(p, "product_name");
        names.addView(text(name.isEmpty() ? "Продукт " + currentBarcode : name, 20, TEXT, true));
        String brand = string(p, "brands");
        if (!brand.isEmpty()) names.addView(text(brand, 14, MUTED, false));
        card.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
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
        card.addView(heading("Оценка"));
        if (!score.complete()) {
            card.addView(text("Недостатъчно данни", 22, GRAY, true));
            card.addView(text("Липсват: " + join(score.missing) + ". Без тях оценката би била подвеждаща.", 14, MUTED, false));
            addLabelButton(card, "Добави от етикета", p);
            return;
        }
        // Продукт с рискова съставка никога не се показва в зелено.
        boolean good = score.value >= 75 && score.harmful.isEmpty();
        int color = good ? GREEN : score.value >= 50 ? AMBER : RED;
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView number = text(String.valueOf(score.value), 40, Color.WHITE, true);
        number.setGravity(Gravity.CENTER);
        number.setBackground(round(color, 48));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(96), dp(96));
        params.rightMargin = dp(16);
        row.addView(number, params);
        LinearLayout words = column();
        words.addView(text(good ? "Добър избор" : score.value >= 50 ? "Консумирай умерено" : "По-добре избягвай",
                20, color, true));
        words.addView(text(score.value + " от 100 точки", 14, MUTED, false));
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(row);

        List<Score.Item> reasons = new ArrayList<>(score.harmful);
        reasons.addAll(score.other);
        if (!reasons.isEmpty()) {
            TextView why = text("Защо са отнети точки", 14, TEXT, true);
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
        TextView note = text("Оценката е по собствена формула на приложението, а не официален стандарт.", 12, MUTED, false);
        note.setPadding(0, dp(8), 0, 0);
        card.addView(note);
        if (p.optBoolean("from_label")) {
            card.addView(text("Използвани са данни, въведени от теб от опаковката.", 12, MUTED, false));
            addLabelButton(card, "Промени данните", p);
        }
    }

    /** Отделен червен раздел само за рисковите съставки. */
    private void showHarmful(Score score) {
        LinearLayout card = card(results);
        if (score.harmful.isEmpty()) {
            boolean known = !score.missing.contains("съставки");
            card.addView(heading("Рискови съставки"));
            card.addView(text(known ? "Не са открити съставки от нашия списък." : "Няма данни за съставките, не може да се провери.",
                    15, known ? GREEN : TEXT, known));
            return;
        }
        card.setBackground(round(RED, 16));
        TextView title = text("⚠  Вредни и рискови съставки: " + score.harmful.size(), 18, Color.WHITE, true);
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
        card.addView(heading("На 100 г / 100 мл"));
        nutrient(card, "Енергия", values, "energy-kcal_100g", "kcal", "");
        nutrient(card, "Мазнини", values, "fat_100g", "г", string(levels, "fat"));
        nutrient(card, "Наситени мазнини", values, "saturated-fat_100g", "г", string(levels, "saturated-fat"));
        nutrient(card, "Захари", values, "sugars_100g", "г", string(levels, "sugars"));
        nutrient(card, "Сол", values, "salt_100g", "г", string(levels, "salt"));
        nutrient(card, "Белтъчини", values, "proteins_100g", "г", "");
    }

    private void nutrient(LinearLayout card, String name, JSONObject values, String key, String unit, String level) {
        double value = values.optDouble(key);
        boolean missing = Double.isNaN(value);
        String note = "";
        int color = TEXT;
        if (!missing && level.equals("low")) { note = "  ниско"; color = GREEN; }
        if (!missing && level.equals("moderate")) { note = "  средно"; color = AMBER; }
        if (!missing && level.equals("high")) { note = "  високо"; color = RED; }
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, dp(5), 0, dp(5));
        row.addView(text(name, 15, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1));
        String amount = missing ? "няма данни" : number(value) + " " + unit + note;
        row.addView(text(amount, 15, missing ? GRAY : color, !missing));
        card.addView(row);
    }

    private void showAllergens(JSONObject p) {
        LinearLayout card = card(results);
        card.addView(heading("Алергени"));
        List<String> contains = allergens(p.optJSONArray("allergens_tags"));
        List<String> traces = allergens(p.optJSONArray("traces_tags"));
        if (contains.isEmpty()) {
            card.addView(text("Няма въведени данни. Това не означава, че продуктът е без алергени.", 15, TEXT, false));
        } else {
            card.addView(text("Съдържа: " + join(contains), 15, RED, true));
        }
        if (!traces.isEmpty()) card.addView(text("Може да съдържа следи от: " + join(traces), 15, AMBER, false));
    }

    private static List<String> allergens(JSONArray tags) {
        List<String> list = new ArrayList<>();
        for (int i = 0; tags != null && i < tags.length(); i++) {
            String tag = tags.optString(i);
            String name = ALLERGENS.get(tag);
            list.add(name != null ? name : tag.replaceFirst("^[a-z]{2}:", "").replace('-', ' '));
        }
        return list;
    }

    private void showAdditives(JSONObject p, Score score) {
        JSONArray tags = p.optJSONArray("additives_tags");
        JSONArray names = p.optJSONArray("additives_tags_bg");
        LinearLayout card = card(results);
        int count = tags == null ? 0 : tags.length();
        card.addView(heading(count == 0 ? "Добавки" : "Добавки (" + count + ")"));
        if (count == 0) {
            boolean known = !string(p, "ingredients_text").isEmpty();
            card.addView(text(known ? "Не са открити добавки в посочените съставки." : "Няма данни.", 15, TEXT, false));
            return;
        }
        for (int i = 0; i < count; i++) {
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
        card.addView(text("В червено са добавките от списъка с рискови съставки.", 13, MUTED, false));
    }

    // ---------- Съставки и превод ----------

    private void showIngredients(int id, JSONObject p) {
        LinearLayout card = card(results);
        card.addView(heading("Съставки"));
        TextView body = text("", 15, TEXT, false);
        body.setLineSpacing(0, 1.2f);
        body.setTextIsSelectable(true);
        card.addView(body);

        String language = string(p, "lang");
        String bulgarian = string(p, "ingredients_text_bg");
        if (bulgarian.isEmpty() && language.equals("bg")) bulgarian = string(p, "ingredients_text");
        if (!bulgarian.isEmpty()) {
            body.setText(clean(bulgarian));
            return;
        }
        String original = string(p, "ingredients_text_en");
        if (!original.isEmpty()) {
            language = "en";
        } else {
            original = string(p, "ingredients_text");
        }
        if (original.isEmpty()) {
            body.setText("Няма въведени съставки за този продукт.");
            return;
        }
        final String shown = clean(original);
        body.setText(shown);
        String source = TranslateLanguage.fromLanguageTag(language);
        TextView status = text("", 13, MUTED, false);
        status.setPadding(0, dp(8), 0, 0);
        card.addView(status);
        if (source == null) {
            status.setText("За този език няма автоматичен превод.");
            return;
        }
        status.setText("Превежда се…");
        checkModels(id, source, ready -> {
            if (ready) {
                translate(id, source, shown, body, status);
            } else {
                offerDownload(id, source, shown, body, status, card);
            }
        });
    }

    private interface Ready { void result(boolean ready); }

    private void checkModels(int id, String source, Ready callback) {
        RemoteModelManager manager = RemoteModelManager.getInstance();
        manager.isModelDownloaded(model(TranslateLanguage.BULGARIAN)).addOnCompleteListener(first -> {
            if (id != requestId) return;
            if (!first.isSuccessful() || !first.getResult()) {
                callback.result(false);
            } else if (source.equals(TranslateLanguage.ENGLISH)) {
                callback.result(true);
            } else {
                manager.isModelDownloaded(model(source)).addOnCompleteListener(second -> {
                    if (id == requestId) callback.result(second.isSuccessful() && second.getResult());
                });
            }
        });
    }

    private static TranslateRemoteModel model(String language) {
        return new TranslateRemoteModel.Builder(language).build();
    }

    private void offerDownload(int id, String source, String original, TextView body, TextView status, LinearLayout card) {
        status.setText("За превод на български е нужен езиков пакет.");
        Button download = button("Преведи на български", GREEN, Color.WHITE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48));
        params.topMargin = dp(10);
        card.addView(download, params);
        download.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Изтегляне на езиков пакет")
                .setMessage("Еднократно ще се изтеглят около 30 MB за всеки нужен език. По-добре използвай Wi-Fi. "
                        + "След това преводът става на самия телефон.")
                .setNegativeButton("Отказ", null)
                .setPositiveButton("Изтегли", (dialog, which) -> {
                    if (id != requestId) return;
                    card.removeView(download);
                    status.setText("Изтегля се езиковият пакет… Първия път може да отнеме няколко минути.");
                    translate(id, source, original, body, status);
                })
                .show());
    }

    private void translate(int id, String source, String original, TextView body, TextView status) {
        closeTranslator();
        Translator current = Translation.getClient(new TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(TranslateLanguage.BULGARIAN)
                .build());
        translator = current;
        current.downloadModelIfNeeded()
                .onSuccessTask(done -> current.translate(lowerCapitals(original)))
                .addOnSuccessListener(translated -> {
                    if (id != requestId) return;
                    body.setText(translated);
                    status.setText("Автоматичен превод с Google Translate, възможни са грешки.\n\nОригинал: " + original);
                })
                .addOnFailureListener(error -> {
                    if (id == requestId) status.setText("Преводът не успя. Провери интернет връзката и свободното място, "
                            + "после провери продукта отново.");
                });
    }

    private void closeTranslator() {
        if (translator != null) translator.close();
        translator = null;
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
        return text.replaceFirst("\\.?0+$", "").replace('.', ',');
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

    private LinearLayout column() {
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
