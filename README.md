# Clienty You

VPN client for Android and Windows. Android uses Kotlin, Jetpack Compose (Material You), Xray-core and the native AmneziaWG engine. Windows uses C#/WPF, sing-box and a native AmneziaWG tunnel service.

## Version 1.2.0: HWID and AmneziaWG

- Every subscription add/refresh sends a stable app-scoped SHA-256 device ID in `x-hwid`, plus `x-device-os`, `x-ver-os`, `x-device-model` and `User-Agent`. Compatible with the HWID header contract used by 3x-ui, Remnawave and other supporting subscription servers. Device registration and limits are enforced by the subscription server; panels without that feature can ignore the headers.
- Errors for blocked devices, exhausted device slots and rejected HWID headers are displayed instead of importing the error response as a profile. Failed refreshes preserve the previous profiles.
- The device ID can be copied from Settings. Device identity is excluded from profile exports and Android backup/device transfer; raw hardware identifiers are not sent.
- Native AmneziaWG engine with the AWG 1.x/2.x/3.1 parameter set: Jc/Jmin/Jmax, S1–S4, H1–H4 ranges, I1–I5 CPS, HeaderProtectionKey, padding, timings, RandomTrailers and DisableCookies. Parameters are preserved when saving and exporting profiles.
- Import native `.conf` files and Amnezia `vpn://` / `.vpn` JSON bundles, including nested `last_config`. Both platforms have a file picker, clipboard import and a full native-profile editor. IPv4/IPv6, multiple peers, DNS and AllowedIPs are retained.
- AWG uses a system TUN and the imported profile's DNS/AllowedIPs on both platforms. Android supports per-app routing. Windows asks for administrator rights to manage its tunnel service. Domain-based proxy routing and local SOCKS/HTTP mode are features of the proxy cores, not of native AWG profiles.
- Shell hook directives and unknown native configuration fields are rejected, rather than executed or silently discarded. Amnezia Premium/Free account APIs are outside this integration.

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

Use the existing signing key for production updates. Do not commit `keystore.properties` or signing keys. The debug variant has the separate application ID `app.clienty.vpn.debug`.

## Windows build

Requires 64-bit Windows, .NET Framework 4.8, Git, Go 1.25+ and a MinGW-w64 C compiler on PATH.

```powershell
./windows/build-amnezia.ps1
./windows/tests/run.ps1 -AmneziaDll ./windows/build/tunnel.dll
./windows/build.ps1 -AmneziaDll ./windows/build/tunnel.dll
```

The portable output is `windows/build/ClientyYou.exe`; it embeds sing-box, Wintun and AmneziaWG. Native source revisions and download checksums are pinned. See [third-party notices](THIRD_PARTY_NOTICES.md).

## Validation

```bash
./gradlew testDebugUnitTest assembleDebug
```

Android unit tests cover qCompress Amnezia bundles, IPv6, preservation of AWG parameters and invalid configuration rejection. Windows integration tests additionally exercise actual subscription HTTP requests against a local test server, verify stable HWID headers and server denial handling, and smoke-test the compiled native DLL ABI/keypair generation. A GitHub Actions template for both platforms is provided in `docs/ci-build.yml.example`; enabling it requires repository credentials with workflow access. Its Android artifacts are development builds; production APKs require the existing private signing key.

Full tunnel connectivity requires an AWG test server and an Android device; build/unit tests alone do not verify a remote handshake.
# Обновление подписок и управление

Clienty You распознаёт AmneziaWG из подписок с `vpn://` (включая Base64 обычного
`.conf` из 3x-ui и сжатые контейнеры), `awg://`, `amneziawg://` и JSON-контейнеров
со списком серверов. Поддерживаются смешанные списки ссылок.

На Android удерживайте заголовок подписки или карточку профиля во вкладке
«Узлы». В Windows используйте правую кнопку мыши или удержание. Меню подписки
содержит обновление, копирование URL, переименование и удаление. Меню профиля
позволяет копировать, редактировать, закреплять и удалять профиль.

