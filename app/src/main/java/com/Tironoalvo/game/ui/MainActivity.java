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
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import java.util.concurrent.Executor;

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
    private static final String GOOGLE_WEB_CLIENT_ID =
            "842770173252-od00acupo6o5m4g6liiaasgd7qgqksh6.apps.googleusercontent.com";
    private CredentialManager credentialManager;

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
        root.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(24), dp(24), dp(24), dp(24));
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
        titleParams.topMargin = dp(14);
        card.addView(title, titleParams);

        TextView subtitle = new TextView(this);
        subtitle.setText("Entre com sua conta Google");
        subtitle.setTextColor(muted);
        subtitle.setTextSize(13);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = dp(6);
        subtitleParams.bottomMargin = dp(20);
        card.addView(subtitle, subtitleParams);

        Button googleButton = actionButton("Continuar com Google", true);
        card.addView(googleButton, new LinearLayout.LayoutParams(-1, dp(50)));
        googleButton.setOnClickListener(v -> beginGoogleSignIn(googleButton));

        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        cardParams.leftMargin = dp(24);
        cardParams.rightMargin = dp(24);
        root.addView(card, cardParams);
        addConfigButton();
    }

    private void beginGoogleSignIn(Button button) {
        button.setEnabled(false);
        button.setText("Conectando ao Google...");
        try {
            if (credentialManager == null) credentialManager = CredentialManager.create(this);
            GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                    .setServerClientId(GOOGLE_WEB_CLIENT_ID)
                    .setFilterByAuthorizedAccounts(false)
                    .setAutoSelectEnabled(false)
                    .build();
            GetCredentialRequest request = new GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build();
            Executor mainExecutor = command -> runOnUiThread(command);
            credentialManager.getCredentialAsync(
                    this, request, new android.os.CancellationSignal(), mainExecutor,
                    new androidx.credentials.CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                        @Override public void onResult(GetCredentialResponse response) {
                            Credential credential = response.getCredential();
                            if (credential instanceof CustomCredential
                                    && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                                    .equals(((CustomCredential) credential).getType())) {
                                try {
                                    GoogleIdTokenCredential googleCredential =
                                            GoogleIdTokenCredential.createFrom(
                                                    ((CustomCredential) credential).getData());
                                    sendGoogleToken(googleCredential.getIdToken(), button);
                                } catch (Exception parseError) {
                                    restoreGoogleButton(button, "Não foi possível ler a conta Google.");
                                }
                            } else {
                                restoreGoogleButton(button, "Tipo de credencial Google não reconhecido.");
                            }
                        }

                        @Override public void onError(GetCredentialException error) {
                            restoreGoogleButton(button, "Login Google cancelado ou indisponível.");
                        }
                    });
        } catch (Exception error) {
            restoreGoogleButton(button, "Não foi possível iniciar o login Google.");
        }
    }

    private void sendGoogleToken(String idToken, Button button) {
        AuthClient.authenticateGoogle(idToken, new AuthClient.Callback() {
            @Override public void onSuccess(String token) {
                try {
                    SessionStore.save(MainActivity.this, token);
                    Toast.makeText(MainActivity.this, "Conta Google conectada.", Toast.LENGTH_SHORT).show();
                    showGameScreen();
                } catch (Exception storageError) {
                    restoreGoogleButton(button, "Não foi possível proteger a sessão neste aparelho.");
                }
            }

            @Override public void onError(String message) {
                restoreGoogleButton(button, message);
            }
        });
    }

    private void restoreGoogleButton(Button button, String message) {
        button.setEnabled(true);
        button.setText("Continuar com Google");
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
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
