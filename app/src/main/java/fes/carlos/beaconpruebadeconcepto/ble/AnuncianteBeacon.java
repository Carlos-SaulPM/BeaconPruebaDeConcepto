package fes.carlos.beaconpruebadeconcepto.ble;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.nio.charset.StandardCharsets;

public class AnuncianteBeacon {

    private static final String TAG = "AnuncianteBeacon";

    private final Context contexto;
    private final BluetoothLeAdvertiser anunciante;
    private final Handler manejador;
    private final BluetoothAdapter adaptadorBluetooth;

    private boolean estaAnunciando = false;
    private String payloadActual = "";
    private AdvertiseCallback callbackAnuncio;
    private Runnable tareaActualizacion;
    private ActualizacionListener listenerActualizacion;

    public interface ActualizacionListener {
        void onBeaconActualizado(String payload);
        void onError(String mensaje);
    }

    public AnuncianteBeacon(Context contexto) {
        this.contexto = contexto;
        this.manejador = new Handler(Looper.getMainLooper());
        //Solicitamos permisos de BLE
        BluetoothManager bluetoothManager = (BluetoothManager)
                contexto.getSystemService(Context.BLUETOOTH_SERVICE);
        //Obtenemos el adaptador
        //Si tenemos los permisos podemos acceder a BLUETOOH_ADVERTISE  Y BLUETOOH_SCAN
        this.adaptadorBluetooth = bluetoothManager.getAdapter();
        this.anunciante = adaptadorBluetooth != null ?
                adaptadorBluetooth.getBluetoothLeAdvertiser() : null;
    }

    public void setListener(ActualizacionListener listener) {
        this.listenerActualizacion = listener;
    }

    public boolean iniciarAnuncio(String payload) {
        if (anunciante == null) {
            Log.e(TAG, "Anunciante BLE no disponible");
            if (listenerActualizacion != null) {
                listenerActualizacion.onError("Anunciante BLE no disponible");
            }
            return false;
        }

        if (payload == null || payload.isEmpty()) {
            payload = ConstantesBeacon.PAYLOAD_DEFAULT;
        }

        payload = payload.trim();

        this.payloadActual = payload;
        Log.i(TAG, ">>> INICIANDO ANUNCIO >>>");
        Log.i(TAG, "Payload total: '" + payload + "' (" + payload.length() + " chars)");

        iniciarTareaActualizacion(payload);
        //Parámetros de configuracion
        //El beacon tiene 4 parametros de configuracion
        //Settings, Datos, Respuesta, obtenerCallback
        AdvertiseSettings settings = construirConfiguracion();
        AdvertiseData datos = construirDatos(payload);
        AdvertiseData respuesta = construirRespuesta(payload);

        Log.i(TAG, ">>> LLAMANDO startAdvertising >>>");

        try {
            //Transmite el beacon
            anunciante.startAdvertising(settings, datos, respuesta, obtenerCallback());
            estaAnunciando = true;
            Log.i(TAG, "Beacon iniciado: " + payload + " (len=" + payload.length() + ")");
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error al iniciar anuncio", e);
            if (listenerActualizacion != null) {
                listenerActualizacion.onError("Error: " + e.getMessage());
            }
            return false;
        }
    }

    public void detenerAnuncio() {
        detenerTareaActualizacion();

        if (anunciante != null && estaAnunciando) {
            try {
                anunciante.stopAdvertising(obtenerCallback());
            } catch (Exception e) {
                Log.w(TAG, "Error al detener anuncio", e);
            }
        }

        estaAnunciando = false;
        payloadActual = "";
        Log.i(TAG, "Beacon detenido");
    }

    private void iniciarTareaActualizacion(String payload) {
        tareaActualizacion = new Runnable() {
            @Override
            public void run() {
                if (estaAnunciando) {
                    AdvertiseSettings settings = construirConfiguracion();
                    AdvertiseData datos = construirDatos(payloadActual);
                    AdvertiseData respuesta = construirRespuesta(payloadActual);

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
                                if (listenerActualizacion != null) {
                                    listenerActualizacion.onBeaconActualizado(payloadActual);
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error al reiniciar beacon", e);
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
            manejador.removeCallbacksAndMessages(null);
            tareaActualizacion = null;
        }
    }

    private AdvertiseSettings construirConfiguracion() {
        return new AdvertiseSettings.Builder()
                //Equilibramos el consumo de la bateria y la velocidad de transmisión
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
                //Usamos el nivel de potencia más alto para la antena
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                //Le dice a los dispositivos que no seconecten a el, si no que solo escuchen
                .setConnectable(false)
                .build();
    }

    private AdvertiseData construirDatos(String payload) {
        AdvertiseData.Builder constructor = new AdvertiseData.Builder();

        try {
            String parte1;
            String parte2;

            if (payload.length() <= ConstantesBeacon.LIMITE_ADVERTISEMENT) {
                parte1 = payload;
                parte2 = "";
            } else {
                parte1 = payload.substring(0, ConstantesBeacon.LIMITE_ADVERTISEMENT);
                parte2 = payload.substring(ConstantesBeacon.LIMITE_ADVERTISEMENT);
            }

            if (!parte1.isEmpty()) {
                byte[] bytes1 = parte1.getBytes(StandardCharsets.UTF_8);
                constructor.addManufacturerData(ConstantesBeacon.MANUFACTURER_ID, bytes1);
            }

            constructor.setIncludeDeviceName(false);

            Log.d(TAG, ">>> CONSTRUYENDO ADV >>>");
            Log.d(TAG, "Payload original: '" + payload + "' (len=" + payload.length() + ")");
            Log.d(TAG, "Parte1 (ADV): '" + parte1 + "' (len=" + parte1.length() + ", bytes=" + parte1.getBytes(StandardCharsets.UTF_8).length + ")");
            Log.d(TAG, "Parte2 (SR): '" + parte2 + "' (len=" + parte2.length() + ")");
            Log.d(TAG, ">>> FIN CONSTRUYENDO ADV >>>");

        } catch (Exception e) {
            Log.e(TAG, "Error construirDatos", e);
        }

        return constructor.build();
    }

    private AdvertiseData construirRespuesta(String payload) {
        AdvertiseData.Builder constructor = new AdvertiseData.Builder();

        try {
            String parte2 = "";
            if (payload.length() > ConstantesBeacon.LIMITE_ADVERTISEMENT) {
                parte2 = payload.substring(ConstantesBeacon.LIMITE_ADVERTISEMENT);
            }

            if (!parte2.isEmpty()) {
                byte[] bytes2 = parte2.getBytes(StandardCharsets.UTF_8);
                constructor.addManufacturerData(ConstantesBeacon.MANUFACTURER_ID_2, bytes2);
                Log.d(TAG, ">>> SR ENVIADO >>>");
                Log.d(TAG, "SR payload: '" + parte2 + "' (len=" + parte2.length() + ", bytes=" + bytes2.length + ")");
                Log.d(TAG, ">>> FIN SR ENVIADO >>>");
            } else {
                Log.d(TAG, ">>> SR NO ENVIADO (payload <= " + ConstantesBeacon.LIMITE_ADVERTISEMENT + ") >>>");
            }

            constructor.setIncludeDeviceName(false);

        } catch (Exception e) {
            Log.e(TAG, "Error construirRespuesta", e);
        }

        return constructor.build();
    }

    private AdvertiseCallback obtenerCallback() {
        if (callbackAnuncio == null) {
            callbackAnuncio = new AdvertiseCallback() {
                @Override
                public void onStartSuccess(AdvertiseSettings settingsInEffect) {
                    Log.i(TAG, "Anuncio iniciado correctamente");
                }

                @Override
                public void onStartFailure(int errorCode) {
                    Log.e(TAG, "Anuncio falló con código: " + errorCode);
                    estaAnunciando = false;
                    if (listenerActualizacion != null) {
                        listenerActualizacion.onError("Error código: " + errorCode);
                    }
                }
            };
        }
        return callbackAnuncio;
    }
}