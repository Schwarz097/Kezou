package com.example.kezou.direction;

import android.content.Context;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

import java.util.function.DoubleConsumer;

public class Compass implements SensorEventListener {

    private final SensorManager manager;
    private final Sensor sensor;
    private final DoubleConsumer listener;

    private final float[] rotation = new float[9];
    private final float[] orientation = new float[3];

    public Compass(Context context, DoubleConsumer listener) {
        this.manager = (SensorManager)
                context.getSystemService(Context.SENSOR_SERVICE);

        this.sensor = manager.getDefaultSensor(
                Sensor.TYPE_ROTATION_VECTOR
        );

        this.listener = listener;
    }

    public boolean start() {
        return sensor != null && manager.registerListener(
                this,
                sensor,
                SensorManager.SENSOR_DELAY_UI
        );
    }

    public void stop() {
        manager.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        SensorManager.getRotationMatrixFromVector(
                rotation,
                event.values
        );

        SensorManager.getOrientation(rotation, orientation);

        double azimuth = Math.toDegrees(orientation[0]);
        azimuth = (azimuth + 360) % 360;

        listener.accept(azimuth);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    public static double toTrueAzimuth(
            double magneticAzimuth,
            double latitude,
            double longitude) {

        GeomagneticField field = new GeomagneticField(
                (float) latitude,
                (float) longitude,
                0,
                System.currentTimeMillis()
        );

        double azimuth = magneticAzimuth + field.getDeclination();

        return (azimuth + 360) % 360;
    }
}