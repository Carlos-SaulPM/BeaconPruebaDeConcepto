package fes.carlos.beaconpruebadeconcepto.ble;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.NotificationCompat;

public class ServicioBeaconEmisor extends Service {

    private static final String TAG = "ServicioBeaconEmisor";
    private static final String CANAL_ID = "canal_beacon_emisor";
    private static final int NOTIFICACION_ID = 1001;

    public static final String ACCION_INICIAR = "com.beaconprueba.INICIAR";
    public static final String ACCION_DETENER = "com.beaconprueba.DETENER";
    public static final String EXTRA_PAYLOAD = "payload";

    private AnuncianteBeacon anuncianteBeacon;

    @Override
    public void onCreate() {
        super.onCreate();
        crearCanalNotificacion();
        anuncianteBeacon = new AnuncianteBeacon(this);
        anuncianteBeacon.setListener(new AnuncianteBeacon.ActualizacionListener() {
            @Override
            public void onBeaconActualizado(String payload) {
                actualizarNotificacion("Beacon ACTIVO: " + payload);
            }

            @Override
            public void onError(String mensaje) {
                actualizarNotificacion("Error: " + mensaje);
            }
        });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;

        String accion = intent.getAction();
        if (ACCION_INICIAR.equals(accion)) {
            String payload = intent.getStringExtra(EXTRA_PAYLOAD);
            if (payload == null || payload.isEmpty()) {
                payload = ConstantesBeacon.PAYLOAD_DEFAULT;
            }

            startForeground(NOTIFICACION_ID, crearNotificacion("Iniciando..."));

            boolean iniciado = anuncianteBeacon.iniciarAnuncio(payload);
            if (iniciado) {
                actualizarNotificacion("Beacon ACTIVO: " + payload);
            } else {
                actualizarNotificacion("Error al iniciar beacon");
            }

        } else if (ACCION_DETENER.equals(accion)) {
            if (anuncianteBeacon != null) {
                anuncianteBeacon.detenerAnuncio();
            }
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }

        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        if (anuncianteBeacon != null) {
            anuncianteBeacon.detenerAnuncio();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void crearCanalNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel canal = new NotificationChannel(
                    CANAL_ID,
                    "Beacon Emisor",
                    NotificationManager.IMPORTANCE_LOW);
            canal.setDescription("Servicio de beacon BLE");
            canal.setShowBadge(false);

            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(canal);
            }
        }
    }

    private Notification crearNotificacion(String texto) {
        Intent intent = new Intent(this, ServicioBeaconEmisor.class);
        intent.setAction(ACCION_DETENER);
        PendingIntent pi = PendingIntent.getService(
                this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CANAL_ID)
                .setContentTitle("Beacon Activo")
                .setContentText(texto)
                .setSmallIcon(android.R.drawable.ic_menu_share)
                .addAction(android.R.drawable.ic_delete, "Detener", pi)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .build();
    }

    private void actualizarNotificacion(String texto) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) {
            nm.notify(NOTIFICACION_ID, crearNotificacion(texto));
        }
    }

    public static void iniciar(Context ctx, String payload) {
        Intent i = new Intent(ctx, ServicioBeaconEmisor.class);
        i.setAction(ACCION_INICIAR);
        i.putExtra(EXTRA_PAYLOAD, payload);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(i);
        } else {
            ctx.startService(i);
        }
    }

    public static void detener(Context ctx) {
        Intent i = new Intent(ctx, ServicioBeaconEmisor.class);
        i.setAction(ACCION_DETENER);
        ctx.startService(i);
    }
}