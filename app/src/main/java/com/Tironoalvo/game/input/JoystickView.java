package com.Tironoalvo.game.input;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

public class JoystickView extends View {
    public interface Listener { void onMove(float x, float y); }
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Listener listener;
    private float knobX, knobY;

    public JoystickView(Context context) { super(context); }
    public void setListener(Listener value) { listener = value; }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float radius = Math.min(cx, cy) * 0.82f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x66333333);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(0x99FFFFFF);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xCCFFFFFF);
        canvas.drawCircle(cx + knobX, cy + knobY, radius * 0.36f, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float radius = Math.max(1f, Math.min(cx, cy) * 0.65f);
        if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
            knobX = knobY = 0;
            if (listener != null) listener.onMove(0, 0);
            invalidate();
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_DOWN || event.getAction() == MotionEvent.ACTION_MOVE) {
            float dx = event.getX() - cx, dy = event.getY() - cy;
            float length = (float) Math.sqrt(dx * dx + dy * dy);
            if (length > radius) { dx = dx / length * radius; dy = dy / length * radius; }
            knobX = dx;
            knobY = dy;
            // No controle visual, arrastar para cima produz movimento para frente.
            if (listener != null) listener.onMove(dx / radius, -dy / radius);
            invalidate();
            return true;
        }
        return true;
    }
}
