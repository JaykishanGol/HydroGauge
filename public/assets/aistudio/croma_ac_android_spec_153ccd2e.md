# Croma 7-in-1 Inverter AC (ESP32) — Android App Specification

This specification documents the live firmware contract (`v4.15-stable`) of the ESP32 IR Blaster & 2-Way Sniffer (`croma_smart_remote`) so you can build a native Android remote-control app (Kotlin / Jetpack Compose) in Google AI Studio.

---

## 1. System & Hardware Context

* **Controller:** ESP32 NodeMCU-32S
* **Target AC Unit:** Croma 7-in-1 Convertible Inverter AC (`CRLA018IND342404`, 1.5T 3-Star)
* **IR Protocol:** Voltas / 2026 Croma 7-in-1 80-bit pulse-distance (`500us` mark, `500us/1500us` space, `38 kHz`, single-burst `ac.send(0)`)
* **Hardware Pins:**
  * `IR_TX_PIN`: `GPIO 4` (BC547 + 940nm IR LED)
  * `IR_RX_PIN`: `GPIO 19` (TSOP1738 2-way physical remote sniffer, `8ms` timeout)
* **Firmware Version:** `v4.15-stable`
* **Default LAN Base URL:** `http://192.168.1.17` (OTA hostname: `croma-smart-ac`)

---

## 2. Android Manifest & Network Requirements

Because the ESP32 hosts a plain HTTP server on port `80` (not HTTPS), Android 9+ blocks cleartext LAN traffic unless allowed:
1. Add `<uses-permission android:name="android.permission.INTERNET" />`
2. Enable `android:usesCleartextTraffic="true"` on `<application>` (or define a `network_security_config.xml` allowing cleartext for `192.168.1.17` / user-configured LAN IP).
3. Disable HTTP response caching on your client (the ESP32 also sends `Cache-Control: no-store, no-cache, must-revalidate` and `Pragma: no-cache`).

---

## 3. HTTP REST API (Primary LAN Interface)

| Method | Endpoint | Purpose |
| :--- | :--- | :--- |
| `GET` | `/api/status` | Poll current AC operational state & health telemetry |
| `GET` | `/api/set?...` | Update AC state, fire single-burst IR, save to NVS, and return updated `200 OK` JSON |
| `GET` | `/api/sniffer` | Retrieve last 20 decoded IR commands (`Web`, `Home Assistant`, `TSOP1738` physical remote, `Timer`) |
| `GET` | `/api/logs` | Retrieve last 40 internal diagnostics (`BOOT`, `WIFI`, `MQTT`, `HTTP`, `SLOW`, `IR_NOISE`) |
| `GET` | `/` | Embedded OLED dark web dashboard |
| `GET`/`POST` | `/update` | Web OTA `.bin` firmware upload portal |

### 3.1 `GET /api/status` Contract

#### Verified Live Response Example (`http://192.168.1.17/api/status`)
```json
{
  "power": false,
  "temp": 28,
  "mode": "cool",
  "fan": "low",
  "swing_v": true,
  "turbo": false,
  "econo": false,
  "sleep": false,
  "silent": false,
  "timer_off": 0,
  "convertible": 0,
  "sleep_lock": true,
  "light": true,
  "rssi": -51,
  "uptime": 125140,
  "free_heap": 194180,
  "reset_reason": "POWERON",
  "wifi_drops": 0,
  "boot_count": 3,
  "source": "Web Dashboard",
  "version": "v4.15-stable",
  "power_watts": 0.7
}
```

#### Field Reference (22 Fields)

| Field | Type | Range / Values | Description |
| :--- | :--- | :--- | :--- |
| `power` | `Boolean` | `true` / `false` | AC power state |
| `temp` | `Int` | `16..30` | Target temperature setpoint in `°C` |
| `mode` | `String` | `"cool"`, `"dry"`, `"fan"`, `"auto"` | Operation mode (no heat mode) |
| `fan` | `String` | `"auto"`, `"low"`, `"medium"`, `"high"` | Fan speed |
| `swing_v` | `Boolean` | `true` / `false` | Vertical auto-swing louvers |
| `turbo` | `Boolean` | `true` / `false` | Turbo cooling mode |
| `econo` | `Boolean` | `true` / `false` | Energy Saver (Eco) mode |
| `sleep` | `Boolean` | `true` / `false` | Sleep mode |
| `silent` | `Boolean` | `true` / `false` | Dedicated silent mode (also linked with `C7` in UI) |
| `timer_off` | `Int` | `>= 0` (`minutes`) | Minutes remaining on non-blocking auto-OFF timer (`0` = disarmed) |
| `convertible` | `Int` | `0..7` | `0`=Off, `1`=C1 (40%), `2`=C2 (60%), `3`=C3 (80%), `4`=C4 (100%), `5`=C5 (110%), `6`=C6 (120%), `7`=Silent (C7) |
| `sleep_lock` | `Boolean` | `true` / `false` | **Sleep Guardian**: auto-rearms Sleep mode `1.5s` after physical remote changes temp in Cool mode |
| `light` | `Boolean` | `true` / `false` | Indoor unit LED display readout state |
| `rssi` | `Int` | `dBm` | Wi-Fi signal strength |
| `uptime` | `Long` | `seconds` | Seconds since last ESP32 boot |
| `free_heap` | `Long` | `bytes` | Free ESP32 heap memory |
| `reset_reason` | `String` | e.g. `"POWERON"` | Hardware reset reason (`POWERON`, `SW_RESET`, `WDT`, `BROWNOUT`, etc.) |
| `wifi_drops` | `Long` | `count` | Total Wi-Fi disconnect events since boot |
| `boot_count` | `Long` | `count` | Persistent boot counter stored in NVS |
| `source` | `String` | Text | Last actor (`"Web Dashboard"`, `"Home Assistant"`, `"Physical Remote"`, `"Physical Remote (OFF)"`, `"Physical Remote (Display)"`, `"Sleep Lock Auto-Rearm"`, `"Off Timer Expired"`, `"Closed-Loop Power Sync"`, `"Startup"`) |
| `version` | `String` | Semver | Firmware version (`"v4.15-stable"`) |
| `power_watts` | `Double` | `Watts` | Live AC power draw relayed from Tapo P110 smart plug via MQTT (`<= 3.0 W` = standby, `>= 850 W` = high draw) |

---

### 3.2 `GET /api/set` Command Contract

Send changes as URL query parameters (e.g. `GET /api/set?temp=25&power=1`). The ESP32 applies state sanitization, sends the IR burst, saves NVS, publishes MQTT, and responds directly with `200 OK` JSON (exact same 22-field schema as `/api/status`).

#### Supported Parameters

| Query Param | Accepted Values | Firmware Side-Effects & Rules |
| :--- | :--- | :--- |
| `power` | `1` or `0` | `0` clears `sleep`, `turbo`, `silent`, `econo`, `convertible=0`, and disarms `timer_off`. |
| `temp` | `16..30` | Automatically sets `power=1`. |
| `mode` | `cool`, `dry`, `fan`, `auto` | Switching away from `cool` clears `sleep`, `econo`, `convertible`, `silent`, and `turbo`. |
| `fan` | `auto`, `low`, `medium`, `high` | Clears `silent` and `turbo`; resets `convertible` to `0` if currently `7`. |
| `swing` (or `swing_v`) | `1` or `0` | Toggles vertical swing (`swing_v`). |
| `turbo` | `1` or `0` | `1` forces `power=1`, `mode=cool`, clears `econo`, `sleep`, `silent`, `convertible=0`. |
| `eco` | `1` or `0` | `1` forces `power=1`, `mode=cool`, clears `turbo`, `sleep`. *(Note: `eco` **can** be combined with Convertible `C1–C7`.)* |
| `sleep` | `1` or `0` | `1` forces `power=1`, `mode=cool`, clears `turbo`, `convertible=0`, `silent`, `econo`. |
| `silent` | `1` or `0` | `1` forces `power=1`, `mode=cool`, `fan=low`, clears `convertible=0`, `turbo`, `sleep`, `econo`. |
| `convertible` | `0..7` | `1..7` forces `power=1`, `mode=cool`, clears `turbo`, `sleep`, `silent` (if `7`, forces `fan=low`). |
| `light` | `1` or `0` | **CRITICAL:** Hardware uses a **momentary toggle IR pulse**, not an absolute state bit. Only send when `power == true` and value actually differs from `state.light`. **NEVER auto-retry** `light` requests on network hiccup/timeout (retrying would double-toggle the AC LED panel). |
| `sleep_lock` | `1` or `0` | Software-only setting when sent alone (does not emit IR). |
| `timer_off` | `0` or minutes (`> 0`) | Starts/cancels ESP32 auto-OFF countdown when `power == true`. Software-only when sent alone (does not emit IR). |
| `no_tx` | `1` | Updates in-memory state without IR transmission, NVS write, or MQTT publish. |

---

### 3.3 `GET /api/sniffer` & `GET /api/logs` Contracts

* **`GET /api/sniffer`:** Returns `history` (up to `20` recent IR TX/RX frames with `age_sec`, `source`, optional `client` IP, `proto`, `bits`, `hex`, `func`) plus `unknown_ir_count` and `last_unknown`.
* **`GET /api/logs`:** Returns system health counters (`boot_count`, `reset_reason`, `uptime_sec`, `free_heap`, `min_free_heap`, `rssi`, `wifi_drops`, `mqtt_drops`, `http_slow_count`, `unknown_ir_count`) and `logs` (up to `40` newest-first ring-buffer entries with `age_sec`, `cat`, `msg`).

---

## 4. Client State Synchronization & UX Rules (from `dashboard_html.h`)

To feel crisp and never fight the hardware or physical remote, replicate these client patterns from the web UI:

1. **Optimistic Lock & Stepper Debounce:**
   * When the user taps `+` / `-` temperature buttons rapidly, update the UI immediately, debounce `300 ms` before issuing `GET /api/set?temp=X&power=1`, and pause background `/api/status` UI overwrites for `~2500 ms` (`userInteractingUntil` / `tempAdjustingUntil`).
2. **Sequence Guard:**
   * Track `cmdSeq` / `lastProcessedSeq` so slower, older HTTP command responses never overwrite newer user actions.
3. **Safe Retry Policy:**
   * Wait `~3500 ms` timeout per `/api/set` request. Retry once after `400 ms` **only if** `light` is not in the parameters and no newer command was fired.
4. **Foreground-Only Polling:**
   * Poll `/api/status` every `1.5–2.0s` while app is in foreground (skip if a poll or `/api/set` request is already in flight); pause polling in background and trigger an immediate refresh on `ON_RESUME`.
5. **Convertible Chip Highlighting:**
   * In UI, `C7 (Silent)` is shown as active whenever `convertible == 7 || silent == true`; tapping the currently active `C1–C7` chip again sends `convertible=0` to exit Convertible mode.
6. **OLED Visual Theme:**
   * True black `#000000` background, `#080808` cards with `#262626` `1dp` borders, Emerald Green `#22C55E` ON/active accents, Crimson `#DC2626` OFF accent, Amber `#FBBF24` for high wattage (`>= 850 W`), and live Tapo wattage pill (`-- W`).

---

## 5. Optional MQTT / Home Assistant Topics

If adding an optional remote MQTT mode:
* **Broker:** `192.168.1.12:1883` (`MQTT_DEV_ID = "croma_ac"`, user `watertank`, password redacted)
* **Discovery Topic:** `homeassistant/climate/croma_ac/config`
* **Availability Topic:** `croma_ac/status` (`"online"` / `"offline"`)
* **State JSON Topic:** `croma_ac/state` (plus `croma_ac/mode/state`, `croma_ac/temp/state`, `croma_ac/fan/state`, `croma_ac/swing/state`, `croma_ac/preset/state`)
* **Command Topics:** `croma_ac/mode/set`, `croma_ac/temp/set`, `croma_ac/fan/set`, `croma_ac/swing/set`, `croma_ac/preset/set`, `croma_ac/power/set`, `croma_ac/timer/set`, `croma_ac/sync/set` (silent power sync without IR), and Tapo wattage input `croma_ac/power_watts`.
