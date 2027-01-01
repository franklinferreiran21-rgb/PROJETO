package com.Tironoalvo.game.auth;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class AuthClient {
    public static final String BASE_URL =
            "https://tironoalvo-auth.franklinferreiran21.workers.dev";

    public interface Callback {
        void onSuccess(String token);
        void onError(String message);
    }

    public interface ProfileCallback {
        void onSuccess(String nickname, String gameId);
        void onError(String message);
    }

    private AuthClient() { }

    public static void authenticate(boolean register, String username, String password,
                                    Callback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL(BASE_URL + (register ? "/register" : "/login"));
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("Accept", "application/json");

                JSONObject body = new JSONObject();
                body.put("username", username);
                body.put("password", password);
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(bytes);
                }

                int status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder response = new StringBuilder();
                if (stream != null) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) response.append(line);
                    }
                }

                JSONObject result = new JSONObject(response.toString());
                if (status >= 200 && status < 300) {
                    String token = result.optString("token", "");
                    if (token.isEmpty()) throw new Exception("Resposta inválida do servidor.");
                    postSuccess(callback, token);
                } else {
                    postError(callback, result.optString("error", "Não foi possível autenticar."));
                }
            } catch (Exception error) {
                postError(callback, "Não foi possível conectar ao servidor. Verifique sua internet e tente novamente.");
            } finally {
                if (connection != null) connection.disconnect();
            }
        }, "auth-request").start();
    }

    public static void authenticateGoogle(String idToken, Callback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL(BASE_URL + "/google");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("Accept", "application/json");

                JSONObject body = new JSONObject();
                body.put("id_token", idToken);
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(bytes);
                }

                int status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder response = new StringBuilder();
                if (stream != null) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) response.append(line);
                    }
                }
                JSONObject result = new JSONObject(response.toString());
                if (status >= 200 && status < 300) {
                    String token = result.optString("token", "");
                    if (token.isEmpty()) throw new Exception("Resposta inválida do servidor.");
                    postSuccess(callback, token);
                } else {
                    postError(callback, result.optString("error", "Não foi possível autenticar com Google."));
                }
            } catch (Exception error) {
                postError(callback, "Não foi possível conectar ao servidor de autenticação.");
            } finally {
                if (connection != null) connection.disconnect();
            }
        }, "google-auth-request").start();
    }

    public static void getProfile(String token, ProfileCallback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL(BASE_URL + "/me");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(15000);
                connection.setRequestProperty("Authorization", "Bearer " + token);
                connection.setRequestProperty("Accept", "application/json");
                int status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder response = new StringBuilder();
                if (stream != null) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) response.append(line);
                    }
                }
                JSONObject result = new JSONObject(response.toString());
                if (status == 200) {
                    JSONObject user = result.optJSONObject("user");
                    String nickname = user == null ? null : user.optString("player_nick", "");
                    String gameId = user == null ? "" : user.optString("id", "");
                    boolean needsNickname = user == null || user.optBoolean("needs_nickname", false)
                            || nickname == null || nickname.trim().isEmpty()
                            || "null".equalsIgnoreCase(nickname);
                    final String profileNickname = needsNickname ? null : nickname;
                    new Handler(Looper.getMainLooper()).post(
                            () -> callback.onSuccess(profileNickname, gameId));
                } else {
                    String message = result.optString("error", "Não foi possível consultar o perfil.");
                    new Handler(Looper.getMainLooper()).post(() -> callback.onError(
                            status == 401 ? "SESSION_INVALID" : message));
                }
            } catch (Exception error) {
                new Handler(Looper.getMainLooper()).post(() ->
                        callback.onError("Não foi possível consultar seu perfil. Verifique a conexão."));
            } finally {
                if (connection != null) connection.disconnect();
            }
        }, "profile-request").start();
    }

    public static void saveNickname(String token, String nickname, Callback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL(BASE_URL + "/profile/nick");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Authorization", "Bearer " + token);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("Accept", "application/json");
                JSONObject body = new JSONObject();
                body.put("nickname", nickname);
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(bytes);
                }
                int status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder response = new StringBuilder();
                if (stream != null) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) response.append(line);
                    }
                }
                JSONObject result = new JSONObject(response.toString());
                if (status >= 200 && status < 300 && result.optBoolean("ok")) {
                    postSuccess(callback, token);
                } else {
                    postError(callback, result.optString("error", "Não foi possível salvar o nick."));
                }
            } catch (Exception error) {
                postError(callback, "Não foi possível salvar o nick. Verifique sua conexão.");
            } finally {
                if (connection != null) connection.disconnect();
            }
        }, "nickname-request").start();
    }

    public static void verifySession(String token, Callback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL(BASE_URL + "/me");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(15000);
                connection.setRequestProperty("Authorization", "Bearer " + token);
                connection.setRequestProperty("Accept", "application/json");
                int status = connection.getResponseCode();
                if (status == 200) {
                    postSuccess(callback, token);
                } else if (status == 401) {
                    postError(callback, "SESSION_INVALID");
                } else {
                    postError(callback, "Não foi possível validar a sessão agora.");
                }
            } catch (Exception error) {
                postError(callback, "Sem conexão para validar a sessão.");
            } finally {
                if (connection != null) connection.disconnect();
            }
        }, "session-check").start();
    }

    public static void logout(String token, Runnable completed) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL(BASE_URL + "/logout");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);
                connection.setRequestProperty("Authorization", "Bearer " + token);
                connection.getResponseCode();
            } catch (Exception ignored) {
                // A sessão local será apagada mesmo se o aparelho estiver offline.
            } finally {
                if (connection != null) connection.disconnect();
                new Handler(Looper.getMainLooper()).post(completed);
            }
        }, "session-logout").start();
    }

    private static void postSuccess(Callback callback, String token) {
        new Handler(Looper.getMainLooper()).post(() -> callback.onSuccess(token));
    }

    private static void postError(Callback callback, String message) {
        new Handler(Looper.getMainLooper()).post(() -> callback.onError(message));
    }
}
