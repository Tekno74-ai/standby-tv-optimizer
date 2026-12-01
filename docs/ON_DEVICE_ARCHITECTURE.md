# On-Device Architecture (v3.0): Standby TV Optimizer

> **Status:** Production v3.0 Standalone On-Device Android TV App  
> **Goal:** Run all TV maintenance, AOT speed-compilation (`dex2oat`), cache trimming, and optional Home Assistant telemetry **100% natively on the Android TV itself**, triggered by OS lifecycle events (`ACTION_SCREEN_OFF`, `ACTION_PACKAGE_REPLACED`, `ACTION_BOOT_COMPLETED`) with **Zero Open Ports** by default (`keep_adb_open: false`).

---

## 1. Why Event-Driven On-Device Beats 24/7 Network Polling

1. **Zero Open Network Ports by Default:**
   - An external server (NAS / Raspberry Pi) requires leaving network ADB (`port 5555`) open 24/7.
   - Holding the one-time `android.permission.WRITE_SECURE_SETTINGS` grant lets **Standby TV Optimizer** keep `Settings.Global.ADB_ENABLED = 0` **99.9% of the time**, opening loopback ADB (`127.0.0.1:5555`) inside a `try-with-resources` `AdbSessionGuard` for only **5–10 seconds** during `ACTION_SCREEN_OFF` and closing it immediately afterward (unless the user opts into `keep_adb_open: true`).
2. **Why `ACTION_SCREEN_OFF` Beats 04:30 AM Cron Jobs:**
   - A sleeping TV generates zero new cache bloat, zero background processes, and zero Google Play updates; all maintenance debt accumulates *while watching TV*.
   - By triggering maintenance on `Intent.ACTION_SCREEN_OFF` (holding a `PowerManager.PARTIAL_WAKE_LOCK` for 5–15 seconds right after the user turns the TV off with the remote, while the physical panel remains 100% dark via `stay_on_while_plugged_in = 0`), the TV cleans RAM, trims caches, compiles updated apps, publishes optional telemetry, and drops cleanly into Deep Sleep.

---

## 2. Event-Driven Execution Model

| Android OS Broadcast / Trigger | When It Fires | On-Device Action |
| :--- | :--- | :--- |
| **`Intent.ACTION_SCREEN_ON`** | User presses Power/Home on the remote to wake the TV. | 1. Cancels any pending `SCREEN_OFF` job and aborts active AOT immediately.<br>2. Records session start timestamp.<br>3. Sends optional `screen_state = "ON"` + `MemAvailable` webhook telemetry. |
| **`Intent.ACTION_SCREEN_OFF`** | User turns off the TV via remote (panel turns off immediately). | 1. Acquires `PARTIAL_WAKE_LOCK` (max 3 min timeout) + `WifiLock`.<br>2. **15-second debounce** (aborts immediately if `SCREEN_ON` fires within 15 s).<br>3. Opens `AdbSessionGuard` (`127.0.0.1:5555`), auto-discovers third-party apps (`pm list packages -3`), selectively stops unprotected background apps, runs `pm trim-caches 4096M` & `sm fstrim`, compiles dirty/uncompiled packages (`cmd package compile -m speed -f`), and closes ADB.<br>4. Publishes optional `screen_state = "OFF"` telemetry.<br>5. Releases `WakeLock` -> TV enters Deep Sleep. |
| **`Intent.ACTION_PACKAGE_ADDED` / `REPLACED`** | Google Play installs or auto-updates an app. | Marks the package in `DirtyPackageQueue` so `dex2oat` (`compile -m speed`) runs on the next `SCREEN_OFF`. |
| **UC5 Live Cache Trim** | Extended active viewing (>60 min). | Gently runs `pm trim-caches 4096M` & `sm fstrim` in the background without force-stopping apps or running `dex2oat`. |
| **`Intent.ACTION_BOOT_COMPLETED`** | Cold boot (e.g. after a power outage). | Starts `WatcherService`, enforces `stay_on_while_plugged_in = 0` and opt-in settings (`SafetyInvariants`), and publishes boot telemetry. |

---

## 3. Modular Software Architecture (Single Responsibility)

The codebase under `android-app/app/src/main/java/io/github/tekno74/standbytvoptimizer/` is split into 6 decoupled packages:

```text
android-app/
└── app/src/main/java/io/github/tekno74/standbytvoptimizer/
    ├── config/
    │   └── DaemonConfig.java          # Reads/validates tv_config.json, opt-in policies, protected_packages, keep_adb_open
    ├── adb/
    │   ├── AdbCrypto.java             # RSA-2048 keypair + SHA1withRSA signing for ADB authentication
    │   ├── AdbSessionGuard.java       # AutoCloseable try-with-resources guard for ADB_ENABLED
    │   └── LocalAdbClient.java        # Executes shell commands strictly against 127.0.0.1:5555 with timeouts
    ├── events/
    │   ├── SystemEventReceiver.java   # BroadcastReceiver for BOOT_COMPLETED, MY_PACKAGE_REPLACED, ACTION_RUN_NOW
    │   ├── WatcherService.java        # Persistent foreground service listening to SCREEN_ON/OFF, PACKAGE_ADDED/REPLACED
    │   └── DirtyPackageQueue.java     # Persistent SharedPreferences set of apps awaiting dex2oat compilation
    ├── engine/
    │   ├── MaintenanceEngine.java     # Orchestrates standby cleanup, auto-discovery, cache/fstrim, AOT, and UC5 live-trim
    │   └── SafetyInvariants.java      # Runtime invariants (stay_on=0, protected_packages, opt-in DNS/NTP/animations)
    ├── telemetry/
    │   ├── MetricsCollector.java      # Reads /proc/meminfo (MemAvailable) and StatFs(/data) directly via Java/Linux APIs
    │   └── HomeAssistantClient.java   # Pushes optional JSON payloads via HTTP POST to user-configured HA webhook
    └── ui/
        └── MainActivity.java          # Leanback D-pad status dashboard with Test / Auth ADB onboarding & opt-in toggles
```
