package bg.chistahrana.app;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Цял екран за избор на частта от снимката със съставките. */
final class CropDialog {
    interface Result { void selected(Bitmap photo, Rect area, boolean lens); }

    private CropDialog() { }

    static void show(MainActivity screen, Bitmap photo, Result result, Runnable cancelled) {
        Dialog dialog = new Dialog(screen, android.R.style.Theme_Black_NoTitleBar);
        LinearLayout page = new LinearLayout(screen);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.BLACK);
        TextView help = screen.text(Lang.t("Завърти снимката, докато текстът застане изправен. После остави в рамката само съставките."), 16, Color.WHITE, false);
        help.setPadding(screen.dp(16), screen.dp(12), screen.dp(16), screen.dp(12));
        page.addView(help);
        Frame frame = new Frame(screen, photo, screen.dp(40), screen.dp(12));
        page.addView(frame, new LinearLayout.LayoutParams(-1, 0, 1));
        Button turn = screen.button(Lang.t("Завърти"), Color.rgb(60, 60, 60), Color.WHITE);
        turn.setOnClickListener(v -> frame.turn());
        LinearLayout.LayoutParams turnParams = new LinearLayout.LayoutParams(-1, screen.dp(48));
        turnParams.setMargins(screen.dp(16), screen.dp(12), screen.dp(16), 0);
        page.addView(turn, turnParams);
        Button read = screen.button(Lang.t("Разчети избраното"), Color.rgb(60, 60, 60), Color.WHITE);
        Button lens = screen.button(Lang.t("Google Lens (най-точно)"), MainActivity.GREEN, Color.WHITE);
        for (Button button : new Button[]{read, lens}) {
            button.setOnClickListener(v -> {
                Rect area = frame.area();
                dialog.setOnCancelListener(null);
                dialog.dismiss();
                result.selected(frame.photo, area, button == lens);
            });
        }
        LinearLayout.LayoutParams lensParams = new LinearLayout.LayoutParams(-1, screen.dp(52));
        lensParams.setMargins(screen.dp(16), screen.dp(12), screen.dp(16), 0);
        page.addView(lens, lensParams);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, screen.dp(52));
        params.setMargins(screen.dp(16), screen.dp(12), screen.dp(16), screen.dp(16));
        page.addView(read, params);
        page.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        dialog.setContentView(page);
        dialog.setOnCancelListener(d -> cancelled.run());
        dialog.show();
    }

    private static final class Frame extends View {
        private Bitmap photo;
        private final float reach;
        private final float margin;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF image = new RectF();
        /** Рамката като част от снимката, 0–1. */
        private final RectF crop = new RectF(0.05f, 0.25f, 0.95f, 0.75f);
        private boolean left;
        private boolean top;
        private boolean right;
        private boolean bottom;
        private float lastX;
        private float lastY;

        Frame(Context context, Bitmap photo, float reach, float margin) {
            super(context);
            this.photo = photo;
            this.reach = reach;
            this.margin = margin;
        }

        Rect area() {
            return new Rect(Math.round(crop.left * photo.getWidth()), Math.round(crop.top * photo.getHeight()),
                    Math.round(crop.right * photo.getWidth()), Math.round(crop.bottom * photo.getHeight()));
        }

        void turn() {
            photo = LabelReader.rotate(photo, 90);
            crop.set(1 - crop.bottom, crop.left, 1 - crop.top, crop.right);
            fit(getWidth(), getHeight());
            invalidate();
        }

        @Override
        protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            fit(width, height);
        }

        private void fit(int width, int height) {
            float scale = Math.min((width - 2 * margin) / photo.getWidth(), (height - 2 * margin) / photo.getHeight());
            float w = photo.getWidth() * scale;
            float h = photo.getHeight() * scale;
            image.set((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2);
        }

        private RectF visible() {
            return new RectF(image.left + crop.left * image.width(), image.top + crop.top * image.height(),
                    image.left + crop.right * image.width(), image.top + crop.bottom * image.height());
        }

        @Override
        protected void onDraw(Canvas canvas) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            canvas.drawBitmap(photo, null, image, paint);
            RectF box = visible();
            paint.setColor(Color.argb(150, 0, 0, 0));
            canvas.drawRect(image.left, image.top, image.right, box.top, paint);
            canvas.drawRect(image.left, box.bottom, image.right, image.bottom, paint);
            canvas.drawRect(image.left, box.top, box.left, box.bottom, paint);
            canvas.drawRect(box.right, box.top, image.right, box.bottom, paint);
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(margin / 4);
            canvas.drawRect(box, paint);
            paint.setStyle(Paint.Style.FILL);
            for (float x : new float[]{box.left, box.right}) {
                for (float y : new float[]{box.top, box.bottom}) canvas.drawCircle(x, y, margin * 0.8f, paint);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                RectF box = visible();
                boolean inRow = y > box.top - reach && y < box.bottom + reach;
                boolean inColumn = x > box.left - reach && x < box.right + reach;
                left = inRow && Math.abs(x - box.left) < reach;
                right = inRow && !left && Math.abs(x - box.right) < reach;
                top = inColumn && Math.abs(y - box.top) < reach;
                bottom = inColumn && !top && Math.abs(y - box.bottom) < reach;
                // Докосване вътре в рамката я мести цялата.
                if (!left && !right && !top && !bottom && box.contains(x, y)) left = right = top = bottom = true;
            } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                float dx = (x - lastX) / image.width();
                float dy = (y - lastY) / image.height();
                if (left && right) {
                    dx = Math.max(-crop.left, Math.min(1 - crop.right, dx));
                    dy = Math.max(-crop.top, Math.min(1 - crop.bottom, dy));
                    crop.offset(dx, dy);
                } else {
                    float least = 0.08f;
                    if (left) crop.left = Math.max(0, Math.min(crop.right - least, crop.left + dx));
                    if (right) crop.right = Math.min(1, Math.max(crop.left + least, crop.right + dx));
                    if (top) crop.top = Math.max(0, Math.min(crop.bottom - least, crop.top + dy));
                    if (bottom) crop.bottom = Math.min(1, Math.max(crop.top + least, crop.bottom + dy));
                }
                invalidate();
            }
            lastX = x;
            lastY = y;
            return true;
        }
    }
}
