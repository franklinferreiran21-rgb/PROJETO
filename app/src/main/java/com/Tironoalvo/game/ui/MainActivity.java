package com.Tironoalvo.game.ui;

import android.app.Activity;
import android.app.Dialog;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.Tironoalvo.game.auth.AuthClient;
import com.Tironoalvo.game.auth.SessionStore;
import com.Tironoalvo.game.game.GameSurface;
import com.Tironoalvo.game.input.JoystickView;

public class MainActivity extends Activity {
    private FrameLayout root;
    private GameSurface game;
    private int white = Color.WHITE;
    private int muted = 0xFF9FB0BF;
    private int accent = 0xFF56B4E9;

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
        try {
            String savedToken = SessionStore.read(this);
            if (savedToken != null) {
                AuthClient.verifySession(savedToken, new AuthClient.Callback() {
                    @Override public void onSuccess(String token) {
                        showGameScreen();
                    }

                    @Override public void onError(String message) {
                        if ("SESSION_INVALID".equals(message)) {
                            SessionStore.clear(MainActivity.this);
                        } else {
                            Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        } catch (Exception invalidStoredSession) {
            SessionStore.clear(this);
        }
    }

    private void enableImmersiveFullscreen() {
        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        window.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) enableImmersiveFullscreen();
    }

    private void showAuthenticationScreen() {
        root.removeAllViews();
        // A tela de login fica transparente para funcionar como uma camada de interface.
        root.setBackgroundColor(Color.TRANSPARENT);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setBackgroundColor(Color.TRANSPARENT);
        scroll.setPadding(dp(18), dp(12), dp(18), dp(12));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(16), dp(22), dp(16));
        card.setBackground(rounded(0xB21C2B38, 22, 0xAA718796, 1));
        card.setElevation(dp(10));

        TextView logo = new TextView(this);
        logo.setText("TA");
        logo.setTextColor(white);
        logo.setTextSize(20);
        logo.setTypeface(Typeface.DEFAULT_BOLD);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(rounded(0xFF287DA8, 18, 0xFF56B4E9, 1));
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(dp(54), dp(54));
        logoParams.gravity = Gravity.CENTER_HORIZONTAL;
        card.addView(logo, logoParams);

        TextView title = new TextView(this);
        title.setText("Tiro no Alvo");
        title.setTextColor(white);
        title.setTextSize(25);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = matchWrap();
        titleParams.topMargin = dp(12);
        card.addView(title, titleParams);

        TextView subtitle = new TextView(this);
        subtitle.setText("Entre para continuar sua jornada");
        subtitle.setTextColor(muted);
        subtitle.setTextSize(13);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = dp(5);
        subtitleParams.bottomMargin = dp(12);
        card.addView(subtitle, subtitleParams);

        final EditText username = field("Nome de usuário", false);
        final EditText password = field("Senha", true);
        final EditText confirmPassword = field("Confirme sua senha", true);
        confirmPassword.setVisibility(View.GONE);
        card.addView(label("USUÁRIO"));
        card.addView(username, fieldParams());
        card.addView(label("SENHA"));
        card.addView(password, fieldParams());
        card.addView(label("CONFIRMAÇÃO"));
        card.addView(confirmPassword, fieldParams());

        final Button submit = actionButton("Entrar", true);
        LinearLayout.LayoutParams submitParams = matchWrap();
        submitParams.topMargin = dp(12);
        card.addView(submit, submitParams);

        final TextView mode = new TextView(this);
        mode.setText("Não tem uma conta?  Criar cadastro");
        mode.setTextColor(accent);
        mode.setTextSize(13);
        mode.setGravity(Gravity.CENTER);
        mode.setPadding(0, dp(16), 0, dp(8));
        card.addView(mode, matchWrap());

        final boolean[] registering = {false};
        mode.setOnClickListener(v -> {
            registering[0] = !registering[0];
            confirmPassword.setVisibility(registering[0] ? View.VISIBLE : View.GONE);
            submit.setText(registering[0] ? "Criar conta" : "Entrar");
            mode.setText(registering[0]
                    ? "Já tem uma conta?  Entrar"
                    : "Não tem uma conta?  Criar cadastro");
        });
        submit.setOnClickListener(v -> {
            String userValue = username.getText().toString().trim();
            String passwordValue = password.getText().toString();
            if (registering[0] && !passwordValue.equals(confirmPassword.getText().toString())) {
                Toast.makeText(this, "As senhas não coincidem.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (userValue.length() < 3 || userValue.length() > 24) {
                Toast.makeText(this, "O usuário deve ter de 3 a 24 caracteres.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (registering[0] && passwordValue.length() < 10) {
                Toast.makeText(this, "A senha deve ter pelo menos 10 caracteres.", Toast.LENGTH_SHORT).show();
                return;
            }
            submit.setEnabled(false);
            submit.setText("Conectando...");
            AuthClient.authenticate(registering[0], userValue, passwordValue,
                    new AuthClient.Callback() {
                @Override public void onSuccess(String token) {
                    try {
                        SessionStore.save(MainActivity.this, token);
                        submit.setEnabled(true);
                        Toast.makeText(MainActivity.this, "Autenticação concluída.", Toast.LENGTH_SHORT).show();
                        showGameScreen();
                    } catch (Exception storageError) {
                        submit.setEnabled(true);
                        submit.setText(registering[0] ? "Criar conta" : "Entrar");
                        Toast.makeText(MainActivity.this,
                                "Não foi possível proteger a sessão neste aparelho.", Toast.LENGTH_LONG).show();
                    }
                }

                @Override public void onError(String message) {
                    submit.setEnabled(true);
                    submit.setText(registering[0] ? "Criar conta" : "Entrar");
                    Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                }
            });
        });

        // O ScrollView ocupa a tela inteira: em aparelhos baixos o conteúdo rola
        // dentro da área disponível, em vez de ultrapassar os limites da tela.
        scroll.addView(card, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams scrollParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        root.addView(scroll, scrollParams);
        addConfigButton();
    }

    private TextView label(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(0xFFB9C9D4);
        view.setTextSize(10);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams p = matchWrap();
        p.topMargin = dp(10);
        view.setLayoutParams(p);
        return view;
    }

    private EditText field(String hint, boolean secret) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setTextSize(14);
        edit.setPadding(dp(14), 0, dp(14), 0);
        edit.setHint(hint);
        edit.setHintTextColor(0xFF7F929F);
        edit.setTextColor(white);
        if (secret) edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        edit.setBackground(rounded(0x9914212B, 10, 0xAA718796, 1));
        return edit;
    }

    private Button actionButton(String text, boolean primary) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setTextColor(white);
        button.setMinHeight(dp(48));
        button.setPadding(dp(12), 0, dp(12), 0);
        button.setBackground(rounded(primary ? 0xFF287DA8 : 0xFF263946,
                12, primary ? 0xFF56B4E9 : 0xFF425766, 1));
        return button;
    }

    private GradientDrawable rounded(int color, int radius, int strokeColor, int strokeWidth) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (strokeWidth > 0) drawable.setStroke(dp(strokeWidth), strokeColor);
        return drawable;
    }

    private LinearLayout.LayoutParams fieldParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(48));
        p.topMargin = dp(6);
        return p;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    private void showGameScreen() {
        root.removeAllViews();
        root.setBackgroundColor(Color.BLACK);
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
                if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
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
        config.setTextColor(white);
        config.setTextSize(25);
        config.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0xCC263946);
        circle.setStroke(dp(1), 0xFF718796);
        config.setBackground(circle);
        config.setElevation(dp(5));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(48), dp(48),
                Gravity.TOP | Gravity.RIGHT);
        p.topMargin = dp(10);
        p.rightMargin = dp(10);
        root.addView(config, p);
        config.setOnClickListener(v -> showEmptyConfigPopup());
    }

    private void showEmptyConfigPopup() {
        final Dialog dialog = new Dialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(20), dp(18), dp(20), dp(18));
        panel.setBackground(rounded(0xFF1B2935, 20, 0xFF526B7A, 1));

        TextView heading = new TextView(this);
        heading.setText("Configurações");
        heading.setTextColor(white);
        heading.setTextSize(18);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        panel.addView(heading, matchWrap());

        try {
            String token = SessionStore.read(this);
            if (token != null) {
                Button logout = actionButton("Sair da conta", true);
                LinearLayout.LayoutParams logoutParams = matchWrap();
                logoutParams.topMargin = dp(18);
                panel.addView(logout, logoutParams);
                logout.setOnClickListener(v -> {
                    logout.setEnabled(false);
                    AuthClient.logout(token, () -> {
                        SessionStore.clear(MainActivity.this);
                        dialog.dismiss();
                        showAuthenticationScreen();
                    });
                });
            }
        } catch (Exception ignored) {
            SessionStore.clear(this);
        }

        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(panel);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams attrs = window.getAttributes();
            attrs.width = dp(280);
            attrs.height = dp(190);
            attrs.gravity = Gravity.CENTER;
            attrs.dimAmount = 0.62f;
            window.setAttributes(attrs);
        }
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(dp(280), dp(190));
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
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
