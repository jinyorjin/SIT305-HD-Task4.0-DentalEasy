package com.eunjin.dentaleasy.auth;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;

import net.openid.appauth.AuthState;

import org.json.JSONException;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class EncryptedAuthState {
    private static final String KEY_ALIAS = "dentaleasy-cognito";
    private static final int IV_LENGTH = 12;
    private final AtomicFile file;

    EncryptedAuthState(Context context) {
        file = new AtomicFile(new File(context.getNoBackupFilesDir(), "cognito-session"));
    }

    AuthState read() {
        if (!file.getBaseFile().exists()) {
            return new AuthState();
        }
        try {
            byte[] encrypted = file.readFully();
            if (encrypted.length <= IV_LENGTH) {
                throw new IOException("Invalid encrypted session");
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(
                    128, Arrays.copyOf(encrypted, IV_LENGTH)));
            byte[] decrypted = cipher.doFinal(encrypted, IV_LENGTH, encrypted.length - IV_LENGTH);
            return AuthState.jsonDeserialize(new String(decrypted, StandardCharsets.UTF_8));
        } catch (GeneralSecurityException | IOException | JSONException e) {
            clear();
            return new AuthState();
        }
    }

    void write(AuthState state) throws GeneralSecurityException, IOException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] encrypted = cipher.doFinal(state.jsonSerializeString().getBytes(StandardCharsets.UTF_8));
        FileOutputStream output = file.startWrite();
        try {
            output.write(cipher.getIV());
            output.write(encrypted);
            file.finishWrite(output);
        } catch (IOException e) {
            file.failWrite(output);
            throw e;
        }
    }

    void clear() {
        file.delete();
    }

    private SecretKey key() throws GeneralSecurityException, IOException {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        SecretKey existing = (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        if (existing != null) {
            return existing;
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build());
        return generator.generateKey();
    }
}