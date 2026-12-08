package com.eunjin.dentaleasy.ai;

import android.content.Context;
import android.util.Log;

import com.eunjin.dentaleasy.auth.CognitoSession;
import com.eunjin.dentaleasy.models.ExplanationResult;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Requests dental explanations through the authenticated DentalEasy HTTP API. */
public class GeminiAIProvider implements AIProvider {
    private static final String TAG = "GeminiAIProvider";
    private static final String ENDPOINT =
            "https://2k6gzgatqg.execute-api.ap-southeast-4.amazonaws.com/default/dentaleasy-ai-function";
    private static final String SAFETY_NOTE =
            "This is general information only. Please see a dentist for personal advice.";

    private final CognitoSession session;

    public GeminiAIProvider(Context context) {
        session = CognitoSession.get(context);
    }

    @Override
    public ExplanationResult explainTerm(String term) {
        String accessToken = session.accessToken(null);
        if (accessToken == null) {
            return null;
        }
        try {
            byte[] request = new JSONObject().put("question", term).toString()
                    .getBytes(StandardCharsets.UTF_8);
            String answer;
            try {
                answer = requestExplanation(request, accessToken);
            } catch (UnauthorizedException e) {
                accessToken = session.accessToken(accessToken);
                if (accessToken == null) {
                    return null;
                }
                answer = requestExplanation(request, accessToken);
            }
            if (isUsefulGeminiResponse(answer)) {
                return new ExplanationResult(answer.trim(), "Source: Gemini AI response.",
                        SAFETY_NOTE, "Gemini", "High", ExplanationResult.Status.AI_SUCCESS);
            }
        } catch (UnauthorizedException e) {
            session.rejectAccessToken(accessToken);
            Log.w(TAG, "Dental API rejected a refreshed session");
        } catch (IOException | JSONException e) {
            Log.w(TAG, "Dental API request or response failed");
        }
        return null;
    }

    private String requestExplanation(byte[] request, String accessToken)
            throws IOException, JSONException, UnauthorizedException {
        HttpURLConnection connection = (HttpURLConnection) new URL(ENDPOINT).openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(30_000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            connection.setRequestProperty("Authorization", "Bearer " + accessToken);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(request);
            }

            int code = connection.getResponseCode();
            if (code == HttpURLConnection.HTTP_UNAUTHORIZED) {
                throw new UnauthorizedException();
            }
            if (code < 200 || code >= 300) {
                // Forbidden, throttled, and server errors fall back without retrying the POST.
                Log.w(TAG, "Dental API returned HTTP " + code);
                return null;
            }
            StringBuilder response = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }
            Object answer = new JSONObject(response.toString()).opt("answer");
            return answer instanceof String ? (String) answer : null;
        } finally {
            connection.disconnect();
        }
    }

    private boolean isUsefulGeminiResponse(String answer) {
        if (answer == null) return false;
        String cleaned = answer.trim();
        if (cleaned.isEmpty()) return false;
        String lower = cleaned.toLowerCase(Locale.US);
        return !lower.contains("i cannot help with that")
                && !lower.contains("i can't help with that")
                && !lower.contains("unable to provide")
                && !lower.equals("null");
    }

    private static final class UnauthorizedException extends Exception {}
}