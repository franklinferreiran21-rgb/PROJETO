package com.franklin.projeto.ui;

import android.app.Activity;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import com.franklin.projeto.game.GameSurface;
import com.franklin.projeto.input.JoystickView;

public class MainActivity extends Activity {
    private GameSurface game;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);

        FrameLayout root = new FrameLayout(this);
        game = new GameSurface(this);
        root.addView(game);

        JoystickView joystick = new JoystickView(this);
        FrameLayout.LayoutParams controls = new FrameLayout.LayoutParams(
                dp(170), dp(170), android.view.Gravity.BOTTOM | android.view.Gravity.LEFT);
        controls.leftMargin = dp(24);
        controls.bottomMargin = dp(24);
        root.addView(joystick, controls);
        joystick.setListener((x, y) -> game.setMovement(x, y));

        game.setOnTouchListener(new View.OnTouchListener() {
            float lastX, lastY;
            boolean tracking;
            @Override public boolean onTouch(View view, MotionEvent event) {
                float x = event.getX(), y = event.getY();
                if (x < view.getWidth() * 0.42f) return false;
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    lastX = x; lastY = y; tracking = true; return true;
                }
                if (event.getAction() == MotionEvent.ACTION_MOVE && tracking) {
                    game.look(x - lastX, y - lastY);
                    lastX = x; lastY = y; return true;
                }
                if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    tracking = false; return true;
                }
                return tracking;
            }
        });
        setContentView(root);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override protected void onResume() { super.onResume(); if (game != null) game.onResume(); }
    @Override protected void onPause() { if (game != null) game.onPause(); super.onPause(); }
}
