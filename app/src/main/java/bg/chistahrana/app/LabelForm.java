package bg.chistahrana.app;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;

/** Данни от опаковката: снимане, поправяне, запазване на телефона и добавяне към резултата. */
final class LabelForm {
    static final int PHOTO_REQUEST = 7101;
    static final int CAMERA_PERMISSION = 7102;

    private final MainActivity screen;
    private String barcode = "";
    private EditText ingredients;
    private TextView status;
    private Button camera;
    private LinearLayout lens;
    private boolean readWhenOpened;

    LabelForm(MainActivity screen, Bundle state) {
        this.screen = screen;
        if (state != null) barcode = state.getString("labelBarcode", "");
    }

    void save(Bundle state) {
        state.putString("labelBarcode", barcode);
    }

    // ---------- Запазени данни ----------

    static JSONObject saved(Context context, String barcode) {
        String value = context.getSharedPreferences("labels", Context.MODE_PRIVATE).getString(barcode, null);
        try {
            return value == null ? null : new JSONObject(value);
        } catch (JSONException e) {
            return null;
        }
    }

    /** Добавя данните от етикета към продукта. Въведеното от потребителя е с предимство. */
    static void apply(JSONObject product, JSONObject label) throws JSONException {
        String text = label.optString("ingredients", "");
        if (!text.isEmpty()) {
            product.put("ingredients_text", text);
            boolean cyrillic = LabelText.cyrillic(text);
            product.remove(cyrillic ? "ingredients_text_en" : "ingredients_text_bg");
            product.put(cyrillic ? "ingredients_text_bg" : "ingredients_text_en", text);
            product.put("lang", cyrillic ? "bg" : "en");
            product.remove("ingredients_analysis_tags");
            product.remove("additives_tags_bg");
            product.remove("additives_tags_en");
            JSONArray additives = new JSONArray();
            for (int code : LabelText.codes(text)) additives.put("en:e" + code);
            product.put("additives_tags", additives);
        }
        JSONObject values = product.optJSONObject("nutriments");
        JSONObject levels = product.optJSONObject("nutrient_levels");
        if (values == null) values = new JSONObject();
        if (levels == null) levels = new JSONObject();
        for (String key : new String[]{"sugars", "saturated-fat", "salt"}) {
            double amount = label.optDouble(key);
            if (Double.isNaN(amount)) continue;
            values.put(key + "_100g", amount);
            levels.put(key, LabelText.level(key, amount, label.optBoolean("drink")));
        }
        product.put("nutriments", values);
        product.put("nutrient_levels", levels);
        product.put("from_label", true);
    }

    // ---------- Форма ----------

    void open(LinearLayout results, String code, JSONObject product) {
        barcode = code;
        results.removeAllViews();
        LinearLayout card = screen.card(results);
        card.addView(screen.heading(Lang.t("1. Съставки")));
        card.addView(screen.text(Lang.t("Снимай само частта със съставките, отблизо и на светло. После провери текста и го поправи, ако има грешки."),
                14, MainActivity.MUTED, false));
        camera = screen.button(Lang.t("Снимай съставките"), MainActivity.GREEN, Color.WHITE);
        camera.setOnClickListener(v -> takePhoto());
        addButton(card, camera);
        String stored = product == null ? "" : MainActivity.string(product, "image_ingredients_url");
        if (stored.startsWith("https://")) {
            Button database = screen.button(Lang.t("Прочети снимката от базата"), Color.rgb(226, 240, 232), MainActivity.GREEN);
            database.setOnClickListener(v -> read(stored.replaceFirst("\\.400\\.jpg$", ".full.jpg")));
            addButton(card, database);
        }
        status = screen.text("", 14, MainActivity.MUTED, false);
        status.setPadding(0, screen.dp(8), 0, 0);
        card.addView(status);
        lens = screen.column();
        card.addView(lens);
        ingredients = new EditText(screen);
        ingredients.setHint(Lang.t("Или напиши съставките тук"));
        ingredients.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        ingredients.setMinLines(4);
        ingredients.setGravity(Gravity.TOP);
        ingredients.setTextSize(15);
        ingredients.setTextColor(MainActivity.TEXT);
        ingredients.setHintTextColor(MainActivity.MUTED);
        card.addView(ingredients);

        LinearLayout table = screen.card(results);
        table.addView(screen.heading(Lang.t("2. На 100 г или 100 мл")));
        table.addView(screen.text(Lang.t("Препиши числата от таблицата на опаковката. Без тях ще видиш рисковите съставки, но не и оценка."),
                14, MainActivity.MUTED, false));
        EditText saturated = number(table, Lang.t("Наситени мазнини, г"));
        EditText sugars = number(table, Lang.t("Захари, г"));
        EditText salt = number(table, Lang.t("Сол, г"));
        CheckBox drink = new CheckBox(screen);
        drink.setText(Lang.t("Това е напитка"));
        drink.setTextSize(15);
        drink.setTextColor(MainActivity.TEXT);
        table.addView(drink);

        if (product != null) {
            String text = MainActivity.string(product, "ingredients_text_bg");
            ingredients.setText(text.isEmpty() ? MainActivity.string(product, "ingredients_text") : text);
            fill(saturated, product, "saturated-fat_100g");
            fill(sugars, product, "sugars_100g");
            fill(salt, product, "salt_100g");
        }
        JSONObject old = saved(screen, barcode);
        if (old != null) drink.setChecked(old.optBoolean("drink"));

        TextView error = screen.text("", 14, MainActivity.RED, true);
        error.setPadding(screen.dp(4), screen.dp(8), 0, 0);
        results.addView(error);
        Button done = screen.button(Lang.t("Покажи резултата"), MainActivity.GREEN, Color.WHITE);
        done.setOnClickListener(v -> {
            try {
                JSONObject label = new JSONObject();
                String text = ingredients.getText().toString().trim();
                label.put("ingredients", text);
                put(label, "saturated-fat", saturated);
                put(label, "sugars", sugars);
                put(label, "salt", salt);
                label.put("drink", drink.isChecked());
                if (text.isEmpty() && label.length() == 2) {
                    error.setText(Lang.t("Добави съставките или поне едно число от таблицата."));
                    return;
                }
                screen.getSharedPreferences("labels", Context.MODE_PRIVATE).edit().putString(barcode, label.toString()).apply();
                screen.loadProduct(barcode);
            } catch (NumberFormatException e) {
                error.setText(Lang.t("Провери числата: трябва да са между 0 и 100, например 12,5."));
            } catch (JSONException e) {
                error.setText(Lang.t("Данните не можаха да се запазят."));
            }
        });
        addButton(results, done);
        Button cancel = screen.button(Lang.t("Отказ"), Color.rgb(226, 232, 228), MainActivity.TEXT);
        cancel.setOnClickListener(v -> screen.loadProduct(barcode));
        addButton(results, cancel);

        if (readWhenOpened) {
            readWhenOpened = false;
            read(null);
        }
    }

    boolean waitingForPhoto() {
        return readWhenOpened;
    }

    private void addButton(LinearLayout parent, Button button) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, screen.dp(48));
        params.topMargin = screen.dp(10);
        parent.addView(button, params);
    }

    private EditText number(LinearLayout parent, String label) {
        LinearLayout row = new LinearLayout(screen);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(screen.text(label, 15, MainActivity.TEXT, false), new LinearLayout.LayoutParams(0, -2, 1));
        EditText field = new EditText(screen);
        field.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));
        field.setSingleLine(true);
        field.setGravity(Gravity.END);
        field.setTextColor(MainActivity.TEXT);
        field.setContentDescription(label);
        row.addView(field, new LinearLayout.LayoutParams(screen.dp(100), -2));
        parent.addView(row);
        return field;
    }

    private static void fill(EditText field, JSONObject product, String key) {
        JSONObject values = product.optJSONObject("nutriments");
        double value = values == null ? Double.NaN : values.optDouble(key);
        if (!Double.isNaN(value)) field.setText(MainActivity.number(value));
    }

    private static void put(JSONObject label, String key, EditText field) throws JSONException {
        double value = LabelText.amount(field.getText().toString());
        if (!Double.isNaN(value)) label.put(key, value);
    }

    // ---------- Снимка ----------

    private File photo() {
        File folder = new File(screen.getCacheDir(), "photos");
        folder.mkdirs();
        return new File(folder, "label.jpg");
    }

    void takePhoto() {
        if (screen.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            screen.requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION);
            return;
        }
        File file = photo();
        file.delete();
        Uri uri = FileProvider.getUriForFile(screen, screen.getPackageName() + ".photos", file);
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, uri);
        intent.setClipData(ClipData.newRawUri("", uri));
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            screen.startActivityForResult(intent, PHOTO_REQUEST);
        } catch (ActivityNotFoundException e) {
            status.setText(Lang.t("Не е намерено приложение за камера."));
        }
    }

    void permissionResult(boolean granted) {
        if (granted && status != null) takePhoto();
        else if (status != null) status.setText(Lang.t("Без достъп до камерата можеш да напишеш съставките ръчно."));
    }

    void photoTaken() {
        if (photo().length() == 0) return;
        if (status != null) {
            read(null);
        } else if (!barcode.isEmpty()) {
            // Телефонът е затворил приложението, докато камерата е била отворена.
            readWhenOpened = true;
            screen.loadProduct(barcode);
        }
    }

    /** Отваря новата снимка или, ако е даден адрес, снимката от базата, за да се избере частта със съставките. */
    private void read(String address) {
        final TextView message = status;
        final Button button = camera;
        final File file = photo();
        button.setEnabled(false);
        message.setText(Lang.t("Отварям снимката…"));
        new Thread(() -> {
            Bitmap loaded = null;
            try {
                if (address != null) {
                    byte[] data = MainActivity.download(address);
                    if (data == null) throw new java.io.IOException("No photo");
                    try (FileOutputStream out = new FileOutputStream(file)) {
                        out.write(data);
                    }
                }
                loaded = LabelReader.load(file);
            } catch (Exception | OutOfMemoryError e) {
                android.util.Log.w("ChistaHrana", "Photo", e);
            }
            file.delete();
            final Bitmap bitmap = loaded;
            screen.runOnUiThread(() -> {
                if (screen.isFinishing()) return;
                button.setEnabled(true);
                if (bitmap == null) {
                    message.setText(Lang.t("Снимката не можа да се отвори. Опитай отново."));
                    return;
                }
                message.setText("");
                CropDialog.show(screen, bitmap, (photo, area) -> recognize(photo, area), () -> message.setText(Lang.t("Избери бутона, за да снимаш отново.")));
            });
        }).start();
    }

    /** За трудни снимки: праща избраната част в Google Lens само ако потребителят натисне бутона. */
    private void offerLens(Bitmap bitmap, Rect area) {
        lens.removeAllViews();
        Button open = screen.button(Lang.t("Отвори в Google Lens"), MainActivity.GREEN, Color.WHITE);
        open.setOnClickListener(v -> {
            File file = new File(photo().getParentFile(), "lens.jpg");
            try (FileOutputStream out = new FileOutputStream(file)) {
                LabelReader.crop(bitmap, area, 2600).compress(Bitmap.CompressFormat.JPEG, 92, out);
            } catch (java.io.IOException e) {
                status.setText(Lang.t("Снимката не можа да се отвори. Опитай отново."));
                return;
            }
            Uri uri = FileProvider.getUriForFile(screen, screen.getPackageName() + ".photos", file);
            Intent send = new Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri);
            send.setClipData(ClipData.newRawUri("", uri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try {
                screen.startActivity(new Intent(send).setPackage("com.google.android.googlequicksearchbox"));
            } catch (ActivityNotFoundException e) {
                screen.startActivity(Intent.createChooser(send, "Google Lens"));
            }
        });
        addButton(lens, open);
        Button paste = screen.button(Lang.t("Постави текста"), Color.rgb(226, 240, 232), MainActivity.GREEN);
        paste.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) screen.getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = clipboard.getPrimaryClip();
            CharSequence copied = clip == null || clip.getItemCount() == 0 ? null : clip.getItemAt(0).coerceToText(screen);
            if (copied == null || copied.length() < 10) {
                status.setText(Lang.t("Няма копиран текст. Първо го копирай от Google Lens."));
            } else {
                ingredients.setText(LabelText.ingredients(copied.toString()));
                status.setText(Lang.t("Готово. Сравни текста с опаковката, особено Е-номерата."));
            }
        });
        addButton(lens, paste);
    }

    private void recognize(Bitmap bitmap, Rect area) {
        final EditText target = ingredients;
        final TextView message = status;
        final Button button = camera;
        final Context context = screen.getApplicationContext();
        button.setEnabled(false);
        message.setText(Lang.t("Разчитам текста… Първия път се изтеглят и езикови файлове (6 MB)."));
        new Thread(() -> {
            LabelReader.Result read = null;
            try {
                read = LabelReader.read(context, bitmap, area);
            } catch (Exception | OutOfMemoryError e) {
                android.util.Log.w("ChistaHrana", "OCR", e);
            }
            final LabelReader.Result result = read;
            final String text = read == null ? "" : LabelText.ingredients(read.text);
            screen.runOnUiThread(() -> {
                button.setEnabled(true);
                if (result == null) {
                    message.setText(Lang.t("Снимката не можа да се разчете. Провери интернет връзката и опитай отново."));
                } else if (text.length() < 10 || result.confidence < 70) {
                    message.setText(Lang.t("Снимката не е достатъчно ясна и текстът би бил грешен. Снимай пак на фокус или използвай Google Lens: ")
                            + Lang.t("избери текста, копирай го, върни се тук и натисни „Постави текста“."));
                    offerLens(bitmap, area);
                } else {
                    lens.removeAllViews();
                    target.setText(text);
                    message.setText(Lang.t("Готово. Сравни текста с опаковката, особено Е-номерата."));
                }
            });
        }).start();
    }
}
