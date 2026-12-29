# CAP Monitor — Android Hardware Telemetry & Capacitor Analysis

**CAP Monitor** is a native Android (Java + Gradle) diagnostic and engineering analysis application with a dark-green graphical dashboard. It launches directly into the GUI (no terminal interface, no root required) and is built with zero external dependencies for broad compatibility (`minSdk 21`, including older devices such as the itel A20).

## Features
- **Overview tab (Measured Telemetry):** Live `BatteryManager` voltage, percentage, temperature, health, charging status, technology, instant current (`BATTERY_PROPERTY_CURRENT_NOW`), charge counter (`BATTERY_PROPERTY_CHARGE_COUNTER`), and live accelerometer, gyroscope, and magnetometer readings with sampling rates (`Hz`). Unavailable sensors are clearly marked as unavailable.
- **Graphs tab:** Live auto-scaling waveforms for acceleration magnitude (`m/s²`), magnetic field magnitude (`µT`), magnetic flux rate (`dB/dt` in `µT/s`), and battery voltage (`V`).
- **Energy tab (Theoretical Harvesting Engine):** Implements Faraday's Law (`EMF = -N × dΦ/dt`), Ohm's Law (`V = IR`), electrical power (`P = V × I`), and theoretical kinetic harvesting estimates driven by live sensor inputs.
- **Capacitor tab (Simulator & Boost Analysis):** Calculates `Q = CV`, `E = ½CV²`, time constant `τ = RC`, series resistor charging loss, DC-DC boost converter input current requirement (`P_in = P_out / η`), and renders interactive RC charging/discharging curves.
- **Device tab:** Device info, RAM, Android API level, full sensor inventory (`Sensor.TYPE_ALL`) with vendor/range/power/max-rate, and a clear report on supported Android APIs vs. unexposed motherboard hardware.

## Important Engineering Limitations
- Android does **not** expose individual motherboard capacitor voltage/charge or charging-IC switching controls to standard apps.
- Measured values and theoretical/simulated calculations are explicitly separated throughout the UI.
- Software cannot create electrical energy or multiply voltage without power conversion losses.

## Automatic APK Build (GitHub Actions)
Push this project (with its full folder structure intact) to the `main` branch of `https://github.com/MarkWainainaWagacha/cap`.
1. Open the repository's **Actions** tab.
2. Wait for **Build CAP Monitor APK** to turn green (or trigger it manually via **Run workflow**).
3. Download the **`CAP-Monitor-debug-apk`** artifact and extract `app-debug.apk`.

## Project Structure
```text
.github/workflows/build-apk.yml
.gitignore
README.md
build.gradle
gradle.properties
settings.gradle
app/
  build.gradle
  proguard-rules.pro
  src/main/
    AndroidManifest.xml
    java/com/mark/capmonitor/
      MainActivity.java
      EnergyEngine.java
      CapacitorEngine.java
      DeviceCompatibility.java
      GraphView.java
    res/
      drawable/ic_launcher.xml
      values/colors.xml
      values/strings.xml
      values/styles.xml
```
