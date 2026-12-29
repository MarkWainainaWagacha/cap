package com.mark.capmonitor;

/**
 * Scientifically grounded electrical and energy-harvesting calculations.
 *
 * IMPORTANT: Calculations produced here are THEORETICAL MODELS derived from
 * real sensor rates (accelerometer dynamic acceleration and magnetometer dB/dt).
 * They are NOT measurements of energy actually harvested by the phone.
 */
public final class EnergyEngine {

    private static final double STANDARD_GRAVITY = 9.80665;

    private EnergyEngine() {}

    /**
     * Faraday's Law of Electromagnetic Induction:
     *   EMF = -N * dPhi / dt
     * where dPhi/dt = A * dB/dt (Tesla * m^2 / s).
     *
     * @param turns         number of coil turns (N)
     * @param coilAreaCm2   coil cross-sectional area in cm^2
     * @param dBdtMicroTps  rate of change of magnetic flux density in uT/s
     * @return induced EMF in Volts (signed per Lenz's law)
     */
    public static double faradayEmfVolts(double turns, double coilAreaCm2, double dBdtMicroTps) {
        double areaM2 = Math.max(0.0, coilAreaCm2) * 1e-4;
        double dBdtTeslaPerSec = dBdtMicroTps * 1e-6;
        double dPhiDt = areaM2 * dBdtTeslaPerSec;
        return -Math.max(0.0, turns) * dPhiDt;
    }

    /**
     * Electrical power: P = V * I
     */
    public static double electricalPowerWatts(double voltageV, double currentA) {
        return voltageV * currentA;
    }

    /**
     * Ohm's Law: V = I * R  ->  I = V / R
     */
    public static double currentFromOhmsLaw(double voltageV, double resistanceOhms) {
        if (resistanceOhms <= 1e-9) return 0.0;
        return voltageV / resistanceOhms;
    }

    /**
     * Ohm's Law: V = I * R
     */
    public static double voltageFromOhmsLaw(double currentA, double resistanceOhms) {
        return currentA * resistanceOhms;
    }

    /**
     * Power delivered to a resistive load: P = V^2 / R
     */
    public static double loadPowerWatts(double voltageV, double resistanceOhms) {
        if (resistanceOhms <= 1e-9) return 0.0;
        return (voltageV * voltageV) / resistanceOhms;
    }

    /**
     * Dynamic acceleration magnitude after subtracting Earth gravity (9.80665 m/s^2).
     */
    public static double dynamicAccelMps2(double ax, double ay, double az) {
        double mag = Math.sqrt(ax * ax + ay * ay + az * az);
        return Math.abs(mag - STANDARD_GRAVITY);
    }

    /**
     * Theoretical kinetic energy harvesting power estimate for an inertial proof mass:
     *   P_est = efficiency * m * a_dyn * v_est
     * where v_est is estimated velocity over interval dt (v_est = a_dyn * dt, clamped).
     *
     * @param massGrams    hypothetical harvester proof mass in grams
     * @param aDynMps2     measured dynamic acceleration (m/s^2)
     * @param dtSeconds    sampling interval (s)
     * @param efficiency   mechanical-to-electrical conversion efficiency (0..1)
     * @return theoretical instantaneous power in Watts
     */
    public static double theoreticalKineticPowerWatts(
            double massGrams, double aDynMps2, double dtSeconds, double efficiency) {
        double massKg = Math.max(0.0, massGrams) * 1e-3;
        double safeDt = Math.max(0.001, Math.min(0.5, dtSeconds));
        double eta = Math.max(0.0, Math.min(1.0, efficiency));
        double vEst = Math.min(2.0, aDynMps2 * safeDt);
        return eta * massKg * aDynMps2 * vEst;
    }

    /**
     * Theoretical maximum energy stored in an ideal capacitor: E = 0.5 * C * V^2
     */
    public static double storedEnergyJoules(double capacitanceFarads, double voltageV) {
        return 0.5 * Math.max(0.0, capacitanceFarads) * voltageV * voltageV;
    }

    /**
     * Formats very small SI values cleanly (V, mV, uV, nV).
     */
    public static String formatVolts(double v) {
        double abs = Math.abs(v);
        if (abs >= 1.0) return String.format(java.util.Locale.US, "%.4f V", v);
        if (abs >= 1e-3) return String.format(java.util.Locale.US, "%.3f mV", v * 1e3);
        if (abs >= 1e-6) return String.format(java.util.Locale.US, "%.3f µV", v * 1e6);
        return String.format(java.util.Locale.US, "%.3f nV", v * 1e9);
    }

    /**
     * Formats power cleanly (W, mW, uW, nW).
     */
    public static String formatWatts(double w) {
        double abs = Math.abs(w);
        if (abs >= 1.0) return String.format(java.util.Locale.US, "%.4f W", w);
        if (abs >= 1e-3) return String.format(java.util.Locale.US, "%.3f mW", w * 1e3);
        if (abs >= 1e-6) return String.format(java.util.Locale.US, "%.3f µW", w * 1e6);
        return String.format(java.util.Locale.US, "%.3f nW", w * 1e9);
    }
}
