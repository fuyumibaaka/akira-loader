package com.akira.loader;
//LuaSafe
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Small vector-like icons drawn in Java so the dashboard needs no image XML. */
public class DashboardIconView extends View {
    public static final int SERVER = 1;
    public static final int DISK = 2;
    public static final int NETWORK = 3;
    public static final int STATUS_ONLINE = 4;
    public static final int STATUS_OFFLINE = 5;
    public static final int CHANNEL = 6;
    public static final int USERS = 7;
    public static final int HOME = 8;
    public static final int ANDROID = 9;
    public static final int SETTINGS = 10;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int kind;
    private int tint;
    private int holeColor = 0xFF30323A;
    private float density;

    public DashboardIconView(Context context, int iconKind, int color) {
        super(context);
        kind = iconKind;
        tint = color;
        density = getResources().getDisplayMetrics().density;
        paint.setColor(color);
        paint.setStrokeWidth(dp(2.5f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStyle(Paint.Style.STROKE);
    }

    public void setTint(int color) {
        tint = color;
        paint.setColor(color);
        invalidate();
    }

    public void setIconKind(int iconKind) {
        kind = iconKind;
        invalidate();
    }

    public void setHoleColor(int color) {
        holeColor = color;
        invalidate();
    }

    private float dp(float value) { return value * density; }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        paint.setColor(tint);
        paint.setStyle(Paint.Style.STROKE);
        float w = getWidth();
        float h = getHeight();
        float s = Math.min(w, h);
        canvas.save();
        canvas.translate((w - s) / 2f, (h - s) / 2f);
        canvas.scale(s / 24f, s / 24f);

        if (kind == SERVER) drawServer(canvas);
        else if (kind == DISK) drawDisk(canvas);
        else if (kind == NETWORK) drawNetwork(canvas);
        else if (kind == STATUS_OFFLINE) drawStatus(canvas, false);
        else if (kind == CHANNEL) drawChannel(canvas);
        else if (kind == USERS) drawUsers(canvas);
        else if (kind == STATUS_ONLINE) drawStatus(canvas, true);
        else if (kind == HOME) drawHome(canvas);
        else if (kind == ANDROID) drawAndroid(canvas);
        else if (kind == SETTINGS) drawSettings(canvas);

        canvas.restore();
    }

    private void drawServer(Canvas c) {
        paint.setStrokeWidth(1.8f);
        c.drawRoundRect(new RectF(3, 3, 21, 9), 0.8f, 0.8f, paint);
        c.drawRoundRect(new RectF(3, 15, 21, 21), 0.8f, 0.8f, paint);
        c.drawCircle(6.2f, 6f, 0.65f, paint);
        c.drawCircle(6.2f, 18f, 0.65f, paint);
        c.drawLine(9, 6, 18.5f, 6, paint);
        c.drawLine(9, 18, 18.5f, 18, paint);
    }

    private void drawDisk(Canvas c) {
        paint.setStyle(Paint.Style.FILL);
        c.drawRoundRect(new RectF(4, 2, 20, 22), 3, 3, paint);
        paint.setColor(holeColor);
        c.drawCircle(12, 11, 5.1f, paint);
        c.drawCircle(12, 11, 1.7f, paint);
        c.drawCircle(7.2f, 18.5f, 0.65f, paint);
        c.drawCircle(16.8f, 18.5f, 0.65f, paint);
    }

    private void drawNetwork(Canvas c) {
        paint.setStrokeWidth(1.8f);
        c.drawCircle(12, 12, 9, paint);
        c.drawOval(new RectF(7.2f, 3, 16.8f, 21), paint);
        c.drawLine(3.5f, 9, 20.5f, 9, paint);
        c.drawLine(3.5f, 15, 20.5f, 15, paint);
    }

    private void drawChannel(Canvas c) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.9f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        // Telegram-like paper plane, drawn as a neutral channel/link symbol.
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(3, 11);
        path.lineTo(21, 3);
        path.lineTo(15, 21);
        path.lineTo(11, 14);
        path.close();
        c.drawPath(path, paint);
        c.drawLine(11, 14, 21, 3, paint);
    }

    private void drawUsers(Canvas c) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.9f);
        c.drawCircle(9, 8, 3.4f, paint);
        c.drawCircle(17, 9, 2.8f, paint);
        c.drawArc(new RectF(2.5f, 13, 16, 23), 180, 180, false, paint);
        c.drawArc(new RectF(12.5f, 14, 22, 22), 180, 180, false, paint);
    }


    private void drawHome(Canvas c) {
        paint.setStrokeWidth(2f);
        android.graphics.Path p = new android.graphics.Path();
        p.moveTo(3, 11); p.lineTo(12, 3); p.lineTo(21, 11);
        c.drawPath(p, paint);
        c.drawRoundRect(new RectF(5.5f, 10, 18.5f, 21), 1.5f, 1.5f, paint);
        c.drawLine(10, 21, 10, 15, paint); c.drawLine(14, 15, 14, 21, paint);
    }

    private void drawAndroid(Canvas c) {
        paint.setStrokeWidth(1.8f);
        c.drawRoundRect(new RectF(5, 8, 19, 20), 4, 4, paint);
        c.drawLine(7, 7, 4, 3, paint); c.drawLine(17, 7, 20, 3, paint);
        c.drawLine(8, 3, 6, 1, paint); c.drawLine(16, 3, 18, 1, paint);
        c.drawLine(8, 20, 8, 23, paint); c.drawLine(16, 20, 16, 23, paint);
        c.drawCircle(9, 12, 0.7f, paint); c.drawCircle(15, 12, 0.7f, paint);
    }

    private void drawSettings(Canvas c) {
        paint.setStrokeWidth(2f);
        c.drawCircle(12, 12, 4, paint);
        c.drawCircle(12, 12, 8, paint);
        c.drawLine(12, 1, 12, 4, paint); c.drawLine(12, 20, 12, 23, paint);
        c.drawLine(1, 12, 4, 12, paint); c.drawLine(20, 12, 23, 12, paint);
        c.drawLine(4.2f, 4.2f, 6.3f, 6.3f, paint); c.drawLine(17.7f, 17.7f, 19.8f, 19.8f, paint);
        c.drawLine(4.2f, 19.8f, 6.3f, 17.7f, paint); c.drawLine(17.7f, 6.3f, 19.8f, 4.2f, paint);
    }

    private void drawStatus(Canvas c, boolean online) {
        c.scale(0.5f, 0.5f);
        paint.setStrokeWidth(3.5f);
        c.drawCircle(24, 24, 20, paint);
        if (online) {
            c.drawLine(14, 24.5f, 21, 31.5f, paint);
            c.drawLine(21, 31.5f, 34, 18.5f, paint);
        } else {
            c.drawLine(16, 16, 32, 32, paint);
            c.drawLine(32, 16, 16, 32, paint);
        }
    }
}
