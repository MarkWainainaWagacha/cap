package com.mark.capmonitor;

import java.util.ArrayList;

/**
 * Pure Java capacitor analysis and RC charge/discharge simulation engine.
 *
 * Implements standard circuit equations:
 *   Q = C * V
 *   E = 0.5 * C * V^2
 *   tau = R * C
 *   Charge:    Vc(t) = Vs * (1 - exp(-t / tau))
 *   Discharge: Vc(t) = V0 * exp(-t / tau)
 *   Series R loss during charging from 0 to Vs: E_loss = 0.5 * C * Vs^2
 *
 * All outputs are analytical simulations for engineering study; Android apps
 * cannot directly charge, discharge, or read internal motherboard capacitors.
 */
public final class CapacitorEngine {

    private CapacitorEngine() {}

    public static final class AnalysisResult {
        public final double capacitanceF;
        public final double supplyVoltageV;
        public final double resistanceOhms;
        public final double chargeCoulombs;
        public final double energyJoules;
        public final double timeConstantSec;
        public final double peakCurrentAmps;
        public final double seriesResistorLossJ;
        public final double requiredBoostInputAmps;
        public final double boostTargetV;
        public final double boostEfficiency;
        public final ArrayList<Float> chargeCurveV;
        public final ArrayList<Float> dischargeCurveV;

        AnalysisResult(
                double capacitanceF,
                double supplyVoltageV,
                double resistanceOhms,
                double chargeCoulombs,
                double energyJoules,
                double timeConstantSec,
                double peakCurrentAmps,
                double seriesResistorLossJ,
                double requiredBoostInputAmps,
                double boostTargetV,
                double boostEfficiency,
                ArrayList<Float> chargeCurveV,
                ArrayList<Float> dischargeCurveV) {
            this.capacitanceF = capacitanceF;
            this.supplyVoltageV = supplyVoltageV;
            this.resistanceOhms = resistanceOhms;
            this.chargeCoulombs = chargeCoulombs;
            this.energyJoules = energyJoules;
            this.timeConstantSec = timeConstantSec;
            this.peakCurrentAmps = peakCurrentAmps;
            this.seriesResistorLossJ = seriesResistorLossJ;
            this.requiredBoostInputAmps = requiredBoostInputAmps;
            this.boostTargetV = boostTargetV;
            this.boostEfficiency = boostEfficiency;
            this.chargeCurveV = chargeCurveV;
            this.dischargeCurveV = dischargeCurveV;
        }
    }

    /**
     * Runs a complete RC capacitor analysis with 5*tau charge & discharge waveforms.
     *
     * @param capacitanceUf    capacitance in microfarads (uF)
     * @param supplyVoltageV   supply/target voltage in Volts (V)
     * @param resistanceOhms   series/load resistance in Ohms
     * @param boostTargetV     hypothetical DC-DC boost output voltage (e.g. 5.0 V)
     * @param boostEfficiency  converter efficiency (0.1 .. 0.99)
     * @param outputCurrentMa  desired output load current (mA)
     */
    public static AnalysisResult analyze(
            double capacitanceUf,
            double supplyVoltageV,
            double resistanceOhms,
            double boostTargetV,
            double boostEfficiency,
            double outputCurrentMa) {

        double c = Math.max(1e-9, capacitanceUf * 1e-6);
        double vs = Math.max(0.0, supplyVoltageV);
        double r = Math.max(0.1, resistanceOhms);
        double eta = Math.max(0.1, Math.min(0.99, boostEfficiency));
        double vOut = Math.max(0.1, boostTargetV);
        double iOut = Math.max(0.0, outputCurrentMa * 1e-3);

        double q = c * vs;                    // Q = C * V
        double e = 0.5 * c * vs * vs;         // E = 1/2 * C * V^2
        double tau = r * c;                   // tau = R * C
        double iPeak = vs / r;                // I0 = V / R (Ohm's law)
        double eLoss = 0.5 * c * vs * vs;     // Ideal RC charging loss in series R

        // Conservation of power for a boost converter: P_in = P_out / eta
        double pOut = vOut * iOut;
        double reqIin = vs > 1e-3 ? (pOut / eta) / vs : 0.0;

        int samples = 80;
        double totalTime = 5.0 * tau;
        ArrayList<Float> chargeCurve = new ArrayList<>(samples);
        ArrayList<Float> dischargeCurve = new ArrayList<>(samples);

        for (int i = 0; i < samples; i++) {
            double t = totalTime * i / (samples - 1);
            double expTerm = Math.exp(-t / tau);
            chargeCurve.add((float) (vs * (1.0 - expTerm)));
            dischargeCurve.add((float) (vs * expTerm));
        }

        return new AnalysisResult(
                c, vs, r, q, e, tau, iPeak, eLoss, reqIin, vOut, eta, chargeCurve, dischargeCurve);
    }

    /**
     * Energy difference when capacitor voltage moves from v1 to v2:
     *   dE = 0.5 * C * (v2^2 - v1^2)
     */
    public static double deltaEnergyJoules(double capacitanceF, double v1, double v2) {
        return 0.5 * Math.max(0.0, capacitanceF) * (v2 * v2 - v1 * v1);
    }

    /**
     * Formats charge in C, mC, uC, or nC.
     */
    public static String formatCoulombs(double q) {
        double abs = Math.abs(q);
        if (abs >= 1.0) return String.format(java.util.Locale.US, "%.4f C", q);
        if (abs >= 1e-3) return String.format(java.util.Locale.US, "%.3f mC", q * 1e3);
        if (abs >= 1e-6) return String.format(java.util.Locale.US, "%.3f µC", q * 1e6);
        return String.format(java.util.Locale.US, "%.3f nC", q * 1e9);
    }

    /**
     * Formats energy in J, mJ, uJ, or nJ.
     */
    public static String formatJoules(double j) {
        double abs = Math.abs(j);
        if (abs >= 1.0) return String.format(java.util.Locale.US, "%.4f J", j);
        if (abs >= 1e-3) return String.format(java.util.Locale.US, "%.3f mJ", j * 1e3);
        if (abs >= 1e-6) return String.format(java.util.Locale.US, "%.3f µJ", j * 1e6);
        return String.format(java.util.Locale.US, "%.3f nJ", j * 1e9);
    }

    /**
     * Formats time constant tau cleanly.
     */
    public static String formatSeconds(double s) {
        if (s >= 1.0) return String.format(java.util.Locale.US, "%.3f s", s);
        if (s >= 1e-3) return String.format(java.util.Locale.US, "%.2f ms", s * 1e3);
        if (s >= 1e-6) return String.format(java.util.Locale.US, "%.2f µs", s * 1e6);
        return String.format(java.util.Locale.US, "%.2f ns", s * 1e9);
    }
}
