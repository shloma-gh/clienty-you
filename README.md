# Clienty You

Android VPN client built with Kotlin, Jetpack Compose (Material You), and `Xray-core` (`libv2ray.aar`).

## Features
- **Background VPN Service (`VpnService`)**: persistent foreground service (`specialUse`), wake-lock support, network handoff detection, Quick Settings tile, auto-connect on boot, and battery optimization exemption shortcut.
- **Multi-Protocol Core**: VLESS (XTLS-Vision, Reality), VMess, Trojan, Shadowsocks (SIP002 / 2022-blake3), Hysteria 2, WireGuard, SOCKS5, HTTP(S) (plus config schemas/parsers for TUIC, OpenVPN, SSH).
- **Subscriptions & URI Import**: fetch `https://` subscription URLs with `Profile-Title` / `Subscription-Userinfo` auto-detection, folder grouping per subscription, and clipboard/batch import (`vless://`, `vmess://`, `trojan://`, `ss://`, `hy2://`, `tuic://`, `wg://`, WireGuard INI, Base64).
- **Routing & Split Tunneling**: global / LAN+RU bypass / rule-based routing, per-app split tunneling (`PackageManager`), custom domain/CIDR/GeoSite rules, DoH/DoT/DoQ/UDP DNS, and live core logs.
- **Material You UI**: dynamic wallpaper color schemes on Android 12+, custom architectural SVG vector icons, and paper/graphite fallback themes.

## Build Instructions

1. Open in Android Studio or build via Gradle (JDK 17, Android SDK 35).
2. Download `libv2ray.aar` from [2dust/AndroidLibXrayLite Releases](https://github.com/2dust/AndroidLibXrayLite/releases) into `app/libs/libv2ray.aar` (or run `./gradlew assembleDebug`, which downloads it automatically if missing).
3. Build release or debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
   For a signed release build, create `keystore.properties` at the project root with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`, then run:
   ```bash
   ./gradlew assembleRelease
   ```
