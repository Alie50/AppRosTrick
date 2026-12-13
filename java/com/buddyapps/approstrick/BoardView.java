package com.buddyapps.approstrick;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The interactive board: square or triangular grid, tap or drag to draw a line. */
public class BoardView extends View {

    public interface Listener {
        void onMove(int edge);
    }

    private static final long POP_MS = 380;

    private final GameEngine engine;
    private Listener listener;
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint letterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cardRect = new RectF();

    private float scale = 1f, ox = 0f, oy = 0f;
    private boolean locked = false;
    private int preview = -1;
    private int startDot = -1;
    private boolean dragging = false;
    private float downX, downY;

    private final Map<Integer, Long> popStart = new HashMap<Integer, Long>();

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            invalidate();
            if (hasAnimation()) postOnAnimation(this);
        }
    };

    public BoardView(Context context, GameEngine engine) {
        super(context);
        this.engine = engine;
        setWillNotDraw(false);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        guidePaint.setStyle(Paint.Style.STROKE);
        guidePaint.setStrokeCap(Paint.Cap.ROUND);
        letterPaint.setTextAlign(Paint.Align.CENTER);
        letterPaint.setTypeface(Ui.font(context, 900));
        letterPaint.setColor(0xFFFFFFFF);
        dotPaint.setColor(0xFFCBD5E1);
        cardPaint.setColor(Ui.CARD);
        borderPaint.setColor(0xFFE9EEF5);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(Ui.dp(context, 1.5f));
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setLocked(boolean l) {
        locked = l;
        if (l) {
            preview = -1;
            startDot = -1;
            dragging = false;
        }
    }

    /** starts the little pop animation of a shape that was just closed. */
    public void popShape(int shape) {
        popStart.put(shape, System.currentTimeMillis());
        removeCallbacks(ticker);
        postOnAnimation(ticker);
    }

    public void resetAnimations() {
        popStart.clear();
        preview = -1;
        startDot = -1;
        dragging = false;
        invalidate();
    }

    private boolean hasAnimation() {
        long now = System.currentTimeMillis();
        for (Long start : popStart.values())
            if (now - start < POP_MS) return true;
        return false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        cardRect.set(0, 0, w, h);
        float radius = Ui.dp(getContext(), 30);
        canvas.drawRoundRect(cardRect, radius, radius, cardPaint);
        canvas.drawRoundRect(cardRect, radius, radius, borderPaint);

        computeLayout(w, h);
        Context ctx = getContext();
        int gridType = engine.gridType;

        // 1. guides (not drawn edges)
        guidePaint.setStrokeWidth(Ui.dp(ctx, gridType == GameEngine.TYPE_SQUARE ? 3.4f : 2.2f));
        guidePaint.setColor(gridType == GameEngine.TYPE_SQUARE ? 0xFFE7EDF5 : 0xFFE9EEF5);
        for (int i = 0; i < engine.edges.length; i++) {
            if (engine.edgeOwner[i] >= 0) continue;
            int a = engine.edges[i][0], b = engine.edges[i][1];
            canvas.drawLine(X(a), Y(a), X(b), Y(b), guidePaint);
        }

        // 2. dots of the square grid
        if (gridType == GameEngine.TYPE_SQUARE) {
            float r = Ui.dp(ctx, 3.2f);
            for (int i = 0; i < engine.px.length; i++)
                canvas.drawCircle(X(i), Y(i), r, dotPaint);
        }

        // 3. closed shapes
        for (int s = 0; s < engine.shapeOwner.length; s++) {
            int owner = engine.shapeOwner[s];
            if (owner < 0) continue;
            float p = 1f;
            Long start = popStart.get(s);
            if (start != null) {
                float t = (System.currentTimeMillis() - start) / (float) POP_MS;
                p = t >= 1f ? 1f : easeOutBack(Math.max(0f, t));
            }
            drawShape(canvas, s, owner, p);
        }

        // 4. drawn lines
        linePaint.setStrokeWidth(Ui.dp(ctx, 6));
        for (int i = 0; i < engine.edges.length; i++) {
            int owner = engine.edgeOwner[i];
            if (owner < 0) continue;
            int a = engine.edges[i][0], b = engine.edges[i][1];
            linePaint.setColor(engine.players[owner].color);
            canvas.drawLine(X(a), Y(a), X(b), Y(b), linePaint);
        }

        // 5. preview of the edge under the finger
        if (preview >= 0 && engine.edgeOwner[preview] < 0) {
            int a = engine.edges[preview][0], b = engine.edges[preview][1];
            linePaint.setStrokeWidth(Ui.dp(ctx, 6));
            linePaint.setColor(Ui.tint(engine.players[engine.current].color, 0.35f));
            canvas.drawLine(X(a), Y(a), X(b), Y(b), linePaint);
        }
    }

    private void drawShape(Canvas canvas, int shape, int owner, float progress) {
        int[] shapeEdges = engine.shapeEdges[shape];
        List<Integer> dots = new ArrayList<Integer>();
        for (int e : shapeEdges) {
            int a = engine.edges[e][0], b = engine.edges[e][1];
            if (!dots.contains(a)) dots.add(a);
            if (!dots.contains(b)) dots.add(b);
        }
        int n = dots.size();
        if (n < 3) return;

        float cx = 0, cy = 0;
        for (int d : dots) {
            cx += X(d);
            cy += Y(d);
        }
        cx /= n;
        cy /= n;

        // order the dots around the centroid
        final float fcx = cx, fcy = cy;
        final List<Integer> ordered = new ArrayList<Integer>(dots);
        java.util.Collections.sort(ordered, new java.util.Comparator<Integer>() {
            @Override
            public int compare(Integer d1, Integer d2) {
                double a1 = Math.atan2(Y(d1) - fcy, X(d1) - fcx);
                double a2 = Math.atan2(Y(d2) - fcy, X(d2) - fcx);
                return Double.compare(a1, a2);
            }
        });

        Path path = new Path();
        for (int i = 0; i < ordered.size(); i++) {
            int d = ordered.get(i);
            float x = fcx + (X(d) - fcx) * progress;
            float y = fcy + (Y(d) - fcy) * progress;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();

        int color = engine.players[owner].color;
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(Ui.tint(color, 0.88f));
        canvas.drawPath(path, fillPaint);

        if (progress > 0.55f) {
            int alpha = (int) (255 * Math.min(1f, (progress - 0.55f) / 0.45f));
            letterPaint.setColor(Ui.tint(0xFFFFFFFF, alpha / 255f));
            float size = engine.gridType == GameEngine.TYPE_SQUARE
                    ? scale * 0.30f : scale * 0.22f;
            size = Math.max(Ui.dp(getContext(), 9), Math.min(size, Ui.dp(getContext(), 30)));
            letterPaint.setTextSize(size);
            String letter = engine.players[owner].initial();
            float baseline = cy - (letterPaint.ascent() + letterPaint.descent()) / 2f;
            canvas.drawText(letter, cx, baseline, letterPaint);
        }
    }

    private static float easeOutBack(float t) {
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float x = t - 1f;
        return 1f + c3 * x * x * x + c1 * x * x;
    }

    private void computeLayout(float w, float h) {
        float pad = Ui.dp(getContext(), 18);
        float innerW = Math.max(1f, w - pad * 2);
        float innerH = Math.max(1f, h - pad * 2);
        float sx = innerW / Math.max(0.001f, engine.boundsW);
        float sy = innerH / Math.max(0.001f, engine.boundsH);
        scale = Math.min(sx, sy);
        ox = pad + (innerW - engine.boundsW * scale) / 2f;
        oy = pad + (innerH - engine.boundsH * scale) / 2f;
    }

    private float X(int dot) {
        return ox + engine.px[dot] * scale;
    }

    private float Y(int dot) {
        return oy + engine.py[dot] * scale;
    }

    private float touchSlop() {
        return Math.max(Ui.dp(getContext(), 9), Math.min(Ui.dp(getContext(), 20), scale * 0.45f));
    }

    private int nearestDot(float x, float y, float max) {
        int best = -1;
        float bestD = max;
        float maxD2 = max * max;
        for (int i = 0; i < engine.px.length; i++) {
            float dx = X(i) - x, dy = Y(i) - y;
            float d2 = dx * dx + dy * dy;
            if (d2 <= maxD2 && (best < 0 || d2 < bestD * bestD)) {
                bestD = (float) Math.sqrt(d2);
                best = i;
            }
        }
        return best;
    }

    private int edgeBetween(int dotA, int dotB) {
        int lo = Math.min(dotA, dotB), hi = Math.max(dotA, dotB);
        for (int i = 0; i < engine.edges.length; i++) {
            if (engine.edges[i][0] == lo && engine.edges[i][1] == hi) return i;
        }
        return -1;
    }

    private int nearestEdge(float x, float y) {
        float max = touchSlop();
        float best = max;
        int bestEdge = -1;
        for (int i = 0; i < engine.edges.length; i++) {
            if (engine.edgeOwner[i] >= 0) continue;
            int a = engine.edges[i][0], b = engine.edges[i][1];
            float d = distToSegment(x, y, X(a), Y(a), X(b), Y(b));
            if (d <= best) {
                best = d;
                bestEdge = i;
            }
        }
        return bestEdge;
    }

    private static float distToSegment(float px, float py, float x1, float y1, float x2, float y2) {
        float dx = x2 - x1, dy = y2 - y1;
        float len2 = dx * dx + dy * dy;
        if (len2 == 0f) return (float) Math.hypot(px - x1, py - y1);
        float t = ((px - x1) * dx + (py - y1) * dy) / len2;
        t = Math.max(0f, Math.min(1f, t));
        float cx = x1 + t * dx, cy = y1 + t * dy;
        return (float) Math.hypot(px - cx, py - cy);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (locked || engine.gameOver) return false;
        float x = ev.getX(), y = ev.getY();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = y;
                dragging = false;
                preview = -1;
                startDot = nearestDot(x, y, touchSlop() * 1.5f);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (startDot >= 0) {
                    int dot = nearestDot(x, y, touchSlop() * 1.5f);
                    if (dot >= 0 && dot != startDot) {
                        int e = edgeBetween(startDot, dot);
                        if (e >= 0 && engine.edgeOwner[e] < 0) {
                            if (preview != e) {
                                preview = e;
                                dragging = true;
                                invalidate();
                            }
                        }
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                int move = -1;
                if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
                    if (dragging && preview >= 0 && engine.edgeOwner[preview] < 0) {
                        move = preview;
                    } else {
                        move = nearestEdge(x, y);
                    }
                }
                preview = -1;
                startDot = -1;
                dragging = false;
                invalidate();
                if (move >= 0 && listener != null) listener.onMove(move);
                return true;
        }
        return super.onTouchEvent(ev);
    }
}
