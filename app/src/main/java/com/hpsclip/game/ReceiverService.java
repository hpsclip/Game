package com.hpsclip.game;

import android.app.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class ReceiverService extends Service {
    private static final int PORT = 8765;
    private static final String CHANNEL = "game_receiver";
    private volatile boolean running = true;
    private volatile ServerSocket server;
    private String token;
    private long lastMessageAt = 0;

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        Notification n = new Notification.Builder(this, CHANNEL)
            .setContentTitle("Game is running")
            .setContentText("Waiting for an authorized message")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true).build();
        startForeground(1, n);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.hasExtra("token")) token = intent.getStringExtra("token");
        if (server == null) {
            Thread worker = new Thread(this::serve, "GameReceiver");
            worker.start();
        }
        return START_STICKY;
    }

    private void serve() {
        try (ServerSocket ss = new ServerSocket(PORT)) {
            server = ss;
            while (running) {
                try (Socket client = ss.accept()) {
                    client.setSoTimeout(5000);
                    if (!client.getInetAddress().isSiteLocalAddress()) continue;
                    InputStream in = client.getInputStream();
                    String request = readLine(in);
                    if (request == null || !request.startsWith("POST /message ")) {
                        writeResponse(client, "404 Not Found", "Not found");
                        continue;
                    }
                    int length = 0;
                    String suppliedToken = "";
                    String line;
                    while ((line = readLine(in)) != null && !line.isEmpty()) {
                        String lower = line.toLowerCase(Locale.ROOT);
                        if (lower.startsWith("content-length:")) {
                            try { length = Integer.parseInt(line.substring(15).trim()); } catch (Exception ignored) {}
                        }
                        if (lower.startsWith("x-game-token:")) suppliedToken = line.substring(13).trim();
                    }
                    if (length < 1 || length > 2000 || token == null || !constantTimeEquals(token, suppliedToken)) {
                        writeResponse(client, "403 Forbidden", "Not authorized or invalid length");
                        continue;
                    }
                    byte[] body = new byte[length];
                    int read = 0;
                    while (read < length) {
                        int count = in.read(body, read, length - read);
                        if (count < 0) break;
                        read += count;
                    }
                    if (read != length) {
                        writeResponse(client, "400 Bad Request", "Incomplete message");
                        continue;
                    }
                    String message = new String(body, StandardCharsets.UTF_8).trim();
                    long now = System.currentTimeMillis();
                    if (message.isEmpty()) {
                        writeResponse(client, "400 Bad Request", "Empty message");
                    } else if (message.length() > 500) {
                        writeResponse(client, "413 Content Too Large", "Maximum 500 characters");
                    } else if (now - lastMessageAt < 3000) {
                        writeResponse(client, "429 Too Many Requests", "Please wait before sending another message");
                    } else {
                        lastMessageAt = now;
                        showMessage(message);
                        writeResponse(client, "200 OK", "Delivered");
                    }
                } catch (SocketTimeoutException ignored) {
                } catch (Exception ignored) {
                }
            }
        } catch (IOException ignored) {
        } finally {
            server = null;
        }
    }

    private String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int previous = -1;
        while (out.size() < 8192) {
            int value = in.read();
            if (value == -1) return out.size() == 0 ? null : out.toString("UTF-8");
            if (previous == 13 && value == 10) {
                byte[] bytes = out.toByteArray();
                return new String(bytes, 0, Math.max(0, bytes.length - 1), StandardCharsets.UTF_8);
            }
            out.write(value);
            previous = value;
        }
        throw new IOException("Header too long");
    }

    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        return java.security.MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private void writeResponse(Socket s, String status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        OutputStream out = s.getOutputStream();
        out.write(("HTTP/1.1 " + status + "\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: " +
                bytes.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(bytes);
        out.flush();
    }

    private void showMessage(String message) {
        Notification n = new Notification.Builder(this, CHANNEL)
            .setContentTitle("Game")
            .setContentText(message)
            .setStyle(new Notification.BigTextStyle().bigText(message))
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setAutoCancel(true).build();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.notify((int)(System.currentTimeMillis() & 0x7fffffff), n);
    }

    private void createChannel() {
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Game messages", NotificationManager.IMPORTANCE_DEFAULT);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    @Override public void onDestroy() {
        running = false;
        try { if (server != null) server.close(); } catch (Exception ignored) {}
        super.onDestroy();
    }

    @Override public android.os.IBinder onBind(Intent intent) { return null; }
}
