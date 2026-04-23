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
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ProgressBar;
import android.text.Editable;
import android.text.TextWatcher;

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
    private TextView textContador;
    private Switch switchAndroidId;
    private Switch switchTimestamp;
    private Button btnIniciar;
    private Button btnDetener;
    private Button btnLimpiarLogs;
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
        configurarContador();
    }

    private void configurarContador() {
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                actualizarContador();
            }
        };

        editToken.addTextChangedListener(watcher);
        editPayload.addTextChangedListener(watcher);

        switchAndroidId.setOnCheckedChangeListener((buttonView, isChecked) -> actualizarContador());
        switchTimestamp.setOnCheckedChangeListener((buttonView, isChecked) -> actualizarContador());

        actualizarContador();
    }

    private void actualizarContador() {
        boolean incluirId = switchAndroidId.isChecked();
        boolean incluirTiempo = switchTimestamp.isChecked();

        String token = editToken.getText().toString();
        String mensaje = editPayload.getText().toString();

        int separadores = 0;
        if (incluirId) separadores++;
        if (!mensaje.isEmpty()) separadores++;
        if (incluirTiempo) separadores++;

        int caracteresReservados = separadores;
        if (incluirId) caracteresReservados += androidId.length();
        if (incluirTiempo) caracteresReservados += 10;

        int disponibles = ConstantesBeacon.LIMITE_PAYLOAD - caracteresReservados;
        int usados = token.length() + mensaje.length();
        int restantes = disponibles - usados;

        textContador.setText("Restantes: " + Math.max(0, restantes) + " caracteres");

        if (restantes < 0) {
            textContador.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
        } else {
            textContador.setTextColor(getResources().getColor(R.color.dark_gray));
        }

        int maxCampo = Math.max(0, disponibles);
        editToken.setFilters(new android.text.InputFilter[]{
            new android.text.InputFilter.LengthFilter(maxCampo)
        });
        editPayload.setFilters(new android.text.InputFilter[]{
            new android.text.InputFilter.LengthFilter(maxCampo)
        });
    }

    private void inicializarVistas() {
        editToken = findViewById(R.id.editToken);
        editPayload = findViewById(R.id.editPayload);
        textDeviceId = findViewById(R.id.textDeviceId);
        textEstado = findViewById(R.id.textEstado);
        textDatosEnviados = findViewById(R.id.textDatosEnviados);
        textLogs = findViewById(R.id.textLogs);
        textContador = findViewById(R.id.textContador);
        switchAndroidId = findViewById(R.id.switchAndroidId);
        switchTimestamp = findViewById(R.id.switchTimestamp);
        btnIniciar = findViewById(R.id.btnIniciar);
        btnDetener = findViewById(R.id.btnDetener);
        btnLimpiarLogs = findViewById(R.id.btnLimpiarLogs);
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

        boolean incluirId = switchAndroidId.isChecked();
        boolean incluirTiempo = switchTimestamp.isChecked();

        StringBuilder payloadBuilder = new StringBuilder();

        if (incluirId) {
            payloadBuilder.append(androidId).append("|");
        }
        payloadBuilder.append(token);
        if (!mensaje.isEmpty()) {
            payloadBuilder.append("|").append(mensaje);
        }
        if (incluirTiempo) {
            payloadBuilder.append("|").append(System.currentTimeMillis() / 1000);
        }

        String payload = payloadBuilder.toString();

        if (payload.length() > ConstantesBeacon.LIMITE_PAYLOAD) {
            Toast.makeText(this, "Datos muy largos para el beacon",
                    Toast.LENGTH_SHORT).show();
            return;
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

    public void onClickLimpiarLogs(View v) {
        textLogs.setText("> Historial limpiado");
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