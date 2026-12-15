package bg.chistahrana.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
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
            + "87416418657359cb625c412a48b6e1d6d41c29bd/bul.traineddata";
    private static final String LANGUAGE_SHA256 = "aebc9b0fcc8cfaf8a9f38a02bb7b85052bd850744696a2c11cf0081820e5b21e";
    private static final int MAX_SIDE = 2600;

    private LabelReader() { }

    static synchronized String read(Context context, File photo) throws Exception {
        File root = new File(context.getFilesDir(), "ocr");
        prepareLanguage(new File(root, "tessdata"));
        Bitmap bitmap = load(photo);
        TessBaseAPI tesseract = new TessBaseAPI();
        try {
            if (!tesseract.init(root.getAbsolutePath(), "bul")) throw new IOException("OCR init");
            tesseract.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO);
            tesseract.setImage(bitmap);
            String text = tesseract.getUTF8Text();
            return text == null ? "" : text;
        } finally {
            tesseract.recycle();
            bitmap.recycle();
        }
    }

    /** Изтегля езиковия файл (1,7 MB) веднъж и проверява, че е точно очакваният. */
    private static void prepareLanguage(File folder) throws Exception {
        File file = new File(folder, "bul.traineddata");
        if (file.exists()) return;
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("No storage");
        byte[] data = MainActivity.download(LANGUAGE_URL);
        if (data == null) throw new IOException("No language file");
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        if (!String.format("%064x", new BigInteger(1, hash)).equals(LANGUAGE_SHA256)) throw new IOException("Bad language file");
        File temporary = new File(folder, "bul.tmp");
        try (FileOutputStream out = new FileOutputStream(temporary)) {
            out.write(data);
        }
        if (!temporary.renameTo(file)) throw new IOException("No storage");
    }

    private static Bitmap load(File photo) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(photo.getPath(), options);
        int side = Math.max(options.outWidth, options.outHeight);
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (side / options.inSampleSize > MAX_SIDE) options.inSampleSize *= 2;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bitmap = BitmapFactory.decodeFile(photo.getPath(), options);
        if (bitmap == null) throw new IOException("No image");
        int orientation = new ExifInterface(photo.getPath())
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        int degrees = orientation == ExifInterface.ORIENTATION_ROTATE_90 ? 90
                : orientation == ExifInterface.ORIENTATION_ROTATE_180 ? 180
                : orientation == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
        if (degrees == 0) return bitmap;
        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }
}
