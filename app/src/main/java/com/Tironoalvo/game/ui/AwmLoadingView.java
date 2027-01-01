package com.Tironoalvo.game.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Animação de carregamento com projétil AWM e partículas de fogo. */
public class AwmLoadingView extends View {
    private static final class Particle {
        float x, y, vx, vy, size, life, maxLife;
        Particle(float x, float y, float vx, float vy, float size, float life) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.size = size; this.life = life; this.maxLife = life;
        }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Particle> particles = new ArrayList<>();
    private final Random random = new Random();
    private volatile float progress;
    private float flamePhase;
    private long lastFrame;

    /** Define o progresso real informado pelas etapas do carregamento. */
    public void setProgress(float value) {
        progress = Math.max(0f, Math.min(100f, value));
        postInvalidateOnAnimation();
    }

    public AwmLoadingView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        lastFrame = 0;
        postInvalidateOnAnimation();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
    }

    private void updateAnimation(float trackStart, float trackWidth, float centerY) {
        long now = android.os.SystemClock.uptimeMillis();
        if (lastFrame == 0) lastFrame = now;
        float delta = Math.min(32f, Math.max(0f, now - lastFrame));
        lastFrame = now;

        flamePhase += delta * 0.015f;

        float bulletTip = trackStart + trackWidth * (progress / 100f);
        float bulletRear = bulletTip - dp(78);
        if (progress > 2f && progress < 100f) {
            for (int i = 0; i < 3; i++) {
                float px = bulletRear - random.nextFloat() * dp(8);
                float py = centerY + (random.nextFloat() - 0.5f) * dp(14);
                particles.add(new Particle(px, py,
                        -dp(1.5f + random.nextFloat() * 2.5f),
                        dp((random.nextFloat() - 0.5f) * 0.8f),
                        dp(4f + random.nextFloat() * 7f),
                        15f + random.nextInt(15)));
            }
        }

        Iterator<Particle> iterator = particles.iterator();
        while (iterator.hasNext()) {
            Particle p = iterator.next();
            p.x += p.vx * (delta / 16f);
            p.y += p.vy * (delta / 16f);
            p.life -= delta / 16f;
            if (p.life <= 0 || p.x < trackStart) iterator.remove();
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float trackWidth = Math.min(dp(520), Math.max(dp(150), getWidth() - dp(112)));
        float totalWidth = trackWidth + dp(90);
        float trackStart = Math.max(dp(8), (getWidth() - totalWidth) / 2f);
        float trackTop = (getHeight() - dp(22)) / 2f;
        float centerY = getHeight() / 2f;
        float trackHeight = dp(22);
        updateAnimation(trackStart, trackWidth, centerY);

        // Trilha da barra.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(2.5f));
        paint.setColor(Color.WHITE);
        canvas.drawRect(trackStart, trackTop, trackStart + trackWidth,
                trackTop + trackHeight, paint);

        float tip = trackStart + trackWidth * (progress / 100f);
        float bulletWidth = dp(78);
        float bulletRear = tip - bulletWidth;

        // Rastro preenchido atrás do projétil.
        paint.setStyle(Paint.Style.FILL);
        if (bulletRear > trackStart + dp(4)) {
            canvas.drawRect(trackStart + dp(4), trackTop + dp(5),
                    bulletRear, trackTop + trackHeight - dp(5), paint);
            drawFlame(canvas, bulletRear, centerY,
                    Math.min(dp(45), bulletRear - trackStart - dp(4)));
        }

        // Partículas claras que saem da chama.
        for (Particle p : particles) {
            float alpha = Math.max(0f, Math.min(1f, p.life / p.maxLife));
            paint.setColor(Color.argb((int) (alpha * 230), 255, 255, 255));
            float radius = p.size * alpha;
            canvas.drawCircle(p.x, p.y, radius / 2f, paint);
        }

        // Projétil recortado dentro da região da barra.
        if (progress > 0f) {
            int save = canvas.save();
            canvas.clipRect(trackStart, trackTop - dp(15),
                    trackStart + trackWidth + dp(15), trackTop + trackHeight + dp(15));
            paint.setColor(Color.WHITE);
            drawBullet(canvas, bulletRear, centerY);
            canvas.restoreToCount(save);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setTextSize(dp(20));
        paint.setTypeface(android.graphics.Typeface.create(
                "sans-serif", android.graphics.Typeface.BOLD));
        paint.setTextAlign(Paint.Align.LEFT);
        String percent = Math.round(progress) + "%";
        canvas.drawText(percent, trackStart + trackWidth + dp(16),
                centerY - (paint.ascent() + paint.descent()) / 2f, paint);

        if (isAttachedToWindow()) postInvalidateDelayed(16);
    }

    private void drawFlame(Canvas canvas, float x, float y, float length) {
        if (length <= 0) return;
        float wave1 = (float) Math.sin(flamePhase) * dp(4);
        float wave2 = (float) Math.cos(flamePhase * 1.3f) * dp(4);
        Path flame = new Path();
        flame.moveTo(x + dp(2), y - dp(11));
        flame.cubicTo(x - length * 0.4f, y - dp(16) + wave1,
                x - length * 0.7f, y - dp(4) - wave2,
                x - length, y - dp(8) + wave1);
        flame.lineTo(x - length * 0.65f, y);
        flame.lineTo(x - length * 1.1f, y + dp(7) + wave2);
        flame.cubicTo(x - length * 0.6f, y + dp(15) - wave1,
                x - length * 0.3f, y + dp(12) + wave2,
                x + dp(2), y + dp(11));
        flame.close();
        paint.setColor(Color.WHITE);
        canvas.drawPath(flame, paint);
    }

    private void drawBullet(Canvas canvas, float x, float y) {
        float d = getResources().getDisplayMetrics().density;
        Path bullet = new Path();
        bullet.moveTo(x, y - 10*d);
        bullet.lineTo(x + 4*d, y - 10*d);
        bullet.lineTo(x + 4*d, y - 8*d);
        bullet.lineTo(x + 7*d, y - 8*d);
        bullet.lineTo(x + 7*d, y - 10*d);
        bullet.lineTo(x + 40*d, y - 10*d);
        bullet.lineTo(x + 48*d, y - 6.5f*d);
        bullet.lineTo(x + 54*d, y - 6.5f*d);
        bullet.quadTo(x + 68*d, y - 6.5f*d, x + 78*d, y);
        bullet.quadTo(x + 68*d, y + 6.5f*d, x + 54*d, y + 6.5f*d);
        bullet.lineTo(x + 48*d, y + 6.5f*d);
        bullet.lineTo(x + 40*d, y + 10*d);
        bullet.lineTo(x + 7*d, y + 10*d);
        bullet.lineTo(x + 7*d, y + 8*d);
        bullet.lineTo(x + 4*d, y + 8*d);
        bullet.lineTo(x + 4*d, y + 10*d);
        bullet.lineTo(x, y + 10*d);
        bullet.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        canvas.drawPath(bullet, paint);
    }
}
