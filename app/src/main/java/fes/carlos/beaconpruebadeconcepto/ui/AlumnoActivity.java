package fes.carlos.beaconpruebadeconcepto.ui;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import fes.carlos.beaconpruebadeconcepto.R;
import fes.carlos.beaconpruebadeconcepto.ble.ConstantesBeacon;
import fes.carlos.beaconpruebadeconcepto.ble.EscaneadorBeacon;

public class AlumnoActivity extends AppCompatActivity {

    private static final int REQUEST_PERMISOS = 1001;
    private static final int REQUEST_BLUETOOTH = 1002;

    private TextView textRssiNumero;
    private ProgressBar progressRssi;
    private TextView textDatosRecibidos;
    private TextView textEstado;
    private TextView textLogs;
    private Button btnEscanear;

    private TextView textDeviceId;
    private TextView textToken;
    private TextView textMensaje;
    private TextView textTimestamp;

    private boolean bluetoothHabilitado = false;
    private boolean estaEscaneando = false;
    private EscaneadorBeacon escaneador;
    private int ultimoRssi = -100;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_alumno);

        inicializarVistas();
        verificarBluetoothYPermisos();
        inicializarEscaneador();
    }

    private void inicializarVistas() {
        textRssiNumero = findViewById(R.id.textRssiNumero);
        progressRssi = findViewById(R.id.progressRssi);
        textDatosRecibidos = findViewById(R.id.textDatosRecibidos);
        textEstado = findViewById(R.id.textEstado);
        textLogs = findViewById(R.id.textLogs);
        btnEscanear = findViewById(R.id.btnEscanear);

        textDeviceId = findViewById(R.id.textDeviceId);
        textToken = findViewById(R.id.textToken);
        textMensaje = findViewById(R.id.textMensaje);
        textTimestamp = findViewById(R.id.textTimestamp);

        textRssiNumero.setText("-- dBm");
        btnEscanear.setEnabled(false);
    }

    private void verificarBluetoothYPermisos() {
        BluetoothManager bm = (BluetoothManager)
                getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm.getAdapter();

        if (adapter == null) {
            agregarLog("Error: Bluetooth no disponible");
            Toast.makeText(this, "Bluetooth no disponible",
                    Toast.LENGTH_LONG).show();
            return;
        }

        if (!adapter.isEnabled()) {
            agregarLog("AVISO: Bluetooth deshabilitado");
            Toast.makeText(this, "Por favor habilita Bluetooth",
                    Toast.LENGTH_LONG).show();
        } else {
            bluetoothHabilitado = true;
            agregarLog("Bluetooth OK");
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (checkSelfPermission(android.Manifest.permission.BLUETOOTH_SCAN)
                    != PackageManager.PERMISSION_GRANTED ||
                checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
                    != PackageManager.PERMISSION_GRANTED) {
                agregarLog("Solicitando permisos Bluetooth...");
                ActivityCompat.requestPermissions(this,
                        new String[]{
                            android.Manifest.permission.BLUETOOTH_SCAN,
                            android.Manifest.permission.BLUETOOTH_CONNECT
                        },
                        REQUEST_BLUETOOTH);
                return;
            }
        }

        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            agregarLog("Solicitando permiso de ubicación...");
            ActivityCompat.requestPermissions(this,
                    new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION},
                    REQUEST_PERMISOS);
            return;
        }

        if (bluetoothHabilitado) {
            btnEscanear.setEnabled(true);
        }
        agregarLog("Permisos OK");
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQUEST_BLUETOOTH) {
            boolean scanGranted = false;
            boolean connectGranted = false;

            for (int i = 0; i < permissions.length; i++) {
                if (android.Manifest.permission.BLUETOOTH_SCAN.equals(permissions[i])) {
                    scanGranted = (grantResults[i] == PackageManager.PERMISSION_GRANTED);
                } else if (android.Manifest.permission.BLUETOOTH_CONNECT.equals(permissions[i])) {
                    connectGranted = (grantResults[i] == PackageManager.PERMISSION_GRANTED);
                }
            }

            if (scanGranted && connectGranted) {
                agregarLog("Permisos Bluetooth concedidos");
                verificarPermisoUbicacion();
            } else {
                agregarLog("ERROR: Permisos Bluetooth denegados");
                Toast.makeText(this, "Se necesitan permisos de Bluetooth",
                        Toast.LENGTH_LONG).show();
            }
            return;
        }

        if (requestCode == REQUEST_PERMISOS) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                agregarLog("Permiso de ubicación concedido");
                Toast.makeText(this, "Permiso concedido",
                        Toast.LENGTH_SHORT).show();
                if (bluetoothHabilitado) {
                    btnEscanear.setEnabled(true);
                }
            } else {
                agregarLog("ERROR: Permiso de ubicación denegado");
                Toast.makeText(this, "Se necesita permiso de ubicación para escanear",
                        Toast.LENGTH_LONG).show();
                btnEscanear.setEnabled(false);
            }
        }
    }

    private void verificarPermisoUbicacion() {
        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            agregarLog("Solicitando permiso de ubicación...");
            ActivityCompat.requestPermissions(this,
                    new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION},
                    REQUEST_PERMISOS);
        } else {
            if (bluetoothHabilitado) {
                btnEscanear.setEnabled(true);
            }
            agregarLog("Permisos OK");
        }
    }

    private void inicializarEscaneador() {
        escaneador = new EscaneadorBeacon(this);
        escaneador.setListener(new EscaneadorBeacon.EscuchaBeacon() {
            @Override
            public void onBeaconEncontrado(EscaneadorBeacon.BeaconDetectado beacon) {
                runOnUiThread(() -> {
                    mostrarBeacon(beacon);
                });
            }

            @Override
            public void onBeaconEncontradoSenalDebil(EscaneadorBeacon.BeaconDetectado beacon) {
                runOnUiThread(() -> {
                    mostrarBeaconSenalDebil(beacon);
                });
            }

            @Override
            public void onEscaneoIniciado() {
                runOnUiThread(() -> {
                    estaEscaneando = true;
                    btnEscanear.setEnabled(false);
                    textEstado.setText("Estado: Escaneando...");
                    agregarLog("Escaneo iniciado");
                });
            }

            @Override
            public void onEscaneoDetenido() {
                runOnUiThread(() -> {
                    estaEscaneando = false;
                    btnEscanear.setEnabled(true);
                    textEstado.setText("Estado: Detenido");
                    agregarLog("Escaneo detenido");
                });
            }

            @Override
            public void onEscaneoTimeout() {
                runOnUiThread(() -> {
                    textEstado.setText("Estado: Timeout - No se encontraron beacons");
                    agregarLog("Timeout: No se detectaron beacons");
                    btnEscanear.setEnabled(true);
                });
            }

            @Override
            public void onEscaneoError(String error) {
                runOnUiThread(() -> {
                    agregarLog("ERROR: " + error);
                    Toast.makeText(AlumnoActivity.this, error,
                            Toast.LENGTH_SHORT).show();
                    btnEscanear.setEnabled(true);
                });
            }
        });
    }

    public void onClickEscanear(View v) {
        if (!bluetoothHabilitado) {
            Toast.makeText(this, "Habilita Bluetooth primero",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Se necesita permiso de ubicación",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        textDatosRecibidos.setText("--");
        textRssiNumero.setText("-- dBm");
        progressRssi.setProgress(0);

        escaneador.iniciarEscaneo();

        textEstado.setText("Estado: Escaneando...");
        agregarLog("Iniciando escaneo...");
    }

    private void mostrarBeacon(EscaneadorBeacon.BeaconDetectado beacon) {
        ultimoRssi = beacon.rssi;

        textRssiNumero.setText(beacon.rssi + " dBm");
        actualizarBarraRssi(beacon.rssi);

        mostrarDatosJson(beacon.payload);

        agregarLog("BEACON: " + beacon.payload.substring(0, Math.min(30, beacon.payload.length())) + " (" + beacon.rssi + " dBm)");
    }

    private void mostrarBeaconSenalDebil(EscaneadorBeacon.BeaconDetectado beacon) {
        ultimoRssi = beacon.rssi;

        textRssiNumero.setText(beacon.rssi + " dBm (débil)");
        actualizarBarraRssi(beacon.rssi);

        mostrarDatosJson(beacon.payload);

        agregarLog("BEACON DÉBIL: " + beacon.payload.substring(0, Math.min(30, beacon.payload.length())) + " (" + beacon.rssi + " dBm)");
    }

    private void mostrarDatosJson(String payload) {
        try {
            String[] partes = payload.split("\\|");

            String deviceId = "--";
            String token = "--";
            String mensaje = "--";
            String timestamp = "--";

            if (partes.length >= 1) deviceId = partes[0];
            if (partes.length >= 2) token = partes[1];
            if (partes.length >= 3) mensaje = partes[2];
            if (partes.length >= 4) timestamp = partes[3];

            textDeviceId.setText(deviceId);
            textToken.setText(token);
            textMensaje.setText(mensaje);
            textTimestamp.setText(timestamp);

            textDatosRecibidos.setText(
                    "ID: " + deviceId + "\n" +
                    "Token: " + token + "\n" +
                    "Mensaje: " + mensaje + "\n" +
                    "Time: " + timestamp + "\n" +
                    "RSSI: " + ultimoRssi + " dBm");

        } catch (Exception e) {
            textDeviceId.setText("Error parse");
            textToken.setText("Error parse");
            textMensaje.setText("Error parse");
            textTimestamp.setText("Error parse");

            textDatosRecibidos.setText("Payload raw: " + payload);
            agregarLog("Error parse: " + e.getMessage());
        }
    }

    private void actualizarBarraRssi(int rssi) {
        int minimo = ConstantesBeacon.RSSI_MINIMO;
        int maximo = ConstantesBeacon.RSSI_MAXIMO;

        int progreso = ((rssi - minimo) * 100) / (maximo - minimo);
        progreso = Math.max(0, Math.min(100, progreso));

        progressRssi.setProgress(progreso);

        int color;
        if (rssi >= -50) {
            color = getColor(R.color.green);
        } else if (rssi >= -70) {
            color = getColor(R.color.orange);
        } else {
            color = getColor(R.color.red);
        }
        progressRssi.setProgressTintList(android.content.res.ColorStateList.valueOf(color));
    }

    private void agregarLog(String mensaje) {
        String logActual = textLogs.getText().toString();
        String[] lineas = logActual.split("\n");
        if (lineas.length > 20) {
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i < lineas.length; i++) {
                sb.append(lineas[i]).append("\n");
            }
            sb.append("> ").append(mensaje);
            textLogs.setText(sb.toString());
        } else {
            textLogs.setText(logActual + "\n> " + mensaje);
        }
    }

    @Override
    protected void onDestroy() {
        if (estaEscaneando) {
            escaneador.detenerEscaneo();
        }
        super.onDestroy();
    }
}