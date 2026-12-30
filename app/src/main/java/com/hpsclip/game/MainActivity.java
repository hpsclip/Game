package com.hpsclip.game;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.net.Uri;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.util.Collections;

public class MainActivity extends Activity {
    private TextView status;
    private String token;
    private boolean waitingForBackgroundPermission = false;
    private boolean waitingForOverlayPermission = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        token = getPreferences(0).getString("token", null);
        if (token == null) {
            java.security.SecureRandom random = new java.security.SecureRandom();
            token = String.format(java.util.Locale.US, "%016x%016x", random.nextLong(), random.nextLong());
            getPreferences(0).edit().putString("token", token).apply();
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(28, 48, 28, 28);
        layout.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView heading = new TextView(this);
        heading.setText("Game");
        heading.setTextSize(32);
        heading.setTypeface(null, Typeface.BOLD);
        layout.addView(heading);

        Button start = new Button(this);
        start.setText("Start Game");
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonParams.topMargin = 28;
        layout.addView(start, buttonParams);

        status = new TextView(this);
        status.setTextSize(16);
        status.setPadding(0, 24, 0, 0);
        layout.addView(status);
        setContentView(layout);

        start.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 41);
                return;
            }
            requestBackgroundPermissionThenOverlay();
        });
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 41 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            requestBackgroundPermissionThenOverlay();
        }
    }

    private void requestBackgroundPermissionThenOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
            if (power != null && !power.isIgnoringBatteryOptimizations(getPackageName())) {
                waitingForBackgroundPermission = true;
                try {
                    Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(intent);
                    return;
                } catch (Exception ignored) {
                    waitingForBackgroundPermission = false;
                }
            }
        }
        requestOverlayPermission();
    }

    private void requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            waitingForOverlayPermission = true;
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
            return;
        }
        startReceiver();
    }

    @Override protected void onResume() {
        super.onResume();
        if (waitingForBackgroundPermission) {
            waitingForBackgroundPermission = false;
            requestOverlayPermission();
        } else if (waitingForOverlayPermission) {
            waitingForOverlayPermission = false;
            if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)) startReceiver();
        }
    }

    private void startReceiver() {
        Intent intent = new Intent(this, ReceiverService.class);
        intent.putExtra("token", token);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent);
        else startService(intent);
        status.setText("Phone IP: " + getLocalIp() +
                "\nPort: 8765\nPairing code: " + token);
    }

    private String getLocalIp() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                for (java.net.InetAddress address : Collections.list(ni.getInetAddresses())) {
                    if (!address.isLoopbackAddress() && address instanceof Inet4Address &&
                            address.isSiteLocalAddress()) return address.getHostAddress();
                }
            }
        } catch (Exception ignored) {}
        return "IP unavailable — check Wi-Fi";
    }
}
