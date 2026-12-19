# GLOBI VPN — Android project

This project now contains an initial Android `VpnService` bridge layer for the sing-box `libbox` 1.14.9 dependency.

## Added in this revision

- Android `VpnService` declaration and foreground-service notification (`systemExempted`, for an active user-approved VPN).
- VPN permission request through `VpnService.prepare()`.
- Start/stop lifecycle and connection state broadcasts.
- Android TUN creation with IPv4/IPv6 routes.
- `protect(fd)` callback for protecting sing-box outbound sockets from VPN routing loops.
- Reflective adapter to the gomobile `PlatformInterface`, `Libbox.NewService`, `BoxService.Start()` and `BoxService.Close()` APIs.
- Local VLESS share-link to sing-box JSON conversion (TLS, REALITY, WS, gRPC and HTTP/XHTTP transport mapping).
- Profile is saved locally in app preferences; no need to send keys to anyone.

## Important verification status

**This is source integration work, not a verified production VPN build.** The current environment does not contain Android SDK/Gradle and cannot download Maven/JitPack dependencies, so the APK could not be compiled or run on a device here.

The platform adapter uses reflection to avoid hard-coding gomobile-generated Java signatures. That allows the Java source to compile independently of generated binding classes, but it does not prove that every callback shape in the exact `libbox 1.14.9` artifact is handled correctly. In particular, network-interface enumeration and optional platform callbacks currently return empty/default values. A real device test is required to confirm `NewService`, `Start`, TUN handoff, DNS, IPv6 and outbound socket protection against the exact AAR.

The share-link converter currently supports **VLESS** only. VMess, Trojan, Shadowsocks, Hysteria2 and WireGuard URI/config conversion are not implemented yet. The bundled country entries are only sample share links from the supplied project; their endpoints and credentials have not been independently verified and may be expired or unavailable. Use a valid profile supplied by your VPN provider.

## Build

Open this folder in Android Studio (JDK 17, Android SDK 35), allow Gradle to resolve the Android Gradle Plugin and `com.github.singbox-android:libbox:1.14.9`, then build the `app` debug variant. Test on a real Android phone because VPN permission, TUN establishment and traffic routing cannot be validated by source inspection alone.

## License

The libbox dependency is distributed under GPL-3.0 by its upstream project. Review license obligations before distributing a modified app.
