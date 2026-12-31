package bg.chistahrana.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.FileProvider;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Един екран: сканиране на баркод, оценка 0–100, вредните съставки в червено и списък със съставките.
 * Ако в базите няма съставки, те се четат от снимка на опаковката и се помнят за същия баркод.
 */
public class MainActivity extends Activity {
    private static final int GREEN = Color.rgb(31, 122, 77);
    private static final int YELLOW = Color.rgb(245, 197, 0);
    private static final int BLUE = Color.rgb(25, 103, 210);
    private static final int PALE_GREEN = Color.rgb(183, 228, 199);

    private static int blend(int from, int to, double share) {
        double t = Math.max(0, Math.min(1, share));
        return Color.rgb((int) Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * t),
                (int) Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * t),
                (int) Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t));
    }

    /** Плавно от светлия през наситения до тъмния цвят. */
    private static int shade(int light, int middle, int dark, double share) {
        return share < 0.5 ? blend(light, middle, share * 2) : blend(middle, dark, share * 2 - 1);
    }

    /** Бял текст върху тъмен фон, тъмен текст върху светъл. */
    private static int onColor(int background) {
        double light = 0.299 * Color.red(background) + 0.587 * Color.green(background) + 0.114 * Color.blue(background);
        return light < 150 ? Color.WHITE : Color.rgb(28, 45, 38);
    }
    private static final int RED = Color.rgb(200, 50, 40);
    private static final int TEXT = Color.rgb(28, 45, 38);
    private static final int MUTED = Color.rgb(96, 110, 103);

    private static final String FIELDS = "product_name,product_name_bg,product_name_en,brands,lang,ingredients_text,"
            + "ingredients_text_bg,ingredients_text_en,ingredients,additives_tags,ingredients_analysis_tags,nova_group,"
            + "nutriments,nutrient_levels,categories_tags,labels_tags,image_front_small_url,image_ingredients_url,nutriscore_grade";
    private static final int PHOTO_REQUEST = 7101;
    private static final int CAMERA_REQUEST = 7102;

    private LinearLayout results;
    private Translator translator;
    private String barcode = "";
    /** Продуктът на екрана и неговият баркод, за да не се тегли пак след снимка. */
    private JSONObject current;
    private String currentCode = "";
    /** Зареждането на последния сканиран продукт. */
    private Thread background;
    /** Поискана е снимка на таблицата, а не на съставките. */
    private boolean table;
    /** Номер на последното сканиране: закъснели отговори за предишен продукт се пренебрегват. */
    private int requestId = 0;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        Lang.load(this);
        if (state != null) {
            barcode = state.getString("barcode", "");
            table = state.getBoolean("table");
            // Телефонът често затваря приложението, докато камерата е отворена: продуктът не се тегли втори път.
            try {
                current = new JSONObject(state.getString("current", ""));
                currentCode = barcode;
            } catch (JSONException e) {
                current = null;
            }
        }
        buildScreen();
        if (barcode.isEmpty()) showAboutLink(); else loadProduct();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("barcode", barcode);
        state.putBoolean("table", table);
        if (current != null && barcode.equals(currentCode)) state.putString("current", current.toString());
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
        page.setLayoutDirection(Lang.rightToLeft() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        page.setBackgroundColor(Color.rgb(243, 246, 243));
        LinearLayout header = column();
        header.setBackgroundColor(GREEN);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(text("Pure Food", 26, Color.WHITE, true), new LinearLayout.LayoutParams(0, -2, 1));
        Button language = button(Lang.code.toUpperCase(Locale.ROOT), Color.rgb(20, 92, 57), Color.WHITE, 15);
        language.setMinWidth(0);
        language.setMinimumWidth(0);
        language.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setSingleChoiceItems(Lang.NAMES, Arrays.asList(Lang.CODES).indexOf(Lang.code), (dialog, chosen) -> {
                    dialog.dismiss();
                    Lang.change(this, Lang.CODES[chosen]);
                    buildScreen();
                    if (barcode.isEmpty()) showAboutLink(); else loadProduct();
                }).show());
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
        if (requestCode == PHOTO_REQUEST) {
            if (resultCode == RESULT_OK) readPhoto();
            return;
        }
        IntentResult scan = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (scan != null && scan.getContents() != null) {
            barcode = scan.getContents();
            loadProduct();
        }
    }

    // ---------- Зареждане ----------

    private void loadProduct() {
        final int id = begin("");
        final String code = barcode;
        // Вече сниман продукт се показва веднага, без интернет.
        JSONObject ready = saved(code);
        if (ready != null && ready.optBoolean("complete")) {
            onScreen(id, () -> showProduct(id, ready));
            return;
        }
        Thread loading = new Thread(() -> {
            try {
                byte[] body = download("https://world.openfoodfacts.org/api/v2/product/" + code
                        + ".json?product_type=all&fields=" + FIELDS + ",product_name_" + Lang.code + ",ingredients_text_" + Lang.code);
                JSONObject data = body == null ? null : new JSONObject(new String(body, StandardCharsets.UTF_8));
                JSONObject found = Usda.complete(code,
                        data == null || data.optInt("status", 0) != 1 ? null : data.optJSONObject("product"));
                JSONObject product = found == null ? new JSONObject() : found;
                JSONObject untouched = new JSONObject(product.toString());
                runOnUiThread(() -> {
                    current = untouched;
                    currentCode = code;
                });
                addSaved(code, product);
                onScreen(id, () -> showProduct(id, product));
                // Снимката в базата се чете бавно, затова известното се показва веднага, а прочетеното го допълва.
                JSONObject read = fromDatabasePhoto(product);
                if (read != null) onScreen(id, () -> showProduct(id, read));
            } catch (IOException | JSONException e) {
                JSONObject saved = saved(code);
                onScreen(id, () -> {
                    if (saved != null) showProduct(id, saved);
                    else message(Lang.t("Няма интернет връзка. Опитай отново."));
                });
            }
        });
        background = loading;
        loading.start();
    }

    /** Изчиства екрана, показва, че се работи, и връща номера на новата заявка. */
    private int begin(String words) {
        closeTranslator();
        // Старото четене се спира, за да не бави новото.
        if (background != null) background.interrupt();
        background = null;
        results.removeAllViews();
        ProgressBar progress = new ProgressBar(this);
        progress.setIndeterminateTintList(ColorStateList.valueOf(GREEN));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(56));
        params.topMargin = dp(40);
        results.addView(progress, params);
        if (!words.isEmpty()) {
            TextView line = text(words, 18, TEXT, false);
            line.setGravity(Gravity.CENTER);
            line.setPadding(0, dp(14), 0, 0);
            results.addView(line);
        }
        return ++requestId;
    }

    // ---------- Съставки от опаковката ----------

    /** Добавя запазеното от предишна снимка. */
    private void addSaved(String code, JSONObject product) throws JSONException {
        JSONObject saved = saved(code);
        if (saved == null) return;
        boolean known = !ingredients(product).isEmpty();
        merge(product, saved);
        product.put("also_in_database", known);
    }

    /** Ако в базите няма съставки, чете снимката на етикета в самата база; null, ако не помага. */
    private JSONObject fromDatabasePhoto(JSONObject product) {
        String photo = string(product, "image_ingredients_url");
        if (!ingredients(product).isEmpty() || !photo.startsWith("https://")) return null;
        try {
            byte[] jpeg = download(photo.replaceFirst("\\.\\d+\\.jpg$", ".full.jpg"));
            Label label = jpeg == null ? null : LabelReader.read(this, jpeg);
            if (label == null || !label.titled || !label.clear()) return null;
            JSONObject read = fromLabel(label);
            if (!estimate(read).reliable()) return null;
            JSONObject result = new JSONObject(product.toString());
            merge(result, read);
            return result;
        } catch (Exception | OutOfMemoryError e) {
            // Снимката в базата не върши работа: остава потребителят да снима опаковката.
            return null;
        }
    }

    /** Съставките от етикета заменят тези в базата; измерените стойности в базата остават. */
    private static void merge(JSONObject product, JSONObject label) throws JSONException {
        if (label.has("ingredients_text")) {
            for (String key : new String[]{"ingredients_text_bg", "ingredients_text_en", "ingredients", "additives_tags", "ingredients_analysis_tags"}) {
                product.remove(key);
            }
            for (String code : Lang.CODES) product.remove("ingredients_text_" + code);
        }
        JSONObject values = label.getJSONObject("nutriments");
        JSONObject known = product.optJSONObject("nutriments");
        // Цяла таблица от новата снимка е по-вярна от частичните прочити преди нея: тогава новите числа остават.
        boolean whole = label.optBoolean("from_photo") && values.has("sugars_100g") && values.has("saturated-fat_100g")
                && values.has("salt_100g") && values.has("energy-kj_100g") && values.has("proteins_100g");
        if (known != null) {
            for (Iterator<String> keys = known.keys(); keys.hasNext(); ) {
                String key = keys.next();
                // Невъзможна сол в базата не измества прочетената от опаковката.
                if (key.equals("salt_100g") && values.has(key) && Nutrition.wrongSalt(known.optDouble(key), list(product, "categories_tags"),
                        string(product, "product_name") + " " + string(product, "product_name_bg"))) continue;
                if (whole && values.has(key)) continue;
                values.put(key, known.get(key));
            }
        }
        for (Iterator<String> keys = label.keys(); keys.hasNext(); ) {
            String key = keys.next();
            if (!key.equals("categories_tags") || !product.has(key)) product.put(key, label.get(key));
        }
    }

    /** Прочетеното от етикета във вида, в който са и данните от Open Food Facts. */
    private static JSONObject fromLabel(Label label) throws JSONException {
        JSONObject product = new JSONObject();
        putValues(product, label);
        product.put("ingredients_text", label.ingredients);
        product.put("lang", label.language);
        product.put("from_photo", true);
        product.put("unclear", label.unclear);
        if (label.drink) product.put("categories_tags", new JSONArray().put("en:beverages"));
        else if (label.cheese) product.put("categories_tags", new JSONArray().put("en:cheeses"));
        String source = TranslateLanguage.fromLanguageTag(label.language);
        if (label.language.equals("bg") || label.language.equals("en") || source == null) return product;
        // Пресмятането познава български и английски, затова другите езици първо се превеждат.
        Translator english;
        try {
            english = Translation.getClient(new TranslatorOptions.Builder()
                    .setSourceLanguage(source).setTargetLanguage(TranslateLanguage.ENGLISH).build());
        } catch (RuntimeException e) {
            return product;
        }
        try {
            Tasks.await(english.downloadModelIfNeeded(), 90, TimeUnit.SECONDS);
            product.put("ingredients_text_en",
                    Tasks.await(english.translate(label.ingredients.toLowerCase(Locale.ROOT)), 30, TimeUnit.SECONDS));
        } catch (ExecutionException | TimeoutException | InterruptedException e) {
            // Без превод остават Е-номерата и думите, които се разпознават на всички езици.
        } finally {
            english.close();
        }
        return product;
    }

    private static void putValues(JSONObject product, Label label) throws JSONException {
        JSONObject values = new JSONObject();
        String[] keys = {"sugars_100g", "saturated-fat_100g", "salt_100g", "energy-kj_100g", "proteins_100g", "fiber_100g"};
        double[] amounts = {label.sugars, label.saturated, label.salt, label.energy, label.proteins, label.fibre};
        for (int i = 0; i < keys.length; i++) if (!Double.isNaN(amounts[i])) values.put(keys[i], amounts[i]);
        product.put("nutriments", values);
        if (label.organic) product.put("labels_tags", new JSONArray().put("en:organic"));
    }

    private JSONObject saved(String code) {
        String text = getSharedPreferences("labels", Context.MODE_PRIVATE).getString(code, null);
        try {
            return text == null ? null : new JSONObject(text);
        } catch (JSONException e) {
            return null;
        }
    }

    private File photo() {
        return new File(new File(getCacheDir(), "photos"), "label.jpg");
    }

    private void takePhoto() {
        table = false;
        openCamera();
    }

    private void takeTable() {
        table = true;
        openCamera();
    }

    private void openCamera() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_REQUEST);
            return;
        }
        LabelReader.prepare(this);
        File file = photo();
        file.getParentFile().mkdirs();
        file.delete();
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".photos", file);
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, uri);
        intent.setClipData(ClipData.newRawUri("", uri));
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(intent, PHOTO_REQUEST);
        } catch (ActivityNotFoundException e) {
            message(Lang.t("На телефона няма приложение за камера."));
        }
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] granted) {
        super.onRequestPermissionsResult(request, permissions, granted);
        if (request == CAMERA_REQUEST && granted.length > 0 && granted[0] == PackageManager.PERMISSION_GRANTED) {
            openCamera();
        } else if (request == CAMERA_REQUEST) {
            requestId++;
            results.removeAllViews();
            LinearLayout card = card(Color.WHITE);
            card.addView(text(Lang.t("Камерата не е разрешена"), 19, TEXT, true));
            card.addView(text(Lang.t("За да снимаш опаковката, отвори настройките → Разрешения → Камера и я разреши."), 16, TEXT, false));
            secondary(card, "Отвори настройките", () -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null))));
            secondary(results, "Назад към продукта", this::loadProduct);
        }
    }

    private void readPhoto() {
        final int id = begin(Lang.t(table ? "Чета таблицата…" : "Чета съставките…"));
        final boolean wantsTable = table;
        final String code = barcode;
        JSONObject before = saved(code);
        // При втора снимка се допълва вече запазеното, напр. таблицата след съставките.
        final boolean again = before != null && before.optBoolean("complete");
        final JSONObject known = again ? before : code.equals(currentCode) ? current : null;
        new Thread(() -> {
            String title = "Снимката не се чете добре";
            String seen = "";
            try (InputStream in = new FileInputStream(photo())) {
                Label label = LabelReader.read(this, LabelReader.bytes(in));
                seen = wantsTable ? label.all : label.ingredients;
                if (!wantsTable && label.clear()) {
                    title = "Не разпознах достатъчно съставки";
                    JSONObject read = fromLabel(label);
                    // Ясно прочетен списък не се отхвърля заради непозната храна: рисковите съставки в него се виждат и така.
                    if (accepted(label, read)) {
                        title = "";
                        if (known != null) {
                            JSONObject product = new JSONObject(known.toString());
                            merge(product, read);
                            product.put("also_in_database", again ? known.optBoolean("also_in_database") || !known.optBoolean("from_photo") && !ingredients(known).isEmpty()
                                    : !ingredients(known).isEmpty());
                            product.put("complete", true);
                            read = product;
                        }
                        getSharedPreferences("labels", Context.MODE_PRIVATE).edit().putString(code, read.toString()).apply();
                    }
                }
                if (wantsTable) title = "Таблицата не се чете добре";
                if (!title.isEmpty() && label.values() >= 3) {
                    // Снимана е таблицата с хранителните стойности, а не съставките.
                    JSONObject table = new JSONObject();
                    putValues(table, label);
                    if (known != null) {
                        JSONObject product = new JSONObject(known.toString());
                        JSONObject fresh = new JSONObject(table.getJSONObject("nutriments").toString());
                        merge(product, table);
                        // Таблицата е снимана нарочно: цялата нова таблица заменя старите числа. Частичната само допълва
                        // липсващите, за да се сглоби таблицата от две снимки на извита опаковка.
                        JSONObject values = product.getJSONObject("nutriments");
                        boolean whole = label.values() >= 5;
                        for (Iterator<String> keys = fresh.keys(); wantsTable && whole && keys.hasNext(); ) {
                            String key = keys.next();
                            values.put(key, fresh.get(key));
                        }
                        product.put("complete", true);
                        table = product;
                    }
                    title = "";
                    getSharedPreferences("labels", Context.MODE_PRIVATE).edit().putString(code, table.toString()).apply();
                }
            } catch (Throwable e) {
                // Техническата грешка се показва отделно, за да не изглежда като лоша снимка.
                title = "Грешка при четенето";
                seen = e.toString();
            }
            final String problem = title;
            final String text = seen.length() > 300 ? seen.substring(0, 300) + "…" : seen;
            onScreen(id, () -> {
                if (problem.isEmpty()) {
                    loadProduct();
                    return;
                }
                if (wantsTable) {
                    LinearLayout card = card(Color.WHITE);
                    card.addView(text(Lang.t(problem), 19, TEXT, true));
                    card.addView(text(Lang.t("Снимай само хранителната информация на 100 г: отблизо, на светло и без отблясъци. Трябва да се виждат и думите, и числата."), 16, TEXT, false));
                    secondary(card, "Снимай таблицата", this::takeTable);
                } else {
                    askPhoto(Lang.t(problem), Lang.t("Снимай само съставките: отблизо, на светло, без отблясъци и изчакай камерата да фокусира."));
                }
                secondary(results, "Назад към продукта", this::loadProduct);
                if (!text.isEmpty()) card(Color.WHITE).addView(text(Lang.t("Прочетох:") + " " + text, 14, MUTED, false));
            });
        }).start();
    }

    private void secondary(LinearLayout parent, String label, Runnable action) {
        Button button = button(Lang.t(label), Color.rgb(226, 240, 231), GREEN, 16);
        button.setOnClickListener(v -> action.run());
        // На някои езици надписът е по-дълъг и заема два реда.
        button.setMinHeight(dp(50));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(10);
        parent.addView(button, params);
    }

    private void askPhoto(String title, String words) {
        LinearLayout card = card(Color.WHITE);
        card.addView(text(title, 19, TEXT, true));
        TextView line = text(words, 16, TEXT, false);
        line.setPadding(0, dp(6), 0, dp(14));
        card.addView(line);
        Button take = button(Lang.t("Снимай съставките"), GREEN, Color.WHITE, 18);
        take.setOnClickListener(v -> takePhoto());
        card.addView(take, new LinearLayout.LayoutParams(-1, dp(56)));
    }

    private static String ingredients(JSONObject p) {
        return (string(p, "ingredients_text_bg") + " " + string(p, "ingredients_text_en") + " " + string(p, "ingredients_text")).trim();
    }

    private static boolean accepted(Label label, JSONObject read) {
        Estimate estimate = estimate(read);
        boolean measured = !Double.isNaN(label.sugars) && !Double.isNaN(label.saturated) && !Double.isNaN(label.salt);
        return estimate.usable() || label.titled && (measured || label.unclear == 0 && estimate.share() >= 0.2);
    }

    /** Приблизителни захар, мазнини и сол от съставките. */
    private static Estimate estimate(JSONObject p) {
        Estimate estimate = Estimate.fromDatabase(p.optJSONArray("ingredients"));
        for (String key : new String[]{"ingredients_text_en", "ingredients_text_bg", "ingredients_text"}) {
            if (!estimate.reliable() && !string(p, key).isEmpty()) estimate = Estimate.fromText(string(p, key));
        }
        return estimate;
    }

    /** Връща съдържанието или null, ако сървърът отговори, че няма такъв запис. */
    static byte[] download(String address) throws IOException {
        return download(12000, address);
    }

    static byte[] download(int timeout, String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setConnectTimeout(timeout);
            connection.setReadTimeout(timeout);
            connection.setRequestProperty("User-Agent", "PureFood/6.11 (Android)");
            int code = connection.getResponseCode();
            if (code == 404) return null;
            if (code != 200) throw new IOException("HTTP " + code);
            try (InputStream in = connection.getInputStream()) {
                return LabelReader.bytes(in);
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
        String ingredients = ingredients(p);
        JSONObject values = p.optJSONObject("nutriments");
        JSONObject levels = p.optJSONObject("nutrient_levels");
        if (values == null) values = new JSONObject();
        if (levels == null) levels = new JSONObject();
        String names = string(p, "product_name") + " " + string(p, "product_name_bg");
        String grade = string(p, "nutriscore_grade");
        if (Nutrition.wrongSalt(values.optDouble("salt_100g"), list(p, "categories_tags"), names)) {
            // Готовата буква и нивото в базата са сметнати със същата грешна сол.
            values.remove("salt_100g");
            levels.remove("salt");
            grade = "";
        }
        double sugars = values.optDouble("sugars_100g");
        double saturated = values.optDouble("saturated-fat_100g");
        double salt = values.optDouble("salt_100g");
        boolean measured = !Double.isNaN(sugars) && !Double.isNaN(saturated) && !Double.isNaN(salt);
        showTitle(id, p);
        if (ingredients.isEmpty() && !measured) {
            askPhoto(Lang.t("Този продукт го няма в базите"), Lang.t("Снимай съставките на опаковката и ще го оценя веднага. Следващия път е нужен само баркодът."));
            return;
        }
        boolean understood = measured;
        boolean rough = false;
        boolean guessed = false;
        if (!measured) {
            // Липсващите захар, мазнини и сол се пресмятат от съставките.
            Estimate estimate = estimate(p);
            understood = estimate.reliable() || p.optBoolean("from_photo") && (estimate.usable() || p.optInt("unclear") == 0 && estimate.share() >= 0.2);
            rough = understood && !estimate.reliable();
            guessed = !estimate.usable();
            if (understood) {
                if (Double.isNaN(sugars)) sugars = estimate.sugars;
                if (Double.isNaN(saturated)) saturated = estimate.saturated;
                // Предположена сол в напитка не се обявява за висока: количеството не е измерено.
                if (Double.isNaN(salt)) salt = Nutrition.saltyDrink(list(p, "categories_tags"), names) ? Math.min(0.75, estimate.salt) : estimate.salt;
            }
        }
        boolean drink = list(p, "categories_tags").contains("en:beverages");
        Score score = new Score(list(p, "additives_tags"), list(p, "ingredients_analysis_tags"), ingredients, p.optInt("nova_group", 0),
                sugars, level(levels, "sugars", sugars, drink), saturated, level(levels, "saturated-fat", saturated, drink),
                salt, level(levels, "salt", salt, drink), string(p, "product_name") + " " + string(p, "product_name_bg") + " " + list(p, "categories_tags"));
        if (understood || !score.harmful.isEmpty()) {
            // При много непознати съставки не се пише „Добър избор“.
            showScore(score, guessed);
            showHarmful(score, ingredients.isEmpty());
        } else {
            // Неразпознати съставки не бива да изглеждат като добра оценка.
            askPhoto(Lang.t("Съставките в базата не са ясни"), Lang.t("Снимай съставките на опаковката и ще го оценя веднага. Следващия път е нужен само баркодът."));
        }
        showAdditives(Additives.find(list(p, "additives_tags"), ingredients));
        showNutrition(Nutrition.of(values, list(p, "categories_tags"), names, ingredients,
                grade, list(p, "labels_tags").contains("en:organic") || list(p, "labels_tags").contains("en:eu-organic")), values);
        showIngredients(id, p);
        if (!p.optBoolean("from_photo") && (understood || !score.harmful.isEmpty())) {
            LinearLayout card = card(Color.WHITE);
            card.addView(text(Lang.t(ingredients.isEmpty() ? "Снимай съставките, за да проверя и за рискови добавки."
                    : "Съставките са от база данни. Ако на опаковката пише друго, снимай ги и ще преизчисля оценката."), 14, MUTED, false));
            secondary(card, "Снимай съставките", this::takePhoto);
        }
        if (p.optBoolean("from_photo")) {
            LinearLayout card = card(Color.WHITE);
            card.addView(text(Lang.t(rough ? "Прочетено от снимка, но някои съставки не са разпознати. Оценката е само приблизителна, сравни с опаковката."
                    : p.optInt("unclear") > 0 ? "Прочетено от снимка, но част от текста не е ясна. Може да има пропуснати рискови съставки, сравни с опаковката."
                    : "Прочетено от снимка. Ако нещо не съвпада с опаковката, снимай пак."), 14, MUTED, false));
            secondary(card, "Снимай пак", this::takePhoto);
            if (p.optBoolean("also_in_database")) {
                secondary(card, "Върни съставките от базата", () -> {
                    getSharedPreferences("labels", Context.MODE_PRIVATE).edit().remove(barcode).apply();
                    loadProduct();
                });
            }
        }
        TextView note = text(Lang.t("Данни: Open Food Facts и USDA, може да са непълни. При алергия гледай етикета. Оценката е ориентировъчна, не е медицински съвет.") + " " + Lang.t("Оценката е мнение по наш метод, а не твърдение, че продуктът е опасен."),
                12, MUTED, false);
        note.setPadding(dp(4), dp(14), dp(4), 0);
        results.addView(note);
        // Лицензът на Open Food Facts иска посочване с връзка на всеки екран с техни данни.
        TextView source = link(p.optBoolean("from_photo") && !p.optBoolean("also_in_database") ? "Open Food Facts" : "© Open Food Facts contributors (ODbL)",
                barcode.isEmpty() ? "https://world.openfoodfacts.org" : "https://world.openfoodfacts.org/product/" + barcode);
        results.addView(source);
        results.addView(reportLink());
        showAboutLink();
    }

    // ---------- За приложението ----------

    private void showAboutLink() {
        TextView about = text(Lang.t("Поверителност и източници"), 14, GREEN, true);
        about.setGravity(Gravity.CENTER);
        about.setPadding(0, dp(18), 0, dp(12));
        about.setOnClickListener(v -> showAbout());
        results.addView(about);
    }

    private void showAbout() {
        requestId++;
        results.removeAllViews();
        LinearLayout privacy = card(Color.WHITE);
        privacy.addView(text(Lang.t("Поверителност"), 19, TEXT, true));
        paragraph(privacy, "Снимките се четат само на телефона и не се изпращат никъде. Снимани продукти се пазят на телефона, докато не изтриеш приложението.");
        paragraph(privacy, "При сканиране баркодът се изпраща до Open Food Facts, а при американски и канадски продукти и до USDA, за да се намерят данните. Няма регистрация, реклами и проследяване от нас.");
        paragraph(privacy, "За превод на съставките се ползва Google ML Kit. Преводът става на телефона, но езикът се тегли от Google, който може да събира технически данни за работата на услугата.");
        privacy.addView(link(Lang.t("Цялата политика за поверителност"), "https://petaril81-cell.github.io/ChistaHranaBG/privacy.html"));
        LinearLayout sources = card(Color.WHITE);
        sources.addView(text(Lang.t("Източници"), 19, TEXT, true));
        paragraph(sources, "Данните за продуктите са от Open Food Facts, по лиценза Open Database License, а снимките им по CC BY-SA. Допълват се от USDA FoodData Central.");
        sources.addView(link("Open Food Facts", "https://world.openfoodfacts.org/terms-of-use"));
        sources.addView(link("USDA FoodData Central", "https://fdc.nal.usda.gov"));
        paragraph(sources, "Полезността се смята по собствена формула, която стъпва на публичен европейски алгоритъм от 2023 г. с наши промени. Приложението не е свързано с авторите му и не е одобрено от тях. Точките за рисковите съставки са избор на приложението според становища на EFSA, IARC и СЗО.");
        paragraph(sources, "Текстът се чете с PP-OCRv5 и ONNX Runtime, баркодът със ZXing.");
        LinearLayout opinion = card(Color.WHITE);
        opinion.addView(text(Lang.t("Оценките са мнение"), 19, TEXT, true));
        paragraph(opinion, "Оценките изразяват мнението на Pure Food, изчислено по един и същ метод за всички продукти. Те не са твърдение, че продуктът е опасен, некачествен или незаконен. Съставките в него може да са разрешени в твоята държава.");
        paragraph(opinion, "Имената и марките принадлежат на собствениците си и се показват само за да се разпознае продуктът. Приложението не е свързано с производителите, не е одобрено от тях и не получава пари за оценките.");
        paragraph(opinion, "Данните може да са грешни или остарели, а производителят може да е сменил състава. Винаги важи етикетът на опаковката.");
        opinion.addView(reportLink());
        opinion.addView(link(Lang.t("Условия за ползване"), "https://petaril81-cell.github.io/ChistaHranaBG/terms.html"));
        LinearLayout health = card(Color.WHITE);
        health.addView(text(Lang.t("Не е медицински съвет"), 19, TEXT, true));
        paragraph(health, "Оценките са ориентировъчни и може да съдържат грешки. Приложението не поставя диагнози и не замества лекар или диетолог. При алергия, заболяване или бременност винаги чети етикета и питай лекар.");
        secondary(results, barcode.isEmpty() ? "Затвори" : "Назад към продукта", () -> {
            results.removeAllViews();
            if (barcode.isEmpty()) showAboutLink(); else loadProduct();
        });
    }

    /** Всеки, и производителите, може да поиска поправка. */
    private TextView reportLink() {
        return link(Lang.t("Съобщи за грешка"), "mailto:petaril81@gmail.com?subject=" + Uri.encode(("Pure Food " + barcode).trim()));
    }

    private void paragraph(LinearLayout card, String words) {
        TextView line = text(Lang.t(words), 15, TEXT, false);
        line.setPadding(0, dp(8), 0, 0);
        card.addView(line);
    }

    private TextView link(String label, String address) {
        TextView link = text(label, 14, GREEN, true);
        link.setPadding(dp(4), dp(10), dp(4), dp(6));
        link.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(address)));
            } catch (ActivityNotFoundException e) {
                // Без браузър връзката просто не се отваря.
            }
        });
        return link;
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
            params.setMarginEnd(dp(14));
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
        String name = string(p, "product_name_" + Lang.code);
        if (name.isEmpty()) name = string(p, "product_name");
        String brand = string(p, "brands");
        LinearLayout names = column();
        names.addView(text(name.isEmpty() ? barcode : name, 19, TEXT, true));
        if (!brand.isEmpty()) names.addView(text(brand, 14, MUTED, false));
        card.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void showScore(Score score, boolean guessed) {
        LinearLayout card = card(Color.WHITE);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView heading = text(Lang.t("Оценка за рискови съставки"), 16, MUTED, true);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(0, 0, 0, dp(10));
        card.addView(heading);
        // По-високата оценка за риск е по-тъмно червена, по-ниската – по-светло червена.
        int risk = shade(Color.rgb(250, 185, 175), Color.rgb(222, 52, 40), Color.rgb(110, 6, 6), score.value / 100.0);
        TextView number = text(String.valueOf(score.value), 60, onColor(risk), true);
        number.setGravity(Gravity.CENTER);
        number.setBackground(round(risk, 70));
        card.addView(number, new LinearLayout.LayoutParams(dp(140), dp(140)));
        // Казва се само доброто: за останалите говорят числото и списъкът.
        if (score.good() && !guessed) {
            TextView words = text(Lang.t("Добър избор"), 22, GREEN, true);
            words.setGravity(Gravity.CENTER);
            words.setPadding(0, dp(10), 0, 0);
            card.addView(words);
        }
        TextView scale = text(Lang.t(score.capped ? "Най-малко 51 от 100, защото има съставка с висок риск" : "от 0 до 100"), 14, MUTED, false);
        scale.setGravity(Gravity.CENTER);
        scale.setPadding(0, score.good() && !guessed ? 0 : dp(10), 0, 0);
        card.addView(scale);
        TextView better = text(Lang.t("По-ниското число е по-добре"), 15, TEXT, true);
        better.setGravity(Gravity.CENTER);
        card.addView(better);
        LinearLayout details = details(card);
        detail(details, Lang.t("Всеки продукт започва от"), "0", TEXT);
        for (Score.Item item : score.harmful) detail(details, item.name, "+" + item.points, RED);
        for (Score.Item item : score.other) detail(details, item.name + (item.reason.isEmpty() ? "" : ": " + item.reason), "+" + item.points, RED);
        if (score.capped) detail(details, Lang.t("Съставка с висок риск: най-малко"), "51", RED);
        detail(details, Lang.t("Крайна оценка"), String.valueOf(score.value), RED);
        for (String line : new String[]{"0 е най-добре, 100 е най-зле.",
                "Колко се добавя: трансмазнини 40, титанов диоксид 30, нитрити 25, преработено месо 25, много сол 15, нитрати 15, много наситени мазнини 15, "
                + "много захар 10, палмово масло 10, синтетични оцветители 10, сулфити 10, ултрапреработена храна 10, фосфати 7, сорбати 5, аспартам 5. "
                + "При средно количество сол, мазнини или захар се добавя половината. Сборът не минава 100.",
                "Точките са избор на приложението според известния риск, не са официален стандарт."}) {
            TextView words2 = text(Lang.t(line), 14, TEXT, false);
            words2.setPadding(0, dp(12), 0, 0);
            details.addView(words2);
        }
    }

    /** Всичко, което вдига вредността, в червено с добавените точки. */
    private void showHarmful(Score score, boolean unknown) {
        List<Score.Item> items = new ArrayList<>(score.harmful);
        items.addAll(score.other);
        if (items.isEmpty()) {
            LinearLayout card = card(Color.WHITE);
            card.addView(unknown ? text(Lang.t("Съставките не са въведени в базата."), 16, TEXT, false)
                    : text(Lang.t("✓ Няма открити рискови съставки"), 18, GREEN, true));
            return;
        }
        LinearLayout card = card(RED);
        card.addView(text(Lang.t("⚠ Рискови съставки"), 19, Color.WHITE, true));
        for (Score.Item item : items) {
            LinearLayout row = new LinearLayout(this);
            row.setPadding(0, dp(12), 0, 0);
            row.addView(text(item.name, 17, Color.WHITE, true), new LinearLayout.LayoutParams(0, -2, 1));
            TextView points = text("+" + item.points, 17, Color.WHITE, true);
            points.setTextDirection(View.TEXT_DIRECTION_LTR);
            row.addView(points);
            card.addView(row);
            if (!item.reason.isEmpty()) card.addView(text(item.reason, 14, Color.WHITE, false));
        }
        if (unknown) {
            TextView line = text(Lang.t("Съставките не са въведени в базата."), 14, Color.WHITE, false);
            line.setPadding(0, dp(12), 0, 0);
            card.addView(line);
        }
    }

    private void showAdditives(List<Additives.Entry> additives) {
        if (additives.isEmpty()) return;
        LinearLayout card = card(Color.WHITE);
        card.addView(text(Lang.t("Добавки (Е-номера)"), 18, TEXT, true));
        for (Additives.Entry entry : additives) {
            int color = entry.level == 'r' ? RED : entry.level == 'y' ? YELLOW : entry.level == 'g' ? BLUE : MUTED;
            LinearLayout row = new LinearLayout(this);
            row.setPadding(0, dp(8), 0, 0);
            TextView dot = text("●", 18, color, true);
            dot.setPaddingRelative(0, 0, dp(10), 0);
            row.addView(dot);
            String name = entry.level == '?' ? Lang.t("няма я в нашия списък") : entry.name;
            row.addView(text(entry.code + " " + name, 16, entry.level == 'r' ? RED : TEXT, entry.level == 'r'), new LinearLayout.LayoutParams(0, -2, 1));
            card.addView(row);
        }
        TextView legend = text(Lang.t("Червено: рискова. Жълто: съмнителна или в големи количества. Синьо: без известен проблем при обичайна употреба."), 13, MUTED, false);
        legend.setPadding(0, dp(12), 0, 0);
        card.addView(legend);
    }

    /** Втора, отделна оценка: колко полезна е храната според хранителните ѝ стойности. */
    private void showNutrition(Nutrition nutrition, JSONObject values) {
        LinearLayout card = card(Color.WHITE);
        if (nutrition == null) {
            card.addView(text(Lang.t("Полезност"), 18, TEXT, true));
            List<String> missing = new ArrayList<>();
            String[][] needed = {{"energy-kj_100g", "калории"}, {"sugars_100g", "захар"}, {"saturated-fat_100g", "наситени мазнини"},
                    {"salt_100g", "сол"}, {"proteins_100g", "белтъчини"}};
            for (String[] one : needed) {
                if (Double.isNaN(values.optDouble(one[0])) && (!one[1].equals("калории") || Double.isNaN(values.optDouble("energy-kcal_100g")))) missing.add(Lang.t(one[1]));
            }
            TextView line = text(!missing.isEmpty() && missing.size() < 4
                    ? Lang.t("За оценката липсва само:") + " " + TextUtils.join(", ", missing) + ". " + Lang.t("Снимай таблицата пак, останалото вече е запазено.")
                    : Lang.t("Няма данни за калории, белтъчини и другите стойности. Снимай таблицата „Хранителна информация“ и ще я сметна."), 15, TEXT, false);
            line.setPadding(0, dp(6), 0, 0);
            card.addView(line);
            secondary(card, "Снимай таблицата", this::takeTable);
            return;
        }
        // Същият вид и размер като оценката за вредни съставки.
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView heading = text(Lang.t("Полезност"), 16, MUTED, true);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(0, 0, 0, dp(10));
        card.addView(heading);
        // По-високата полезност е по-тъмно зелена, по-ниската – по-светло зелена.
        int useful = shade(Color.rgb(216, 242, 224), Color.rgb(72, 170, 110), Color.rgb(14, 88, 48), nutrition.value / 100.0);
        TextView number = text(String.valueOf(nutrition.value), 60, onColor(useful), true);
        number.setGravity(Gravity.CENTER);
        number.setBackground(round(useful, 70));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(140), dp(140));
        size.bottomMargin = dp(10);
        card.addView(number, size);
        if (!nutrition.good.isEmpty()) card.addView(centered(Lang.t("Плюс:") + " " + TextUtils.join(", ", nutrition.good), 15, GREEN, true));
        if (!nutrition.bad.isEmpty()) card.addView(centered(Lang.t("Минус:") + " " + TextUtils.join(", ", nutrition.bad), 15, RED, true));
        card.addView(centered(Lang.t("от 0 до 100"), 14, MUTED, false));
        card.addView(centered(Lang.t("По-високото число е по-добре"), 15, TEXT, true));
        TextView note = centered(Lang.t("По хранителните стойности за 100 г.") + (nutrition.noFibre ? " " + Lang.t("Фибрите не са посочени.") : ""), 13, MUTED, false);
        note.setPadding(0, dp(8), 0, 0);
        card.addView(note);
        LinearLayout details = details(card);
        if (!nutrition.parts.isEmpty()) detail(details, Lang.t("Начало, преди минусите и плюсовете"), String.valueOf(nutrition.start), TEXT);
        for (Nutrition.Part part : nutrition.parts) {
            int shade = part.change == 0 ? MUTED : part.change > 0 ? GREEN : RED;
            String change = part.change == 0 ? "0" : (part.change > 0 ? "+" : "−") + Math.abs(part.change);
            detail(details, part.name + (part.amount.isEmpty() ? "" : ": " + part.amount), change, shade);
        }
        if (!nutrition.parts.isEmpty()) detail(details, Lang.t("Крайна оценка"), String.valueOf(nutrition.value), GREEN);
        TextView summary = text(nutrition.summary(), 14, TEXT, false);
        summary.setPadding(0, dp(12), 0, 0);
        details.addView(summary);
    }

    /** Бутон „Как е оценено?“ и разяснение под него; стои скрито, за да остане екранът кратък. */
    private LinearLayout details(LinearLayout card) {
        LinearLayout details = column();
        details.setVisibility(View.GONE);
        secondary(card, "Как е оценено?", () -> details.setVisibility(details.getVisibility() == View.GONE ? View.VISIBLE : View.GONE));
        card.addView(details, new LinearLayout.LayoutParams(-1, -2));
        return details;
    }

    private void detail(LinearLayout details, String name, String points, int color) {
        LinearLayout line = new LinearLayout(this);
        line.setPadding(0, dp(10), 0, 0);
        line.addView(text(name, 15, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1));
        TextView number = text(points, 15, color, true);
        number.setPaddingRelative(dp(10), 0, 0, 0);
        // Знакът „+“ или „−“ остава пред числото и на арабски.
        number.setTextDirection(View.TEXT_DIRECTION_LTR);
        line.addView(number);
        details.addView(line);
    }

    /** Показва съставките веднага; ако са на друг език, ги превежда сам и ги подменя. */
    private void showIngredients(int id, JSONObject p) {
        String wanted = Lang.code;
        String language = string(p, "lang");
        String original = string(p, "ingredients_text_" + wanted);
        if (!original.isEmpty()) {
            language = wanted;
        } else if (language.equals(wanted) && !string(p, "ingredients_text").isEmpty()) {
            original = string(p, "ingredients_text");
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
        Translator current;
        try {
            current = Translation.getClient(new TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(wanted)
                .build());
        } catch (RuntimeException e) {
            // На телефони без услугите на Google преводът може да липсва: остава оригиналът.
            return;
        }
        translator = current;
        final Translator ready = current;
        ready.downloadModelIfNeeded()
                .onSuccessTask(done -> ready.translate(shown.toLowerCase(Locale.ROOT)))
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

    private TextView centered(String value, int size, int color, boolean bold) {
        TextView view = text(value, size, color, bold);
        view.setGravity(Gravity.CENTER);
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
