package bg.chistahrana.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Допълва липсващите данни от USDA FoodData Central (американски продукти, обществено достояние). */
final class Usda {
    /** Общ ключ без регистрация: до 30 търсения на час и 50 на ден от един адрес. */
    private static final String KEY = "DEMO_KEY";

    private Usda() { }

    /** Връща продукта, допълнен от USDA, ако в Open Food Facts липсват съставки или стойности. */
    static JSONObject complete(String barcode, JSONObject product) {
        JSONObject values = product == null ? null : product.optJSONObject("nutriments");
        boolean full = values != null && values.has("sugars_100g") && values.has("salt_100g")
                && values.has("saturated-fat_100g") && !MainActivity.string(product, "ingredients_text").isEmpty();
        // В USDA са само продуктите с американски и канадски баркод; за останалите търсенето само би бавило.
        boolean american = strip(barcode).length() <= 12 && barcode.length() >= 12;
        if (full || !american) return product;
        try {
            String bare = strip(barcode);
            // В USDA един и същ баркод е записан с различен брой водещи нули.
            StringBuilder query = new StringBuilder(bare);
            for (int length = bare.length() + 1; length <= 14; length++) {
                if (length >= 12) query.append("%20").append(pad(bare, length));
            }
            byte[] body = MainActivity.download(5000, "https://api.nal.usda.gov/fdc/v1/foods/search?api_key=" + KEY
                    + "&dataType=Branded&pageSize=10&query=" + query);
            if (body == null) return product;
            JSONArray foods = new JSONObject(new String(body, "UTF-8")).optJSONArray("foods");
            for (int i = 0; foods != null && i < foods.length(); i++) {
                JSONObject food = foods.getJSONObject(i);
                if (strip(food.optString("gtinUpc")).equals(bare)) return merge(product, food);
            }
        } catch (java.io.IOException | JSONException e) {
            // Втората база е само допълнение: без нея остава резултатът от първата.
        }
        return product;
    }

    private static String strip(String code) {
        return code.replaceFirst("^0+", "");
    }

    private static String pad(String code, int length) {
        StringBuilder padded = new StringBuilder(code);
        while (padded.length() < length) padded.insert(0, '0');
        return padded.toString();
    }

    private static JSONObject merge(JSONObject product, JSONObject food) throws JSONException {
        JSONObject result = product == null ? new JSONObject() : product;
        if (MainActivity.string(result, "product_name").isEmpty()) result.put("product_name", food.optString("description"));
        if (MainActivity.string(result, "brands").isEmpty()) result.put("brands", food.optString("brandOwner"));
        String ingredients = MainActivity.string(food, "ingredients").replaceFirst("(?i)^ingredients:\\s*", "");
        if (MainActivity.string(result, "ingredients_text").isEmpty() && !ingredients.isEmpty()) {
            result.put("ingredients_text", ingredients);
            result.put("ingredients_text_en", ingredients);
            result.put("lang", "en");
            JSONArray additives = new JSONArray();
            for (int code : LabelText.codes(ingredients)) additives.put("en:e" + code);
            result.put("additives_tags", additives);
        }
        JSONObject values = result.optJSONObject("nutriments");
        if (values == null) values = new JSONObject();
        JSONArray nutrients = food.optJSONArray("foodNutrients");
        for (int i = 0; nutrients != null && i < nutrients.length(); i++) {
            JSONObject nutrient = nutrients.getJSONObject(i);
            double value = nutrient.optDouble("value");
            if (Double.isNaN(value)) continue;
            int id = nutrient.optInt("nutrientId");
            String key = id == 1003 ? "proteins" : id == 1079 ? "fiber" : id == 1004 ? "fat" : id == 1008 ? "energy-kcal" : id == 1258 ? "saturated-fat"
                    : id == 2000 ? "sugars" : id == 1093 ? "salt" : "";
            // USDA дава натрий в милиграми: сол = натрий × 2,5.
            if (id == 1093) value = value * 2.5 / 1000;
            if (!key.isEmpty() && !values.has(key + "_100g")) values.put(key + "_100g", value);
        }
        result.put("nutriments", values);
        JSONObject levels = result.optJSONObject("nutrient_levels");
        if (levels == null) levels = new JSONObject();
        boolean drink = food.optString("servingSizeUnit").toLowerCase(java.util.Locale.ROOT).startsWith("ml");
        for (String key : new String[]{"sugars", "saturated-fat", "salt"}) {
            if (!levels.has(key) && values.has(key + "_100g")) {
                levels.put(key, LabelText.level(key, values.optDouble(key + "_100g"), drink));
            }
        }
        result.put("nutrient_levels", levels);
        result.put("from_usda", true);
        return result;
    }
}
