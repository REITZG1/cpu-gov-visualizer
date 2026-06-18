# CPU Governor Visualizer

Real-time per-core CPU frequency monitoring for **rooted Android** devices.

## Features

- **Live frequency chart** — Real-time line graph per core (updated every 500ms)
- **Governor control** — View & switch CPU governors on-the-fly
- **Core stats** — Current freq, min/max, temperature, online/offline status
- **Game Mode Overlay** — Floating widget showing live freq + governor overlay on top of games
- **Drag overlay** — Move the overlay anywhere on screen
- **Material 3 Dark Theme** — AMOLED-friendly UI

## Tech Stack

- **Kotlin** + **Jetpack Compose**
- **Root access** via shell (su) — reads from `/sys/devices/system/cpu/`
- **Custom Canvas chart** — lightweight real-time frequency graph
- **Foreground Service** for floating overlay widget

## Requirements

- Android 8.0+ (API 26)
- Rooted device (Magisk/KernelSU)
- Overlay permission (for game mode widget)

## How it works

The app reads CPU sysfs nodes using `su`:
- `/sys/devices/system/cpu/cpuX/cpufreq/scaling_cur_freq` — current freq
- `/sys/devices/system/cpu/cpuX/cpufreq/scaling_governor` — current governor
- `/sys/devices/system/cpu/cpuX/cpufreq/scaling_available_governors` — available governors
- `/sys/devices/system/cpu/cpuX/online` — online status

## Build

```bash
./gradlew assembleRelease
```

## License

MIT
