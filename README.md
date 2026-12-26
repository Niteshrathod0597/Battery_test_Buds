# Battery test

1. **Firebase console:** Create a Realtime Database. Rules (testing only — anyone with the URL can read and write):
   `{"rules":{"stations":{".read":true,".write":true}}}`
2. **Android Firebase config:** Register Android app `com.example.batterytest` in Firebase console, download `google-services.json` (after creating the Realtime Database so `firebase_url` is included), and place it at `app/google-services.json`. The `com.google.gms.google-services` plugin is already configured in Gradle.
3. **Android Studio:** Open this folder, use JDK 17, let Gradle sync, and run on your phone.
4. **ESP32-C3 Mini firmware (`firmware/station_1/station_1.ino` & `station_2/station_2.ino`):**
   - Set `WIFI_SSID`, `WIFI_PASS`, and `DB_URL` (no trailing slash) in each `.ino`.
   - Wiring: MAX4466 `VCC` → `3V3`, `GND` → `GND`, `OUT` → `GPIO 3` (Left / `ADC1_CH3`) and `GPIO 4` (Right / `ADC1_CH4`).
   - In Arduino IDE, select **ESP32C3 Dev Module**, enable **USB CDC On Boot**, and check Serial Monitor at **115200 baud** for `HTTP=200`.
5. **Host phone:** Pair earbuds, select the station, turn on **Host Bridge**, allow notification access, and keep the app open. Dropout detection and the 1-hour auto-stop run on this phone.
