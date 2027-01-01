package com.Tironoalvo.game.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Lightweight Android Canvas version of the lobby fire-ember effect. */
public class FireParticlesView extends View {
    private static final int[] PALETTE = {
            Color.rgb(255, 110, 20),
            Color.rgb(255, 165, 30),
            Color.rgb(255, 210, 80)
    };

    private static class Ember {
        float x, y, vx, vy, size, alpha, decay;
        int color;

        Ember(float x, float y, float vx, float vy, float size, float decay, int color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.size = size;
            this.alpha = 1f;
            this.decay = decay;
            this.color = color;
        }
    }

    private final List<Ember> embers = new ArrayList<>();
    private final Random random = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean running;

    public FireParticlesView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setClickable(false);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = true;
        postInvalidateOnAnimation();
    }

    @Override protected void onDetachedFromWindow() {
        running = false;
        super.onDetachedFromWindow();
    }

    private void spawnEmbers() {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        int count = random.nextInt(3) + 1;
        for (int i = 0; i < count; i++) {
            float startX = random.nextFloat() * (getWidth() * 0.45f);
            float startY = getHeight() + random.nextFloat() * 20f;
            float vx = random.nextFloat() * 1.4f - 0.2f;
            float vy = -(random.nextFloat() * 2.2f + 0.8f);
            float size = random.nextFloat() * 4f + 2f;
            float decay = random.nextFloat() * 0.008f + 0.004f;
            int color = PALETTE[random.nextInt(PALETTE.length)];
            embers.add(new Ember(startX, startY, vx, vy, size, decay, color));
        }
    }

    private void updateEmbers() {
        Iterator<Ember> iterator = embers.iterator();
        while (iterator.hasNext()) {
            Ember ember = iterator.next();
            ember.x += ember.vx + (float) Math.sin(ember.y * 0.03) * 0.4f;
            ember.y += ember.vy;
            ember.alpha -= ember.decay;
            if (ember.alpha <= 0f || ember.y < -10f) iterator.remove();
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!running) return;

        spawnEmbers();
        updateEmbers();

        for (Ember ember : embers) {
            int alpha = Math.max(0, Math.min(255, (int) (ember.alpha * 255f)));

            paint.setColor(ember.color);
            paint.setAlpha((int) (alpha * 0.35f));
            float glowSize = ember.size * 2.8f;
            canvas.drawCircle(ember.x, ember.y, glowSize * 0.5f, paint);

            paint.setColor(Color.WHITE);
            paint.setAlpha(alpha);
            canvas.drawCircle(ember.x, ember.y, ember.size * 0.5f, paint);
        }

        postInvalidateDelayed(16);
    }
}
