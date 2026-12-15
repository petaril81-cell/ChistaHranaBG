package bg.chistahrana.app;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Един екран: сканиране на баркод, оценка 0–100, вредните съставки в червено и списък със съставките. */
public class MainActivity extends Activity {
    private static final int GREEN = Color.rgb(31, 122, 77);
    private static final int AMBER = Color.rgb(201, 130, 0);
    private static final int RED = Color.rgb(200, 50, 40);
    private static final int TEXT = Color.rgb(28, 45, 38);
    private static final int MUTED = Color.rgb(96, 110, 103);

    private static final String FIELDS = "product_name,product_name_bg,product_name_en,brands,lang,ingredients_text,"
            + "ingredients_text_bg,ingredients_text_en,ingredients,additives_tags,ingredients_analysis_tags,nova_group,"
            + "nutriments,nutrient_levels,categories_tags,image_front_small_url";

    private LinearLayout results;
    private Translator translator;
    private String barcode = "";
    /** Номер на последното сканиране: закъснели отговори за предишен продукт се пренебрегват. */
    private int requestId = 0;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        Lang.load(this);
        if (state != null) barcode = state.getString("barcode", "");
        buildScreen();
        if (!barcode.isEmpty()) loadProduct();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("barcode", barcode);
    }

    @Override
    protected void onDestroy() {
        requestId++;
        closeTranslator();
        super.onDestroy();
    }

    private void buildScreen() {
        getWindow().setStatusBarColor(GREEN);
        LinearLayout page = column();
        page.setBackgroundColor(Color.rgb(243, 246, 243));
        LinearLayout header = column();
        header.setBackgroundColor(GREEN);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(text("Pure Food", 26, Color.WHITE, true), new LinearLayout.LayoutParams(0, -2, 1));
        Button language = button(Lang.english ? "BG" : "EN", Color.rgb(20, 92, 57), Color.WHITE, 15);
        language.setMinWidth(0);
        language.setMinimumWidth(0);
        language.setOnClickListener(v -> {
            Lang.change(this);
            buildScreen();
            if (!barcode.isEmpty()) loadProduct();
        });
        top.addView(language, new LinearLayout.LayoutParams(dp(56), dp(48)));
        header.addView(top);
        Button scan = button(Lang.t("Сканирай баркод"), Color.WHITE, GREEN, 20);
        scan.setOnClickListener(v -> new IntentIntegrator(this)
                .setDesiredBarcodeFormats(IntentIntegrator.PRODUCT_CODE_TYPES)
                .setPrompt(Lang.t("Насочи камерата към баркода"))
                .setBeepEnabled(false)
                .setOrientationLocked(false)
                .initiateScan());
        LinearLayout.LayoutParams scanParams = new LinearLayout.LayoutParams(-1, dp(64));
        scanParams.topMargin = dp(14);
        header.addView(scan, scanParams);
        page.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        results = column();
        results.setPadding(dp(16), dp(4), dp(16), dp(24));
        scroll.addView(results);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        page.setOnApplyWindowInsetsListener((v, insets) -> {
            header.setPadding(dp(20), dp(14) + insets.getSystemWindowInsetTop(), dp(20), dp(20));
            scroll.setPadding(0, 0, 0, insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(page);
        page.requestApplyInsets();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        IntentResult scan = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (scan != null && scan.getContents() != null) {
            barcode = scan.getContents();
            loadProduct();
        }
    }

    // ---------- Зареждане ----------

    private void loadProduct() {
        final int id = ++requestId;
        final String code = barcode;
        closeTranslator();
        results.removeAllViews();
        ProgressBar progress = new ProgressBar(this);
        progress.setIndeterminateTintList(ColorStateList.valueOf(GREEN));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(56));
        params.topMargin = dp(40);
        results.addView(progress, params);
        new Thread(() -> {
            try {
                byte[] body = download("https://world.openfoodfacts.org/api/v2/product/" + code
                        + ".json?product_type=all&fields=" + FIELDS);
                JSONObject data = body == null ? null : new JSONObject(new String(body, StandardCharsets.UTF_8));
                JSONObject product = Usda.complete(code,
                        data == null || data.optInt("status", 0) != 1 ? null : data.optJSONObject("product"));
                onScreen(id, () -> showProduct(id, product == null ? new JSONObject() : product));
            } catch (Exception e) {
                onScreen(id, () -> message(Lang.t("Няма интернет връзка. Опитай отново.")));
            }
        }).start();
    }

    /** Връща съдържанието или null, ако сървърът отговори, че няма такъв запис. */
    static byte[] download(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(12000);
            connection.setRequestProperty("User-Agent", "PureFood/3.0 (Android)");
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
        String ingredients = (string(p, "ingredients_text_bg") + " " + string(p, "ingredients_text_en") + " "
                + string(p, "ingredients_text")).trim();
        JSONObject values = p.optJSONObject("nutriments");
        JSONObject levels = p.optJSONObject("nutrient_levels");
        if (values == null) values = new JSONObject();
        if (levels == null) levels = new JSONObject();
        double sugars = values.optDouble("sugars_100g");
        double saturated = values.optDouble("saturated-fat_100g");
        double salt = values.optDouble("salt_100g");
        boolean measured = !Double.isNaN(sugars) && !Double.isNaN(saturated) && !Double.isNaN(salt);
        showTitle(id, p);
        if (ingredients.isEmpty() && !measured) {
            message(Lang.t("Няма данни за съставките на този продукт в безплатните бази."));
            return;
        }
        boolean understood = measured;
        if (!measured) {
            // Липсващите захар, мазнини и сол се пресмятат от съставките.
            Estimate estimate = Estimate.fromDatabase(p.optJSONArray("ingredients"));
            for (String key : new String[]{"ingredients_text_en", "ingredients_text_bg", "ingredients_text"}) {
                if (!estimate.reliable() && !string(p, key).isEmpty()) estimate = Estimate.fromText(string(p, key));
            }
            understood = estimate.reliable();
            if (understood) {
                if (Double.isNaN(sugars)) sugars = estimate.sugars;
                if (Double.isNaN(saturated)) saturated = estimate.saturated;
                if (Double.isNaN(salt)) salt = estimate.salt;
            }
        }
        boolean drink = list(p, "categories_tags").contains("en:beverages");
        Score score = new Score(list(p, "additives_tags"), list(p, "ingredients_analysis_tags"), ingredients, p.optInt("nova_group", 0),
                sugars, level(levels, "sugars", sugars, drink), saturated, level(levels, "saturated-fat", saturated, drink),
                salt, level(levels, "salt", salt, drink));
        if (understood || !score.harmful.isEmpty()) {
            showScore(score);
            showHarmful(score, ingredients.isEmpty());
        } else {
            // Неразпознати съставки не бива да изглеждат като добра оценка.
            message(Lang.t("Съставките не са достатъчно ясни за оценка."));
        }
        showIngredients(id, p);
        TextView note = text(Lang.t("Данни: Open Food Facts и USDA, може да са непълни. При алергия гледай етикета. Оценката е ориентировъчна, не е медицински съвет."),
                12, MUTED, false);
        note.setPadding(dp(4), dp(14), dp(4), 0);
        results.addView(note);
    }

    private static String level(JSONObject levels, String key, double amount, boolean drink) {
        String level = string(levels, key);
        return level.isEmpty() && !Double.isNaN(amount) ? LabelText.level(key, amount, drink) : level;
    }

    private void showTitle(int id, JSONObject p) {
        LinearLayout card = card(Color.WHITE);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        String imageUrl = string(p, "image_front_small_url");
        if (imageUrl.startsWith("https://")) {
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(72), dp(72));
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
        String name = string(p, Lang.english ? "product_name_en" : "product_name_bg");
        if (name.isEmpty()) name = string(p, "product_name");
        String brand = string(p, "brands");
        LinearLayout names = column();
        names.addView(text(name.isEmpty() ? barcode : name, 19, TEXT, true));
        if (!brand.isEmpty()) names.addView(text(brand, 14, MUTED, false));
        card.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void showScore(Score score) {
        boolean good = score.value >= 75 && score.harmful.isEmpty();
        int color = good ? GREEN : score.value >= 50 ? AMBER : RED;
        LinearLayout card = card(Color.WHITE);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView number = text(String.valueOf(score.value), 60, Color.WHITE, true);
        number.setGravity(Gravity.CENTER);
        number.setBackground(round(color, 70));
        card.addView(number, new LinearLayout.LayoutParams(dp(140), dp(140)));
        TextView words = text(Lang.t(good ? "Добър избор" : score.value >= 50 ? "Консумирай умерено" : "По-добре избягвай"), 22, color, true);
        words.setGravity(Gravity.CENTER);
        words.setPadding(0, dp(10), 0, 0);
        card.addView(words);
        TextView scale = text(Lang.t("от 0 до 100"), 14, MUTED, false);
        scale.setGravity(Gravity.CENTER);
        card.addView(scale);
    }

    /** Всичко, което сваля оценката, в червено с отнетите точки. */
    private void showHarmful(Score score, boolean unknown) {
        List<Score.Item> items = new ArrayList<>(score.harmful);
        items.addAll(score.other);
        if (items.isEmpty()) {
            LinearLayout card = card(Color.WHITE);
            card.addView(unknown ? text(Lang.t("Съставките не са въведени в базата."), 16, TEXT, false)
                    : text(Lang.t("✓ Няма открити вредни съставки"), 18, GREEN, true));
            return;
        }
        LinearLayout card = card(RED);
        card.addView(text(Lang.t("⚠ Вредно в този продукт"), 19, Color.WHITE, true));
        for (Score.Item item : items) {
            LinearLayout row = new LinearLayout(this);
            row.setPadding(0, dp(12), 0, 0);
            row.addView(text(item.name, 17, Color.WHITE, true), new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(text("−" + item.points, 17, Color.WHITE, true));
            card.addView(row);
            if (!item.reason.isEmpty()) card.addView(text(item.reason, 14, Color.WHITE, false));
        }
        if (unknown) {
            TextView line = text(Lang.t("Съставките не са въведени в базата."), 14, Color.WHITE, false);
            line.setPadding(0, dp(12), 0, 0);
            card.addView(line);
        }
    }

    /** Показва съставките веднага; ако са на друг език, ги превежда сам и ги подменя. */
    private void showIngredients(int id, JSONObject p) {
        String wanted = Lang.english ? "en" : "bg";
        String language = string(p, "lang");
        String original = string(p, "ingredients_text_" + wanted);
        if (!original.isEmpty()) {
            language = wanted;
        } else if (!string(p, "ingredients_text_en").isEmpty()) {
            original = string(p, "ingredients_text_en");
            language = "en";
        } else {
            original = string(p, "ingredients_text");
        }
        if (original.isEmpty()) return;
        LinearLayout card = card(Color.WHITE);
        card.addView(text(Lang.t("Съставки"), 18, TEXT, true));
        String shown = original.replace("_", "").replace("&quot;", "\"").replaceAll("\\s+", " ").trim();
        TextView body = text(shown, 16, TEXT, false);
        body.setPadding(0, dp(8), 0, 0);
        body.setLineSpacing(0, 1.2f);
        card.addView(body);
        String source = TranslateLanguage.fromLanguageTag(language);
        if (language.equals(wanted) || source == null) return;
        Translator current = Translation.getClient(new TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(Lang.english ? TranslateLanguage.ENGLISH : TranslateLanguage.BULGARIAN)
                .build());
        translator = current;
        current.downloadModelIfNeeded()
                .onSuccessTask(done -> current.translate(shown.toLowerCase(Locale.ROOT)))
                .addOnSuccessListener(translated -> {
                    if (id == requestId) body.setText(translated);
                });
    }

    private void closeTranslator() {
        if (translator != null) translator.close();
        translator = null;
    }

    // ---------- Помощни ----------

    static String string(JSONObject object, String key) {
        return object.isNull(key) ? "" : object.optString(key, "").trim();
    }

    private static List<String> list(JSONObject p, String key) {
        JSONArray array = p.optJSONArray(key);
        List<String> items = new ArrayList<>();
        for (int i = 0; array != null && i < array.length(); i++) items.add(array.optString(i));
        return items;
    }

    private void message(String words) {
        card(Color.WHITE).addView(text(words, 18, TEXT, false));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout card(int color) {
        LinearLayout card = column();
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.setBackground(round(color, 16));
        card.setElevation(dp(2));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(12);
        results.addView(card, params);
        return card;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private Button button(String label, int background, int foreground, int size) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(size);
        button.setTextColor(foreground);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setBackground(round(background, 14));
        button.setPadding(0, 0, 0, 0);
        button.setStateListAnimator(null);
        return button;
    }
}
