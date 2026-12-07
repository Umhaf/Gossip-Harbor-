package com.legend.gossipstyle.test;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

public class BoardView extends View {

    public interface Listener {
        void onMerge(int newLevel);
        void onSell();
        void onChanged();
    }

    final int cols, rows, maxLv;
    final int[] cells;
    final String[] icons;
    Listener listener;

    final Paint cellPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint lvPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF rect = new RectF();

    float cellSize;
    int dragFrom = -1;
    float tx, ty;

    public BoardView(Context ctx, int cols, int rows, int[] cells, String[] icons, Listener l) {
        super(ctx);
        this.cols = cols;
        this.rows = rows;
        this.cells = cells;
        this.icons = icons;
        this.maxLv = icons.length - 1;
        this.listener = l;
        iconPaint.setTextAlign(Paint.Align.CENTER);
        lvPaint.setTextAlign(Paint.Align.CENTER);
        lvPaint.setColor(Color.rgb(27, 42, 72));
        lvPaint.setFakeBoldText(true);
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        int h = Math.round(w * (rows / (float) cols));
        setMeasuredDimension(w, h);
    }

    int indexAt(float x, float y) {
        if (x < 0 || y < 0 || x >= getWidth() || y >= getHeight()) return -1;
        int c = (int) (x / cellSize);
        int r = (int) (y / cellSize);
        if (c >= cols || r >= rows) return -1;
        return r * cols + c;
    }

    int levelColor(int lv) {
        float hue = (200f + lv * 22f) % 360f;
        return Color.HSVToColor(new float[]{hue, 0.22f, 1f});
    }

    void drawItem(Canvas canvas, int lv, float cx, float cy, boolean showLevel) {
        iconPaint.setTextSize(cellSize * 0.55f);
        Paint.FontMetrics fm = iconPaint.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(icons[lv], cx, baseline, iconPaint);
        if (showLevel) {
            lvPaint.setTextSize(cellSize * 0.18f);
            canvas.drawText(String.valueOf(lv), cx + cellSize * 0.33f, cy - cellSize * 0.30f, lvPaint);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        cellSize = getWidth() / (float) cols;
        float pad = cellSize * 0.05f;
        float radius = cellSize * 0.18f;

        for (int i = 0; i < cells.length; i++) {
            int c = i % cols, r = i / cols;
            rect.set(c * cellSize + pad, r * cellSize + pad,
                    (c + 1) * cellSize - pad, (r + 1) * cellSize - pad);
            int lv = cells[i];
            cellPaint.setColor(lv == 0 ? Color.rgb(232, 238, 246) : levelColor(lv));
            canvas.drawRoundRect(rect, radius, radius, cellPaint);
            if (lv > 0 && i != dragFrom) {
                drawItem(canvas, lv, rect.centerX(), rect.centerY(), true);
            }
        }

        if (dragFrom >= 0 && cells[dragFrom] > 0) {
            drawItem(canvas, cells[dragFrom], tx, ty - cellSize * 0.3f, false);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                int i = indexAt(e.getX(), e.getY());
                if (i >= 0 && cells[i] > 0) {
                    dragFrom = i;
                    tx = e.getX();
                    ty = e.getY();
                    getParent().requestDisallowInterceptTouchEvent(true);
                    invalidate();
                    return true;
                }
                return false;
            }
            case MotionEvent.ACTION_MOVE:
                if (dragFrom >= 0) {
                    tx = e.getX();
                    ty = e.getY();
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP: {
                if (dragFrom < 0) return true;
                int from = dragFrom;
                int to = indexAt(e.getX(), e.getY());
                dragFrom = -1;
                handleDrop(from, to);
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                dragFrom = -1;
                invalidate();
                return true;
        }
        return super.onTouchEvent(e);
    }

    void handleDrop(int from, int to) {
        if (to < 0) return;

        if (to == from) {
            // Tap: sell the top-level item
            if (cells[from] == maxLv) {
                cells[from] = 0;
                if (listener != null) listener.onSell();
                if (listener != null) listener.onChanged();
            }
            return;
        }

        if (cells[to] == 0) {
            cells[to] = cells[from];
            cells[from] = 0;
        } else if (cells[to] == cells[from] && cells[to] < maxLv) {
            cells[to]++;
            cells[from] = 0;
            if (listener != null) listener.onMerge(cells[to]);
        } else {
            int tmp = cells[to];
            cells[to] = cells[from];
            cells[from] = tmp;
        }
        if (listener != null) listener.onChanged();
    }
}
