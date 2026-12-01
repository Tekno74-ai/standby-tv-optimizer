# AGENTS.md – Rules for AI Agents in Standby TV Optimizer (`io.github.tekno74.standbytvoptimizer`)

> **READ THIS FIRST** before reading, creating, or editing code in this public repository.  
> See [`README.md`](README.md) and [`docs/ON_DEVICE_ARCHITECTURE.md`](docs/ON_DEVICE_ARCHITECTURE.md) for architecture and setup details.

---

## 1. Critical Invariants & Community Rules

1. **Zero Personal / Household Data:**
   - This repository is **100% public and generic**. Never commit personal names, home addresses, private IP addresses, Home Assistant tokens, UniFi credentials, or household-specific entity IDs.
2. **100% Dark Standby Maintenance:**
   - Background maintenance on `ACTION_SCREEN_OFF` must run with the screen OFF (`PARTIAL_WAKE_LOCK`).
   - `Settings.Global.STAY_ON_WHILE_PLUGGED_IN` MUST always be reset to `0`. Never execute `svc power stayon true`.
3. **Safe Opt-In System Settings (`SafetyInvariants.java`):**
   - Never silently overwrite user settings (`private_dns_mode`, `ntp_server`, `animation_scale`, `default_launcher`, `enabled_accessibility_services`) unless explicitly configured/opted-in via `DaemonConfig` / `tv_config.json`.
4. **Never Disable Network Interfaces:**
   - Never run `svc wifi disable` or break Ethernet/Wi-Fi connectivity.
5. **Respect `protected_packages` & Launchers:**
   - Never force-stop or disable `io.github.tekno74.standbytvoptimizer`, active TV launchers, input methods, or packages listed in `protected_packages`.
6. **Clean Compilation Target:**
   - AOT compilation must use `cmd package compile -m speed -f <pkg>` only during standby (aborting if `ACTION_SCREEN_ON` fires). Never run `dex2oat` during UC5 live trimming.

---

## 2. Deterministic Build & Verification

Run from `c:\Users\marcu\antigravity\standby-tv-optimizer\android-app` (or `./gradlew assembleRelease` on Linux/macOS):

```powershell
# Build release APK:
.\build-and-install.ps1

# Verify zero private strings or secrets before commit:
git status
```

---

## 3. Android App Module Structure (`io.github.tekno74.standbytvoptimizer`)

* **`config/DaemonConfig.java`**: Config reader/sync (`tv_config.json`, opt-in policies, `protected_packages`, `keep_adb_open`, `auto_discover_user_apps`).
* **`adb/AdbCrypto.java`, `AdbSessionGuard.java`, `LocalAdbClient.java`**: Loopback `127.0.0.1:5555` TCP ADB client and `AutoCloseable` `ADB_ENABLED` guard.
* **`events/SystemEventReceiver.java`, `WatcherService.java`, `DirtyPackageQueue.java`**: Lifecycle triggers (`SCREEN_ON`, `SCREEN_OFF`, `PACKAGE_ADDED`/`REPLACED`, `BOOT_COMPLETED`).
* **`engine/SafetyInvariants.java`, `MaintenanceEngine.java`**: Dark standby invariants, Auto-Discovery (`pm list packages -3`), batched cleanup, `fstrim`, AOT compilation, and UC5 live trim.
* **`telemetry/MetricsCollector.java`, `HomeAssistantClient.java`**: `/proc/meminfo` (`MemAvailable`), `StatFs`, local JSON status, and Home Assistant Webhook POST client.
* **`ui/MainActivity.java`**: High-contrast Leanback D-pad dashboard with first-run setup guide and `Test / Auth ADB` onboarding action.
