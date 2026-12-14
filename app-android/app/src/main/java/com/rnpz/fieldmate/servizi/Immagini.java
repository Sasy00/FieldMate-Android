package com.rnpz.fieldmate.servizi;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Operazioni sulle foto: riduzione prima del salvataggio e miniature per la scheda. */
public final class Immagini {

    /** lato massimo della foto salvata, in pixel */
    private static final int LATO_MASSIMO = 1600;
    private static final int QUALITA_JPEG = 80;

    private Immagini() {
    }

    /**
     * Riduce la foto (lato massimo 1600 px, JPEG qualità 80) e la raddrizza secondo l'orientamento EXIF:
     * occupa meno memoria e si invia più in fretta. Il file viene sostituito.
     */
    public static void riduci(File file) throws IOException {
        String percorso = file.getAbsolutePath();
        BitmapFactory.Options dimensioni = new BitmapFactory.Options();
        dimensioni.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(percorso, dimensioni);
        int lato = Math.max(dimensioni.outWidth, dimensioni.outHeight);
        if (lato <= 0) throw new IOException("Foto non leggibile");

        BitmapFactory.Options opzioni = new BitmapFactory.Options();
        opzioni.inSampleSize = campionamento(lato, LATO_MASSIMO);
        Bitmap foto = BitmapFactory.decodeFile(percorso, opzioni);
        if (foto == null) throw new IOException("Foto non leggibile");

        Matrix trasformazione = new Matrix();
        float scala = (float) LATO_MASSIMO / Math.max(foto.getWidth(), foto.getHeight());
        if (scala < 1f) trasformazione.postScale(scala, scala);
        trasformazione.postRotate(rotazione(percorso));
        Bitmap finale = Bitmap.createBitmap(foto, 0, 0, foto.getWidth(), foto.getHeight(), trasformazione, true);

        File temporaneo = new File(percorso + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temporaneo)) {
            finale.compress(Bitmap.CompressFormat.JPEG, QUALITA_JPEG, out);
        }
        if (finale != foto) finale.recycle();
        foto.recycle();
        if (!temporaneo.renameTo(file)) throw new IOException("Salvataggio della foto non riuscito");
    }

    /** Miniatura con lato di circa «lato» pixel, oppure null se il file non si legge. */
    public static Bitmap miniatura(File file, int lato) {
        BitmapFactory.Options dimensioni = new BitmapFactory.Options();
        dimensioni.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), dimensioni);
        int massimo = Math.max(dimensioni.outWidth, dimensioni.outHeight);
        if (massimo <= 0) return null;
        BitmapFactory.Options opzioni = new BitmapFactory.Options();
        opzioni.inSampleSize = campionamento(massimo, lato);
        return BitmapFactory.decodeFile(file.getAbsolutePath(), opzioni);
    }

    /** Potenza di 2 con cui leggere l'immagine senza scendere sotto il lato richiesto. */
    private static int campionamento(int lato, int richiesto) {
        int campione = 1;
        while (lato / (campione * 2) >= richiesto) campione *= 2;
        return campione;
    }

    private static int rotazione(String percorso) {
        try {
            int orientamento = new ExifInterface(percorso)
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            switch (orientamento) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    return 90;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    return 180;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    return 270;
                default:
                    return 0;
            }
        } catch (IOException e) {
            return 0;
        }
    }
}
