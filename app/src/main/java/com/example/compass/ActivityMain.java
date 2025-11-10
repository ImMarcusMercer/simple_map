package com.example.compass;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.animation.Animation;
import android.view.animation.RotateAnimation;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class ActivityMain extends AppCompatActivity implements SensorEventListener {

    private Float azimuth_angle;
    private SensorManager compassSensorManager;
    private Sensor accelerometer;
    private Sensor magnetometer;
    private TextView tv_degrees;
    private ImageView iv_compass;
    private float current_degree = 0f;

    private float[] accel_read;
    private float[] magnetic_read;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        compassSensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        accelerometer = compassSensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        magnetometer = compassSensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);

        tv_degrees = findViewById(R.id.tv_degrees);
        iv_compass = findViewById(R.id.iv_compass);
    }

    @Override
    protected void onResume() {
        super.onResume();
        compassSensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        compassSensorManager.registerListener(this, magnetometer, SensorManager.SENSOR_DELAY_UI);
    }

    @Override
    protected void onPause() {
        super.onPause();
        compassSensorManager.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            accel_read = event.values.clone();
        }
        if (event.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
            magnetic_read = event.values.clone();
        }

        if (accel_read != null && magnetic_read != null) {
            float[] R = new float[9];
            float[] I = new float[9];
            boolean successful_read = SensorManager.getRotationMatrix(R, I, accel_read, magnetic_read);

            if (successful_read) {
                float[] orientation = new float[3];
                SensorManager.getOrientation(R, orientation);
                azimuth_angle = orientation[0];
                float degrees = (float) Math.toDegrees(azimuth_angle);
                int degreesInt = Math.round(degrees);
                if (degreesInt < 0) degreesInt += 360;
//                tv_degrees.setText(degreesInt + "° ");
                if (degreesInt == 0){
                    tv_degrees.setText(degreesInt + "° N");
                }
                if (degreesInt >= 1 && degreesInt <= 89){
                    tv_degrees.setText(degreesInt + "° NE");
                }
                if(degreesInt ==90){
                    tv_degrees.setText("0° E");
                }
                if(degreesInt >=91 && degreesInt <= 179){
                    int temporary=180-degreesInt;
                    tv_degrees.setText(temporary + "° SE");
                }
                if(degreesInt == 180){
                    tv_degrees.setText( "0° S");
                }
                if(degreesInt >=181 && degreesInt <= 269){
                    int temporary=degreesInt-180;
                    tv_degrees.setText(temporary + "° SW");
                }
                if(degreesInt == 270){
                    tv_degrees.setText( "0° W");
                }
                if(degreesInt >=271 && degreesInt <= 359){
                    int temporary=360-degreesInt;
                    tv_degrees.setText(temporary + "° NW");
                }



                RotateAnimation rotate = new RotateAnimation(current_degree, -degreesInt,
                        Animation.RELATIVE_TO_SELF, 0.5f,
                        Animation.RELATIVE_TO_SELF, 0.5f);
                rotate.setDuration(100);
                rotate.setFillAfter(true);
                iv_compass.startAnimation(rotate);
                current_degree = -degreesInt;
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Optional: Handle accuracy changes if needed
    }
}