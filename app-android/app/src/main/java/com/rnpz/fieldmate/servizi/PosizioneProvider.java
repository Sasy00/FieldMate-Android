package com.rnpz.fieldmate.servizi;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;

import com.rnpz.fieldmate.dominio.Posizione;

/**
 * Posizione dal GPS del telefono (RF07, D5 Sezione 3.3): LocationManager con GPS_PROVIDER, un aggiornamento
 * ogni 2 secondi finché una schermata la osserva. Una posizione simulata (mock) è segnata come «non_attendibile»;
 * sopra i 20 m di accuratezza l'interfaccia mostra un avviso. Funziona senza rete.
 */
public class PosizioneProvider {

    private static final long INTERVALLO_MS = 2000;

    private final Context context;
    private final LocationManager locationManager;
    private final Aggiornamenti aggiornamenti = new Aggiornamenti();
    private volatile Posizione ultima;

    public PosizioneProvider(Context context) {
        this.context = context.getApplicationContext();
        this.locationManager = (LocationManager) this.context.getSystemService(Context.LOCATION_SERVICE);
    }

    /** Posizione aggiornata ogni 2 secondi; il GPS resta acceso solo mentre qualcuno la osserva. */
    public LiveData<Posizione> richiediPosizione() {
        return aggiornamenti;
    }

    /** Ultima posizione conosciuta (anche se il GPS è spento), oppure null. */
    @SuppressLint("MissingPermission")
    public Posizione ultimaPosizione() {
        if (ultima != null) return ultima;
        if (!permessoConcesso() || locationManager == null) return null;
        try {
            Location nota = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (nota == null) nota = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            return nota != null ? da(nota) : null;
        } catch (IllegalArgumentException | SecurityException e) {
            return null;
        }
    }

    public boolean permessoConcesso() {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Da chiamare quando l'utente concede il permesso mentre la mappa è aperta. */
    public void permessoAppenaConcesso() {
        aggiornamenti.riavvia();
    }

    private static Posizione da(Location l) {
        boolean simulata = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? l.isMock() : l.isFromMockProvider();
        return new Posizione(l.getLatitude(), l.getLongitude(),
                l.hasAltitude() ? l.getAltitude() : null,
                l.hasAccuracy() ? (double) l.getAccuracy() : null,
                simulata ? Posizione.NON_ATTENDIBILE : Posizione.GPS,
                l.getTime());
    }

    /**
     * LiveData che accende il GPS quando ha osservatori (onActive) e lo spegne quando non ne ha più (onInactive).
     * Tutti i metodi di LocationListener sono scritti per esteso: su Android 10 e precedenti non hanno
     * un'implementazione predefinita.
     */
    private class Aggiornamenti extends LiveData<Posizione> implements LocationListener {

        @Override
        protected void onActive() {
            avvia();
        }

        @Override
        protected void onInactive() {
            if (locationManager != null) locationManager.removeUpdates(this);
        }

        void riavvia() {
            if (hasActiveObservers()) {
                onInactive();
                avvia();
            }
        }

        @SuppressLint("MissingPermission")
        private void avvia() {
            if (!permessoConcesso() || locationManager == null) return;
            try {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, INTERVALLO_MS, 0, this,
                        Looper.getMainLooper());
            } catch (IllegalArgumentException | SecurityException e) {
                return; // telefono senza GPS
            }
            Posizione nota = ultimaPosizione();
            if (getValue() == null && nota != null) setValue(nota);
        }

        @Override
        public void onLocationChanged(@NonNull Location location) {
            ultima = da(location);
            setValue(ultima);
        }

        @Override
        public void onProviderEnabled(@NonNull String provider) {
        }

        @Override
        public void onProviderDisabled(@NonNull String provider) {
        }

        @Override
        @SuppressWarnings("deprecation")
        public void onStatusChanged(String provider, int status, Bundle extras) {
        }
    }
}
