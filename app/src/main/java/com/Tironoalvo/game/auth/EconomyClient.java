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

/**
 * Cliente da economia. Todos os saldos, recompensas, preços e compras são
 * validados pelo servidor; este cliente nunca calcula nem grava saldo local.
 */
public final class EconomyClient {
    private static final String BASE_URL =
            "https://tironoalvo-auth.franklinferreiran21.workers.dev";

    public interface Callback {
        void onSuccess(JSONObject result);
        void onError(String message, int statusCode);
    }

    private EconomyClient() { }

    public static void getWallet(String sessionToken, Callback callback) {
        request("GET", "/wallet", sessionToken, null, null, callback);
    }

    public static void getMissions(String sessionToken, Callback callback) {
        request("GET", "/missions", sessionToken, null, null, callback);
    }

    public static void claimMission(String sessionToken, String missionId, Callback callback) {
        try {
            JSONObject body = new JSONObject();
            body.put("mission_id", missionId);
            request("POST", "/missions/claim", sessionToken, body, null, callback);
        } catch (Exception error) {
            postError(callback, "Não foi possível preparar o resgate.", 0);
        }
    }

    /**
     * Reutilize o mesmo idempotencyKey ao repetir uma solicitação cujo resultado
     * ficou incerto por queda de conexão. Gere uma chave nova para outra compra.
     */
    public static void purchase(String sessionToken, String itemId,
                                String idempotencyKey, Callback callback) {
        try {
            JSONObject body = new JSONObject();
            body.put("item_id", itemId);
            request("POST", "/shop/purchase", sessionToken, body, idempotencyKey, callback);
        } catch (Exception error) {
            postError(callback, "Não foi possível preparar a compra.", 0);
        }
    }

    private static void request(String method, String path, String token,
                                JSONObject body, String idempotencyKey,
                                Callback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                if (token == null || token.trim().isEmpty()) {
                    postError(callback, "Faça login novamente.", 401);
                    return;
                }
                URL url = new URL(BASE_URL + path);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod(method);
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(18000);
                connection.setRequestProperty("Authorization", "Bearer " + token);
                connection.setRequestProperty("Accept", "application/json");

                if (idempotencyKey != null) {
                    connection.setRequestProperty("Idempotency-Key", idempotencyKey);
                }

                if (body != null) {
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                    connection.setFixedLengthStreamingMode(bytes.length);
                    try (OutputStream output = connection.getOutputStream()) {
                        output.write(bytes);
                    }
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
                    new Handler(Looper.getMainLooper()).post(() -> callback.onSuccess(result));
                } else {
                    String message = result.optString("error", "Não foi possível concluir a operação.");
                    postError(callback, message, status);
                }
            } catch (Exception error) {
                postError(callback, "Sem conexão com o servidor. O saldo não foi alterado localmente.", 0);
            } finally {
                if (connection != null) connection.disconnect();
            }
        }, "economy-" + path.replace('/', '-')).start();
    }

    private static void postError(Callback callback, String message, int statusCode) {
        new Handler(Looper.getMainLooper()).post(() -> callback.onError(message, statusCode));
    }
}
