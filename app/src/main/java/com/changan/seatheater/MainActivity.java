package com.changan.seatheater;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private ChanganCanHelper canHelper;
    private TextView tvStatus, tvDriverLevel, tvPassengerLevel, tvTempThreshold, tvTimer;
    private SeekBar sbDriver, sbPassenger, sbTempThreshold, sbTimer;
    private Switch swAutoStart;
    private SharedPreferences prefs;
    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private Runnable turnOffRunnable;
    private final int[] timerOptions = {0, 5, 10, 15, 20, 30, 45};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences("seat_prefs", MODE_PRIVATE);

        tvStatus = findViewById(R.id.tvStatus);
        tvDriverLevel = findViewById(R.id.tvDriverLevel);
        tvPassengerLevel = findViewById(R.id.tvPassengerLevel);
        tvTempThreshold = findViewById(R.id.tvTempThreshold);
        tvTimer = findViewById(R.id.tvTimer);

        sbDriver = findViewById(R.id.sbDriver);
        sbPassenger = findViewById(R.id.sbPassenger);
        sbTempThreshold = findViewById(R.id.sbTempThreshold);
        sbTimer = findViewById(R.id.sbTimer);
        swAutoStart = findViewById(R.id.swAutoStart);

        Button btnTurnOffAll = findViewById(R.id.btnTurnOffAll);
        Button btnFloating = findViewById(R.id.btnFloating);

        canHelper = new ChanganCanHelper();
        canHelper.connect(this, (connected, ambientTemp) -> runOnUiThread(() -> {
            String tempStr = Float.isNaN(ambientTemp)
                    ? "--°C"
                    : String.format(Locale.getDefault(), "%.1f°C", ambientTemp);
            tvStatus.setText((connected ? "CAN: OK" : "CAN: тест") + " | Улица: " + tempStr);
            if (connected) {
                int dLvl = Math.max(0, Math.min(3, canHelper.getSeatHeat(ChanganCanHelper.ZONE_DRIVER)));
                int pLvl = Math.max(0, Math.min(3, canHelper.getSeatHeat(ChanganCanHelper.ZONE_PASSENGER)));
                sbDriver.setProgress(dLvl);
                sbPassenger.setProgress(pLvl);
                updateLevelLabel(tvDriverLevel, dLvl);
                updateLevelLabel(tvPassengerLevel, pLvl);
            }
        }));

        sbDriver.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                updateLevelLabel(tvDriverLevel, progress);
                if (fromUser) {
                    canHelper.setSeatHeat(ChanganCanHelper.ZONE_DRIVER, progress);
                    scheduleAutoOff();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        sbPassenger.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                updateLevelLabel(tvPassengerLevel, progress);
                if (fromUser) {
                    canHelper.setSeatHeat(ChanganCanHelper.ZONE_PASSENGER, progress);
                    scheduleAutoOff();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnTurnOffAll.setOnClickListener(v -> {
            sbDriver.setProgress(0);
            sbPassenger.setProgress(0);
            canHelper.setSeatHeat(ChanganCanHelper.ZONE_DRIVER, 0);
            canHelper.setSeatHeat(ChanganCanHelper.ZONE_PASSENGER, 0);
            if (turnOffRunnable != null) timerHandler.removeCallbacks(turnOffRunnable);
            Toast.makeText(this, "Подогрев выключен", Toast.LENGTH_SHORT).show();
        });

        boolean savedAuto = prefs.getBoolean("auto_start", false);
        int savedTemp = Math.max(-30, Math.min(20, prefs.getInt("temp_threshold", 5)));
        int savedTimerIdx = Math.max(0, Math.min(timerOptions.length - 1, prefs.getInt("timer_idx", 3)));

        swAutoStart.setChecked(savedAuto);
        sbTempThreshold.setProgress(savedTemp + 30);
        sbTimer.setProgress(savedTimerIdx);
        tvTempThreshold.setText("Включать, если на улице ниже: " + (savedTemp > 0 ? "+" + savedTemp : savedTemp) + " °C");
        tvTimer.setText(timerOptions[savedTimerIdx] == 0
                ? "Таймер автоотключения: Выкл"
                : "Таймер автоотключения: " + timerOptions[savedTimerIdx] + " мин");

        swAutoStart.setOnCheckedChangeListener((buttonView, isChecked) ->
                prefs.edit().putBoolean("auto_start", isChecked).apply());

        sbTempThreshold.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int temp = progress - 30;
                tvTempThreshold.setText("Включать, если на улице ниже: " + (temp > 0 ? "+" + temp : temp) + " °C");
                prefs.edit().putInt("temp_threshold", temp).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        sbTimer.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int idx = Math.max(0, Math.min(timerOptions.length - 1, progress));
                int mins = timerOptions[idx];
                tvTimer.setText(mins == 0 ? "Таймер автоотключения: Выкл" : "Таймер автоотключения: " + mins + " мин");
                prefs.edit().putInt("timer_idx", idx).putInt("timer_minutes", mins).apply();
                scheduleAutoOff();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnFloating.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
                startActivity(intent);
                Toast.makeText(this, "Разрешите показ поверх других окон и нажмите ещё раз", Toast.LENGTH_LONG).show();
            } else {
                Intent serviceIntent = new Intent(this, FloatingSeatService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent);
                } else {
                    startService(serviceIntent);
                }
                Toast.makeText(this, "Плавающая кнопка запущена", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateLevelLabel(TextView tv, int level) {
        switch (level) {
            case 0: tv.setText("Выключено (0)"); break;
            case 1: tv.setText("Уровень 1 (Слабый)"); break;
            case 2: tv.setText("Уровень 2 (Средний)"); break;
            case 3: tv.setText("Уровень 3 (Максимум)"); break;
        }
    }

    private void scheduleAutoOff() {
        if (turnOffRunnable != null) timerHandler.removeCallbacks(turnOffRunnable);
        int idx = Math.max(0, Math.min(timerOptions.length - 1, sbTimer.getProgress()));
        int mins = timerOptions[idx];
        if (mins > 0 && (sbDriver.getProgress() > 0 || sbPassenger.getProgress() > 0)) {
            turnOffRunnable = () -> {
                sbDriver.setProgress(0);
                sbPassenger.setProgress(0);
                canHelper.setSeatHeat(ChanganCanHelper.ZONE_DRIVER, 0);
                canHelper.setSeatHeat(ChanganCanHelper.ZONE_PASSENGER, 0);
            };
            timerHandler.postDelayed(turnOffRunnable, mins * 60 * 1000L);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (turnOffRunnable != null) {
            timerHandler.removeCallbacks(turnOffRunnable);
        }
        if (canHelper != null) {
            canHelper.disconnect();
        }
    }
}
