# Third-party components

- Android AmneziaWG configuration/crypto classes and JNI declarations in `app/src/main/java/org/amnezia/awg/` are copied without functional changes from [amneziawg-android](https://github.com/amnezia-vpn/amneziawg-android/tree/ff15093bf3856fea0947923474870b86efb682f0/tunnel/src/main/java/org/amnezia/awg). Copyright WireGuard LLC and contributors; Apache-2.0. The full license is in `licenses/AmneziaWG-Android-Apache-2.0.txt`. Original copyright headers are retained.
- Android `libwg-go.so` is extracted at build time from the official [AmneziaWG v3.1.20260814 APK](https://github.com/amnezia-vpn/amneziawg-android/releases/tag/v3.1.20260814), SHA-256 `74f109a948f012e8b90b4055e98bb9bee77bbb8e5d0fe7d5a057dd9698009697`. Native engine source: [amneziawg-go](https://github.com/amnezia-vpn/amneziawg-go/tree/v3.1.20260814), MIT. Its dependencies and notices are available in that source tree.
- Windows `tunnel.dll` is built from [amneziawg-windows](https://github.com/amnezia-vpn/amneziawg-windows/tree/e90531d15802cb976773f3b63443bc281f738ca3), MIT; see the upstream README for the full license. It uses AmneziaWG-Go v3.1.20260814.
- Windows also bundles [sing-box 1.14.8](https://github.com/SagerNet/sing-box/tree/v1.14.8) (GPL-3.0) and [Wintun 0.14.1](https://www.wintun.net/) (license included in the official archive). Their source and license notices are available at these links. Downloads are checksum-pinned in `windows/build.ps1`.
- Android uses [AndroidLibXrayLite v26.12.11](https://github.com/2dust/AndroidLibXrayLite/releases/tag/v26.12.11), checksum-pinned in Gradle.
- Windows embeds [SagerNet sing-geoip geoip-ru](https://github.com/SagerNet/sing-geoip/blob/c948ee42f8a031c96bda72b172dc97a9906083d5/geoip-ru.srs), GPL-3.0-or-later. See `licenses/sing-geoip-GPL-3.0.txt` and `licenses/GPL-3.0.txt`. Other Geo sets are downloaded on demand from SagerNet sing-geoip or sing-geosite.

## MIT notice for the AmneziaWG Windows library

Copyright (C) 2018-2021 WireGuard LLC. All Rights Reserved.

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
