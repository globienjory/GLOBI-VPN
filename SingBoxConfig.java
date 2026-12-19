package com.globi.vpn;

import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/** Converts common share links into a minimal sing-box JSON configuration. */
public final class SingBoxConfig {
    private SingBoxConfig() {}

    public static String fromShareLink(String raw) throws Exception {
        Uri u = Uri.parse(raw.trim());
        String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
        JSONObject out = new JSONObject();
        out.put("type", "vless");
        out.put("tag", "proxy");
        if (!"vless".equals(scheme)) {
            throw new IllegalArgumentException("Пока поддерживается VLESS. Для VMess, Trojan, Shadowsocks и WireGuard добавим отдельные конвертеры.");
        }
        String host = u.getHost();
        int port = u.getPort();
        String uuid = u.getUserInfo();
        if (host == null || port < 1 || uuid == null || uuid.trim().isEmpty()) {
            throw new IllegalArgumentException("Неверная VLESS-ссылка: проверь адрес, порт и UUID.");
        }
        out.put("server", host);
        out.put("server_port", port);
        out.put("uuid", uuid);
        String flow = u.getQueryParameter("flow");
        if (flow != null && !flow.isEmpty()) out.put("flow", flow);

        String security = u.getQueryParameter("security");
        if ("tls".equals(security) || "reality".equals(security)) {
            JSONObject tls = new JSONObject();
            tls.put("enabled", true);
            String sni = u.getQueryParameter("sni");
            if (sni != null && !sni.isEmpty()) tls.put("server_name", sni);
            String fp = u.getQueryParameter("fp");
            if (fp != null && !fp.isEmpty()) {
                JSONObject utls = new JSONObject(); utls.put("enabled", true); utls.put("fingerprint", fp); tls.put("utls", utls);
            }
            if ("reality".equals(security)) {
                JSONObject reality = new JSONObject(); reality.put("enabled", true);
                String pbk = u.getQueryParameter("pbk"), sid = u.getQueryParameter("sid");
                if (pbk == null || pbk.isEmpty()) throw new IllegalArgumentException("В ссылке REALITY отсутствует pbk.");
                reality.put("public_key", pbk); if (sid != null) reality.put("short_id", sid);
                tls.put("reality", reality);
            }
            out.put("tls", tls);
        }

        String type = u.getQueryParameter("type");
        if (type != null && !"tcp".equals(type)) {
            JSONObject transport = new JSONObject();
            if ("ws".equals(type)) {
                transport.put("type", "ws");
                String path = u.getQueryParameter("path"); if (path != null) transport.put("path", path);
                String hostHeader = u.getQueryParameter("host");
                if (hostHeader != null) { JSONObject headers = new JSONObject(); headers.put("Host", hostHeader); transport.put("headers", headers); }
            } else if ("grpc".equals(type)) {
                transport.put("type", "grpc");
                String serviceName = u.getQueryParameter("serviceName"); if (serviceName != null) transport.put("service_name", serviceName);
            } else if ("http".equals(type) || "xhttp".equals(type)) {
                transport.put("type", "http");
                JSONArray hosts = new JSONArray(); String h = u.getQueryParameter("host"); if (h != null) hosts.put(h);
                if (hosts.length() > 0) transport.put("host", hosts);
                String path = u.getQueryParameter("path"); if (path != null) transport.put("path", path);
            } else {
                throw new IllegalArgumentException("Неизвестный транспорт VLESS: " + type);
            }
            out.put("transport", transport);
        }

        JSONArray inbounds = new JSONArray();
        JSONObject tun = new JSONObject(); tun.put("type", "tun"); tun.put("tag", "tun-in");
        tun.put("interface_name", "globi-tun"); tun.put("address", new JSONArray().put("172.19.0.1/30").put("fdfe:dcba:9876::1/126"));
        tun.put("mtu", 9000); tun.put("auto_route", true); tun.put("strict_route", true); inbounds.put(tun);
        JSONArray outbounds = new JSONArray(); outbounds.put(out); outbounds.put(new JSONObject().put("type", "direct").put("tag", "direct"));
        JSONArray rules = new JSONArray();
        JSONObject route = new JSONObject(); route.put("final", "proxy"); route.put("rules", rules);
        JSONObject root = new JSONObject(); root.put("log", new JSONObject().put("level", "info"));
        root.put("dns", new JSONObject().put("servers", new JSONArray().put(new JSONObject().put("tag", "dns-remote").put("address", "1.1.1.1").put("detour", "proxy"))).put("final", "dns-remote"));
        root.put("inbounds", inbounds); root.put("outbounds", outbounds); root.put("route", route);
        return root.toString();
    }
}
