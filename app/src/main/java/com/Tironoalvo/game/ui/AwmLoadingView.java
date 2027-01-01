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
        float d = getResources().getDisplayMetrics().density;
        float a = (float) Math.sin(flamePhase) * d * 2.5f;
        float b = (float) Math.cos(flamePhase * 1.35f) * d * 2.5f;

        // Chama principal: três línguas alongadas, como o desenho de referência.
        Path flame = new Path();
        flame.moveTo(x + d, y - d * 9);
        flame.cubicTo(x - length * .24f, y - d * 17 + a,
                x - length * .58f, y - d * 5 + b,
                x - length, y - d * 8 + a);
        flame.cubicTo(x - length * .78f, y - d * 1,
                x - length * .57f, y - d * 1,
                x - length * .42f, y);
        flame.cubicTo(x - length * .68f, y + d * 3 + b,
                x - length * .83f, y + d * 8 + a,
                x - length * 1.08f, y + d * 7);
        flame.cubicTo(x - length * .73f, y + d * 15 - b,
                x - length * .32f, y + d * 13 + a,
                x + d, y + d * 9);
        flame.close();

        Path upperTongue = new Path();
        upperTongue.moveTo(x - length * .12f, y - d * 5);
        upperTongue.cubicTo(x - length * .48f, y - d * 15 + b,
                x - length * .72f, y - d * 12 + a,
                x - length * .88f, y - d * 13);
        upperTongue.cubicTo(x - length * .70f, y - d * 4,
                x - length * .42f, y - d * 2,
                x - length * .12f, y - d * 5);
        upperTongue.close();

        Path lowerTongue = new Path();
        lowerTongue.moveTo(x - length * .12f, y + d * 5);
        lowerTongue.cubicTo(x - length * .43f, y + d * 13 + a,
                x - length * .67f, y + d * 12 - b,
                x - length * .91f, y + d * 13);
        lowerTongue.cubicTo(x - length * .68f, y + d * 4,
                x - length * .40f, y + d * 3,
                x - length * .12f, y + d * 5);
        lowerTongue.close();

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        canvas.drawPath(flame, paint);
        canvas.drawPath(upperTongue, paint);
        canvas.drawPath(lowerTongue, paint);
    }

    private void drawBullet(Canvas canvas, float x, float y) {
        float d = getResources().getDisplayMetrics().density;
        Path body = new Path();

        // Corpo cilíndrico, ombro e ogiva pontiaguda.
        body.moveTo(x, y - d * 9);
        body.lineTo(x + d * 5, y - d * 9);
        body.lineTo(x + d * 5, y - d * 7);
        body.lineTo(x + d * 9, y - d * 7);
        body.lineTo(x + d * 9, y - d * 9);
        body.lineTo(x + d * 43, y - d * 9);
        body.cubicTo(x + d * 49, y - d * 9, x + d * 52, y - d * 6,
                x + d * 57, y - d * 5);
        body.lineTo(x + d * 63, y - d * 4);
        body.quadTo(x + d * 72, y - d * 2, x + d * 79, y);
        body.quadTo(x + d * 72, y + d * 2, x + d * 63, y + d * 4);
        body.lineTo(x + d * 57, y + d * 5);
        body.cubicTo(x + d * 52, y + d * 6, x + d * 49, y + d * 9,
                x + d * 43, y + d * 9);
        body.lineTo(x + d * 9, y + d * 9);
        body.lineTo(x + d * 9, y + d * 7);
        body.lineTo(x + d * 5, y + d * 7);
        body.lineTo(x + d * 5, y + d * 9);
        body.lineTo(x, y + d * 9);
        body.close();

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        canvas.drawPath(body, paint);

        // Sulcos da base e friso do estojo, preservando o acabamento branco.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, d * 1.1f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(Color.LTGRAY);
        canvas.drawLine(x + d * 7, y - d * 6, x + d * 7, y + d * 6, paint);
        canvas.drawLine(x + d * 12, y - d * 8, x + d * 12, y + d * 8, paint);
        canvas.drawLine(x + d * 44, y - d * 8, x + d * 44, y + d * 8, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
    }
}
