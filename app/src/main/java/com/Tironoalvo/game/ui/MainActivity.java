package com.Tironoalvo.game.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.Tironoalvo.game.game.GameSurface;
import com.Tironoalvo.game.input.JoystickView;

public class MainActivity extends Activity {
    // Caminho reservado para a futura persistência local. Nenhum arquivo é criado nesta versão.
    private static final String USERS_FILE = "/storage/emulated/0/users.json";
    private FrameLayout root;
    private GameSurface game;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        enableImmersiveFullscreen();
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams attrs = getWindow().getAttributes();
            attrs.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(attrs);
        }

        root = new FrameLayout(this);
        setContentView(root);
        showAuthenticationScreen();
    }

    private void enableImmersiveFullscreen() {
        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        final int flags = View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        window.getDecorView().setSystemUiVisibility(flags);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) enableImmersiveFullscreen();
    }

    private void showAuthenticationScreen() {
        root.removeAllViews();
        root.setBackgroundColor(0xFF101820);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(28), dp(22), dp(28), dp(22));
        panel.setBackgroundColor(0xFF1B2935);

        TextView title = new TextView(this);
        title.setText("Tiro no Alvo");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(28);
        title.setGravity(Gravity.CENTER);
        panel.addView(title, matchWrap());

        TextView subtitle = new TextView(this);
        subtitle.setText("Acesse sua conta ou crie um cadastro");
        subtitle.setTextColor(0xFFB8C7D1);
        subtitle.setTextSize(14);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subParams = matchWrap();
        subParams.topMargin = dp(8);
        subParams.bottomMargin = dp(22);
        panel.addView(subtitle, subParams);

        final EditText username = field("Usuário");
        final EditText password = field("Senha");
        final EditText confirmPassword = field("Confirmar senha");
        confirmPassword.setVisibility(View.GONE);
        panel.addView(username, fieldParams());
        panel.addView(password, fieldParams());
        panel.addView(confirmPassword, fieldParams());

        final Button modeButton = new Button(this);
        modeButton.setText("Criar cadastro");
        panel.addView(modeButton, matchWrap());

        final Button submit = new Button(this);
        submit.setText("Entrar");
        LinearLayout.LayoutParams submitParams = matchWrap();
        submitParams.topMargin = dp(10);
        panel.addView(submit, submitParams);

        TextView storageInfo = new TextView(this);
        storageInfo.setText("Cadastro local planejado: " + USERS_FILE
                + "\nLogin e cadastro ainda não estão ativos.");
        storageInfo.setTextColor(0xFF9FB0BC);
        storageInfo.setTextSize(11);
        storageInfo.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams infoParams = matchWrap();
        infoParams.topMargin = dp(12);
        panel.addView(storageInfo, infoParams);

        final boolean[] registering = {false};
        modeButton.setOnClickListener(v -> {
            registering[0] = !registering[0];
            confirmPassword.setVisibility(registering[0] ? View.VISIBLE : View.GONE);
            modeButton.setText(registering[0] ? "Já tenho uma conta" : "Criar cadastro");
            submit.setText(registering[0] ? "Cadastrar" : "Entrar");
        });
        submit.setOnClickListener(v ->
                Toast.makeText(this, "Login/cadastro ainda não está disponível.", Toast.LENGTH_SHORT).show());

        Button demo = new Button(this);
        demo.setText("Abrir jogo (teste)");
        LinearLayout.LayoutParams demoParams = matchWrap();
        demoParams.topMargin = dp(8);
        panel.addView(demo, demoParams);
        demo.setOnClickListener(v -> showGameScreen());

        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                dp(390), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        panelParams.leftMargin = dp(18);
        panelParams.rightMargin = dp(18);
        root.addView(panel, panelParams);
        addConfigButton();
    }

    private EditText field(String hint) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setHint(hint);
        if (hint.toLowerCase().contains("senha")) {
            edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        edit.setTextColor(0xFFFFFFFF);
        edit.setHintTextColor(0xFF9FB0BC);
        edit.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF8EA6B7));
        return edit;
    }

    private LinearLayout.LayoutParams fieldParams() {
        LinearLayout.LayoutParams p = matchWrap();
        p.topMargin = dp(5);
        return p;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private void showGameScreen() {
        root.removeAllViews();
        root.setBackgroundColor(0xFF000000);
        game = new GameSurface(this);
        root.addView(game, new FrameLayout.LayoutParams(-1, -1));

        JoystickView joystick = new JoystickView(this);
        FrameLayout.LayoutParams controls = new FrameLayout.LayoutParams(
                dp(170), dp(170), Gravity.BOTTOM | Gravity.LEFT);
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
        addConfigButton();
    }

    private void addConfigButton() {
        TextView config = new TextView(this);
        config.setText("\u2699");
        config.setTextColor(0xFFFFFFFF);
        config.setTextSize(27);
        config.setGravity(Gravity.CENTER);
        config.setBackgroundColor(0x88304050);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(48), dp(48),
                Gravity.TOP | Gravity.RIGHT);
        p.topMargin = dp(8);
        p.rightMargin = dp(8);
        root.addView(config, p);
        config.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Configurações")
                .setMessage("As configurações serão implementadas posteriormente.")
                .setPositiveButton("OK", null)
                .show());
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override protected void onResume() {
        super.onResume();
        if (game != null) game.onResume();
        enableImmersiveFullscreen();
    }

    @Override protected void onPause() {
        if (game != null) game.onPause();
        super.onPause();
    }
}
