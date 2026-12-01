package io.github.tekno74.standbytvoptimizer.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import io.github.tekno74.standbytvoptimizer.adb.AdbSessionGuard;
import io.github.tekno74.standbytvoptimizer.adb.LocalAdbClient;
import io.github.tekno74.standbytvoptimizer.config.DaemonConfig;
import io.github.tekno74.standbytvoptimizer.engine.SafetyInvariants;
import io.github.tekno74.standbytvoptimizer.events.DirtyPackageQueue;
import io.github.tekno74.standbytvoptimizer.events.WatcherService;
import io.github.tekno74.standbytvoptimizer.telemetry.HomeAssistantClient;
import io.github.tekno74.standbytvoptimizer.telemetry.MetricsCollector;

/**
 * Module 6 (ui): Android TV status & onboarding dashboard for Standby TV Optimizer v3.0 (Community Edition).
 */
public final class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private DaemonConfig config;
    private DirtyPackageQueue dirtyQueue;

    private LinearLayout setupBanner;
    private TextView setupBannerText;
    private TextView statusText;
    private Button btnRunNow;
    private Button btnTestAdb;
    private Button btnToggleAdb;
    private Button btnToggleAutoDisc;
    private Button btnToggleAnim;
    private Button btnRefresh;

    private String adbTestStatus = "NOT TESTED YET";
    private boolean hasTestedAdb = false;
    private boolean adbTestInProgress = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        config = new DaemonConfig(this);
        dirtyQueue = new DirtyPackageQueue(this);

        startForegroundService(new Intent(this, WatcherService.class));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0F172A"));
        root.setPadding(52, 34, 52, 34);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setClipChildren(false);
        root.setClipToPadding(false);

        TextView title = new TextView(this);
        title.setText("Standby TV Optimizer v3.0 (Beta)");
        title.setTextColor(Color.parseColor("#38BDF8"));
        title.setTextSize(25f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Event-Driven On-Device Android TV Maintenance (Auto-Discovery + Dark Standby AOT)");
        subtitle.setTextColor(Color.parseColor("#94A3B8"));
        subtitle.setTextSize(13f);
        subtitle.setPadding(0, 4, 0, 16);
        root.addView(subtitle);

        // First-run setup guide banner (shown when WRITE_SECURE_SETTINGS is missing)
        setupBanner = new LinearLayout(this);
        setupBanner.setOrientation(LinearLayout.VERTICAL);
        setupBanner.setPadding(24, 14, 24, 14);
        GradientDrawable bannerBg = new GradientDrawable();
        bannerBg.setColor(Color.parseColor("#3B2F0B"));
        bannerBg.setCornerRadius(14f);
        bannerBg.setStroke(2, Color.parseColor("#F59E0B"));
        setupBanner.setBackground(bannerBg);
        LinearLayout.LayoutParams bannerLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        bannerLp.setMargins(0, 0, 0, 14);
        setupBanner.setLayoutParams(bannerLp);

        TextView setupTitle = new TextView(this);
        setupTitle.setText("First-Time Setup Required");
        setupTitle.setTextColor(Color.parseColor("#FDE047"));
        setupTitle.setTextSize(14f);
        setupTitle.setTypeface(Typeface.DEFAULT_BOLD);
        setupBanner.addView(setupTitle);

        setupBannerText = new TextView(this);
        setupBannerText.setText(
                "Setup required via PC ADB: adb shell pm grant io.github.tekno74.standbytvoptimizer android.permission.WRITE_SECURE_SETTINGS\n"
                        + "Then press \"Test / Auth ADB\" below while the screen is ON to accept the \"Allow USB debugging?\" prompt."
        );
        setupBannerText.setTextColor(Color.parseColor("#FEF3C7"));
        setupBannerText.setTextSize(12.5f);
        setupBannerText.setTypeface(Typeface.MONOSPACE);
        setupBannerText.setPadding(0, 4, 0, 0);
        setupBanner.addView(setupBannerText);
        root.addView(setupBanner);

        // Main Status Card
        statusText = new TextView(this);
        statusText.setTextColor(Color.parseColor("#E2E8F0"));
        statusText.setTextSize(13.5f);
        statusText.setTypeface(Typeface.MONOSPACE);
        statusText.setLineSpacing(4f, 1.08f);
        statusText.setPadding(28, 20, 28, 20);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor("#1E293B"));
        cardBg.setCornerRadius(16f);
        cardBg.setStroke(2, Color.parseColor("#334155"));
        statusText.setBackground(cardBg);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardLp.setMargins(0, 0, 0, 20);
        root.addView(statusText, cardLp);

        // 6 High-Contrast D-Pad TV Control Buttons
        LinearLayout buttonRow = new LinearLayout(this);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setGravity(Gravity.CENTER);
        buttonRow.setClipChildren(false);
        buttonRow.setClipToPadding(false);
        buttonRow.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        btnRunNow = createTvButton("Run Now");
        btnRunNow.setOnClickListener(v -> {
            btnRunNow.setText("Running...");
            Intent runIntent = new Intent(this, WatcherService.class);
            runIntent.setAction(WatcherService.ACTION_MANUAL_RUN);
            startForegroundService(runIntent);
            handler.postDelayed(() -> {
                btnRunNow.setText("Run Now");
                refreshStatus();
            }, 4000);
        });

        btnTestAdb = createTvButton("Test / Auth ADB");
        btnTestAdb.setOnClickListener(v -> testAndAuthorizeLoopbackAdb());

        btnToggleAdb = createTvButton("ADB: CLOSED");
        btnToggleAdb.setOnClickListener(v -> {
            boolean nextKeepOpen = !config.isKeepAdbOpen();
            config.setKeepAdbOpen(nextKeepOpen);
            AdbSessionGuard.setAdbEnabledDirect(this, nextKeepOpen);
            refreshStatus();
        });

        btnToggleAutoDisc = createTvButton("Auto-Disc: ON");
        btnToggleAutoDisc.setOnClickListener(v -> {
            config.setAutoDiscoverUserApps(!config.isAutoDiscoverUserApps());
            refreshStatus();
        });

        btnToggleAnim = createTvButton("0.5x Anim: OFF");
        btnToggleAnim.setOnClickListener(v -> {
            boolean next = !config.isApplyAnimationScale();
            config.setApplyAnimationScale(next);
            if (next) {
                SafetyInvariants.enforceDirectSettings(this, config);
            }
            refreshStatus();
        });

        btnRefresh = createTvButton("Refresh");
        btnRefresh.setOnClickListener(v -> refreshStatus());

        buttonRow.addView(btnRunNow);
        buttonRow.addView(btnTestAdb);
        buttonRow.addView(btnToggleAdb);
        buttonRow.addView(btnToggleAutoDisc);
        buttonRow.addView(btnToggleAnim);
        buttonRow.addView(btnRefresh);
        root.addView(buttonRow);

        setContentView(root);
        refreshStatus();

        if (AdbSessionGuard.hasWriteSecureSettings(this) && !hasTestedAdb) {
            btnTestAdb.requestFocus();
        } else {
            btnRunNow.requestFocus();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void testAndAuthorizeLoopbackAdb() {
        if (adbTestInProgress) return;
        adbTestInProgress = true;
        adbTestStatus = "TESTING...";
        btnTestAdb.setText("Testing ADB...");
        refreshStatus();

        executor.execute(() -> {
            String resultStatus;
            try (AdbSessionGuard g = new AdbSessionGuard(getApplicationContext(), config.shouldCloseAdbAfterRun())) {
                String res = new LocalAdbClient(getApplicationContext(), config.getAdbPort())
                        .runShellCommand("echo OK", 10000);
                if (res != null && res.contains("OK")) {
                    resultStatus = "AUTHORIZED & READY";
                } else {
                    resultStatus = "FAILED: Unexpected response (" + res + ")";
                }
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                resultStatus = "FAILED: " + msg;
            }
            final String finalStatus = resultStatus;
            handler.post(() -> {
                adbTestInProgress = false;
                hasTestedAdb = true;
                adbTestStatus = finalStatus;
                btnTestAdb.setText("Test / Auth ADB");
                refreshStatus();
            });
        });
    }

    private Button createTvButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12.5f);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setGravity(Gravity.CENTER);
        b.setPadding(10, 14, 10, 14);
        b.setFocusable(true);
        b.setFocusableInTouchMode(true);
        b.setStateListAnimator(null);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
        );
        lp.setMargins(6, 4, 6, 4);
        b.setLayoutParams(lp);
        b.setOnFocusChangeListener((v, hasFocus) -> styleAllButtons());
        return b;
    }

    private void styleTvButton(Button b, boolean active, int accentColor, int activeBgColor) {
        if (b == null) return;
        boolean focused = b.hasFocus();

        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                focused
                        ? new int[]{Color.parseColor("#0284C7"), Color.parseColor("#1D4ED8")}
                        : (active
                            ? new int[]{Color.parseColor("#172536"), activeBgColor}
                            : new int[]{Color.parseColor("#131C2E"), Color.parseColor("#1E293B")})
        );
        bg.setCornerRadius(12f);

        if (focused) {
            bg.setStroke(4, Color.parseColor("#F8FAFC"));
            b.setTextColor(Color.parseColor("#FFFFFF"));
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setScaleX(1.06f);
            b.setScaleY(1.06f);
            b.setElevation(12f);
        } else if (active) {
            bg.setStroke(2, accentColor);
            b.setTextColor(accentColor);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setScaleX(1.0f);
            b.setScaleY(1.0f);
            b.setElevation(2f);
        } else {
            bg.setStroke(2, Color.parseColor("#334155"));
            b.setTextColor(Color.parseColor("#CBD5E1"));
            b.setTypeface(Typeface.DEFAULT);
            b.setScaleX(1.0f);
            b.setScaleY(1.0f);
            b.setElevation(0f);
        }
        b.setBackground(bg);
    }

    private void styleAllButtons() {
        boolean adbAuthorized = "AUTHORIZED & READY".equals(adbTestStatus);
        styleTvButton(btnRunNow, false, Color.parseColor("#38BDF8"), Color.parseColor("#0F2942"));
        styleTvButton(btnTestAdb, adbAuthorized, Color.parseColor("#34D399"), Color.parseColor("#0D3329"));
        styleTvButton(btnToggleAdb, config != null && config.isKeepAdbOpen(), Color.parseColor("#34D399"), Color.parseColor("#0D3329"));
        styleTvButton(btnToggleAutoDisc, config != null && config.isAutoDiscoverUserApps(), Color.parseColor("#38BDF8"), Color.parseColor("#0F2942"));
        styleTvButton(btnToggleAnim, config != null && config.isApplyAnimationScale(), Color.parseColor("#38BDF8"), Color.parseColor("#0F2942"));
        styleTvButton(btnRefresh, false, Color.parseColor("#38BDF8"), Color.parseColor("#0F2942"));
    }

    private void refreshStatus() {
        config.syncFromExternalJsonIfPresent();
        MetricsCollector.SystemSnapshot snap = MetricsCollector.collect(this);
        boolean hasPerm = AdbSessionGuard.hasWriteSecureSettings(this);
        Set<String> dirty = dirtyQueue.getDirtyPackages();
        String webhook = config.getHaWebhookUrl();
        String dns = config.getDesiredPrivateDns();
        String launcher = config.getDefaultLauncher();
        int protectedCount = config.getProtectedPackages().size();

        setupBanner.setVisibility(hasPerm ? View.GONE : View.VISIBLE);

        String dnsDesc = (dns != null && !dns.isEmpty()) ? dns : "UNCHANGED";
        String launcherDesc = (launcher != null && !launcher.isEmpty()) ? launcher : "UNCHANGED";

        StringBuilder sb = new StringBuilder();
        sb.append("WRITE_SECURE_SETTINGS    : ").append(hasPerm ? "GRANTED (Ready)" : "MISSING — Run PC ADB grant").append("\n");
        sb.append("Loopback ADB (127.0.0.1:").append(config.getAdbPort()).append("): ").append(adbTestStatus).append("\n");
        sb.append("ADB Port Policy          : ")
                .append(config.isKeepAdbOpen() ? "KEEP OPEN (port " + config.getAdbPort() + ")" : "AUTO-CLOSE AFTER RUN (Zero Open Ports)")
                .append("\n");
        sb.append("Auto-Discovery (3rd)     : ").append(config.isAutoDiscoverUserApps() ? "ENABLED" : "DISABLED").append("\n");
        sb.append(String.format(Locale.US, "0.5x Animation Scale     : %s\n",
                config.isApplyAnimationScale()
                        ? String.format(Locale.US, "ENABLED (%.1fx)", config.getAnimationScale())
                        : "OPT-IN (OFF)"));
        sb.append("Private DNS / Launcher   : ").append(dnsDesc).append(" / ").append(launcherDesc).append("\n");
        sb.append("Protected Packages       : ").append(protectedCount).append(" package(s)\n");
        sb.append("System Health            : ").append(MetricsCollector.formatSummary(snap)).append("\n");
        sb.append("Pending AOT Queue        : ").append(dirty.size()).append(" app(s)\n");
        sb.append("HA Webhook               : ").append(webhook != null && !webhook.isEmpty() ? "CONFIGURED" : "NOT SET").append("\n\n");
        sb.append(HomeAssistantClient.getLastTelemetrySummary(this));

        statusText.setText(sb.toString());
        btnToggleAdb.setText(config.isKeepAdbOpen() ? "ADB: OPEN" : "ADB: CLOSED");
        btnToggleAutoDisc.setText(config.isAutoDiscoverUserApps() ? "Auto-Disc: ON" : "Auto-Disc: OFF");
        btnToggleAnim.setText(config.isApplyAnimationScale() ? "0.5x Anim: ON" : "0.5x Anim: OFF");
        styleAllButtons();
    }
}
