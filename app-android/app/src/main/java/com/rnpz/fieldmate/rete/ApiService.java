package com.rnpz.fieldmate.rete;

import java.util.List;

import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * API REST del server FieldMate (Retrofit). Gli indirizzi sono relativi a BuildConfig.SERVER_URL (…/api/).
 * Le chiamate si eseguono sempre fuori dal thread principale, con execute().
 */
public interface ApiService {

    @POST("auth/login")
    Call<Messaggi.LoginRisposta> login(@Body Messaggi.LoginRichiesta richiesta);

    @POST("auth/refresh")
    Call<Messaggi.RinnovoRisposta> rinnova(@Body Messaggi.RinnovoRichiesta richiesta);

    @GET("escursioni")
    Call<List<Messaggi.EscursioneAssegnata>> escursioni();

    @GET("escursioni/{id}/pacchetto")
    Call<Messaggi.Pacchetto> pacchetto(@Path("id") int escursioneId);

    @GET("escursioni/{id}/avanzamento")
    Call<List<Messaggi.AvanzamentoGruppo>> avanzamento(@Path("id") int escursioneId);

    @POST("sync/push")
    Call<Messaggi.PushRisposta> push(@Body Messaggi.PushRichiesta richiesta);

    @GET("sync/pull")
    Call<Messaggi.PullRisposta> pull(@Query("escursione") int escursioneId, @Query("dopo") long dopo);

    /** Il file della foto, una per richiesta, dopo che i suoi metadati sono arrivati con il push. */
    @PUT("foto/{id}")
    Call<Void> caricaFoto(@Path("id") String fotoId, @Body RequestBody file);

    @POST("rilevazioni/{id}/restituisci")
    Call<Messaggi.CambioStato> restituisci(@Path("id") String rilevazioneId, @Body Messaggi.Commento commento);

    @POST("rilevazioni/{id}/pubblica")
    Call<Messaggi.CambioStato> pubblica(@Path("id") String rilevazioneId);

    // ---------------------------------------------------------------- gestione del docente (RF03, RF04)

    /** ruolo: «studente» oppure «docente» */
    @GET("utenti")
    Call<List<Messaggi.Utente>> utenti(@Query("ruolo") String ruolo);

    @GET("escursioni/{id}")
    Call<Messaggi.DettaglioEscursione> dettaglioEscursione(@Path("id") int escursioneId);

    @POST("escursioni")
    Call<Messaggi.DettaglioEscursione> creaEscursione(@Body Messaggi.DatiEscursione dati);

    @PUT("escursioni/{id}")
    Call<Messaggi.DettaglioEscursione> modificaEscursione(@Path("id") int escursioneId, @Body Messaggi.DatiEscursione dati);

    @DELETE("escursioni/{id}")
    Call<Void> eliminaEscursione(@Path("id") int escursioneId);

    @POST("escursioni/{id}/gruppi")
    Call<Void> creaGruppo(@Path("id") int escursioneId, @Body Messaggi.DatiGruppo dati);

    @PUT("gruppi/{id}")
    Call<Void> modificaGruppo(@Path("id") int gruppoId, @Body Messaggi.DatiGruppo dati);

    @DELETE("gruppi/{id}")
    Call<Void> eliminaGruppo(@Path("id") int gruppoId);
}
