package com.example.kezou.direction;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import java.util.function.Consumer;

public class Locator implements LocationListener {

    private final Context context;
    private final LocationManager manager;
    private final Consumer<Location> listener;

    private boolean running;

    public Locator(Context context, Consumer<Location> listener) {
        this.context = context;
        this.manager = (LocationManager)
                context.getSystemService(Context.LOCATION_SERVICE);
        this.listener = listener;
    }

    public boolean start() {
        if (running) {
            return true;
        }

        boolean fine = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;

        boolean coarse = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;

        if ((!fine && !coarse) || manager == null) {
            return false;
        }

        if (fine && manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            manager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    2000,
                    0,
                    this,
                    Looper.getMainLooper()
            );

            running = true;
        }

        if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            manager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    2000,
                    0,
                    this,
                    Looper.getMainLooper()
            );

            running = true;
        }

        return running;
    }

    public void stop() {
        if (running) {
            manager.removeUpdates(this);
            running = false;
        }
    }

    @Override
    public void onLocationChanged(Location location) {
        listener.accept(location);
    }

    @Override
    public void onProviderEnabled(String provider) {
    }

    @Override
    public void onProviderDisabled(String provider) {
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {
    }
}