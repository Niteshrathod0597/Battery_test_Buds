#include <WiFi.h>
#include <WiFiClientSecure.h>
#include <HTTPClient.h>

const char* WIFI_SSID = "YOUR_WIFI";
const char* WIFI_PASS = "YOUR_PASSWORD";
const char* DB_URL = "https://battery-tester-buds-default-rtdb.asia-southeast1.firebasedatabase.app";  // no trailing slash
const char* STATION = "station_2";

// ESP32-C3 Mini ADC1 pins wired to the two MAX4466 OUT pins
const int PIN_L = 3;  // GPIO3 (ADC1_CH3)
const int PIN_R = 4;  // GPIO4 (ADC1_CH4)

WiFiClientSecure net;
HTTPClient http;

void readRms(float &l, float &r) {
  double sl = 0, sr = 0, ql = 0, qr = 0;
  long n = 0;
  unsigned long t = millis();
  while (millis() - t < 50) {
    int a = analogRead(PIN_L), b = analogRead(PIN_R);
    sl += a; sr += b; ql += (double)a * a; qr += (double)b * b; n++;
    delayMicroseconds(100);
  }
  l = sqrt(max(0.0, ql / n - (sl / n) * (sl / n)));  // removes DC bias
  r = sqrt(max(0.0, qr / n - (sr / n) * (sr / n)));
}

void setup() {
  Serial.begin(115200);
  delay(1000);  // wait for ESP32-C3 USB CDC Serial to enumerate
  Serial.printf("\n[%s] Starting ESP32-C3 Mini (PIN_L=GPIO%d, PIN_R=GPIO%d)\n", STATION, PIN_L, PIN_R);

  analogReadResolution(12);
  analogSetAttenuation(ADC_11db);  // full range for MAX4466 ~1.65V DC bias

  WiFi.mode(WIFI_STA);
  // WiFi.setTxPower(WIFI_POWER_8_5dBm);  // uncomment if your C3 Mini has trouble connecting
  WiFi.setAutoReconnect(true);
  WiFi.begin(WIFI_SSID, WIFI_PASS);

  Serial.print("Connecting to WiFi");
  unsigned long start = millis();
  while (WiFi.status() != WL_CONNECTED && millis() - start < 15000) {
    delay(500);
    Serial.print(".");
  }
  if (WiFi.status() == WL_CONNECTED) {
    Serial.printf("\nWiFi connected! IP: %s\n", WiFi.localIP().toString().c_str());
  } else {
    Serial.println("\nWiFi connect timeout, will keep retrying...");
  }

  net.setInsecure();  // skips certificate checking: for bench testing
  http.setReuse(true);
}

void loop() {
  unsigned long t = millis();
  float l, r;
  readRms(l, r);
  if (WiFi.status() == WL_CONNECTED) {
    http.begin(net, String(DB_URL) + "/stations/" + STATION + "/live.json");
    http.setTimeout(2000);
    http.addHeader("Content-Type", "application/json");
    int rssi = WiFi.RSSI();
    char body[128];
    snprintf(body, sizeof(body), "{\"left_rms\":%.1f,\"right_rms\":%.1f,\"rssi\":%d,\"ts\":{\".sv\":\"timestamp\"}}", l, r, rssi);
    int code = http.PATCH(String(body));
    if (code > 0) {
      http.getString();
      Serial.printf("L=%.1f R=%.1f RSSI=%ddBm HTTP=%d\n", l, r, rssi, code);
    } else {
      Serial.printf("L=%.1f R=%.1f RSSI=%ddBm HTTP error %d (%s)\n", l, r, rssi, code, http.errorToString(code).c_str());
    }
    http.end();
  } else {
    static unsigned long lastWarn = 0;
    if (millis() - lastWarn >= 3000) {
      lastWarn = millis();
      Serial.printf("L=%.1f R=%.1f (WiFi disconnected, status=%d)\n", l, r, WiFi.status());
    }
  }
  long wait = 300 - (long)(millis() - t);
  if (wait > 0) delay(wait);
}
