package com.mark.capmonitor;

import android.app.ActivityManager;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.BatteryManager;
import android.os.Build;
import java.util.List;
import java.util.Locale;

/**
 * Inspects real Android hardware, OS version, battery APIs, and full sensor inventory.
 */
public final class DeviceCompatibility {

    private DeviceCompatibility() {}

    public static String buildSummary(Context ctx, SensorManager sm, BatteryManager bm) {
        StringBuilder sb = new StringBuilder();
        sb.append("Manufacturer: ").append(Build.MANUFACTURER).append("\n");
        sb.append("Model: ").append(Build.MODEL).append("\n");
        sb.append("Device / Board: ").append(Build.DEVICE).append(" / ").append(Build.BOARD).append("\n");
        sb.append("Android Version: ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Primary ABI: ").append(
                Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0
                        ? Build.SUPPORTED_ABIS[0] : "unknown").append("\n");

        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            long totalMb = mi.totalMem / (1024L * 1024L);
            long availMb = mi.availMem / (1024L * 1024L);
            sb.append(String.format(Locale.US, "RAM: %d MB available / %d MB total\n", availMb, totalMb));
        }

        sb.append("\nCore Sensors Present:\n");
        sb.append("  • Accelerometer: ").append(hasSensor(sm, Sensor.TYPE_ACCELEROMETER)).append("\n");
        sb.append("  • Gyroscope: ").append(hasSensor(sm, Sensor.TYPE_GYROSCOPE)).append("\n");
        sb.append("  • Magnetometer: ").append(hasSensor(sm, Sensor.TYPE_MAGNETIC_FIELD)).append("\n");
        sb.append("  • Linear Accel: ").append(hasSensor(sm, Sensor.TYPE_LINEAR_ACCELERATION)).append("\n");

        sb.append("\nBatteryManager Property APIs (API 21+):\n");
        if (bm != null) {
            int cap = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            long currentNow = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            long chargeCounter = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
            sb.append("  • Capacity property: ").append(cap != Integer.MIN_VALUE && cap >= 0 ? cap + "%" : "not exposed").append("\n");
            sb.append("  • Instant current (µA): ").append(
                    currentNow != Long.MIN_VALUE && currentNow != 0 ? currentNow + " µA" : "not exposed").append("\n");
            sb.append("  • Charge counter (µAh): ").append(
                    chargeCounter != Long.MIN_VALUE && chargeCounter > 0 ? chargeCounter + " µAh" : "not exposed").append("\n");
        } else {
            sb.append("  • BatteryManager service unavailable\n");
        }

        return sb.toString().trim();
    }

    public static String buildFullSensorInventory(SensorManager sm) {
        if (sm == null) return "SensorManager unavailable.";
        List<Sensor> list = sm.getSensorList(Sensor.TYPE_ALL);
        if (list == null || list.isEmpty()) return "No hardware sensors reported.";

        StringBuilder sb = new StringBuilder();
        sb.append("Total reported sensors: ").append(list.size()).append("\n\n");
        for (Sensor s : list) {
            int minDelayUs = s.getMinDelay();
            String maxHz = minDelayUs > 0
                    ? String.format(Locale.US, "%.1f Hz", 1_000_000f / minDelayUs)
                    : "on-change / special";
            sb.append("• ").append(s.getName()).append("\n");
            sb.append(String.format(Locale.US,
                    "   Vendor: %s | Range: %.2f | Power: %.3f mA | Max rate: %s\n",
                    s.getVendor(), s.getMaximumRange(), s.getPower(), maxHz));
        }
        return sb.toString().trim();
    }

    public static String hardwareInterfaceReport() {
        return "SUPPORTED (Standard Android APIs):\n"
                + "  ✓ Battery voltage, percentage, temperature, health & plug state (ACTION_BATTERY_CHANGED)\n"
                + "  ✓ Battery current/charge counter where vendor HAL exposes them\n"
                + "  ✓ Live 3-axis accelerometer, gyroscope, magnetometer & sensor power ratings\n"
                + "  ✓ Real-time mathematical modeling (Faraday, Ohm, P=VI, E=½CV², Q=CV)\n\n"
                + "NOT EXPOSED BY ANDROID (Hardware/OS Security Boundary):\n"
                + "  ✗ Individual motherboard capacitor voltage or charge\n"
                + "  ✗ Charging IC (PMIC) switching duty cycle or MOSFET control\n"
                + "  ✗ Direct coil/inductor voltage injection or energy creation via software\n"
                + "  ✗ Root-level sysfs nodes (intentionally NOT used; no root required)";
    }

    private static String hasSensor(SensorManager sm, int type) {
        if (sm == null) return "NO";
        Sensor s = sm.getDefaultSensor(type);
        if (s == null) return "NOT PRESENT";
        int delay = s.getMinDelay();
        String rate = delay > 0 ? String.format(Locale.US, " (max %.0f Hz)", 1_000_000f / delay) : "";
        return "YES — " + s.getName() + rate;
    }
}
