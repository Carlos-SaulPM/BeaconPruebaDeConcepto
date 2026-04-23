package fes.carlos.beaconpruebadeconcepto.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import fes.carlos.beaconpruebadeconcepto.R;

public class SelectorRolActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_selector_rol);
    }

    public void onClickProfesor(View v) {
        startActivity(new Intent(this, ProfesorActivity.class));
    }

    public void onClickAlumno(View v) {
        startActivity(new Intent(this, AlumnoActivity.class));
    }
}