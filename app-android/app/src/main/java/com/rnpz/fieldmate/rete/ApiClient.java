package com.rnpz.fieldmate.rete;

import com.rnpz.fieldmate.BuildConfig;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Crea il client Retrofit verso il server. */
public final class ApiClient {

    /** Chi fornisce il token di accesso (SessioneRepository). */
    public interface FornitoreToken {
        /** Token di accesso ancora valido, rinnovato se serve; null se non c'è una sessione. */
        String tokenValido();

        /** Chiede al server un nuovo token di accesso con il token di rinnovo; null se non riesce. */
        String rinnovaToken();
    }

    private ApiClient() {
    }

    /**
     * @param fornitore se non è null ogni richiesta porta l'intestazione «Authorization: Bearer …»
     *                  e, se il server risponde 401, il token si rinnova una volta e la richiesta si ripete.
     *                  Per login e rinnovo si passa null.
     */
    public static ApiService crea(FornitoreToken fornitore) {
        OkHttpClient.Builder http = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS);

        if (fornitore != null) {
            http.addInterceptor(catena -> {
                Request richiesta = catena.request();
                String token = fornitore.tokenValido();
                if (token == null) return catena.proceed(richiesta);
                return catena.proceed(richiesta.newBuilder().header("Authorization", "Bearer " + token).build());
            });
            http.authenticator((percorso, risposta) -> {
                if (risposta.priorResponse() != null) return null; // già riprovato una volta: ci si arrende
                String token = fornitore.rinnovaToken();
                if (token == null) return null;
                return risposta.request().newBuilder().header("Authorization", "Bearer " + token).build();
            });
        }

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(BuildConfig.SERVER_URL)
                .client(http.build())
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        return retrofit.create(ApiService.class);
    }
}
