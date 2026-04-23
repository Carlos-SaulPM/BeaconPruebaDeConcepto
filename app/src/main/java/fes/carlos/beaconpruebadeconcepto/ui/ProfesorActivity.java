package fes.carlos.beaconpruebadeconcepto.ui;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ProgressBar;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import fes.carlos.beaconpruebadeconcepto.R;
import fes.carlos.beaconpruebadeconcepto.ble.AnuncianteBeacon;
import fes.carlos.beaconpruebadeconcepto.ble.ConstantesBeacon;

public class ProfesorActivity extends AppCompatActivity {

    private static final int REQUEST_BLUETOOTH = 1001;

    private EditText editToken;
    private EditText editPayload;
    private TextView textDeviceId;
    private TextView textEstado;
    private TextView textDatosEnviados;
    private TextView textLogs;
    private Button btnIniciar;
    private Button btnDetener;
    private ProgressBar progressBeacon;

    private boolean bluetoothHabilitado = false;
    private boolean estaAnunciando = false;
    private AnuncianteBeacon anunciante;

    private String androidId = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profesor);

        inicializarVistas();
        obtenerAndroidId();
        verificarBluetooth();
        inicializarAnunciante();
    }

    private void inicializarVistas() {
        editToken = findViewById(R.id.editToken);
        editPayload = findViewById(R.id.editPayload);
        textDeviceId = findViewById(R.id.textDeviceId);
        textEstado = findViewById(R.id.textEstado);
        textDatosEnviados = findViewById(R.id.textDatosEnviados);
        textLogs = findViewById(R.id.textLogs);
        btnIniciar = findViewById(R.id.btnIniciar);
        btnDetener = findViewById(R.id.btnDetener);
        progressBeacon = findViewById(R.id.progressBeacon);

        btnIniciar.setEnabled(false);
        btnDetener.setEnabled(false);
    }

    private void obtenerAndroidId() {
        try {
            androidId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
            if (androidId == null || androidId.isEmpty()) {
                androidId = "unknown";
            }
            textDeviceId.setText(androidId);
            agregarLog("Android ID: " + androidId);
        } catch (Exception e) {
            androidId = "error";
            textDeviceId.setText("Error: " + e.getMessage());
            agregarLog("Error al obtener Android ID");
        }
    }

    private void verificarBluetooth() {
        BluetoothManager bm = (BluetoothManager)
                getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm.getAdapter();

        if (adapter == null) {
            agregarLog("Error: Bluetooth no disponible en este dispositivo");
            Toast.makeText(this, "Bluetooth no disponible",
                    Toast.LENGTH_LONG).show();
            return;
        }

        if (!adapter.isEnabled()) {
            agregarLog("AVISO: Bluetooth deshabilitado");
            Toast.makeText(this, "Por favor habilita Bluetooth",
                    Toast.LENGTH_LONG).show();
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (checkSelfPermission(android.Manifest.permission.BLUETOOTH_ADVERTISE)
                    != PackageManager.PERMISSION_GRANTED ||
                checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
                    != PackageManager.PERMISSION_GRANTED) {
                agregarLog("Solicitando permisos Bluetooth...");
                ActivityCompat.requestPermissions(this,
                        new String[]{
                            android.Manifest.permission.BLUETOOTH_ADVERTISE,
                            android.Manifest.permission.BLUETOOTH_CONNECT
                        },
                        REQUEST_BLUETOOTH);
                return;
            }
        }

        bluetoothHabilitado = true;
        btnIniciar.setEnabled(true);
        agregarLog("Bluetooth OK");
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQUEST_BLUETOOTH) {
            boolean advertiseGranted = false;
            boolean connectGranted = false;

            for (int i = 0; i < permissions.length; i++) {
                if (android.Manifest.permission.BLUETOOTH_ADVERTISE.equals(permissions[i])) {
                    advertiseGranted = (grantResults[i] == PackageManager.PERMISSION_GRANTED);
                } else if (android.Manifest.permission.BLUETOOTH_CONNECT.equals(permissions[i])) {
                    connectGranted = (grantResults[i] == PackageManager.PERMISSION_GRANTED);
                }
            }

            if (advertiseGranted && connectGranted) {
                agregarLog("Permisos Bluetooth concedidos");
                bluetoothHabilitado = true;
                btnIniciar.setEnabled(true);
            } else {
                agregarLog("ERROR: Permisos Bluetooth denegados");
                Toast.makeText(this, "Se necesitan permisos de Bluetooth",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void inicializarAnunciante() {
        anunciante = new AnuncianteBeacon(this);
        anunciante.setListener(new AnuncianteBeacon.ActualizacionListener() {
            @Override
            public void onBeaconActualizado(String payload) {
                runOnUiThread(() -> {
                    textDatosEnviados.setText("Enviando: " + payload);
                    agregarLog("Beacon actualizado: " + payload);
                });
            }

            @Override
            public void onError(String mensaje) {
                runOnUiThread(() -> {
                    agregarLog("ERROR: " + mensaje);
                    Toast.makeText(ProfesorActivity.this, mensaje,
                            Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

public void onClickIniciar(View v) {
        String token = editToken.getText().toString().trim();
        String mensaje = editPayload.getText().toString().trim();

        if (token.isEmpty()) {
            Toast.makeText(this, "Ingresa el token de asistencia",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (!bluetoothHabilitado) {
            Toast.makeText(this, "Habilita Bluetooth primero",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        String timestamp = String.valueOf(System.currentTimeMillis() / 1000);

        String payload;
        if (!mensaje.isEmpty()) {
            payload = androidId + "|" + token + "|" + mensaje + "|" + timestamp;
        } else {
            payload = androidId + "|" + token + "|" + timestamp;
        }

        if (payload.length() > ConstantesBeacon.LIMITE_PAYLOAD) {
            payload = payload.substring(0, ConstantesBeacon.LIMITE_PAYLOAD);
            agregarLog("AVISO: Payload truncado a " + ConstantesBeacon.LIMITE_PAYLOAD + " bytes");
        }

        agregarLog("Payload (" + payload.length() + " bytes): " + payload);

        if (!anunciante.iniciarAnuncio(payload)) {
            agregarLog("ERROR: No se pudo iniciar el beacon");
            return;
        }

        estaAnunciando = true;
        btnIniciar.setEnabled(false);
        btnDetener.setEnabled(true);
        textEstado.setText("Estado: Emitiendo beacon...");
        textDatosEnviados.setText("Enviando: " + payload);
        progressBeacon.setVisibility(View.VISIBLE);

        agregarLog("Beacon iniciado - ID: " + androidId);
    }

    public void onClickDetener(View v) {
        if (anunciante != null) {
            anunciante.detenerAnuncio();
        }

        estaAnunciando = false;
        btnIniciar.setEnabled(true);
        btnDetener.setEnabled(false);
        textEstado.setText("Estado: Detenido");
        progressBeacon.setVisibility(View.GONE);

        agregarLog("Beacon detenido");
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
        if (estaAnunciando && anunciante != null) {
            anunciante.detenerAnuncio();
        }
        super.onDestroy();
    }
}