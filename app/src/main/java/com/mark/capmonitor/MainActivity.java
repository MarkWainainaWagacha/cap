package com.mark.capmonitor;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/**
 * CAP Monitor - Native Android Hardware Telemetry, Energy Harvesting Analysis
 * and Capacitor Simulation Dashboard.
 *
 * Launches directly into its dark-green graphical engineering interface.
 * No root access, no terminal interface, no fabricated sensor readings.
 */
public class MainActivity extends Activity implements SensorEventListener {

    private static final int COL_BG = Color.rgb(6, 18, 13);
    private static final int COL_CARD = Color.rgb(14, 36, 28);
    private static final int COL_CARD_BORDER = Color.rgb(34, 82, 62);
    private static final int COL_ACCENT = Color.rgb(52, 211, 153);
    private static final int COL_AMBER = Color.rgb(245, 158, 11);
    private static final int COL_TEXT = Color.rgb(236, 253, 245);
    private static final int COL_MUTED = Color.rgb(159, 184, 172);
    private static final int MAX_SAMPLES = 90;

    private SensorManager sensorManager;
    private BatteryManager batteryManager;
    private Sensor accel, gyro, mag;
    private BroadcastReceiver batteryReceiver;

    // Live measured values
    private float ax, ay, az, gx, gy, gz, mx, my, mz;
    private boolean hasAccel, hasGyro, hasMag;
    private float prevMagTotal = Float.NaN;
    private long prevMagNs = 0L;
    private long prevAccelNs = 0L;
    private double accelDtSec = 0.06;
    private double magRateHz = 0.0;
    private double accelRateHz = 0.0;
    private double dBdtMicroTps = 0.0;

    private int batteryPct = -1;
    private int batteryMv = -1;
    private int batteryTempTenths = -1;
    private int plugged = 0;
    private int batteryStatus = -1;
    private int batteryHealth = -1;
    private String batteryTech = "Unknown";

    // Waveform histories
    private final ArrayList<Float> accelHistory = new ArrayList<>();
    private final ArrayList<Float> magHistory = new ArrayList<>();
    private final ArrayList<Float> dBdtHistory = new ArrayList<>();
    private final ArrayList<Float> voltHistory = new ArrayList<>();

    // Navigation & sections
    private LinearLayout[] tabPanels = new LinearLayout[5];
    private Button[] tabButtons = new Button[5];
    private int activeTab = 0;

    // Live UI references
    private TextView updatedText, batteryCardText, batteryApiText;
    private TextView accelCardText, gyroCardText, magCardText;
    private TextView energyOutText;
    private TextView capResultText;
    private TextView compatText, sensorListText;
    private GraphView accelGraph, magGraph, dBdtGraph, voltGraph;
    private GraphView capChargeGraph, capDischargeGraph;

    // Energy model inputs
    private EditText inTurns, inAreaCm2, inMassG, inLoadR, inHarvestEta;
    // Capacitor simulator inputs
    private EditText inCapUf, inCapVs, inCapR, inBoostV, inBoostEta, inLoadMa;

    private long lastUiRefreshMs = 0L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(COL_BG);
        getWindow().setNavigationBarColor(COL_BG);

        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        batteryManager = (BatteryManager) getSystemService(BATTERY_SERVICE);
        if (sensorManager != null) {
            accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
            mag = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        }

        buildUi();
        registerBatteryReceiver();
        runCapacitorSimulation();
        refreshCompatTab();
    }

    private void buildUi() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(COL_BG);

        // Header bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(16), dp(14), dp(16), dp(8));
        header.setBackgroundColor(Color.rgb(9, 26, 20));

        TextView title = makeText("CAP MONITOR", 21, true, COL_ACCENT);
        header.addView(title);
        TextView subtitle = makeText("ANDROID HARDWARE TELEMETRY & CAPACITOR ANALYSIS", 10, false, COL_MUTED);
        header.addView(subtitle);
        updatedText = makeText("Waiting for device telemetry...", 11, false, COL_AMBER);
        header.addView(updatedText);
        outer.addView(header);

        // Horizontal tab strip
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setBackgroundColor(Color.rgb(9, 26, 20));
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setPadding(dp(10), dp(4), dp(10), dp(10));

        String[] names = {"OVERVIEW", "GRAPHS", "ENERGY", "CAPACITOR", "DEVICE"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(names[i]);
            b.setTextSize(11);
            b.setAllCaps(true);
            b.setPadding(dp(14), dp(6), dp(14), dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(36));
            lp.rightMargin = dp(8);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectTab(idx);
                }
            });
            tabButtons[i] = b;
            tabRow.addView(b, lp);
        }
        tabScroll.addView(tabRow);
        outer.addView(tabScroll);

        // Scrollable content area
        ScrollView scroll = new ScrollView(this);
        LinearLayout contentHost = new LinearLayout(this);
        contentHost.setOrientation(LinearLayout.VERTICAL);
        contentHost.setPadding(dp(14), dp(12), dp(14), dp(28));
        scroll.addView(contentHost);
        outer.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        tabPanels[0] = buildOverviewPanel();
        tabPanels[1] = buildGraphsPanel();
        tabPanels[2] = buildEnergyPanel();
        tabPanels[3] = buildCapacitorPanel();
        tabPanels[4] = buildDevicePanel();

        for (LinearLayout p : tabPanels) {
            contentHost.addView(p);
        }

        setContentView(outer);
        selectTab(0);
    }

    private void selectTab(int index) {
        activeTab = index;
        for (int i = 0; i < tabPanels.length; i++) {
            tabPanels[i].setVisibility(i == index ? View.VISIBLE : View.GONE);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(18));
            if (i == index) {
                bg.setColor(COL_ACCENT);
                tabButtons[i].setTextColor(Color.rgb(3, 24, 16));
            } else {
                bg.setColor(COL_CARD);
                bg.setStroke(dp(1), COL_CARD_BORDER);
                tabButtons[i].setTextColor(COL_TEXT);
            }
            tabButtons[i].setBackground(bg);
        }
        if (index == 4) {
            refreshCompatTab();
        }
    }

    private LinearLayout buildOverviewPanel() {
        LinearLayout panel = makePanel();

        addSectionHeader(panel, "BATTERY TELEMETRY (MEASURED)");
        batteryCardText = makeText("Waiting for battery broadcast...", 14, true, COL_TEXT);
        addCard(panel, batteryCardText);
        batteryApiText = makeText("Checking BatteryManager property APIs...", 12, false, COL_MUTED);
        addCard(panel, batteryApiText);

        addSectionHeader(panel, "MOTION & MAGNETIC SENSORS (MEASURED)");
        accelCardText = makeText(accel != null ? "Accelerometer: waiting..." : "Accelerometer: NOT AVAILABLE", 13, false, COL_TEXT);
        addCard(panel, accelCardText);
        gyroCardText = makeText(gyro != null ? "Gyroscope: waiting..." : "Gyroscope: NOT AVAILABLE", 13, false, COL_TEXT);
        addCard(panel, gyroCardText);
        magCardText = makeText(mag != null ? "Magnetometer: waiting..." : "Magnetometer: NOT AVAILABLE", 13, false, COL_TEXT);
        addCard(panel, magCardText);

        addSectionHeader(panel, "ENGINEERING SCOPE");
        TextView note = makeText(
                "MEASURED values come directly from Android hardware sensors and BatteryManager.\n"
                        + "THEORETICAL values in the Energy and Capacitor tabs use Faraday's Law, Ohm's Law, "
                        + "P = V·I, Q = C·V, and E = ½CV².\n\n"
                        + "Android does not expose individual motherboard capacitor voltage or allow software "
                        + "to create electrical energy.",
                12, false, COL_AMBER);
        addCard(panel, note);

        return panel;
    }

    private LinearLayout buildGraphsPanel() {
        LinearLayout panel = makePanel();

        addSectionHeader(panel, "ACCELERATION MAGNITUDE (m/s²)");
        accelGraph = new GraphView(this);
        accelGraph.setUnit("m/s²");
        accelGraph.setLineColor(COL_ACCENT);
        addGraphCard(panel, accelGraph, 165);

        addSectionHeader(panel, "MAGNETIC FIELD MAGNITUDE (µT)");
        magGraph = new GraphView(this);
        magGraph.setUnit("µT");
        magGraph.setLineColor(Color.rgb(56, 189, 248));
        addGraphCard(panel, magGraph, 165);

        addSectionHeader(panel, "MAGNETIC FLUX RATE dB/dt (µT/s)");
        dBdtGraph = new GraphView(this);
        dBdtGraph.setUnit("µT/s");
        dBdtGraph.setLineColor(COL_AMBER);
        addGraphCard(panel, dBdtGraph, 155);

        addSectionHeader(panel, "BATTERY VOLTAGE HISTORY (V)");
        voltGraph = new GraphView(this);
        voltGraph.setUnit("V");
        voltGraph.setLineColor(Color.rgb(167, 139, 250));
        addGraphCard(panel, voltGraph, 155);

        return panel;
    }

    private LinearLayout buildEnergyPanel() {
        LinearLayout panel = makePanel();

        addSectionHeader(panel, "THEORETICAL HARVESTING PARAMETERS");
        LinearLayout form = makeCardContainer();
        inTurns = addInputRow(form, "Coil turns (N)", "200");
        inAreaCm2 = addInputRow(form, "Coil area A (cm²)", "4.0");
        inMassG = addInputRow(form, "Proof mass m (g)", "10.0");
        inLoadR = addInputRow(form, "Load resistance R (Ω)", "100");
        inHarvestEta = addInputRow(form, "Efficiency η (0.01–1.0)", "0.25");
        panel.addView(form, cardLayoutParams());

        addSectionHeader(panel, "LIVE EQUATION OUTPUTS (THEORETICAL)");
        energyOutText = makeText("Waiting for sensor updates...", 13, false, COL_TEXT);
        addCard(panel, energyOutText);

        addSectionHeader(panel, "EQUATIONS IMPLEMENTED");
        TextView eq = makeText(
                "• Faraday's Law:  EMF = -N · dΦ/dt  (dΦ/dt = A · dB/dt)\n"
                        + "• Ohm's Law:      V = I · R   →   I = V / R\n"
                        + "• Power:          P = V · I = V² / R\n"
                        + "• Kinetic est.:   P_k = η · m · a_dyn · v_est\n\n"
                        + "Note: Outputs are strictly theoretical estimates from live motion "
                        + "and magnetic-field rate changes, not harvested battery charge.",
                12, false, COL_MUTED);
        addCard(panel, eq);

        return panel;
    }

    private LinearLayout buildCapacitorPanel() {
        LinearLayout panel = makePanel();

        addSectionHeader(panel, "CAPACITOR & RC SIMULATOR INPUTS");
        LinearLayout form = makeCardContainer();
        inCapUf = addInputRow(form, "Capacitance C (µF)", "470");
        inCapVs = addInputRow(form, "Supply voltage Vs (V)", "3.8");
        inCapR = addInputRow(form, "Series/load R (Ω)", "100");
        inBoostV = addInputRow(form, "Boost target Vout (V)", "5.0");
        inBoostEta = addInputRow(form, "Boost efficiency η", "0.85");
        inLoadMa = addInputRow(form, "Target load Iout (mA)", "100");

        Button runBtn = new Button(this);
        runBtn.setText("RUN CAPACITOR ANALYSIS");
        runBtn.setTextSize(13);
        runBtn.setTypeface(null, Typeface.BOLD);
        runBtn.setTextColor(Color.rgb(3, 24, 16));
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(COL_ACCENT);
        btnBg.setCornerRadius(dp(10));
        runBtn.setBackground(btnBg);
        runBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runCapacitorSimulation();
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp(44));
        blp.topMargin = dp(10);
        form.addView(runBtn, blp);
        panel.addView(form, cardLayoutParams());

        addSectionHeader(panel, "CALCULATED RESULTS (SIMULATED)");
        capResultText = makeText("", 13, false, COL_TEXT);
        addCard(panel, capResultText);

        addSectionHeader(panel, "RC CHARGING CURVE Vc(t) [0 → 5τ]");
        capChargeGraph = new GraphView(this);
        capChargeGraph.setUnit("V");
        capChargeGraph.setLineColor(COL_ACCENT);
        addGraphCard(panel, capChargeGraph, 155);

        addSectionHeader(panel, "RC DISCHARGING CURVE Vc(t) [0 → 5τ]");
        capDischargeGraph = new GraphView(this);
        capDischargeGraph.setUnit("V");
        capDischargeGraph.setLineColor(COL_AMBER);
        addGraphCard(panel, capDischargeGraph, 155);

        addSectionHeader(panel, "HARDWARE LIMITATION NOTE");
        TextView limit = makeText(
                "Software cannot charge an internal motherboard capacitor, multiply voltage, "
                        + "or bypass energy conservation. A DC-DC boost converter raises voltage only "
                        + "by drawing proportionally higher input current (P_in = P_out / η).",
                12, false, COL_AMBER);
        addCard(panel, limit);

        return panel;
    }

    private LinearLayout buildDevicePanel() {
        LinearLayout panel = makePanel();

        addSectionHeader(panel, "DEVICE & BATTERY API SUMMARY");
        compatText = makeText("Loading...", 12, false, COL_TEXT);
        addCard(panel, compatText);

        addSectionHeader(panel, "ANDROID HARDWARE INTERFACE REPORT");
        TextView report = makeText(DeviceCompatibility.hardwareInterfaceReport(), 12, false, COL_MUTED);
        addCard(panel, report);

        addSectionHeader(panel, "FULL INSTALLED SENSOR INVENTORY");
        sensorListText = makeText("Loading...", 11, false, COL_TEXT);
        addCard(panel, sensorListText);

        return panel;
    }

    private void registerBatteryReceiver() {
        batteryReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                batteryPct = (level >= 0 && scale > 0) ? Math.round(level * 100f / scale) : -1;
                batteryMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
                batteryTempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
                plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
                batteryStatus = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                batteryHealth = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
                String tech = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
                batteryTech = (tech != null && tech.length() > 0) ? tech : "Unknown";

                if (batteryMv > 0) {
                    pushHistory(voltHistory, batteryMv / 1000f);
                }
                refreshUi(true);
            }
        };
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(batteryReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(batteryReceiver, filter);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        registerSensor(accel);
        registerSensor(gyro);
        registerSensor(mag);
    }

    private void registerSensor(Sensor s) {
        if (s != null && sensorManager != null) {
            sensorManager.registerListener(this, s, SensorManager.SENSOR_DELAY_UI);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (batteryReceiver != null) {
            try {
                unregisterReceiver(batteryReceiver);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    public void onSensorChanged(SensorEvent event) {
        float[] v = event.values;
        int type = event.sensor.getType();
        long nowNs = event.timestamp;

        if (type == Sensor.TYPE_ACCELEROMETER) {
            ax = v[0];
            ay = v[1];
            az = v[2];
            hasAccel = true;
            if (prevAccelNs > 0 && nowNs > prevAccelNs) {
                double dt = (nowNs - prevAccelNs) / 1e9;
                if (dt > 0.001 && dt < 2.0) {
                    accelDtSec = dt;
                    accelRateHz = 1.0 / dt;
                }
            }
            prevAccelNs = nowNs;
            float magA = (float) Math.sqrt(ax * ax + ay * ay + az * az);
            pushHistory(accelHistory, magA);
        } else if (type == Sensor.TYPE_GYROSCOPE) {
            gx = v[0];
            gy = v[1];
            gz = v[2];
            hasGyro = true;
        } else if (type == Sensor.TYPE_MAGNETIC_FIELD) {
            mx = v[0];
            my = v[1];
            mz = v[2];
            hasMag = true;
            float total = (float) Math.sqrt(mx * mx + my * my + mz * mz);
            if (!Float.isNaN(prevMagTotal) && prevMagNs > 0 && nowNs > prevMagNs) {
                double dt = (nowNs - prevMagNs) / 1e9;
                if (dt > 0.001 && dt < 2.0) {
                    magRateHz = 1.0 / dt;
                    dBdtMicroTps = (total - prevMagTotal) / dt;
                    pushHistory(dBdtHistory, (float) Math.abs(dBdtMicroTps));
                }
            }
            prevMagTotal = total;
            prevMagNs = nowNs;
            pushHistory(magHistory, total);
        }

        refreshUi(false);
    }

    private void refreshUi(boolean force) {
        long nowMs = System.currentTimeMillis();
        if (!force && nowMs - lastUiRefreshMs < 120L) return;
        lastUiRefreshMs = nowMs;

        updatedText.setText("Live update: " + new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()));

        String vStr = batteryMv >= 0 ? String.format(Locale.US, "%.3f V", batteryMv / 1000f) : "unavailable";
        String pctStr = batteryPct >= 0 ? batteryPct + "%" : "unavailable";
        String tempStr = batteryTempTenths >= 0 ? String.format(Locale.US, "%.1f °C", batteryTempTenths / 10f) : "unavailable";
        batteryCardText.setText(String.format(Locale.US,
                "Level: %s   |   Voltage: %s\nStatus: %s (%s)\nTemp: %s   |   Health: %s   |   Tech: %s",
                pctStr, vStr, statusLabel(batteryStatus), plugLabel(plugged),
                tempStr, healthLabel(batteryHealth), batteryTech));

        if (batteryManager != null) {
            long currentUa = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            long counterUah = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
            String curStr = (currentUa != Long.MIN_VALUE && currentUa != 0)
                    ? String.format(Locale.US, "%.2f mA", currentUa / 1000.0)
                    : "not exposed by device";
            String cntStr = (counterUah != Long.MIN_VALUE && counterUah > 0)
                    ? String.format(Locale.US, "%.1f mAh", counterUah / 1000.0)
                    : "not exposed by device";
            batteryApiText.setText("BatteryManager properties:\n  • Instant current: " + curStr
                    + "\n  • Charge counter: " + cntStr);
        }

        accelCardText.setText(hasAccel
                ? String.format(Locale.US, "Accelerometer (%.1f Hz)\nX: %.3f   Y: %.3f   Z: %.3f m/s²\n|a| = %.3f m/s²",
                accelRateHz, ax, ay, az, Math.sqrt(ax * ax + ay * ay + az * az))
                : (accel == null ? "Accelerometer: NOT AVAILABLE" : "Accelerometer: waiting for reading..."));

        gyroCardText.setText(hasGyro
                ? String.format(Locale.US, "Gyroscope\nX: %.4f   Y: %.4f   Z: %.4f rad/s", gx, gy, gz)
                : (gyro == null ? "Gyroscope: NOT AVAILABLE" : "Gyroscope: waiting for reading..."));

        magCardText.setText(hasMag
                ? String.format(Locale.US, "Magnetometer (%.1f Hz)\nX: %.2f   Y: %.2f   Z: %.2f µT\n|B| = %.2f µT   |   dB/dt = %.2f µT/s",
                magRateHz, mx, my, mz, Math.sqrt(mx * mx + my * my + mz * mz), dBdtMicroTps)
                : (mag == null ? "Magnetometer: NOT AVAILABLE" : "Magnetometer: waiting for reading..."));

        if (activeTab == 1) {
            accelGraph.setData(accelHistory);
            magGraph.setData(magHistory);
            dBdtGraph.setData(dBdtHistory);
            voltGraph.setData(voltHistory);
        }

        if (activeTab == 2) {
            updateEnergyCalculations();
        }
    }

    private void updateEnergyCalculations() {
        double turns = parsePositive(inTurns, 200.0);
        double areaCm2 = parsePositive(inAreaCm2, 4.0);
        double massG = parsePositive(inMassG, 10.0);
        double loadR = parsePositive(inLoadR, 100.0);
        double eta = Math.min(1.0, Math.max(0.01, parsePositive(inHarvestEta, 0.25)));

        double emf = EnergyEngine.faradayEmfVolts(turns, areaCm2, dBdtMicroTps);
        double iOhm = EnergyEngine.currentFromOhmsLaw(Math.abs(emf), loadR);
        double pEm = EnergyEngine.electricalPowerWatts(Math.abs(emf), iOhm);

        double aDyn = hasAccel ? EnergyEngine.dynamicAccelMps2(ax, ay, az) : 0.0;
        double pKin = EnergyEngine.theoreticalKineticPowerWatts(massG, aDyn, accelDtSec, eta);
        double battV = batteryMv > 0 ? batteryMv / 1000.0 : 0.0;
        double battOhmI = battV > 0 ? EnergyEngine.currentFromOhmsLaw(battV, loadR) : 0.0;
        double battLoadP = EnergyEngine.loadPowerWatts(battV, loadR);

        energyOutText.setText(
                "FARADAY INDUCTION (using live dB/dt):\n"
                        + "  • dB/dt = " + String.format(Locale.US, "%.2f µT/s", dBdtMicroTps) + "\n"
                        + "  • EMF = -N·dΦ/dt = " + EnergyEngine.formatVolts(emf) + "\n"
                        + "  • Load I = |EMF|/R = " + String.format(Locale.US, "%.3f µA", iOhm * 1e6) + "\n"
                        + "  • EM Power P = V·I = " + EnergyEngine.formatWatts(pEm) + "\n\n"
                        + "KINETIC HARVESTING (using live |a| - g):\n"
                        + "  • Dynamic accel = " + String.format(Locale.US, "%.3f m/s²", aDyn) + "\n"
                        + "  • Theoretical P_k = " + EnergyEngine.formatWatts(pKin) + "\n\n"
                        + "OHM'S LAW AT MEASURED BATTERY VOLTAGE:\n"
                        + "  • V_batt = " + String.format(Locale.US, "%.3f V", battV)
                        + "  |  I (at " + String.format(Locale.US, "%.0fΩ", loadR) + ") = "
                        + String.format(Locale.US, "%.2f mA", battOhmI * 1e3) + "\n"
                        + "  • Load power P = V²/R = " + EnergyEngine.formatWatts(battLoadP));
    }

    private void runCapacitorSimulation() {
        double cUf = parsePositive(inCapUf, 470.0);
        double vs = parsePositive(inCapVs, batteryMv > 0 ? batteryMv / 1000.0 : 3.8);
        double r = parsePositive(inCapR, 100.0);
        double boostV = parsePositive(inBoostV, 5.0);
        double boostEta = Math.min(0.99, Math.max(0.1, parsePositive(inBoostEta, 0.85)));
        double loadMa = parsePositive(inLoadMa, 100.0);

        CapacitorEngine.AnalysisResult res =
                CapacitorEngine.analyze(cUf, vs, r, boostV, boostEta, loadMa);

        capResultText.setText(
                "• Charge Q = C·V = " + CapacitorEngine.formatCoulombs(res.chargeCoulombs) + "\n"
                        + "• Stored Energy E = ½CV² = " + CapacitorEngine.formatJoules(res.energyJoules) + "\n"
                        + "• RC Time Constant τ = R·C = " + CapacitorEngine.formatSeconds(res.timeConstantSec) + "\n"
                        + "• Peak Charge Current I₀ = Vs/R = "
                        + String.format(Locale.US, "%.2f mA", res.peakCurrentAmps * 1e3) + "\n"
                        + "• Series Resistor Heat Loss (0→Vs) = "
                        + CapacitorEngine.formatJoules(res.seriesResistorLossJ) + "\n\n"
                        + "BOOST CONVERTER REQUIREMENT:\n"
                        + String.format(Locale.US,
                        "• To output %.2f V @ %.0f mA (η=%.0f%%), input must supply %.2f mA at %.2f V.",
                        res.boostTargetV, loadMa, res.boostEfficiency * 100.0,
                        res.requiredBoostInputAmps * 1e3, res.supplyVoltageV));

        capChargeGraph.setFixedRange(0f, Math.max(0.1f, (float) vs));
        capChargeGraph.setData(res.chargeCurveV);
        capDischargeGraph.setFixedRange(0f, Math.max(0.1f, (float) vs));
        capDischargeGraph.setData(res.dischargeCurveV);
    }

    private void refreshCompatTab() {
        compatText.setText(DeviceCompatibility.buildSummary(this, sensorManager, batteryManager));
        sensorListText.setText(DeviceCompatibility.buildFullSensorInventory(sensorManager));
    }

    private void pushHistory(ArrayList<Float> list, float value) {
        list.add(value);
        if (list.size() > MAX_SAMPLES) {
            list.remove(0);
        }
    }

    private double parsePositive(EditText et, double fallback) {
        if (et == null) return fallback;
        try {
            double v = Double.parseDouble(et.getText().toString().trim());
            if (!Double.isNaN(v) && !Double.isInfinite(v) && v >= 0.0) return v;
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private String statusLabel(int s) {
        switch (s) {
            case BatteryManager.BATTERY_STATUS_CHARGING: return "CHARGING";
            case BatteryManager.BATTERY_STATUS_DISCHARGING: return "DISCHARGING";
            case BatteryManager.BATTERY_STATUS_FULL: return "FULL";
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: return "NOT CHARGING";
            default: return "UNKNOWN";
        }
    }

    private String plugLabel(int p) {
        switch (p) {
            case BatteryManager.BATTERY_PLUGGED_AC: return "AC";
            case BatteryManager.BATTERY_PLUGGED_USB: return "USB";
            case BatteryManager.BATTERY_PLUGGED_WIRELESS: return "WIRELESS";
            default: return "UNPLUGGED";
        }
    }

    private String healthLabel(int h) {
        switch (h) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return "GOOD";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "OVERHEAT";
            case BatteryManager.BATTERY_HEALTH_DEAD: return "DEAD";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "OVER VOLTAGE";
            case BatteryManager.BATTERY_HEALTH_COLD: return "COLD";
            default: return "UNKNOWN";
        }
    }

    // --- UI helper builders ---
    private LinearLayout makePanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        return p;
    }

    private LinearLayout makeCardContainer() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COL_CARD);
        bg.setStroke(dp(1), COL_CARD_BORDER);
        bg.setCornerRadius(dp(12));
        c.setBackground(bg);
        return c;
    }

    private LinearLayout.LayoutParams cardLayoutParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        return lp;
    }

    private void addSectionHeader(LinearLayout parent, String title) {
        TextView t = makeText(title, 12, true, COL_ACCENT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        lp.bottomMargin = dp(4);
        parent.addView(t, lp);
    }

    private void addCard(LinearLayout parent, View child) {
        LinearLayout card = makeCardContainer();
        card.addView(child);
        parent.addView(card, cardLayoutParams());
    }

    private void addGraphCard(LinearLayout parent, GraphView graph, int heightDp) {
        LinearLayout card = makeCardContainer();
        card.setPadding(dp(6), dp(6), dp(6), dp(6));
        card.addView(graph, new LinearLayout.LayoutParams(-1, dp(heightDp)));
        parent.addView(card, cardLayoutParams());
    }

    private EditText addInputRow(LinearLayout parent, String label, String initial) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.bottomMargin = dp(6);

        TextView tv = makeText(label, 12, false, COL_MUTED);
        row.addView(tv, new LinearLayout.LayoutParams(0, -2, 1.3f));

        EditText et = new EditText(this);
        et.setText(initial);
        et.setTextSize(13);
        et.setTextColor(COL_TEXT);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(9, 24, 18));
        bg.setStroke(dp(1), COL_CARD_BORDER);
        bg.setCornerRadius(dp(6));
        et.setBackground(bg);
        et.setPadding(dp(10), dp(6), dp(10), dp(6));
        row.addView(et, new LinearLayout.LayoutParams(0, -2, 1f));

        parent.addView(row, rlp);
        return et;
    }

    private TextView makeText(String s, int sp, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private int dp(float x) {
        return (int) (x * getResources().getDisplayMetrics().density + 0.5f);
    }
}
