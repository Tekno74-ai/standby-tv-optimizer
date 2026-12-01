# Standby TV Optimizer v3.0 (Beta) 📺⚡

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%20TV%20%7C%20Google%20TV-brightgreen.svg)]()
[![Android API](https://img.shields.io/badge/Android-API%2028%2B%20(Android%209--14)-blue.svg)]()
[![Built with AI](https://img.shields.io/badge/Built%20with-AI%20Pair--Programming-blueviolet.svg)]()

> **Event-driven, 100% On-Device Android Standby TV Optimizer** — automatic `SCREEN_OFF` RAM cleanup, cache trimming, `fstrim`, AOT `speed` compilation (`dex2oat`), and optional Home Assistant webhook telemetry with **Zero Open Network Ports** by default.

---

> [!WARNING]
> **Compatibility & Beta Notice:**
> * **Tested 24/7 on:** Philips Android TV 12 (MediaTek MT5887).
> * **Loopback ADB Requirement (`127.0.0.1:5555`):** Standby TV Optimizer executes privileged shell commands (`cmd package compile`, `am force-stop`, `pm trim-caches`) over Android's local loopback ADB socket.
>   * On TVs with native **Network Debugging** in Developer Options (such as Philips, many MediaTek/Realtek Android TV sets, or Shield TV), toggling `ADB_ENABLED=1` automatically opens `127.0.0.1:5555`.
>   * On stock Google TV / Chromecast devices where USB debugging does not bind TCP port `5555` by default, you must run `adb tcpip 5555` after connecting via USB/pairing, or keep TCP ADB enabled.
>   * Always open **Standby TV Optimizer** on the TV screen and run **Test / Auth ADB** once while the screen is **ON** to accept the Android *"Allow USB debugging?"* RSA authorization prompt.

---

## 🌟 Why On-Device Standby TV Optimizer?

Most Android TVs with 1.5–2 GB RAM slow down over time:
* Background streaming apps leak memory and accumulate fragmented caches.
* Google Play auto-updates reset apps to unoptimized JIT bytecode, causing 10–25 second cold-start delays on weak quad-core SoCs.
* External server/NAS ADB scripts require leaving TCP port `5555` open 24/7 or sending Wake-on-LAN packets that can accidentally light up the TV at night.

**Standby TV Optimizer v3.0** runs directly on the TV itself:
1. **100% Dark Standby Maintenance (`ACTION_SCREEN_OFF`):** Waits 15 seconds after you turn off the TV (aborting immediately if you turn it back on), holds a `PARTIAL_WAKE_LOCK` while the panel stays completely dark (`stay_on_while_plugged_in = 0`), trims caches, stops background apps, runs `dex2oat`, and lets the TV drop into Deep Sleep.
2. **Auto-Discovery AOT Speed-Compilation (`cmd package compile -m speed`):** Automatically discovers installed third-party apps (`pm list packages -3`, `ACTION_PACKAGE_ADDED`, `ACTION_PACKAGE_REPLACED`) and keeps them compiled to native machine code without maintaining manual package lists.
3. **Zero Open Ports by Default (`keep_adb_open: false`):** Uses `WRITE_SECURE_SETTINGS` via `AdbSessionGuard` (`AutoCloseable`) to enable `ADB_ENABLED=1` strictly for the ~5–10 second loopback maintenance window and resets `ADB_ENABLED=0` immediately afterward. (You can toggle **ADB: OPEN** in the UI if you want port `5555` kept open for PC debugging).
4. **UC5 Live Cache Trim:** During extended active viewing (>60 min), gently runs `pm trim-caches 4096M` and `sm fstrim` in the background without force-stopping any app or interrupting playback.
5. **Safe Opt-In Defaults:** Never touches your Private DNS, NTP server, animation scales, default launcher, or accessibility services unless you explicitly opt in via the UI or `tv_config.json`.
6. **Optional Home Assistant Telemetry:** Publishes power state, `MemAvailable` (true free RAM), storage metrics, AOT count, and ANRs to a Home Assistant Webhook (no long-lived token required).

---

## 🚀 4-Step Quickstart

### Step 1: Build & Sideload the APK
From Windows PowerShell (requires JDK 17 + Android SDK):
```powershell
cd android-app
.\build-and-install.ps1
```
Or build on Linux/macOS:
```bash
cd android-app
./gradlew assembleRelease
```
Then install the built APK on your TV:
```bash
adb connect <TV_IP>:5555
adb install -r android-app/app/build/outputs/apk/release/app-release.apk
```

### Step 2: Grant One-Time Permissions via ADB
Run these commands once from your computer while connected to the TV (persists across reboots):
```bash
adb shell pm grant io.github.tekno74.standbytvoptimizer android.permission.WRITE_SECURE_SETTINGS
adb shell cmd appops set io.github.tekno74.standbytvoptimizer RUN_IN_BACKGROUND allow
adb shell cmd appops set io.github.tekno74.standbytvoptimizer RUN_ANY_IN_BACKGROUND allow
adb shell cmd appops set io.github.tekno74.standbytvoptimizer GET_USAGE_STATS allow
adb shell dumpsys deviceidle whitelist +io.github.tekno74.standbytvoptimizer
```

### Step 3: Authorize Loopback ADB With the Screen ON
1. Launch **Standby TV Optimizer** from your TV app row.
2. Select **Test / Auth ADB** and press **OK** on your remote.
3. When Android prompts **"Allow USB debugging?"**, select **Always allow from this computer** → **Allow**.
4. Verify the status card shows `Loopback ADB (127.0.0.1:5555): AUTHORIZED & READY`.

### Step 4: Optional Configuration (`tv_config.json`)
By default, **Standby TV Optimizer** works out-of-the-box with safe defaults (Auto-Discovery enabled, Zero Open Ports).
To customize settings, push a `tv_config.json` (see [`config.example.json`](config.example.json)):
```bash
adb push config.example.json /sdcard/Android/data/io.github.tekno74.standbytvoptimizer/files/tv_config.json
```

---

## ⚙️ Configuration Reference (`tv_config.json`)

| Key | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `adb_port` | integer | `5555` | Loopback ADB TCP port (`tv_port` is also accepted). |
| `keep_adb_open` | boolean | `false` | `false` = Zero Open Ports (auto-closes ADB after every run). Set `true` to keep port `5555` open. |
| `auto_discover_user_apps` | boolean | `true` | Automatically discover all user-installed apps (`pm list packages -3`) for cache/AOT maintenance. |
| `force_stop_background_apps` | boolean | `true` | Stop inactive background apps during `SCREEN_OFF` (never kills launcher or `protected_packages`). |
| `protected_packages` | array | `[]` | Package names to never force-stop or disable (e.g. local dashboard or server apps). |
| `apply_animation_scale` | boolean | `false` | Opt-in: set `true` to apply `animation_scale` on runs. |
| `animation_scale` | float | `0.5` | Global window/transition/animator duration multiplier when `apply_animation_scale` is `true`. |
| `desired_private_dns` | string | `""` | Opt-in: e.g. `"off"` or `"opportunistic"`. Empty leaves TV Private DNS untouched. |
| `ntp_server` | string | `""` | Opt-in: e.g. `"time.google.com"`. Empty leaves TV NTP server untouched. |
| `default_launcher` | string | `""` | Opt-in: component name (e.g. `com.spocky.projengmenu/.ui.home.MainActivity`) preserved as Home and in accessibility filtering. |
| `disable_accessibility_services` | boolean | `false` | Opt-in guard: preserves only `default_launcher` accessibility services to prevent remote D-pad lag. |
| `screen_off_debounce_seconds` | integer | `15` | Delay after `SCREEN_OFF` before maintenance runs (aborts if turned back ON). |
| `live_trim_interval_minutes` | integer | `60` | Minimum interval between gentle UC5 live cache/fstrim runs while watching TV. |
| `core_apps` | array | `[...]` | Base streaming apps to include even if `auto_discover_user_apps` is `false`. |
| `disabled_packages` | array | `[]` | Packages to keep disabled for user 0 (`pm disable-user --user 0`). |
| `ha_webhook_url` | string | `""` | Optional Home Assistant Webhook URL (`http://<HA_IP>:8123/api/webhook/<ID>`). |

---

## 📊 Home Assistant Integration (Optional)

Set `ha_webhook_url` in `tv_config.json` (for example `http://192.168.0.10:8123/api/webhook/tv_optimizer_telemetry`) and add a persistent **Trigger-based Template Sensor** in Home Assistant's `configuration.yaml`:

```yaml
template:
  - trigger:
      - platform: webhook
        webhook_id: tv_optimizer_telemetry
        allowed_methods:
          - POST
        local_only: true
    binary_sensor:
      - name: "TV Active"
        unique_id: tv_optimizer_active
        device_class: power
        state: "{{ trigger.json.screen_state == 'ON' }}"
    sensor:
      - name: "Standby TV Optimizer Status"
        unique_id: tv_optimizer_status
        state: "{{ trigger.json.status }}"
        attributes:
          event: "{{ trigger.json.event }}"
          mem_available_mb: "{{ trigger.json.mem_available_mb }}"
          mem_freed_mb: "{{ trigger.json.mem_freed_mb }}"
          data_free_gb: "{{ trigger.json.data_free_gb }}"
          apps_stopped: "{{ trigger.json.apps_stopped }}"
          apps_compiled: "{{ trigger.json.apps_compiled }}"
          fresh_anrs: "{{ trigger.json.fresh_anrs }}"
          adb_enabled_after: "{{ trigger.json.adb_enabled_after }}"
          timestamp: "{{ trigger.json.timestamp }}"
```

---

## 🔒 Permissions & Security Disclosure

Every permission declared in [`AndroidManifest.xml`](android-app/app/src/main/AndroidManifest.xml) is listed below. **Standby TV Optimizer** contains zero analytics, zero ads, and zero external cloud servers.

| Permission | Why it is needed | Scope & Data Flow |
| :--- | :--- | :--- |
| `INTERNET` | Connects to the TV's local loopback ADB socket (`127.0.0.1:5555`) and, if configured, sends JSON telemetry to the user's local `ha_webhook_url`. | Local LAN / loopback only; disabled if `ha_webhook_url` is empty. |
| `WAKE_LOCK` | Holds a brief `PARTIAL_WAKE_LOCK` (max 3 min timeout, typically 5–10 s) after `ACTION_SCREEN_OFF` while keeping the physical screen and backlight 100% black (`stay_on_while_plugged_in = 0`). | CPU-only standby lock; released immediately after cleanup. |
| `FOREGROUND_SERVICE` | Keeps `WatcherService` running reliably on Android 12+ to receive `ACTION_SCREEN_OFF` and `ACTION_PACKAGE_REPLACED` broadcasts. | Local system service only. |
| `RECEIVE_BOOT_COMPLETED` | Automatically restarts `WatcherService` after a cold boot or power outage. | Local boot trigger only. |
| `WRITE_SECURE_SETTINGS` *(one-time ADB grant)* | Used by `AdbSessionGuard` (`AutoCloseable`) to turn `Settings.Global.ADB_ENABLED` on for the ~5–10 s maintenance window and immediately reset it to `0` on exit, plus optional opt-in settings (`animation_scale`, `ntp_server`, `private_dns_mode`). | Never granted or used silently without explicit user `pm grant`. |
| `PACKAGE_USAGE_STATS` *(optional)* | Detects prolonged active streaming (>60 min) to schedule gentle UC5 background cache trim without force-stopping any app. | Read-only foreground package check. |

### Network ADB Transparency (`keep_adb_open: false`)
* With the default `keep_adb_open: false`, `Settings.Global.ADB_ENABLED` remains `0` **99.9% of the day** (passing CleanYourTV's `tools/adb-closed.py <tv_ip>` verification while the TV is on or idle).
* During the ~5–10 second `ACTION_SCREEN_OFF` maintenance window, `AdbSessionGuard` opens `ADB_ENABLED=1` inside a `try-with-resources` block so `LocalAdbClient` can connect to `127.0.0.1:5555`, and guarantees `ADB_ENABLED=0` in `close()` before the TV drops into Deep Sleep. (Note that while `ADB_ENABLED=1` is briefly active, Android's `adbd` on devices with OEM Network Debugging may bind TCP `5555` for those ~5–10 seconds until `close()` turns it back off).

---

## 🏗️ Architecture & References

* **Modular Design & Event Lifecycle:** [docs/ON_DEVICE_ARCHITECTURE.md](docs/ON_DEVICE_ARCHITECTURE.md)
* **Community Debloat Profiles:** [CleanYourTV (Gathin23/cleanyourtv)](https://github.com/Gathin23/cleanyourtv)
* **Recommended Lightweight Launcher:** [Projectivy Launcher](https://github.com/spocky/projectivy-launcher)
* **License:** [MIT License](LICENSE)
