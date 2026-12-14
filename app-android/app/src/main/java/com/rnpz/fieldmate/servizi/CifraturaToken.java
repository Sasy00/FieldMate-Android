package com.rnpz.fieldmate.servizi;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Cifra il token di rinnovo con una chiave AES conservata nel Keystore di Android (CR-02).
 * La chiave non esce mai dal Keystore: senza di essa il token salvato nel database è illeggibile.
 * Formato del testo cifrato (Base64): 12 byte di IV seguiti dai dati cifrati con AES/GCM.
 */
public final class CifraturaToken {

    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String ALIAS = "fieldmate_token";
    private static final String ALGORITMO = "AES/GCM/NoPadding";
    private static final int LUNGHEZZA_IV = 12;
    private static final int LUNGHEZZA_TAG_BIT = 128;

    private CifraturaToken() {
    }

    public static String cifra(String testo) {
        try {
            Cipher cipher = Cipher.getInstance(ALGORITMO);
            cipher.init(Cipher.ENCRYPT_MODE, chiave());
            byte[] iv = cipher.getIV();
            byte[] cifrato = cipher.doFinal(testo.getBytes(StandardCharsets.UTF_8));
            byte[] tutto = new byte[iv.length + cifrato.length];
            System.arraycopy(iv, 0, tutto, 0, iv.length);
            System.arraycopy(cifrato, 0, tutto, iv.length, cifrato.length);
            return Base64.encodeToString(tutto, Base64.NO_WRAP);
        } catch (GeneralSecurityException | java.io.IOException e) {
            throw new IllegalStateException("Cifratura del token non riuscita", e);
        }
    }

    /** Restituisce il token in chiaro, oppure null se non si riesce a decifrarlo (per esempio chiave cancellata). */
    public static String decifra(String cifratoBase64) {
        try {
            byte[] tutto = Base64.decode(cifratoBase64, Base64.NO_WRAP);
            if (tutto.length <= LUNGHEZZA_IV) return null;
            byte[] iv = Arrays.copyOfRange(tutto, 0, LUNGHEZZA_IV);
            byte[] cifrato = Arrays.copyOfRange(tutto, LUNGHEZZA_IV, tutto.length);
            Cipher cipher = Cipher.getInstance(ALGORITMO);
            cipher.init(Cipher.DECRYPT_MODE, chiave(), new GCMParameterSpec(LUNGHEZZA_TAG_BIT, iv));
            return new String(cipher.doFinal(cifrato), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | java.io.IOException | IllegalArgumentException e) {
            return null;
        }
    }

    /** La chiave AES del Keystore; la prima volta viene creata. */
    private static SecretKey chiave() throws GeneralSecurityException, java.io.IOException {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(ALIAS)) {
            KeyStore.SecretKeyEntry voce = (KeyStore.SecretKeyEntry) keyStore.getEntry(ALIAS, null);
            return voce.getSecretKey();
        }
        KeyGenerator generatore = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        generatore.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return generatore.generateKey();
    }
}
