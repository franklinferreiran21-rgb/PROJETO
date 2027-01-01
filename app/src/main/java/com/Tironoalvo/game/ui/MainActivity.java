package com.Tironoalvo.game.ui;

import com.Tironoalvo.game.R;

import android.app.Activity;
import android.app.Dialog;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.text.InputFilter;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.net.Uri;
import java.net.HttpURLConnection;
import java.net.URL;
import android.widget.FrameLayout;
import android.widget.ImageView;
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
import java.io.InputStream;

import com.Tironoalvo.game.auth.AuthClient;
import com.Tironoalvo.game.auth.EconomyClient;
import com.Tironoalvo.game.auth.SessionStore;
import com.Tironoalvo.game.game.GameSurface;
import com.Tironoalvo.game.input.JoystickView;

public class MainActivity extends Activity {
    private FrameLayout root;
    private GameSurface game;
    private int white = Color.WHITE;
    private static final String GOOGLE_WEB_CLIENT_ID =
            "842770173252-od00acupo6o5m4g6liiaasgd7qgqksh6.apps.googleusercontent.com";
    private CredentialManager credentialManager;
    // Local UI gate: only a successful server profile check can unlock gameplay.
    private boolean accessGranted = false;
    private String playerNickname = "Jogador";
    private String playerGameId = "";
    private String googleProfilePhotoUrl = "";
    private String activeSessionToken = "";
    private TextView moneyBalanceView;
    private TextView diamondBalanceView;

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

        try {
            String savedToken = SessionStore.read(this);
            if (savedToken != null) {
                showLoadingScreen("Verificando sua conta...", null, 10f);
                verifyStoredSession(savedToken);
            } else {
                showAuthenticationScreen();
            }
        } catch (Exception invalidStoredSession) {
            SessionStore.clear(this);
            showAuthenticationScreen();
        }
    }

    private void verifyStoredSession(String token) {
        showLoadingScreen("Verificando sua conta...", null, 10f);
        AuthClient.verifySession(token, new AuthClient.Callback() {
            @Override public void onSuccess(String verifiedToken) {
                showLoadingScreen("Sessão validada. Carregando perfil...", null, 55f);
                loadPlayerProfile(verifiedToken);
            }

            @Override public void onError(String message) {
                if ("SESSION_INVALID".equals(message)) {
                    SessionStore.clear(MainActivity.this);
                    showAuthenticationScreen();
                } else {
                    showLoadingScreen(message, () -> verifyStoredSession(token), 10f);
                }
            }
        });
    }

    private void showLoadingScreen(String message, Runnable retryAction, float progressValue) {
        if (root == null) return;
        root.removeAllViews();
        root.setBackgroundColor(Color.BLACK);

        ImageView background = new ImageView(this);
        background.setScaleType(ImageView.ScaleType.CENTER_CROP);
        try (InputStream stream = getAssets().open("loading.jpg")) {
            background.setImageBitmap(BitmapFactory.decodeStream(stream));
        } catch (Exception imageError) {
            background.setBackgroundColor(Color.BLACK);
        }
        root.addView(background, new FrameLayout.LayoutParams(-1, -1));

        View shade = new View(this);
        shade.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { 0x00000000, 0x66000000, 0xE8000000 }));
        FrameLayout.LayoutParams shadeParams =
                new FrameLayout.LayoutParams(-1, dp(190), Gravity.BOTTOM);
        root.addView(shade, shadeParams);

        LinearLayout loadingPanel = new LinearLayout(this);
        loadingPanel.setOrientation(LinearLayout.VERTICAL);
        loadingPanel.setGravity(Gravity.CENTER);
        loadingPanel.setPadding(dp(24), dp(12), dp(24), dp(22));

        TextView status = new TextView(this);
        status.setText(message == null ? "Carregando..." : message);
        status.setTextColor(Color.WHITE);
        status.setTextSize(14);
        status.setTypeface(Typeface.DEFAULT_BOLD);
        status.setGravity(Gravity.CENTER);
        loadingPanel.addView(status, new LinearLayout.LayoutParams(-1, dp(34)));

        AwmLoadingView awmLoading = new AwmLoadingView(this);
        LinearLayout.LayoutParams animationParams =
                new LinearLayout.LayoutParams(-1, dp(92));
        animationParams.topMargin = dp(4);
        awmLoading.setProgress(progressValue);
        loadingPanel.addView(awmLoading, animationParams);

        if (retryAction != null) {
            Button retry = actionButton("TENTAR NOVAMENTE", true);
            LinearLayout.LayoutParams retryParams =
                    new LinearLayout.LayoutParams(dp(220), dp(48));
            retryParams.topMargin = dp(12);
            loadingPanel.addView(retry, retryParams);
            retry.setOnClickListener(v -> retryAction.run());
        }

        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                -1, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        root.addView(loadingPanel, panelParams);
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
        accessGranted = false;
        root.removeAllViews();
        root.setBackgroundColor(0xFF07111B);

        // Full-screen artwork loaded from app/src/main/assets/loading.jpg.
        ImageView background = new ImageView(this);
        background.setScaleType(ImageView.ScaleType.CENTER_CROP);
        try (InputStream stream = getAssets().open("loading.jpg")) {
            Bitmap bitmap = BitmapFactory.decodeStream(stream);
            background.setImageBitmap(bitmap);
        } catch (Exception imageError) {
            background.setBackgroundColor(0xFF07111B);
        }
        root.addView(background, new FrameLayout.LayoutParams(-1, -1));

        // Subtle dark fade at the bottom keeps the sign-in action readable.
        View bottomShade = new View(this);
        GradientDrawable shade = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { 0x0007111B, 0xB807111B, 0xF507111B });
        bottomShade.setBackground(shade);
        FrameLayout.LayoutParams shadeParams = new FrameLayout.LayoutParams(
                -1, dp(250), Gravity.BOTTOM);
        root.addView(bottomShade, shadeParams);

        TextView prompt = new TextView(this);
        prompt.setText("SUA MISSÃO COMEÇA AQUI");
        prompt.setTextColor(0xFFE7EDF2);
        prompt.setTextSize(11);
        prompt.setLetterSpacing(0.18f);
        prompt.setTypeface(Typeface.DEFAULT_BOLD);
        prompt.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams promptParams = new FrameLayout.LayoutParams(
                -1, dp(24), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        promptParams.bottomMargin = dp(116);
        root.addView(prompt, promptParams);

        Button googleButton = new Button(this);
        googleButton.setText("Continuar com Google");
        googleButton.setAllCaps(false);
        googleButton.setTextSize(16);
        googleButton.setTypeface(Typeface.DEFAULT_BOLD);
        googleButton.setTextColor(0xFF202124);
        googleButton.setGravity(Gravity.CENTER);
        googleButton.setMinHeight(dp(58));
        googleButton.setPadding(dp(22), 0, dp(22), 0);
        googleButton.setCompoundDrawablesWithIntrinsicBounds(
                R.drawable.ic_google_logo, 0, 0, 0);
        googleButton.setCompoundDrawablePadding(dp(14));
        googleButton.setBackground(rounded(0xFFFFFFFF, 15, 0xFFDADCE0, 1));
        googleButton.setElevation(dp(9));
        FrameLayout.LayoutParams buttonParams = new FrameLayout.LayoutParams(
                dp(300), dp(58), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        buttonParams.bottomMargin = dp(42);
        root.addView(googleButton, buttonParams);
        googleButton.setOnClickListener(v -> beginGoogleSignIn(googleButton));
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
                                    Uri photoUri = googleCredential.getProfilePictureUri();
                                    if (photoUri != null) {
                                        googleProfilePhotoUrl = photoUri.toString();
                                        getSharedPreferences("google_profile", MODE_PRIVATE)
                                                .edit().putString("photo_url", googleProfilePhotoUrl).apply();
                                    }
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
        showLoadingScreen("Enviando autenticação ao servidor...", null, 20f);
        AuthClient.authenticateGoogle(idToken, new AuthClient.Callback() {
            @Override public void onSuccess(String token) {
                try {
                    SessionStore.save(MainActivity.this, token);
                    loadPlayerProfile(token);
                } catch (Exception storageError) {
                    restoreGoogleButton(button, "Não foi possível proteger a sessão neste aparelho.");
                }
            }

            @Override public void onError(String message) {
                restoreGoogleButton(button, message);
            }
        });
    }


    private void loadPlayerProfile(String token) {
        activeSessionToken = token;
        showLoadingScreen("Consultando perfil no servidor...", null, 70f);
        AuthClient.getProfile(token, new AuthClient.ProfileCallback() {
            @Override public void onSuccess(String nickname, String gameId) {
                playerNickname = nickname == null ? "" : nickname;
                playerGameId = gameId == null ? "" : gameId;
                if (nickname == null || nickname.trim().isEmpty()) {
                    accessGranted = false;
                    showNicknameScreen(token);
                } else {
                    accessGranted = true;
                    showGameScreen();
                }
            }

            @Override public void onError(String message) {
                if ("SESSION_INVALID".equals(message)) {
                    SessionStore.clear(MainActivity.this);
                    showAuthenticationScreen();
                } else {
                    showLoadingScreen(message, () -> loadPlayerProfile(token), 70f);
                }
            }
        });
    }

    private void showNicknameScreen(String token) {
        root.removeAllViews();
        root.setBackgroundColor(0xFF07111B);

        ImageView background = new ImageView(this);
        background.setScaleType(ImageView.ScaleType.FIT_XY);
        try (InputStream stream = getAssets().open("nickname.jpg")) {
            Bitmap bitmap = BitmapFactory.decodeStream(stream);
            background.setImageBitmap(bitmap);
        } catch (Exception imageError) {
            background.setBackgroundColor(0xFF07111B);
        }
        root.addView(background, new FrameLayout.LayoutParams(-1, -1));

        root.post(() -> {
            if (root.getWidth() == 0 || root.getHeight() == 0) return;
            int width = root.getWidth();
            int height = root.getHeight();
            int left = (int) (width * 0.565f);
            int fieldWidth = (int) (width * 0.29f);

            TextView heading = new TextView(this);
            heading.setText("IDENTIFIQUE-SE");
            heading.setTextColor(0xFFE8F4FA);
            heading.setTextSize(18);
            heading.setLetterSpacing(0.16f);
            heading.setTypeface(Typeface.DEFAULT_BOLD);
            heading.setGravity(Gravity.CENTER);
            FrameLayout.LayoutParams headingParams = new FrameLayout.LayoutParams(
                    fieldWidth, (int) (height * 0.07f), Gravity.TOP | Gravity.LEFT);
            headingParams.leftMargin = left;
            headingParams.topMargin = (int) (height * 0.17f);
            root.addView(heading, headingParams);

            EditText nicknameInput = new EditText(this);
            nicknameInput.setSingleLine(true);
            nicknameInput.setTextSize(17);
            nicknameInput.setTextColor(0xFFFFFFFF);
            nicknameInput.setHintTextColor(0xFF9FB0BF);
            nicknameInput.setHint("Seu nick no jogo");
            nicknameInput.setTypeface(Typeface.DEFAULT_BOLD);
            nicknameInput.setGravity(Gravity.CENTER);
            nicknameInput.setPadding(dp(12), 0, dp(12), 0);
            nicknameInput.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            nicknameInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
            nicknameInput.setFilters(new InputFilter[] { new InputFilter.LengthFilter(16) });
            nicknameInput.setBackground(rounded(0xD9081723, 10, 0xFF56B4E9, 2));
            nicknameInput.setElevation(dp(5));
            FrameLayout.LayoutParams inputParams = new FrameLayout.LayoutParams(
                    fieldWidth, (int) (height * 0.105f), Gravity.TOP | Gravity.LEFT);
            inputParams.leftMargin = left;
            inputParams.topMargin = (int) (height * 0.29f);
            root.addView(nicknameInput, inputParams);

            Button confirmButton = new Button(this);
            confirmButton.setText("CONFIRMAR NICK");
            confirmButton.setAllCaps(false);
            confirmButton.setTextSize(15);
            confirmButton.setTextColor(0xFFFFFFFF);
            confirmButton.setTypeface(Typeface.DEFAULT_BOLD);
            confirmButton.setBackground(rounded(0xFF17658C, 10, 0xFF70C9F2, 2));
            confirmButton.setElevation(dp(7));
            FrameLayout.LayoutParams buttonParams = new FrameLayout.LayoutParams(
                    fieldWidth, (int) (height * 0.105f), Gravity.TOP | Gravity.LEFT);
            buttonParams.leftMargin = left;
            buttonParams.topMargin = (int) (height * 0.51f);
            root.addView(confirmButton, buttonParams);

            Runnable submitNickname = () -> submitNickname(token, nicknameInput, confirmButton);
            confirmButton.setOnClickListener(v -> submitNickname.run());
            nicknameInput.setOnEditorActionListener((view, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    submitNickname.run();
                    return true;
                }
                return false;
            });
            nicknameInput.requestFocus();
        });
    }

    private void submitNickname(String token, EditText input, Button button) {
        String nickname = input.getText().toString().trim();
        if (!nickname.matches("[A-Za-z0-9_]{3,16}")) {
            Toast.makeText(this,
                    "Use de 3 a 16 caracteres: letras, números ou _.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        Object service = getSystemService(Context.INPUT_METHOD_SERVICE);
        if (service instanceof InputMethodManager) {
            ((InputMethodManager) service).hideSoftInputFromWindow(input.getWindowToken(), 0);
        }
        input.setEnabled(false);
        button.setEnabled(false);
        button.setText("VERIFICANDO...");

        AuthClient.saveNickname(token, nickname, new AuthClient.Callback() {
            @Override public void onSuccess(String ignored) {
                accessGranted = true;
                Toast.makeText(MainActivity.this, "Nick registrado.", Toast.LENGTH_SHORT).show();
                try {
                    String savedToken = SessionStore.read(MainActivity.this);
                    if (savedToken != null) loadPlayerProfile(savedToken);
                } catch (Exception profileException) { showAuthenticationScreen(); }
            }

            @Override public void onError(String message) {
                accessGranted = false;
                input.setEnabled(true);
                button.setEnabled(true);
                button.setText("CONFIRMAR NICK");
                input.setError(message);
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void restoreGoogleButton(Button button, String message) {
        showAuthenticationScreen();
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
        button.setBackground(rounded(primary ? Color.WHITE : 0xFF263946,
                12, primary ? 0xFFFFFFFF : 0xFF425766, 1));
        if (primary) button.setTextColor(Color.BLACK);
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
        if (!accessGranted) {
            showAuthenticationScreen();
            Toast.makeText(this, "Faça login com Google para entrar no jogo.", Toast.LENGTH_LONG).show();
            return;
        }

        root.removeAllViews();
        root.setBackgroundColor(0xFF07111B);

        ImageView background = new ImageView(this);
        background.setScaleType(ImageView.ScaleType.CENTER_CROP);
        try (InputStream stream = getAssets().open("lobby_profile.jpg")) {
            background.setImageBitmap(BitmapFactory.decodeStream(stream));
        } catch (Exception imageError) {
            background.setBackgroundColor(0xFF07111B);
        }
        root.addView(background, new FrameLayout.LayoutParams(-1, -1));
        root.addView(new FireParticlesView(this), new FrameLayout.LayoutParams(-1, -1));

        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int playWidth = Math.min(dp(190), Math.max(dp(132), (int) (screenWidth * 0.27f)));

        // Perfil no topo esquerdo.
        ImageView profile = new ImageView(this);
        profile.setImageResource(R.drawable.ic_google_logo);
        profile.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable avatar = new GradientDrawable();
        avatar.setShape(GradientDrawable.OVAL);
        avatar.setColor(Color.WHITE);
        avatar.setStroke(dp(1), 0xFFE5E7EB);
        profile.setBackground(avatar);
        profile.setClipToOutline(true);
        profile.setElevation(dp(4));
        FrameLayout.LayoutParams profileParams = new FrameLayout.LayoutParams(
                dp(46), dp(46), Gravity.TOP | Gravity.LEFT);
        profileParams.leftMargin = dp(12);
        profileParams.topMargin = dp(12);
        root.addView(profile, profileParams);
        profile.setOnClickListener(v -> showPlayerProfile());

        if (googleProfilePhotoUrl == null || googleProfilePhotoUrl.isEmpty()) {
            googleProfilePhotoUrl = getSharedPreferences("google_profile", MODE_PRIVATE)
                    .getString("photo_url", "");
        }
        loadGoogleProfilePhoto(profile);

        // Saldos compactos ao lado da foto.
        LinearLayout balances = new LinearLayout(this);
        balances.setOrientation(LinearLayout.HORIZONTAL);
        balances.setGravity(Gravity.CENTER_VERTICAL);
        balances.setPadding(dp(7), 0, dp(7), 0);
        balances.setBackground(rounded(0xA61B2935, 13, 0x665D7180, 1));
        balances.setElevation(dp(4));
        FrameLayout.LayoutParams balancesParams = new FrameLayout.LayoutParams(
                dp(146), dp(46), Gravity.TOP | Gravity.LEFT);
        balancesParams.leftMargin = dp(66);
        balancesParams.topMargin = dp(12);
        root.addView(balances, balancesParams);

        TextView coins = new TextView(this);
        coins.setText("🪙 —");
        coins.setTextColor(Color.WHITE);
        coins.setTextSize(14);
        coins.setTypeface(Typeface.DEFAULT_BOLD);
        coins.setGravity(Gravity.CENTER);
        moneyBalanceView = coins;
        balances.addView(coins, new LinearLayout.LayoutParams(0, -1, 1));

        View separator = new View(this);
        separator.setBackgroundColor(0x665D7180);
        balances.addView(separator, new LinearLayout.LayoutParams(dp(1), dp(24)));

        TextView diamonds = new TextView(this);
        diamonds.setText("💎 —");
        diamonds.setTextColor(Color.WHITE);
        diamonds.setTextSize(14);
        diamonds.setTypeface(Typeface.DEFAULT_BOLD);
        diamonds.setGravity(Gravity.CENTER);
        diamondBalanceView = diamonds;
        balances.addView(diamonds, new LinearLayout.LayoutParams(0, -1, 1));

        // Configurações: alvo de toque compacto, com tela própria.
        TextView config = new TextView(this);
        config.setText("⚙");
        config.setTextColor(0xFFDCE3E8);
        config.setTextSize(27);
        config.setGravity(Gravity.CENTER);
        config.setBackgroundColor(Color.TRANSPARENT);
        FrameLayout.LayoutParams configParams = new FrameLayout.LayoutParams(
                dp(44), dp(44), Gravity.TOP | Gravity.RIGHT);
        configParams.rightMargin = dp(10);
        configParams.topMargin = dp(10);
        root.addView(config, configParams);
        config.setOnClickListener(v -> showConfigScreen());

        // Atalhos informativos à esquerda. Permanecem desativados nesta versão.
        LinearLayout sideMenu = new LinearLayout(this);
        sideMenu.setOrientation(LinearLayout.VERTICAL);
        sideMenu.setGravity(Gravity.CENTER_VERTICAL);
        sideMenu.setPadding(dp(8), dp(8), dp(8), dp(8));
        sideMenu.setBackground(rounded(0xFFFFFFFF, 10, 0x00000000, 0));
        FrameLayout.LayoutParams menuParams = new FrameLayout.LayoutParams(
                dp(138), -2, Gravity.CENTER_VERTICAL | Gravity.LEFT);
        menuParams.leftMargin = dp(12);
        root.addView(sideMenu, menuParams);

        String[] menuLabels = { "Menu Royale", "Inventário", "Missões" };
        for (String label : menuLabels) {
            TextView item = new TextView(this);
            item.setText(label);
            item.setTextColor(0xFF202020);
            item.setTextSize(13);
            item.setTypeface(Typeface.DEFAULT_BOLD);
            item.setGravity(Gravity.CENTER);
            item.setSingleLine(true);
            item.setBackgroundColor(Color.TRANSPARENT);
            boolean missionsEnabled = "Missões".equals(label);
            item.setEnabled(missionsEnabled);
            item.setAlpha(missionsEnabled ? 1f : 0.55f);
            if (missionsEnabled) item.setOnClickListener(v -> showMissionsScreen());
            LinearLayout.LayoutParams itemParams = new LinearLayout.LayoutParams(
                    -1, dp(36));
            itemParams.bottomMargin = dp(4);
            sideMenu.addView(item, itemParams);
        }

        TextView subtitle = new TextView(this);
        subtitle.setText("Prepare-se para a partida");
        subtitle.setTextColor(0xFFE6E9EC);
        subtitle.setTextSize(13);
        subtitle.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams subtitleParams = new FrameLayout.LayoutParams(
                playWidth, dp(30), Gravity.RIGHT | Gravity.BOTTOM);
        subtitleParams.rightMargin = dp(12);
        subtitleParams.bottomMargin = dp(91);
        root.addView(subtitle, subtitleParams);

        Button play = actionButton("JOGAR", true);
        play.setTextSize(14);
        play.setMinHeight(0);
        play.setPadding(dp(8), 0, dp(8), 0);
        play.setBackgroundTintList(null);
        play.setBackground(rounded(Color.WHITE, 13, 0xFFFFFFFF, 1));
        play.setElevation(dp(5));
        FrameLayout.LayoutParams playParams = new FrameLayout.LayoutParams(
                playWidth, dp(52), Gravity.RIGHT | Gravity.BOTTOM);
        playParams.rightMargin = dp(12);
        playParams.bottomMargin = dp(25);
        root.addView(play, playParams);
        play.setOnClickListener(v -> showGameplayScreen());
        refreshWalletBalances();
    }


    private void refreshWalletBalances() {
        final String token = activeSessionToken;
        if (token == null || token.isEmpty()) return;
        EconomyClient.getWallet(token, new EconomyClient.Callback() {
            @Override public void onSuccess(org.json.JSONObject result) {
                if (moneyBalanceView != null) {
                    moneyBalanceView.setText("🪙 " + result.optLong("money", 0));
                }
                if (diamondBalanceView != null) {
                    diamondBalanceView.setText("💎 " + result.optLong("diamonds", 0));
                }
            }

            @Override public void onError(String message, int statusCode) {
                if (statusCode == 401) {
                    Toast.makeText(MainActivity.this, "Sessão expirada. Entre novamente.", Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    private void showMissionsScreen() {
        root.removeAllViews();
        root.setBackgroundColor(0xFF07111B);
        ImageView background = new ImageView(this);
        background.setScaleType(ImageView.ScaleType.CENTER_CROP);
        try (InputStream stream = getAssets().open("lobby_profile.jpg")) {
            background.setImageBitmap(BitmapFactory.decodeStream(stream));
        } catch (Exception imageError) {
            background.setBackgroundColor(0xFF07111B);
        }
        root.addView(background, new FrameLayout.LayoutParams(-1, -1));
        View shade = new View(this);
        shade.setBackgroundColor(0xB807111B);
        root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        root.addView(new FireParticlesView(this), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(24), dp(22), dp(24), dp(22));
        panel.setBackground(rounded(0xF01B2935, 18, 0x665D7180, 1));
        int panelWidth = Math.min(dp(440),
                (int) (getResources().getDisplayMetrics().widthPixels * 0.84f));
        root.addView(panel, new FrameLayout.LayoutParams(panelWidth, -2, Gravity.CENTER));

        TextView heading = new TextView(this);
        heading.setText("MISSÕES");
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(20);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setGravity(Gravity.CENTER);
        panel.addView(heading, matchWrap());

        TextView missionName = new TextView(this);
        missionName.setText("Missão 1 — Crie sua conta");
        missionName.setTextColor(Color.WHITE);
        missionName.setTextSize(17);
        missionName.setTypeface(Typeface.DEFAULT_BOLD);
        missionName.setGravity(Gravity.CENTER);
        missionName.setPadding(0, dp(24), 0, dp(8));
        panel.addView(missionName, matchWrap());

        TextView description = new TextView(this);
        description.setText("Crie sua conta no Tiro no Alvo.");
        description.setTextColor(0xFFD5DEE5);
        description.setTextSize(13);
        description.setGravity(Gravity.CENTER);
        panel.addView(description, matchWrap());

        TextView progress = new TextView(this);
        progress.setText("Progresso: verificando...");
        progress.setTextColor(Color.WHITE);
        progress.setTextSize(15);
        progress.setTypeface(Typeface.DEFAULT_BOLD);
        progress.setGravity(Gravity.CENTER);
        progress.setPadding(0, dp(18), 0, dp(8));
        panel.addView(progress, matchWrap());

        TextView reward = new TextView(this);
        reward.setText("Recompensa: 5.000 dinheiro");
        reward.setTextColor(0xFFFFD66B);
        reward.setTextSize(15);
        reward.setTypeface(Typeface.DEFAULT_BOLD);
        reward.setGravity(Gravity.CENTER);
        reward.setPadding(0, dp(4), 0, dp(18));
        panel.addView(reward, matchWrap());

        Button claim = actionButton("VERIFICANDO MISSÃO...", true);
        claim.setEnabled(false);
        panel.addView(claim, matchWrap());

        Button back = actionButton("VOLTAR AO LOBBY", false);
        LinearLayout.LayoutParams backParams = matchWrap();
        backParams.topMargin = dp(10);
        panel.addView(back, backParams);
        back.setOnClickListener(v -> showGameScreen());

        final String token = activeSessionToken;
        if (token == null || token.isEmpty()) {
            progress.setText("Faça login para consultar a missão.");
            claim.setText("LOGIN NECESSÁRIO");
            return;
        }
        EconomyClient.getMissions(token, new EconomyClient.Callback() {
            @Override public void onSuccess(org.json.JSONObject result) {
                org.json.JSONArray missions = result.optJSONArray("missions");
                org.json.JSONObject mission = missions == null ? null : missions.optJSONObject(0);
                if (mission == null) {
                    progress.setText("Missão indisponível.");
                    claim.setText("INDISPONÍVEL");
                    return;
                }
                boolean claimed = mission.optBoolean("claimed", false);
                progress.setText("Progresso: " + mission.optInt("progress", 0)
                        + "/" + mission.optInt("target", 1));
                if (claimed) {
                    missionName.setVisibility(View.GONE);
                    description.setVisibility(View.GONE);
                    progress.setVisibility(View.GONE);
                    reward.setVisibility(View.GONE);
                    claim.setVisibility(View.GONE);
                    TextView empty = new TextView(MainActivity.this);
                    empty.setText("Nenhuma missão disponível no momento.");
                    empty.setTextColor(0xFFD5DEE5);
                    empty.setTextSize(14);
                    empty.setGravity(Gravity.CENTER);
                    empty.setPadding(0, dp(28), 0, dp(18));
                    panel.addView(empty, panel.indexOfChild(back));
                } else {
                    claim.setText("RESGATAR 5.000");
                    claim.setEnabled(true);
                    claim.setOnClickListener(v -> {
                        claim.setEnabled(false);
                        claim.setText("VALIDANDO NO SERVIDOR...");
                        EconomyClient.claimMission(token, "create_account",
                                new EconomyClient.Callback() {
                            @Override public void onSuccess(org.json.JSONObject response) {
                                Toast.makeText(MainActivity.this,
                                        "Missão concluída: +5.000 dinheiro.",
                                        Toast.LENGTH_LONG).show();
                                org.json.JSONObject wallet = response.optJSONObject("wallet");
                                if (wallet != null) {
                                    if (moneyBalanceView != null) {
                                        moneyBalanceView.setText("🪙 " + wallet.optLong("money", 0));
                                    }
                                    if (diamondBalanceView != null) {
                                        diamondBalanceView.setText("💎 " + wallet.optLong("diamonds", 0));
                                    }
                                }
                                showMissionsScreen();
                            }

                            @Override public void onError(String message, int statusCode) {
                                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                                showMissionsScreen();
                            }
                        });
                    });
                }
            }

            @Override public void onError(String message, int statusCode) {
                progress.setText("Não foi possível validar no servidor.");
                claim.setText(statusCode == 401 ? "LOGIN NECESSÁRIO" : "TENTE NOVAMENTE");
                claim.setEnabled(false);
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadGoogleProfilePhoto(ImageView imageView) {
        final String photoUrl = googleProfilePhotoUrl;
        if (photoUrl == null || photoUrl.isEmpty()) return;
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(photoUrl).openConnection();
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(8000);
                connection.setInstanceFollowRedirects(true);
                connection.connect();
                try (InputStream stream = connection.getInputStream()) {
                    Bitmap bitmap = BitmapFactory.decodeStream(stream);
                    if (bitmap != null) {
                        runOnUiThread(() -> {
                            if (imageView.getParent() != null) imageView.setImageBitmap(bitmap);
                        });
                    }
                }
            } catch (Exception photoError) {
                // Mantém o ícone do Google se a foto não puder ser carregada.
            } finally {
                if (connection != null) connection.disconnect();
            }
        }, "google-profile-photo").start();
    }

    private void showPlayerProfile() {
        root.removeAllViews();
        root.setBackgroundColor(0xFF07111B);
        ImageView background = new ImageView(this);
        background.setScaleType(ImageView.ScaleType.CENTER_CROP);
        try (InputStream stream = getAssets().open("lobby_profile.jpg")) {
            background.setImageBitmap(BitmapFactory.decodeStream(stream));
        } catch (Exception imageError) {
            background.setBackgroundColor(0xFF07111B);
        }
        root.addView(background, new FrameLayout.LayoutParams(-1, -1));
        View shade = new View(this);
        shade.setBackgroundColor(0x7707111B);
        root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        root.addView(new FireParticlesView(this), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(28), dp(24), dp(28), dp(24));
        panel.setBackground(rounded(0xD9142431, 20, 0xFF56B4E9, 2));
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(dp(390), -2, Gravity.CENTER);
        root.addView(panel, panelParams);
        TextView heading = new TextView(this);
        heading.setText("PERFIL"); heading.setTextColor(white); heading.setTextSize(22);
        heading.setTypeface(Typeface.DEFAULT_BOLD); heading.setGravity(Gravity.CENTER);
        panel.addView(heading, matchWrap());
        TextView nick = new TextView(this);
        nick.setText("Nickgame: " + playerNickname); nick.setTextColor(white); nick.setTextSize(18);
        nick.setGravity(Gravity.CENTER); nick.setPadding(0, dp(24), 0, dp(12));
        panel.addView(nick, matchWrap());
        TextView id = new TextView(this);
        id.setText("ID do jogo: " + (playerGameId.isEmpty() ? "Indisponível" : playerGameId));
        id.setTextColor(0xFFB7C7D2); id.setTextSize(14); id.setGravity(Gravity.CENTER);
        id.setPadding(0, dp(8), 0, dp(22)); panel.addView(id, matchWrap());
        Button back = actionButton("VOLTAR AO LOBBY", true);
        panel.addView(back, matchWrap()); back.setOnClickListener(v -> showGameScreen());
    }

    private void showGameplayScreen() {
        if (!accessGranted) {
            showAuthenticationScreen();
            Toast.makeText(this, "Faça login com Google para entrar no jogo.", Toast.LENGTH_LONG).show();
            return;
        }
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
        config.setOnClickListener(v -> showConfigScreen());
    }

    private void showConfigScreen() {
        root.removeAllViews();
        root.setBackgroundColor(0xFF07111B);

        ImageView background = new ImageView(this);
        background.setScaleType(ImageView.ScaleType.CENTER_CROP);
        try (InputStream stream = getAssets().open("lobby_profile.jpg")) {
            background.setImageBitmap(BitmapFactory.decodeStream(stream));
        } catch (Exception imageError) {
            background.setBackgroundColor(0xFF07111B);
        }
        root.addView(background, new FrameLayout.LayoutParams(-1, -1));

        View overlay = new View(this);
        overlay.setBackgroundColor(0x9907111B);
        root.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        root.addView(new FireParticlesView(this), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(22), dp(22), dp(22), dp(22));
        panel.setBackground(rounded(0xE61B2935, 18, 0x77526B7A, 1));
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                Math.min(dp(310), (int) (getResources().getDisplayMetrics().widthPixels * 0.82f)),
                -2, Gravity.CENTER);
        root.addView(panel, panelParams);

        TextView heading = new TextView(this);
        heading.setText("CONFIGURAÇÕES");
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(18);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setGravity(Gravity.CENTER);
        panel.addView(heading, matchWrap());

        Button back = actionButton("VOLTAR AO LOBBY", true);
        LinearLayout.LayoutParams backParams = matchWrap();
        backParams.topMargin = dp(20);
        panel.addView(back, backParams);
        back.setOnClickListener(v -> showGameScreen());

        try {
            String token = SessionStore.read(this);
            if (token != null) {
                Button logout = actionButton("SAIR DA CONTA", false);
                LinearLayout.LayoutParams logoutParams = matchWrap();
                logoutParams.topMargin = dp(10);
                panel.addView(logout, logoutParams);
                logout.setOnClickListener(v -> {
                    logout.setEnabled(false);
                    AuthClient.logout(token, () -> {
                        accessGranted = false;
                        SessionStore.clear(MainActivity.this);
                        showAuthenticationScreen();
                    });
                });
            }
        } catch (Exception ignored) {
            SessionStore.clear(this);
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
