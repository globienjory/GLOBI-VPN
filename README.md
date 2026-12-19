# GLOBI VPN — Android project

## Features in this revision

- Redesigned dark / neon-purple Android home screen.
- Local profile saving and VLESS / VMess / WireGuard profile import.
- VLESS share-link conversion (TLS, REALITY, WS, gRPC and HTTP/XHTTP).
- VMess Base64 share-link conversion (TCP, WS, gRPC and TLS).
- WireGuard text configuration import (Interface + Peer fields).
- Android VPN permission flow, foreground service and connection-state reporting.
- Build APK with GitHub Actions.

## Important verification status

A successful GitHub Actions build confirms that the APK compiles. It does **not** prove that a VPN tunnel connects or routes traffic correctly on every Android device. The sing-box libbox integration still needs real-device testing, including the exact generated libbox callbacks, TUN handoff, DNS, IPv4/IPv6 routing, and socket protection.

VMess and WireGuard profiles are now converted into sing-box outbound configurations, but support still depends on the exact libbox version and profile options. Some provider-specific transports or advanced WireGuard settings may need additional mapping. Use a valid profile from a provider you trust. Do not share private keys or complete WireGuard configs publicly.

The preloaded country profiles are examples from the supplied project. Their servers and credentials have not been independently checked and may be expired or unavailable.

## Build

GitHub Actions builds the debug APK after pushes to `main`. Open the project in Android Studio (JDK 17, Android SDK 35) for local builds. Install and test on a real Android phone to verify VPN permission, connection, DNS, and actual traffic routing.

## License

The libbox dependency is distributed under GPL-3.0 by its upstream project. Review license obligations before distributing a modified app.
