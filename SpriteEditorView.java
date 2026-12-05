package com.rumblewild.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.Base64;
import android.view.MotionEvent;
import android.view.View;
import java.io.ByteArrayOutputStream;

public class SpriteEditorView extends View {
    private static final int GRID = 16;
    private final int[][] pixels = new int[GRID][GRID];
    private final Paint paint = new Paint();
    public int brushColor = Color.parseColor("#38BDF8");
    public boolean eraser = false;

    public SpriteEditorView(Context ctx) {
        super(ctx);
        clear();
    }

    public void clear() {
        for (int y = 0; y < GRID; y++)
            for (int x = 0; x < GRID; x++)
                pixels[y][x] = Color.TRANSPARENT;
        invalidate();
    }

    public String exportBase64Png() {
        Bitmap bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint();
        int cell = 128 / GRID;
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                if (pixels[y][x] != Color.TRANSPARENT) {
                    p.setColor(pixels[y][x]);
                    c.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, p);
                }
            }
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.PNG, 100, bos);
        return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float cell = Math.min(w, h) / GRID;
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                paint.setColor(((x + y) % 2 == 0) ? Color.parseColor("#1E293B") : Color.parseColor("#334155"));
                c.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, paint);
                if (pixels[y][x] != Color.TRANSPARENT) {
                    paint.setColor(pixels[y][x]);
                    c.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, paint);
                }
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        getParent().requestDisallowInterceptTouchEvent(true);
        if (e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE) {
            float cell = Math.min(getWidth(), getHeight()) / GRID;
            int gx = (int) (e.getX() / cell);
            int gy = (int) (e.getY() / cell);
            if (gx >= 0 && gx < GRID && gy >= 0 && gy < GRID) {
                pixels[gy][gx] = eraser ? Color.TRANSPARENT : brushColor;
                invalidate();
            }
        }
        return true;
    }
}
