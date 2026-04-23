package fes.carlos.beaconpruebadeconcepto.ble;

public class ConstantesBeacon {

    public static final int MANUFACTURER_ID = 0x0001;

    public static final int MANUFACTURER_ID_2 = 0x0002;

    public static final int LIMITE_PAYLOAD = 50;

    public static final int MAX_TOKEN = 35;
    public static final int MAX_MENSAJE = 15;

    public static final int TIEMPO_ACTUALIZACION_MS = 30000;

    public static final int TIEMPO_ESCANEO_MS = 15000;

    public static final int UMBRAL_RSSI = -80;

    public static final int RSSI_MINIMO = -100;
    public static final int RSSI_MAXIMO = -30;

    public static final String[] MATERIAS = {
        "ING-SOFTWARE-001",
        "BD-DATOS-001",
        "MATEMATICA-001",
        "FISICA-001",
        "QUIMICA-001"
    };

    public static final String[] MATERIAS_NOMBRES = {
        "Ing. Software",
        "Bases de Datos",
        "Matemáticas",
        "Física",
        "Química"
    };

    public static String obtenerUuidCorto(String uuidCompleto) {
        if (uuidCompleto == null) return "";
        if (uuidCompleto.startsWith("ING-SOFTWARE")) return "ING-S";
        if (uuidCompleto.startsWith("BD-DATOS")) return "BD-DA";
        if (uuidCompleto.startsWith("MATEMATICA")) return "MATEM";
        if (uuidCompleto.startsWith("FISICA")) return "FISIC";
        if (uuidCompleto.startsWith("QUIMICA")) return "QUIMI";
        if (uuidCompleto.length() > 5) return uuidCompleto.substring(0, 5);
        return uuidCompleto;
    }

    public static String obtenerUuidCompleto(String uuidCorto) {
        if (uuidCorto == null) return "";
        if (uuidCorto.startsWith("ING-S")) return "ING-SOFTWARE-001";
        if (uuidCorto.startsWith("BD-DA")) return "BD-DATOS-001";
        if (uuidCorto.startsWith("MATEM")) return "MATEMATICA-001";
        if (uuidCorto.startsWith("FISIC")) return "FISICA-001";
        if (uuidCorto.startsWith("QUIMI")) return "QUIMICA-001";
        return uuidCorto;
    }

    public static int obtenerIndiceMateria(String uuid) {
        if (uuid == null) return -1;
        for (int i = 0; i < MATERIAS.length; i++) {
            if (MATERIAS[i].equals(uuid)) return i;
        }
        return -1;
    }
}