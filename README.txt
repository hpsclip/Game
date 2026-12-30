GAME RECEIVER — SOURCE PROJECT

What it does
- Android app name: Game
- Main button: Start Game
- Requests notification permission on Android 13+
- Starts a foreground service and listens on TCP port 8765
- Shows authorized messages as Android notifications
- Sender runs only on your Termux phone

Build
GitHub Actions builds a debug APK automatically after a push.
Open the Actions tab, select "Build Game APK", open the latest run,
then download the "Game-debug-apk" artifact. Extract the ZIP to get app-debug.apk.

Termux sender
1. Copy termux-sender/sender.py to your Termux phone.
2. Run: python sender.py
3. Enter the IP and pairing code shown by Game.
4. Both phones must be on the same trusted Wi-Fi network.

Notes
- Receiver is opt-in and starts only after Start Game.
- Pairing code is required.
- Messages are limited to 500 characters and rate-limited to one every 3 seconds.
- Android may stop services under battery restrictions.
- No hidden start or notification-permission bypass.
