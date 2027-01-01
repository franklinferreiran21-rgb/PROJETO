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

/** Natural-looking, lightweight glowing embers for the lobby and profile screens. */
public class FireParticlesView extends View {
    private static class Ember {
        float x, y, vx, vy, size, age, lifetime, phase, alpha;
        int color;

        Ember(float x, float y, float vx, float vy, float size,
              float lifetime, float phase, int color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.size = size;
            this.lifetime = lifetime;
            this.phase = phase;
            this.color = color;
        }
    }

    private final List<Ember> embers = new ArrayList<>();
    private final Random random = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean running;
    private int frame;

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
        embers.clear();
        super.onDetachedFromWindow();
    }

    private void spawnEmber() {
        if (getWidth() <= 0 || getHeight() <= 0 || embers.size() >= 55) return;

        // Small sparks rise from the lower part of the scene, with irregular spacing.
        float startX = random.nextFloat() * getWidth();
        float startY = getHeight() * (0.78f + random.nextFloat() * 0.22f);
        float size = 0.8f + random.nextFloat() * 1.8f;
        float vy = -(0.65f + random.nextFloat() * 1.35f);
        float vx = (random.nextFloat() - 0.5f) * 0.65f;
        float lifetime = 75f + random.nextFloat() * 95f;
        int color;
        int choice = random.nextInt(5);
        if (choice == 0) color = Color.rgb(255, 205, 105);
        else if (choice < 3) color = Color.rgb(255, 151, 48);
        else color = Color.rgb(255, 105, 25);

        embers.add(new Ember(startX, startY, vx, vy, size, lifetime,
                random.nextFloat() * 6.28f, color));
    }

    private void updateEmbers() {
        Iterator<Ember> iterator = embers.iterator();
        while (iterator.hasNext()) {
            Ember ember = iterator.next();
            ember.age += 1f;
            float progress = ember.age / ember.lifetime;

            // Gentle sideways turbulence and a slight loss of lift as sparks cool.
            ember.vx += (float) Math.sin(ember.phase + ember.age * 0.075f) * 0.012f;
            ember.vx *= 0.995f;
            ember.vy += 0.006f;
            ember.x += ember.vx + (float) Math.sin(ember.phase + ember.age * 0.035f) * 0.22f;
            ember.y += ember.vy;

            float fadeIn = Math.min(1f, ember.age / 9f);
            float fadeOut = Math.max(0f, 1f - progress);
            ember.alpha = Math.min(fadeIn, fadeOut * 1.7f);

            if (progress >= 1f || ember.y < -8f
                    || ember.x < -12f || ember.x > getWidth() + 12f) {
                iterator.remove();
            }
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!running) return;

        frame++;
        // Average emission is intentionally low: sparks should complement, not cover, the art.
        if (frame % 3 == 0 && random.nextFloat() < 0.82f) spawnEmber();
        updateEmbers();

        for (Ember ember : embers) {
            int alpha = Math.max(0, Math.min(255, (int) (ember.alpha * 150f)));
            float pulse = 0.88f + 0.12f
                    * (float) Math.sin(ember.phase + ember.age * 0.12f);
            float radius = ember.size * pulse;

            // Soft amber halo, then a small warm core (never a stark white dot).
            paint.setColor(ember.color);
            paint.setAlpha((int) (alpha * 0.22f));
            canvas.drawCircle(ember.x, ember.y, radius * 2.5f, paint);

            paint.setAlpha((int) (alpha * 0.78f));
            canvas.drawCircle(ember.x, ember.y, radius, paint);

            paint.setColor(Color.rgb(255, 220, 150));
            paint.setAlpha((int) (alpha * 0.48f));
            canvas.drawCircle(ember.x, ember.y, Math.max(0.45f, radius * 0.35f), paint);
        }

        postInvalidateDelayed(16);
    }
}
