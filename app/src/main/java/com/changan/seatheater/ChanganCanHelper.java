package com.changan.seatheater;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.util.Log;
import java.lang.reflect.Method;

public class ChanganCanHelper {
    private static final String TAG = "ChanganCanHelper";
    public static final int PROP_SEAT_HEAT = 356517131;
    public static final int ZONE_DRIVER = 1;
    public static final int ZONE_PASSENGER = 4;
    public static final int SENSOR_ENV_TEMP = 291504901;

    private Object carInstance;
    private Object hvacManager;
    private Object sensorManager;
    private boolean isConnected = false;

    public interface OnStatusListener {
        void onConnectionChanged(boolean connected, float ambientTemp);
    }

    private OnStatusListener listener;

    public void connect(Context context, OnStatusListener statusListener) {
        this.listener = statusListener;
        try {
            Class<?> carClass = Class.forName("android.car.Car");
            Method createCar = carClass.getMethod("createCar", Context.class, ServiceConnection.class);
            carInstance = createCar.invoke(null, context.getApplicationContext(), new ServiceConnection() {
                @Override
                public void onServiceConnected(ComponentName name, IBinder service) {
                    try {
                        Method getCarManager = carClass.getMethod("getCarManager", String.class);
                        hvacManager = getCarManager.invoke(carInstance, "hvac");
                        sensorManager = getCarManager.invoke(carInstance, "sensor");
                        isConnected = (hvacManager != null);
                        float temp = readAmbientTemp();
                        if (listener != null) listener.onConnectionChanged(isConnected, temp);
                    } catch (Exception e) {
                        Log.e(TAG, "Error getting managers", e);
                    }
                }

                @Override
                public void onServiceDisconnected(ComponentName name) {
                    isConnected = false;
                    if (listener != null) listener.onConnectionChanged(false, Float.NaN);
                }
            });
            Method connectMethod = carClass.getMethod("connect");
            connectMethod.invoke(carInstance);
        } catch (Exception e) {
            Log.e(TAG, "Car API unavailable", e);
            if (listener != null) listener.onConnectionChanged(false, Float.NaN);
        }
    }

    public void disconnect() {
        listener = null;
        if (carInstance != null) {
            try {
                Method disconnectMethod = carInstance.getClass().getMethod("disconnect");
                disconnectMethod.invoke(carInstance);
            } catch (Exception e) {
                Log.e(TAG, "Disconnect error", e);
            } finally {
                carInstance = null;
                hvacManager = null;
                sensorManager = null;
                isConnected = false;
            }
        }
    }

    public void setSeatHeat(int zone, int level) {
        if (hvacManager == null) return;
        try {
            Method setIntProperty = hvacManager.getClass().getMethod("setIntProperty", int.class, int.class, int.class);
            setIntProperty.invoke(hvacManager, PROP_SEAT_HEAT, zone, level);
        } catch (Exception e) {
            Log.e(TAG, "Failed to set seat heat", e);
        }
    }

    public int getSeatHeat(int zone) {
        if (hvacManager == null) return 0;
        try {
            Method getIntProperty = hvacManager.getClass().getMethod("getIntProperty", int.class, int.class);
            Object val = getIntProperty.invoke(hvacManager, PROP_SEAT_HEAT, zone);
            return (val instanceof Integer) ? (Integer) val : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    public float readAmbientTemp() {
        if (sensorManager == null) return Float.NaN;
        try {
            Method getLatestSensorEvent = sensorManager.getClass().getMethod("getLatestSensorEvent", int.class);
            Object event = getLatestSensorEvent.invoke(sensorManager, SENSOR_ENV_TEMP);
            if (event != null) {
                float[] floatValues = (float[]) event.getClass().getField("floatValues").get(event);
                if (floatValues != null && floatValues.length > 0) {
                    return floatValues[0];
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Temp read error", e);
        }
        return Float.NaN;
    }
}
