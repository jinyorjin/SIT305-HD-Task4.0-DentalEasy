package com.eunjin.dentaleasy.auth;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.eunjin.dentaleasy.R;

import net.openid.appauth.AuthState;
import net.openid.appauth.AuthorizationException;
import net.openid.appauth.AuthorizationRequest;
import net.openid.appauth.AuthorizationResponse;
import net.openid.appauth.AuthorizationService;
import net.openid.appauth.AuthorizationServiceConfiguration;
import net.openid.appauth.EndSessionRequest;
import net.openid.appauth.ResponseTypeValues;

import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class CognitoSession {
    private static final String TAG = "CognitoSession";
    private static final String DOMAIN =
            "https://ap-southeast-4fcujrazy4.auth.ap-southeast-4.amazoncognito.com";
    private static final String CLIENT_ID = "2b9nfgd84v2456vu4nai12ppcc";
    private static final Uri CALLBACK = Uri.parse("dentaleasy://callback");
    private static final String SCOPES = "openid";
    private static final AuthorizationServiceConfiguration CONFIGURATION =
            new AuthorizationServiceConfiguration(Uri.parse(DOMAIN + "/oauth2/authorize"),
                    Uri.parse(DOMAIN + "/oauth2/token"), null, Uri.parse(DOMAIN + "/logout"));

    private static CognitoSession instance;

    public static synchronized CognitoSession get(Context context) {
        if (instance == null) {
            instance = new CognitoSession(context.getApplicationContext());
        }
        return instance;
    }

    private final Context context;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final EncryptedAuthState storage;
    private final MutableLiveData<Integer> status = new MutableLiveData<>(0);
    private AuthState state;
    private CompletableFuture<String> pendingRefresh;

    private CognitoSession(Context context) {
        this.context = context;
        storage = new EncryptedAuthState(context);
        state = storage.read();
    }

    public LiveData<Integer> status() {
        return status;
    }

    public synchronized boolean isSignedIn() {
        return state.getAccessToken() != null;
    }

    public Intent signInIntent(AuthorizationService service) {
        // AppAuth generates and checks OAuth state, nonce, and the S256 PKCE challenge.
        AuthorizationRequest request = new AuthorizationRequest.Builder(CONFIGURATION, CLIENT_ID,
                ResponseTypeValues.CODE, CALLBACK).setScope(SCOPES).build();
        return service.getAuthorizationRequestIntent(request);
    }

    public void completeSignIn(Intent result) {
        AuthorizationResponse response = AuthorizationResponse.fromIntent(result);
        if (response == null || response.authorizationCode == null) {
            status.setValue(R.string.auth_sign_in_failed);
            return;
        }
        status.setValue(R.string.auth_signing_in);
        AuthorizationService service = new AuthorizationService(context);
        service.performTokenRequest(response.createTokenExchangeRequest(), (tokens, error) -> {
            service.dispose();
            synchronized (this) {
                if (tokens == null || tokens.accessToken == null) {
                    status.postValue(R.string.auth_sign_in_failed);
                    return;
                }
                AuthState signedIn = new AuthState(response, null);
                signedIn.update(tokens, null);
                if (save(signedIn)) {
                    state = signedIn;
                    status.postValue(0);
                }
            }
        });
    }

    // Called from the dental search worker. Concurrent searches share one refresh request.
    public String accessToken(String rejectedToken) {
        CompletableFuture<String> refresh;
        synchronized (this) {
            String accessToken = state.getAccessToken();
            if (accessToken == null) {
                return null;
            }
            Long expires = state.getAccessTokenExpirationTime();
            if (!accessToken.equals(rejectedToken)
                    && expires != null && expires > System.currentTimeMillis() + 60_000) {
                return accessToken;
            }
            if (state.getRefreshToken() == null) {
                clear(R.string.auth_session_expired);
                return null;
            }
            if (pendingRefresh == null) {
                pendingRefresh = new CompletableFuture<>();
                refreshOnMainThread(state, pendingRefresh);
            }
            refresh = pendingRefresh;
        }
        try {
            return refresh.get(25, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (ExecutionException | TimeoutException e) {
            return null;
        }
    }

    private void refreshOnMainThread(AuthState session, CompletableFuture<String> refresh) {
        mainHandler.post(() -> {
            synchronized (this) {
                if (pendingRefresh != refresh) {
                    return;
                }
            }
            AuthorizationService service = new AuthorizationService(context);
            service.performTokenRequest(session.createTokenRefreshRequest(), (tokens, error) -> {
                service.dispose();
                synchronized (this) {
                    if (pendingRefresh != refresh) {
                        if (tokens != null && tokens.refreshToken != null) {
                            revoke(tokens.refreshToken);
                        }
                        return;
                    }
                    pendingRefresh = null;
                    if (tokens != null && tokens.accessToken != null) {
                        session.update(tokens, null);
                        if (save(session)) {
                            refresh.complete(session.getAccessToken());
                            return;
                        }
                    } else if (error != null && "invalid_grant".equals(error.error)) {
                        clear(R.string.auth_session_expired);
                    }
                    refresh.complete(null);
                }
            });
        });
    }

    public synchronized void rejectAccessToken(String token) {
        if (Objects.equals(token, state.getAccessToken()) && token != null) {
            clear(R.string.auth_session_expired);
        }
    }

    public synchronized Intent signOut(AuthorizationService service) {
        String refreshToken = state.getRefreshToken();
        clear(0);
        if (refreshToken != null) {
            revoke(refreshToken);
        }
        // Cognito uses logout_uri and client_id on its managed login logout endpoint.
        Map<String, String> parameters = new HashMap<>();
        parameters.put("client_id", CLIENT_ID);
        parameters.put("logout_uri", CALLBACK.toString());
        EndSessionRequest request = new EndSessionRequest.Builder(CONFIGURATION)
                .setAdditionalParameters(parameters)
                .build();
        return service.getEndSessionRequestIntent(request);
    }

    private boolean save(AuthState session) {
        try {
            storage.write(session);
            return true;
        } catch (IOException | GeneralSecurityException e) {
            clear(R.string.auth_storage_failed);
            return false;
        }
    }

    private void clear(int message) {
        state = new AuthState();
        storage.clear();
        if (pendingRefresh != null) {
            pendingRefresh.complete(null);
            pendingRefresh = null;
        }
        status.postValue(message);
    }

    private void revoke(String refreshToken) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(DOMAIN + "/oauth2/revoke").openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(5_000);
                connection.setReadTimeout(5_000);
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                connection.setDoOutput(true);
                String body = "client_id=" + CLIENT_ID + "&token=" + Uri.encode(refreshToken);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body.getBytes(StandardCharsets.UTF_8));
                }
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    Log.w(TAG, "Cognito did not confirm token revocation");
                }
            } catch (IOException e) {
                Log.w(TAG, "Cognito token revocation could not be reached");
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }, "cognito-revoke").start();
    }
}