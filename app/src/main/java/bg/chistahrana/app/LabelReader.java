package bg.chistahrana.app;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

/** Чете етикет от снимка на самия телефон, без интернет. Извиква се извън главната нишка. */
final class LabelReader {
    private static final int MAX_SIDE = 4200;
    private static Ocr ocr;

    private LabelReader() { }

    private static ExecutorService threads;

    /** Зарежда моделите предварително, докато потребителят снима. */
    static void prepare(Context context) {
        new Thread(() -> {
            try {
                load(context);
            } catch (Exception | LinkageError e) {
                // Ако не стане сега, грешката ще се покаже при самото четене.
            }
        }).start();
    }

    private static synchronized void load(Context context) throws Exception {
        if (ocr == null) {
            threads = Executors.newFixedThreadPool(workers());
            AssetManager assets = context.getApplicationContext().getAssets();
            ocr = new Ocr(model(assets, "detect.onnx"), model(assets, "cyrillic.onnx"), letters(assets, "cyrillic.txt"),
                    model(assets, "latin.onnx"), letters(assets, "latin.txt"));
        }
    }

    /** Телефоните имат 2–4 бързи ядра; повече нишки само ги бавят. */
    private static int workers() {
        return Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2));
    }

    static synchronized Label read(Context context, byte[] jpeg) throws Exception {
        load(context);
        Bitmap bitmap = load(jpeg);
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
        bitmap.recycle();
        return new Label(ocr.read(pixels, width, height, Label.GUIDE, threads));
    }

    private static Ocr.Model model(AssetManager assets, String name) throws Exception {
        OrtEnvironment environment = OrtEnvironment.getEnvironment();
        OrtSession session;
        try (InputStream in = assets.open("ocr/" + name)) {
            // Редовете се четат едновременно, по един на нишка; търсенето на редове ползва всички ядра само.
            OrtSession.SessionOptions options = new OrtSession.SessionOptions();
            options.setIntraOpNumThreads(name.equals("detect.onnx") ? workers() : 1);
            // Иначе нишките на търсенето се въртят напразно и пречат на четенето след него.
            options.addConfigEntry("session.force_spinning_stop", "1");
            session = environment.createSession(bytes(in), options);
        }
        String input = session.getInputNames().iterator().next();
        return (data, inputShape, shape) -> {
            try (OnnxTensor tensor = OnnxTensor.createTensor(environment, FloatBuffer.wrap(data), inputShape);
                 OrtSession.Result result = session.run(Collections.singletonMap(input, tensor))) {
                OnnxTensor output = (OnnxTensor) result.get(0);
                long[] size = output.getInfo().getShape();
                System.arraycopy(size, 0, shape, 0, shape.length);
                FloatBuffer buffer = output.getFloatBuffer();
                float[] values = new float[buffer.remaining()];
                buffer.get(values);
                return values;
            }
        };
    }

    private static String[] letters(AssetManager assets, String name) throws IOException {
        try (InputStream in = assets.open("ocr/" + name)) {
            return new String(bytes(in), "UTF-8").replace("\r", "").replaceFirst("\n$", "").split("\n", -1);
        }
    }

    static byte[] bytes(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16384];
        int n;
        while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
        return out.toByteArray();
    }

    private static Bitmap load(byte[] jpeg) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, options);
        int side = Math.max(options.outWidth, options.outHeight);
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (side / options.inSampleSize > MAX_SIDE) options.inSampleSize *= 2;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, options);
        if (bitmap == null) throw new IOException("No image");
        int orientation = new ExifInterface(new ByteArrayInputStream(jpeg))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        int degrees = orientation == ExifInterface.ORIENTATION_ROTATE_90 ? 90
                : orientation == ExifInterface.ORIENTATION_ROTATE_180 ? 180
                : orientation == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
        if (degrees == 0) return bitmap;
        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, false);
    }
}
