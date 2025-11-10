package com.example.compass;

import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity implements SensorEventListener {
    private SensorManager sensorManager;
    private Sensor rotationVector, accelerometer, magnetometer;

    private ImageView dialView, needleView;
    private TextView degreesView, dirView, statusView;
    private final float[] accel = new float[3];
    private final float[] magnet = new float[3];
    private boolean hasAccel = false, hasMag = false;

    private float lastAzimuth = 0f; // heading for readout
    private float lastDial = 0f;    // current rotation applied to the dial


    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        dialView = findViewById(R.id.compassDial);
        needleView = findViewById(R.id.compassNeedle);
        degreesView = findViewById(R.id.txtDegrees);
        dirView = findViewById(R.id.txtDirection);
        statusView = findViewById(R.id.txtStatus);
        needleView.setRotation(0f);

        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotationVector = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        accelerometer  = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        magnetometer   = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);

        if (rotationVector != null) statusView.setText("OK: Rotation Vector");
        else if (accelerometer != null && magnetometer != null) statusView.setText("OK: Accel+Mag fallback");
        else statusView.setText("No required sensors");
    }

    @Override protected void onResume() {
        super.onResume();
        if (rotationVector != null) {
            sensorManager.registerListener(this, rotationVector, SensorManager.SENSOR_DELAY_UI);
        } else {
            if (accelerometer != null)
                sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
            if (magnetometer != null)
                sensorManager.registerListener(this, magnetometer, SensorManager.SENSOR_DELAY_UI);
        }
    }

    @Override protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
    }

    @SuppressLint("DefaultLocale")
    @Override public void onSensorChanged(SensorEvent event) {
        float azimuthDeg;

        if (event.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR)
        {
            float[] rot = new float[9];
            float[] orient = new float[3];
            SensorManager.getRotationMatrixFromVector(rot, event.values);
            float[] rotRemapped = new float[9];
            // Use device natural axis remap to get correct heading in portrait
            SensorManager.remapCoordinateSystem(
                    rot,
                    SensorManager.AXIS_X,
                    SensorManager.AXIS_Z,
                    rotRemapped
            );
            SensorManager.getOrientation(rotRemapped, orient);
            azimuthDeg = (float) Math.toDegrees(orient[0]);
        }
        else {
            if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
                System.arraycopy(lowPass(event.values, accel), 0, accel, 0, 3);
                hasAccel = true;
            } else if (event.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
                System.arraycopy(lowPass(event.values, magnet), 0, magnet, 0, 3);
                hasMag = true;
            } else return;

            if (!(hasAccel && hasMag)) return;

            float[] R = new float[9], I = new float[9], orient = new float[3];
            boolean ok = SensorManager.getRotationMatrix(R, I, accel, magnet);
            if (!ok) return;

            float[] Rm = new float[9];
            SensorManager.remapCoordinateSystem(R, SensorManager.AXIS_X, SensorManager.AXIS_Z, Rm);
            SensorManager.getOrientation(Rm, orient);
            azimuthDeg = (float) Math.toDegrees(orient[0]);
        }

        // Normalize to [0,360)
        azimuthDeg = (azimuthDeg + 360f) % 360f;

        // Rotate the DIAL so the fixed needle appears to point to heading.
        // Dial rotation is the negative azimuth.
        float targetDial = -azimuthDeg;

        // shortest-arc interpolation for the dial
        float fromDial = lastDial;
        float toDial = targetDial;
        if (Math.abs(toDial - fromDial) > 180f) {
            if (toDial > fromDial) fromDial += 360f; else toDial += 360f;
        }

        ObjectAnimator anim = ObjectAnimator.ofFloat(dialView, "rotation", fromDial, toDial);
        anim.setDuration(250);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.start();

        // commit states
        lastDial = ((targetDial % 360f) + 360f) % 360f;
        lastAzimuth = azimuthDeg % 360f;

        // readout based on true heading
        degreesView.setText(String.format("%.0f°", lastAzimuth));
        dirView.setText(bearingToCardinal(lastAzimuth));

    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {
        switch (accuracy) {
            case SensorManager.SENSOR_STATUS_NO_CONTACT:
            case SensorManager.SENSOR_STATUS_UNRELIABLE:
                statusView.setText("Calibrate: move in 8-figure");
                break;
            default:
                // do nothing
        }
    }

    private static float[] lowPass(float[] input, float[] output) {
        final float alpha = 0.2f;
        if (output[0] == 0f && output[1] == 0f && output[2] == 0f)
            return input.clone();
        output[0] = output[0] + alpha * (input[0] - output[0]);
        output[1] = output[1] + alpha * (input[1] - output[1]);
        output[2] = output[2] + alpha * (input[2] - output[2]);
        return output;
    }

    private static String bearingToCardinal(float deg) {
        final String[] dirs = {"N","NNE","NE","ENE","E","ESE","SE","SSE",
                "S","SSW","SW","WSW","W","WNW","NW","NNW"};
        int idx = Math.round(deg / 22.5f) % 16;
        return dirs[idx];
    }
}
