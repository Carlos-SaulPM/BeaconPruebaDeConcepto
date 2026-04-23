package fes.carlos.beaconpruebadeconcepto.ble;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import java.nio.charset.StandardCharsets;

public class ServicioBeaconEmisor extends Service {

    private static final String TAG = "ServicioBeaconEmisor";
    private static final String CANAL_ID = "canal_beacon_emisor";
    private static final int NOTIFICACION_ID = 1001;

    public static final String ACCION_INICIAR = "com.beaconprueba.INICIAR";
    public static final String ACCION_DETENER = "com.beaconprueba.DETENER";
    public static final String EXTRA_PAYLOAD = "payload";

    private BluetoothLeAdvertiser anunciante;
    private Handler manejador;
    private Runnable tareaActualizacion;
    private boolean estaAnunciando = false;
    private String payloadActual = "";
    private AdvertiseCallback callbackAnuncio;

    @Override
    public void onCreate() {
        super.onCreate();
        manejador = new Handler(Looper.getMainLooper());
        iniciarBluetooth();
        crearCanalNotificacion();
    }

    private void iniciarBluetooth() {
        BluetoothManager bm = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        if (bm != null) {
            BluetoothAdapter a = bm.getAdapter();
            if (a != null) {
                anunciante = a.getBluetoothLeAdvertiser();
            }
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;

        String accion = intent.getAction();
        if (ACCION_INICIAR.equals(accion)) {
            payloadActual = intent.getStringExtra(EXTRA_PAYLOAD);
            if (payloadActual == null || payloadActual.isEmpty()) {
                payloadActual = "TESTBEACON";
            }
            if (payloadActual.length() > 20) {
                payloadActual = payloadActual.substring(0, 20);
            }

            startForeground(NOTIFICACION_ID, crearNotificacion("Iniciando..."));
            iniciarAnuncio();
        } else if (ACCION_DETENER.equals(accion)) {
            detenerAnuncio();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }

        return START_STICKY;
    }

    private void iniciarAnuncio() {
        if (anunciante == null) {
            Log.e(TAG, "Anunciante no disponible");
            stopSelf();
            return;
        }

        AdvertiseSettings settings = new AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .setConnectable(false)
                .build();

        AdvertiseData datos = new AdvertiseData.Builder()
                .setIncludeDeviceName(true)
                .build();

        AdvertiseData respuesta = new AdvertiseData.Builder()
                .addManufacturerData(ConstantesBeacon.MANUFACTURER_ID,
                        payloadActual.getBytes(StandardCharsets.UTF_8))
                .build();

        try {
            anunciante.startAdvertising(settings, datos, respuesta, obtenerCallback());
            iniciarTareaActualizacion();
            estaAnunciando = true;
            actualizarNotificacion("Beacon ACTIVO: " + payloadActual);
            Log.i(TAG, "Beacon iniciado: " + payloadActual);
        } catch (Exception e) {
            Log.e(TAG, "Error al iniciar", e);
            actualizarNotificacion("Error: " + e.getMessage());
        }
    }

    private void detenerAnuncio() {
        if (anunciante != null && estaAnunciando) {
            try {
                anunciante.stopAdvertising(obtenerCallback());
            } catch (Exception e) {
                Log.w(TAG, "Error al detener", e);
            }
        }
        detenerTareaActualizacion();
        estaAnunciando = false;
        Log.i(TAG, "Beacon detenido");
    }

    private void iniciarTareaActualizacion() {
        tareaActualizacion = new Runnable() {
            @Override
            public void run() {
                if (estaAnunciando && payloadActual != null) {
                    AdvertiseSettings settings = new AdvertiseSettings.Builder()
                            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
                            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                            .setConnectable(false)
                            .build();

                    AdvertiseData datos = new AdvertiseData.Builder()
                            .setIncludeDeviceName(true)
                            .build();

                    AdvertiseData respuesta = new AdvertiseData.Builder()
                            .addManufacturerData(ConstantesBeacon.MANUFACTURER_ID,
                                    payloadActual.getBytes(StandardCharsets.UTF_8))
                            .build();

                    try {
                        anunciante.stopAdvertising(obtenerCallback());
                    } catch (Exception e) {
                        Log.w(TAG, "Error al detener antes de reiniciar", e);
                    }

                    manejador.postDelayed(() -> {
                        if (estaAnunciando) {
                            try {
                                anunciante.startAdvertising(settings, datos, respuesta,
                                        obtenerCallback());
                            } catch (Exception e) {
                                Log.e(TAG, "Error al reiniciar", e);
                            }
                        }
                    }, 100);

                    manejador.postDelayed(this, ConstantesBeacon.TIEMPO_ACTUALIZACION_MS);
                }
            }
        };
        manejador.postDelayed(tareaActualizacion, ConstantesBeacon.TIEMPO_ACTUALIZACION_MS);
    }

    private void detenerTareaActualizacion() {
        if (tareaActualizacion != null) {
            manejador.removeCallbacks(tareaActualizacion);
            tareaActualizacion = null;
        }
    }

    private AdvertiseCallback obtenerCallback() {
        if (callbackAnuncio == null) {
            callbackAnuncio = new AdvertiseCallback() {
                @Override
                public void onStartSuccess(AdvertiseSettings settingsInEffect) {
                    Log.i(TAG, "Anuncio exitoso");
                }

                @Override
                public void onStartFailure(int errorCode) {
                    Log.e(TAG, "Anuncio falló: " + errorCode);
                    estaAnunciando = false;
                    actualizarNotificacion("Error código: " + errorCode);
                }
            };
        }
        return callbackAnuncio;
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

    @Override
    public void onDestroy() {
        detenerAnuncio();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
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