package bg.chistahrana.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/** Търсене по име в световната база Open Food Facts. */
final class ProductSearch {
    static final class Hit {
        final String code;
        final String name;
        final String brand;

        Hit(String code, String name, String brand) {
            this.code = code;
            this.name = name;
            this.brand = brand;
        }
    }

    private ProductSearch() { }

    /** Първо са продуктите с въведени хранителни стойности. С onlyComplete се връщат само те. */
    static List<Hit> find(String words, String except, boolean onlyComplete) throws IOException, JSONException {
        byte[] body = MainActivity.download("https://search.openfoodfacts.org/search?page_size=40"
                + "&fields=code,product_name,brands,nutriscore_grade&q=" + URLEncoder.encode(words.replaceAll("[^\\p{L}\\p{N} ]", " "), "UTF-8"));
        List<Hit> complete = new ArrayList<>();
        List<Hit> other = new ArrayList<>();
        JSONArray hits = body == null ? null : new JSONObject(new String(body, "UTF-8")).optJSONArray("hits");
        for (int i = 0; hits != null && i < hits.length(); i++) {
            JSONObject hit = hits.getJSONObject(i);
            String code = MainActivity.string(hit, "code");
            String name = MainActivity.string(hit, "product_name");
            if (!code.matches("\\d{8,14}") || name.isEmpty() || same(code, except)) continue;
            JSONArray brands = hit.optJSONArray("brands");
            String brand = brands == null ? MainActivity.string(hit, "brands") : brands.optString(0);
            Hit item = new Hit(code, name, brand.replaceFirst("^[a-z]{2}:", ""));
            (MainActivity.string(hit, "nutriscore_grade").matches("[a-e]") ? complete : other).add(item);
        }
        if (!onlyComplete) complete.addAll(other);
        return complete.subList(0, Math.min(8, complete.size()));
    }

    private static boolean same(String first, String second) {
        return first.replaceFirst("^0+", "").equals(second.replaceFirst("^0+", ""));
    }
}
