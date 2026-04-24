package fes.carlos.beaconpruebadeconcepto.ble;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.SparseArray;

import java.nio.charset.StandardCharsets;
import java.util.List;

public class EscaneadorBeacon {

    private static final String TAG = "EscaneadorBeacon";

    private final Context contexto;
    private final BluetoothLeScanner escanner;
    private final Handler manejador;
    private final BluetoothAdapter adaptadorBluetooth;

    private boolean estaEscaneando = false;

    private ScanCallback callbackEscaneo;
    private Runnable tareaTimeout;
    private EscuchaBeacon listener;

    private String ultimoMac = "";
    private String payloadAnterior = "";

    public static class BeaconDetectado {
        public String payload;
        public String nombreDispositivo;
        public String direccionMac;
        public int rssi;
        public long timestamp;

        public BeaconDetectado(String payload, String nombre, String mac, int rssi) {
            this.payload = payload;
            this.nombreDispositivo = nombre;
            this.direccionMac = mac;
            this.rssi = rssi;
            this.timestamp = System.currentTimeMillis();
        }

        @Override
        public String toString() {
            return "BeaconDetectado{" +
                    "payload='" + payload + '\'' +
                    ", nombre='" + nombreDispositivo + '\'' +
                    ", rssi=" + rssi +
                    '}';
        }
    }

    public interface EscuchaBeacon {
        void onBeaconEncontrado(BeaconDetectado beacon);
        void onBeaconEncontradoSenalDebil(BeaconDetectado beacon);
        void onEscaneoIniciado();
        void onEscaneoDetenido();
        void onEscaneoTimeout();
        void onEscaneoError(String error);
    }

    public EscaneadorBeacon(Context contexto) {
        this.contexto = contexto;
        this.manejador = new Handler(Looper.getMainLooper());

        BluetoothManager bluetoothManager = (BluetoothManager)
                contexto.getSystemService(Context.BLUETOOTH_SERVICE);
        this.adaptadorBluetooth = bluetoothManager.getAdapter();
        this.escanner = adaptadorBluetooth != null ?
                adaptadorBluetooth.getBluetoothLeScanner() : null;
    }

    public void setListener(EscuchaBeacon listener) {
        this.listener = listener;
    }

    public boolean isEstaEscaneando() {
        return estaEscaneando;
    }

    public void iniciarEscaneo() {
        if (escanner == null) {
            Log.e(TAG, "Escanner BLE no disponible");
            if (listener != null) {
                listener.onEscaneoError("Escanner BLE no disponible");
            }
            return;
        }

        ultimoMac = "";
        payloadAnterior = "";

        ScanSettings settings = new ScanSettings.Builder()
                //El escaneo debe trabajar al maximo y escanea constantemente
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .setReportDelay(0)
                .build();

        try {
            escanner.startScan(null, settings, obtenerCallback());
            iniciarTimeout();

            estaEscaneando = true;
            Log.i(TAG, "Escaneo iniciado");

            if (listener != null) {
                listener.onEscaneoIniciado();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error al iniciar escaneo", e);
            if (listener != null) {
                listener.onEscaneoError("Error: " + e.getMessage());
            }
        }
    }

    public void detenerEscaneo() {
        detenerTimeout();

        if (escanner != null && estaEscaneando) {
            try {
                escanner.stopScan(obtenerCallback());
            } catch (Exception e) {
                Log.w(TAG, "Error al detener escaneo", e);
            }
        }

        estaEscaneando = false;
        ultimoMac = "";
        payloadAnterior = "";
        Log.i(TAG, "Escaneo detenido");

        if (listener != null) {
            listener.onEscaneoDetenido();
        }
    }

    private void iniciarTimeout() {
        tareaTimeout = new Runnable() {
            @Override
            public void run() {
                if (estaEscaneando) {
                    detenerEscaneo();
                    if (listener != null) {
                        listener.onEscaneoTimeout();
                    }
                }
            }
        };
        manejador.postDelayed(tareaTimeout, ConstantesBeacon.TIEMPO_ESCANEO_MS);
    }

    private void detenerTimeout() {
        if (tareaTimeout != null) {
            manejador.removeCallbacks(tareaTimeout);
            manejador.removeCallbacksAndMessages(null);
            tareaTimeout = null;
        }
    }

    private ScanCallback obtenerCallback() {
        if (callbackEscaneo == null) {
            callbackEscaneo = new ScanCallback() {
                @Override
                public void onScanResult(int callbackType, ScanResult result) {
                    procesarResultado(result);
                }

                @Override
                public void onBatchScanResults(List<ScanResult> results) {
                    for (ScanResult result : results) {
                        procesarResultado(result);
                    }
                }

                @Override
                public void onScanFailed(int errorCode) {
                    Log.e(TAG, "Escaneo falló: " + errorCode);
                    estaEscaneando = false;
                    if (listener != null) {
                        listener.onEscaneoError("Error escaneo: " + errorCode);
                    }
                }
            };
        }
        return callbackEscaneo;
    }

    private void procesarResultado(ScanResult resultado) {
        if (resultado.getScanRecord() == null) {
            return;
        }

        String nombre = resultado.getDevice().getName();
        String mac = resultado.getDevice().getAddress();
        int rssi = resultado.getRssi();

        SparseArray<byte[]> manufacturerDataMap = resultado.getScanRecord().getManufacturerSpecificData();

        if (manufacturerDataMap == null || manufacturerDataMap.size() == 0) {
            return;
        }

        byte[] manufacturerData = manufacturerDataMap.get(ConstantesBeacon.MANUFACTURER_ID);

        if (manufacturerData == null || manufacturerData.length == 0) {
            return;
        }

        Log.d(TAG, ">>> RECIBIDO >>>");
        Log.d(TAG, "MAC: " + mac);
        Log.d(TAG, "RSSI: " + rssi);
        Log.d(TAG, "Manufacturer IDs disponibles: " + manufacturerDataMap.size());

        for (int i = 0; i < manufacturerDataMap.size(); i++) {
            int key = manufacturerDataMap.keyAt(i);
            byte[] data = manufacturerDataMap.get(key);
            Log.d(TAG, "  ID 0x" + String.format("%04X", key) + ": " + data.length + " bytes");
        }

        String payloadAdv = new String(manufacturerData, StandardCharsets.UTF_8).trim();

        Log.d(TAG, "MANUFACTURER 1 (0x" + String.format("%04X", ConstantesBeacon.MANUFACTURER_ID) + ") bytes: " + manufacturerData.length);
        Log.d(TAG, "MANUFACTURER 1 raw hex: " + bytesToHex(manufacturerData));
        Log.d(TAG, "MANUFACTURER 1 string: '" + payloadAdv + "'");

        byte[] manufacturerData2 = manufacturerDataMap.get(ConstantesBeacon.MANUFACTURER_ID_2);
        String payloadScanResp = "";
        if (manufacturerData2 != null && manufacturerData2.length > 0) {
            payloadScanResp = new String(manufacturerData2, StandardCharsets.UTF_8).trim();
            Log.d(TAG, "MANUFACTURER 2 (0x" + String.format("%04X", ConstantesBeacon.MANUFACTURER_ID_2) + ") bytes: " + manufacturerData2.length);
            Log.d(TAG, "MANUFACTURER 2 raw hex: " + bytesToHex(manufacturerData2));
            Log.d(TAG, "MANUFACTURER 2 string: '" + payloadScanResp + "'");
        } else {
            Log.d(TAG, "MANUFACTURER 2 NO RECIBIDO (null o vacio)");
        }

        if (!mac.equals(ultimoMac)) {
            ultimoMac = mac;
            payloadAnterior = "";
        }

        String payload;
        if (!payloadScanResp.isEmpty()) {
            payload = payloadAdv + payloadScanResp;
            Log.d(TAG, "COMBINADO: '" + payload + "' (" + manufacturerData.length + "+" + manufacturerData2.length + "=" + (manufacturerData.length + manufacturerData2.length) + " bytes)");
        } else {
            payload = payloadAdv;
            Log.d(TAG, "SOLO ADV (SR vacio): '" + payload + "' (" + manufacturerData.length + " bytes)");
        }
        Log.d(TAG, ">>> FIN RECIBIDO >>>");

        BeaconDetectado beacon = new BeaconDetectado(payload, nombre, mac, rssi);

        if (listener != null) {
            if (rssi >= ConstantesBeacon.UMBRAL_RSSI) {
                listener.onBeaconEncontrado(beacon);
            } else {
                listener.onBeaconEncontradoSenalDebil(beacon);
            }
        }
    }

    private String bytesToHex(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(bytes.length, 50); i++) {
            sb.append(String.format("%02X ", bytes[i]));
        }
        return sb.toString().trim();
    }
}