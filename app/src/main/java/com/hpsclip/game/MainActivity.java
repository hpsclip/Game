package com.hpsclip.game;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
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

        TextView info = new TextView(this);
        info.setText("Receive messages from your other phone over the same Wi-Fi network.");
        info.setTextSize(16);
        info.setPadding(0, 20, 0, 24);
        layout.addView(info);

        Button start = new Button(this);
        start.setText("Start Game");
        layout.addView(start, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        status = new TextView(this);
        status.setTextSize(14);
        status.setPadding(0, 24, 0, 0);
        layout.addView(status);
        setContentView(layout);

        start.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 41);
                status.setText("Allow notifications, then tap Start Game again.");
                return;
            }
            startReceiver();
        });
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 41 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            startReceiver();
        } else if (requestCode == 41) {
            status.setText("Notification permission is required to show incoming messages.");
        }
    }

    private void startReceiver() {
        Intent intent = new Intent(this, ReceiverService.class);
        intent.putExtra("token", token);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent);
        else startService(intent);
        status.setText("Receiver started. Keep both phones on the same Wi-Fi.\n\n" +
                "Phone IP: " + getLocalIp() + "\nPort: 8765\nPairing code: " + token +
                "\n\nEnter these details in the sender on your Termux phone.");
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
