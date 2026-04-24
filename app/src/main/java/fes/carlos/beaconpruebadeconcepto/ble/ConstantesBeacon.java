package fes.carlos.beaconpruebadeconcepto.ble;

public class ConstantesBeacon {

    private ConstantesBeacon() {
        throw new IllegalStateException("Clase de utilidad");
    }

    public static final int MANUFACTURER_ID = 0x0001;

    public static final int MANUFACTURER_ID_2 = 0x0002;

    public static final int LIMITE_ADVERTISEMENT = 20;

    public static final int LIMITE_PAYLOAD = 50;

    public static final int TIEMPO_ACTUALIZACION_MS = 30000;

    public static final int TIEMPO_ESCANEO_MS = 15000;

    public static final int UMBRAL_RSSI = -80;

    public static final int RSSI_MINIMO = -100;

    public static final int RSSI_MAXIMO = -30;

    public static final String PAYLOAD_DEFAULT = "TESTBEACON";
}