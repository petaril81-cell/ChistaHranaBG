package bg.chistahrana.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.media.ExifInterface;

import com.googlecode.tesseract.android.TessBaseAPI;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.security.MessageDigest;

/** Разчита български текст от снимка на самия телефон (Tesseract). Извиква се извън главната нишка. */
final class LabelReader {
    private static final String LANGUAGE_URL = "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/"
            + "87416418657359cb625c412a48b6e1d6d41c29bd/";
    private static final String BULGARIAN_SHA256 = "aebc9b0fcc8cfaf8a9f38a02bb7b85052bd850744696a2c11cf0081820e5b21e";
    private static final String ENGLISH_SHA256 = "7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2";
    private static final int MAX_PHOTO_SIDE = 4200;
    private static final int MAX_TEXT_SIDE = 2600;

    private LabelReader() { }

    static final class Result {
        final String text;
        /** Средна сигурност 0–100. Под 70 текстът обикновено е безсмислица. */
        final int confidence;

        Result(String text, int confidence) {
            this.text = text;
            this.confidence = confidence;
        }
    }

    static synchronized Result read(Context context, Bitmap photo, Rect area) throws Exception {
        File root = new File(context.getFilesDir(), "ocr");
        prepareLanguage(new File(root, "tessdata"), "bul", BULGARIAN_SHA256);
        prepareLanguage(new File(root, "tessdata"), "eng", ENGLISH_SHA256);
        Bitmap bitmap = crop(photo, area, MAX_TEXT_SIDE);
        TessBaseAPI tesseract = new TessBaseAPI();
        try {
            if (!tesseract.init(root.getAbsolutePath(), "bul+eng")) throw new IOException("OCR init");
            tesseract.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO);
            Result best = recognize(tesseract, bitmap);
            if (best.confidence >= 80) return best;
            best = better(best, recognize(tesseract, enhance(crop(photo, area, 1300))));
            if (best.confidence >= 65) return best;
            // Текстът може да е завъртян: пробва се в останалите посоки.
            Bitmap small = crop(photo, area, 1300);
            for (int degrees = 90; degrees < 360; degrees += 90) {
                Result turned = recognize(tesseract, rotate(small, degrees));
                if (turned.confidence > best.confidence + 10) {
                    best = better(turned, recognize(tesseract, rotate(bitmap, degrees)));
                }
                if (best.confidence >= 80) return best;
            }
            return best;
        } finally {
            tesseract.recycle();
            if (bitmap != photo) bitmap.recycle();
        }
    }

    private static Result recognize(TessBaseAPI tesseract, Bitmap bitmap) {
        tesseract.setImage(bitmap);
        String text = tesseract.getUTF8Text();
        boolean empty = text == null || text.trim().length() < 20;
        return new Result(text == null ? "" : text, empty ? 0 : tesseract.meanConfidence());
    }

    private static Result better(Result first, Result second) {
        return second.confidence > first.confidence ? second : first;
    }

    private static Bitmap enhance(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
        return Bitmap.createBitmap(Enhance.apply(pixels, width, height), width, height, Bitmap.Config.ARGB_8888);
    }

    static Bitmap rotate(Bitmap bitmap, int degrees) {
        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }

    static Bitmap crop(Bitmap photo, Rect area, int side) {
        float scale = Math.min(1f, side / (float) Math.max(area.width(), area.height()));
        Matrix matrix = new Matrix();
        matrix.postScale(scale, scale);
        return Bitmap.createBitmap(photo, area.left, area.top, area.width(), area.height(), matrix, true);
    }

    /** Изтегля езиков файл веднъж и проверява, че е точно очакваният. */
    private static void prepareLanguage(File folder, String language, String sha256) throws Exception {
        File file = new File(folder, language + ".traineddata");
        if (file.exists()) return;
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("No storage");
        byte[] data = MainActivity.download(LANGUAGE_URL + language + ".traineddata");
        if (data == null) throw new IOException("No language file");
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        if (!String.format("%064x", new BigInteger(1, hash)).equals(sha256)) throw new IOException("Bad language file");
        File temporary = new File(folder, language + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temporary)) {
            out.write(data);
        }
        if (!temporary.renameTo(file)) throw new IOException("No storage");
    }

    static Bitmap load(File photo) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(photo.getPath(), options);
        int side = Math.max(options.outWidth, options.outHeight);
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (side / options.inSampleSize > MAX_PHOTO_SIDE) options.inSampleSize *= 2;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bitmap = BitmapFactory.decodeFile(photo.getPath(), options);
        if (bitmap == null) throw new IOException("No image");
        int orientation = new ExifInterface(photo.getPath())
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        int degrees = orientation == ExifInterface.ORIENTATION_ROTATE_90 ? 90
                : orientation == ExifInterface.ORIENTATION_ROTATE_180 ? 180
                : orientation == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
        return degrees == 0 ? bitmap : rotate(bitmap, degrees);
    }
}
