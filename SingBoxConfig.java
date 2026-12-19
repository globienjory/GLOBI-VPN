package com.globi.vpn;

import android.net.Uri;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Converts VLESS, VMess, Hysteria2 share links and WireGuard text profiles to sing-box JSON. */
public final class SingBoxConfig {
    private SingBoxConfig() {}

    public static String fromShareLink(String raw) throws Exception {
        if (raw == null || raw.trim().isEmpty()) throw new IllegalArgumentException("Вставь VPN-ссылку или WireGuard-конфигурацию.");
        String value = raw.trim();
        if (value.startsWith("[Interface]")) return wireGuard(value);
        String scheme = Uri.parse(value).getScheme();
        if (scheme == null) throw new IllegalArgumentException("Неизвестный формат профиля.");
        switch (scheme.toLowerCase(Locale.ROOT)) {
            case "vless": return vless(value);
            case "vmess": return vmess(value);
            case "wireguard": return wireGuardUri(value);\n            case "hysteria2": return hysteria2(value);
            default: throw new IllegalArgumentException("Поддерживаются VLESS, VMess, Hysteria2 и WireGuard.");
        }
    }

    private static String vless(String raw) throws Exception {
        Uri u = Uri.parse(raw);
        String host = u.getHost(), uuid = u.getUserInfo();
        int port = u.getPort();
        if (host == null || port < 1 || uuid == null || uuid.isEmpty())
            throw new IllegalArgumentException("Неверная VLESS-ссылка: проверь адрес, порт и UUID.");
        JSONObject out = new JSONObject().put("type", "vless").put("tag", "proxy")
                .put("server", host).put("server_port", port).put("uuid", uuid);
        String flow = u.getQueryParameter("flow");
        if (flow != null && !flow.isEmpty()) out.put("flow", flow);
        addTls(out, u.getQueryParameter("security"), u.getQueryParameter("sni"),
                u.getQueryParameter("fp"), u.getQueryParameter("pbk"), u.getQueryParameter("sid"));
        addTransport(out, u.getQueryParameter("type"), u.getQueryParameter("path"),
                u.getQueryParameter("host"), u.getQueryParameter("serviceName"));
        return wrap(out);
    }

    private static String vmess(String raw) throws Exception {
        String encoded = raw.substring(raw.indexOf(':') + 1).trim();
        while (encoded.startsWith("/")) encoded = encoded.substring(1);
        int hash = encoded.indexOf('#'); if (hash >= 0) encoded = encoded.substring(0, hash);
        int query = encoded.indexOf('?'); if (query >= 0) encoded = encoded.substring(0, query);
        byte[] bytes;
        try { bytes = Base64.decode(encoded, Base64.DEFAULT | Base64.URL_SAFE); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("Не удалось прочитать VMess-ссылку: неверный Base64."); }
        JSONObject data = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        String host = data.optString("add", ""), uuid = data.optString("id", "");
        int port = parseInt(data.optString("port", ""), -1);
        if (host.isEmpty() || uuid.isEmpty() || port < 1)
            throw new IllegalArgumentException("В VMess-профиле отсутствуют сервер, порт или UUID.");
        JSONObject out = new JSONObject().put("type", "vmess").put("tag", "proxy")
                .put("server", host).put("server_port", port).put("uuid", uuid)
                .put("security", data.optString("scy", "auto"))
                .put("alter_id", parseInt(data.optString("aid", "0"), 0));
        String tls = data.optString("tls", "");
        if ("tls".equalsIgnoreCase(tls)) addTls(out, "tls",
                first(data.optString("sni", ""), data.optString("host", host)),
                data.optString("fp", ""), null, null);
        String net = data.optString("net", "tcp");
        addTransport(out, net, data.optString("path", ""),
                data.optString("host", ""), data.optString("path", ""));
        return wrap(out);
    }

    private static String hysteria2(String raw) throws Exception {
        Uri u = Uri.parse(raw);
        String host = u.getHost();
        String password = u.getUserInfo();
        int port = u.getPort();
        if (host == null || host.isEmpty() || password == null || password.isEmpty()
                || port < 1 || port > 65535) {
            throw new IllegalArgumentException("Неверная Hysteria2-ссылка: нужны пароль, адрес и порт.");
        }
        JSONObject out = new JSONObject().put("type", "hysteria2").put("tag", "proxy")
                .put("server", host).put("server_port", port).put("password", password);
        String sni = u.getQueryParameter("sni");
        if (sni == null || sni.isEmpty()) sni = host;
        JSONObject tls = new JSONObject().put("enabled", true).put("server_name", sni);
        String insecure = u.getQueryParameter("insecure");
        if ("1".equals(insecure) || "true".equalsIgnoreCase(insecure)) {
            tls.put("insecure", true);
        }
        String fp = u.getQueryParameter("fp");
        if (fp != null && !fp.isEmpty()) tls.put("utls", new JSONObject().put("enabled", true).put("fingerprint", fp));
        out.put("tls", tls);
        return wrap(out);
    }

    private static String wireGuard(String raw) throws Exception {
        String privateKey = "", address = "", endpoint = "", publicKey = "", psk = "", dns = "";
        for (String line : raw.split("\\r?\\n")) {
            String s = line.trim();
            if (s.isEmpty() || s.startsWith("#") || s.startsWith(";") || s.startsWith("[")) continue;
            int eq = s.indexOf('='); if (eq < 0) continue;
            String k = s.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            String v = s.substring(eq + 1).trim();
            if (k.equals("privatekey")) privateKey = v;
            else if (k.equals("address")) address = v;
            else if (k.equals("endpoint")) endpoint = v;
            else if (k.equals("publickey")) publicKey = v;
            else if (k.equals("presharedkey")) psk = v;
            else if (k.equals("dns")) dns = v;
        }
        if (privateKey.isEmpty() || address.isEmpty() || endpoint.isEmpty() || publicKey.isEmpty())
            throw new IllegalArgumentException("WireGuard: нужны PrivateKey, Address, Endpoint и PublicKey (секция Peer).");
        int split = endpoint.lastIndexOf(':');
        if (split < 1 || split == endpoint.length() - 1)
            throw new IllegalArgumentException("WireGuard: неверный Endpoint. Укажи host:port.");
        String server = endpoint.substring(0, split).trim();
        if (server.startsWith("[") && server.endsWith("]")) server = server.substring(1, server.length()-1);
        int port = parseInt(endpoint.substring(split + 1), -1);
        if (port < 1 || port > 65535) throw new IllegalArgumentException("WireGuard: неверный порт Endpoint.");
        JSONObject out = new JSONObject().put("type", "wireguard").put("tag", "proxy")
                .put("server", server).put("server_port", port).put("local_address", csv(address))
                .put("private_key", privateKey).put("peer_public_key", publicKey).put("mtu", 1280);
        if (!psk.isEmpty()) out.put("pre_shared_key", psk);
        if (!dns.isEmpty()) out.put("detour", "direct");
        return wrap(out, dns);
    }

    private static String wireGuardUri(String raw) throws Exception {
        Uri u = Uri.parse(raw);
        String key = u.getUserInfo();
        String host = u.getHost(); int port = u.getPort();
        String pub = u.getQueryParameter("publickey");
        String addr = u.getQueryParameter("address");
        if (key == null || host == null || port < 1 || pub == null || addr == null)
            throw new IllegalArgumentException("WireGuard URI должна содержать private key, publickey, address и server:port.");
        JSONObject out = new JSONObject().put("type", "wireguard").put("tag", "proxy")
                .put("server", host).put("server_port", port).put("local_address", csv(addr))
                .put("private_key", key).put("peer_public_key", pub).put("mtu", 1280);
        String psk = u.getQueryParameter("presharedkey"); if (psk != null && !psk.isEmpty()) out.put("pre_shared_key", psk);
        return wrap(out);
    }

    private static String wrap(JSONObject outbound) throws Exception { return wrap(outbound, ""); }
    private static String wrap(JSONObject outbound, String dnsText) throws Exception {
        JSONArray inbounds = new JSONArray();
        JSONObject tun = new JSONObject().put("type", "tun").put("tag", "tun-in")
                .put("interface_name", "globi-tun")
                .put("address", new JSONArray().put("172.19.0.1/30").put("fdfe:dcba:9876::1/126"))
                .put("mtu", 1400).put("auto_route", true).put("strict_route", true);
        inbounds.put(tun);
        JSONArray outbounds = new JSONArray().put(outbound).put(new JSONObject().put("type", "direct").put("tag", "direct"));
        JSONArray dnsServers = new JSONArray().put(new JSONObject().put("tag", "dns-remote").put("address", "1.1.1.1").put("detour", "proxy"));
        JSONObject root = new JSONObject().put("log", new JSONObject().put("level", "info"))
                .put("dns", new JSONObject().put("servers", dnsServers).put("final", "dns-remote"))
                .put("inbounds", inbounds).put("outbounds", outbounds)
                .put("route", new JSONObject().put("final", "proxy"));
        return root.toString();
    }

    private static void addTls(JSONObject out, String security, String sni, String fp, String pbk, String sid) throws Exception {
        if (!"tls".equalsIgnoreCase(security) && !"reality".equalsIgnoreCase(security)) return;
        JSONObject tls = new JSONObject().put("enabled", true);
        if (sni != null && !sni.isEmpty()) tls.put("server_name", sni);
        if (fp != null && !fp.isEmpty()) tls.put("utls", new JSONObject().put("enabled", true).put("fingerprint", fp));
        if ("reality".equalsIgnoreCase(security)) {
            if (pbk == null || pbk.isEmpty()) throw new IllegalArgumentException("В REALITY-ссылке отсутствует pbk.");
            tls.put("reality", new JSONObject().put("enabled", true).put("public_key", pbk).put("short_id", sid == null ? "" : sid));
        }
        out.put("tls", tls);
    }

    private static void addTransport(JSONObject out, String type, String path, String host, String service) throws Exception {
        if (type == null || type.isEmpty() || "tcp".equalsIgnoreCase(type)) return;
        JSONObject tr = new JSONObject();
        if ("ws".equalsIgnoreCase(type)) {
            tr.put("type", "ws"); if (path != null && !path.isEmpty()) tr.put("path", path);
            if (host != null && !host.isEmpty()) tr.put("headers", new JSONObject().put("Host", host));
        } else if ("grpc".equalsIgnoreCase(type)) {
            tr.put("type", "grpc"); if (service != null && !service.isEmpty()) tr.put("service_name", service);
        } else if ("http".equalsIgnoreCase(type) || "xhttp".equalsIgnoreCase(type)) {
            tr.put("type", "http"); if (path != null && !path.isEmpty()) tr.put("path", path);
            if (host != null && !host.isEmpty()) tr.put("host", new JSONArray().put(host));
        } else throw new IllegalArgumentException("Неподдерживаемый транспорт: " + type);
        out.put("transport", tr);
    }

    private static JSONArray csv(String value) {
        JSONArray a = new JSONArray();
        for (String s : value.split(",")) if (!s.trim().isEmpty()) a.put(s.trim());
        return a;
    }
    private static int parseInt(String value, int fallback) {
        try { return Integer.parseInt(value.trim()); } catch (Exception e) { return fallback; }
    }
    private static String first(String a, String b) { return a == null || a.isEmpty() ? b : a; }
}