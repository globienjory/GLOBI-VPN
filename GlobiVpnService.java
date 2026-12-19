package com.globi.vpn;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;

/** Android VPN lifecycle and reflective adapter for the gomobile libbox API. */
public class GlobiVpnService extends VpnService {
    public static final String ACTION_START = "com.globi.vpn.START";
    public static final String ACTION_STOP = "com.globi.vpn.STOP";
    public static final String EXTRA_CONFIG = "config";
    public static final String STATE = "com.globi.vpn.STATE";
    public static final String EXTRA_STATE = "state";
    private static final String TAG = "GlobiVpnService";
    private static final int NOTIFICATION_ID = 7041;
    private ParcelFileDescriptor tun;
    private Object boxService;
    private volatile boolean stopping;

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        if (ACTION_STOP.equals(intent.getAction())) { stopEngine(); stopSelf(); return START_NOT_STICKY; }
        if (ACTION_START.equals(intent.getAction())) {
            String config = intent.getStringExtra(EXTRA_CONFIG);
            startForeground(NOTIFICATION_ID, notification("Подключение GLOBI VPN…"));
            new Thread(() -> startEngine(config), "globi-singbox-start").start();
        }
        return START_STICKY;
    }

    private Notification notification(String text) {
        String channel = "globi_vpn";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(channel, "GLOBI VPN", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(c);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, channel) : new Notification.Builder(this);
        return b.setContentTitle("GLOBI VPN").setContentText(text).setSmallIcon(android.R.drawable.stat_sys_warning).setOngoing(true).build();
    }

    private void startEngine(String json) {
        try {
            if (json == null || json.trim().isEmpty()) throw new IllegalArgumentException("Профиль пустой.");
            File dir = new File(getFilesDir(), "singbox"); if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Не удалось создать каталог sing-box.");
            File cfg = new File(dir, "config.json");
            try (FileOutputStream fos = new FileOutputStream(cfg)) { fos.write(json.getBytes(StandardCharsets.UTF_8)); }
            initializeLibbox(dir);
            Class<?> platformClass = Class.forName("io.nekohasekai.libbox.PlatformInterface");
            Object platform = Proxy.newProxyInstance(platformClass.getClassLoader(), new Class[]{platformClass}, (proxy, method, args) -> platformCall(method, args));
            Class<?> libbox = Class.forName("io.nekohasekai.libbox.Libbox");
            Method newService = null;
            for (Method m : libbox.getMethods()) if (m.getName().equals("NewService") && m.getParameterTypes().length == 2) { newService = m; break; }
            if (newService == null) throw new IllegalStateException("В libbox 1.14.9 не найден NewService(String, PlatformInterface).");
            boxService = newService.invoke(null, json, platform);
            Method start = boxService.getClass().getMethod("Start"); start.invoke(boxService);
            broadcast("CONNECTED", "Подключено"); updateNotification("Защищённое соединение активно");
        } catch (Throwable e) {
            Log.e(TAG, "sing-box start failed", e);
            stopEngine(); broadcast("ERROR", readable(e)); stopForeground(true); stopSelf();
        }
    }

    private void initializeLibbox(File dir) throws Exception {
        Class<?> libbox = Class.forName("io.nekohasekai.libbox.Libbox");
        for (Method m : libbox.getMethods()) {
            if (!m.getName().equalsIgnoreCase("setup") || m.getParameterTypes().length != 1) continue;
            Class<?> optionsClass = m.getParameterTypes()[0]; Object options = optionsClass.newInstance();
            setOption(options, "setBasePath", dir.getAbsolutePath()); setOption(options, "setWorkingDirectory", dir.getAbsolutePath());
            setOption(options, "setTempPath", getCacheDir().getAbsolutePath()); setOption(options, "setDebug", false);
            m.invoke(null, options); return;
        }
        // Some libbox builds initialize lazily and do not expose setup().
    }
    private void setOption(Object o, String name, Object value) {
        try { for (Method m : o.getClass().getMethods()) if (m.getName().equals(name) && m.getParameterTypes().length == 1) { m.invoke(o, value); return; } } catch (Exception ignored) {}
    }

    private Object platformCall(Method m, Object[] a) throws Exception {
        String n = m.getName().toLowerCase();
        if (m.getDeclaringClass() == Object.class) {
            if (n.equals("tostring")) return "GLOBI sing-box platform";
            if (n.equals("hashcode")) return System.identityHashCode(this);
            if (n.equals("equals")) return a != null && a.length == 1 && a[0] == this;
        }
        if (n.equals("useplatformautodetectinterfacecontrol")) return true;
        if (n.equals("autodetectinterfacecontrol")) { int fd = ((Number)a[0]).intValue(); if (!protect(fd)) throw new IllegalStateException("Android не смог защитить сокет от VPN-петли."); return null; }
        if (n.equals("opentun")) return openTun();
        if (n.equals("undernetworkextension") || n.equals("includeallnetworks") || n.equals("useprocfs") || n.startsWith("useplatform")) return false;
        if (n.equals("getinterfaces") || n.equals("systemcertificates")) return emptyIterator(m.getReturnType());
        if (n.equals("cleardnscache") || n.startsWith("registermyinterface") || n.startsWith("close") || n.startsWith("start")) return null;
        if (m.getReturnType() == boolean.class) return false;
        if (m.getReturnType() == int.class || m.getReturnType() == long.class) return 0;
        if (m.getReturnType() == String.class) return "";
        return null;
    }

    private Object emptyIterator(Class<?> type) {
        if (!type.isInterface()) return null;
        return Proxy.newProxyInstance(type.getClassLoader(), new Class[]{type}, (p, method, args) -> {
            String name=method.getName().toLowerCase();
            if(name.equals("hasnext")) return false;
            if(name.equals("next")) return null;
            if(method.getReturnType()==boolean.class) return false;
            if(method.getReturnType()==int.class || method.getReturnType()==long.class) return 0;
            return null;
        });
    }

    private synchronized int openTun() throws Exception {
        if (tun != null) return tun.getFd();
        Builder b = new Builder().setSession("GLOBI VPN").setMtu(9000)
                .addAddress("172.19.0.1", 30).addRoute("0.0.0.0", 0).addDnsServer("1.1.1.1");
        if (Build.VERSION.SDK_INT >= 21) { b.addAddress("fdfe:dcba:9876::1", 126).addRoute("::", 0).addDnsServer("2606:4700:4700::1111"); }
        tun = b.establish();
        if (tun == null) throw new IllegalStateException("Android не создал VPN-интерфейс. Разреши подключение GLOBI VPN.");
        return tun.getFd();
    }

    private void updateNotification(String s) { ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(NOTIFICATION_ID, notification(s)); }
    private void broadcast(String state, String detail) { Intent i = new Intent(STATE); i.setPackage(getPackageName()); i.putExtra(EXTRA_STATE, state); i.putExtra("detail", detail); sendBroadcast(i); }
    private String readable(Throwable e) { Throwable t=e; while(t instanceof InvocationTargetException && ((InvocationTargetException)t).getTargetException()!=null) t=((InvocationTargetException)t).getTargetException(); String s=t.getMessage(); return s==null?t.getClass().getSimpleName():s; }

    private synchronized void stopEngine() {
        stopping = true;
        try { if (boxService != null) { boxService.getClass().getMethod("Close").invoke(boxService); } } catch (Exception e) { Log.w(TAG,"close",e); }
        boxService = null;
        try { if (tun != null) tun.close(); } catch (Exception ignored) {}
        tun = null;
        broadcast("DISCONNECTED", "Отключено"); stopForeground(true);
    }
    @Override public void onRevoke() { stopEngine(); stopSelf(); super.onRevoke(); }
    @Override public void onDestroy() { stopEngine(); super.onDestroy(); }
}
