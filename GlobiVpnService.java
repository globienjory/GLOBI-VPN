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
            File dir = new File(getFilesDir(), "singbox");
            File cache = new File(getCacheDir(), "singbox");
            if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Не удалось создать приватный каталог sing-box: " + dir);
            if (!cache.exists() && !cache.mkdirs()) throw new IllegalStateException("Не удалось создать временный каталог sing-box: " + cache);
            if (!dir.canWrite() || !cache.canWrite()) throw new IllegalStateException("Android запретил запись в приватные каталоги приложения.");
            File cfg = new File(dir, "config.json");
            try (FileOutputStream fos = new FileOutputStream(cfg)) { fos.write(json.getBytes(StandardCharsets.UTF_8)); }
            initializeLibbox(dir, cache);
            Class<?> platformClass = Class.forName("io.nekohasekai.libbox.PlatformInterface");
            Object platform = Proxy.newProxyInstance(platformClass.getClassLoader(), new Class[]{platformClass}, (proxy, method, args) -> platformCall(method, args));
            Method newService = findServiceFactory(json, platformClass);
            if (newService == null) {
                throw new IllegalStateException("Не найден метод создания VPN-сервиса в Libbox/BoxService. Проверь совместимость libbox 1.14.9.");
            }
            Object factory = Modifier.isStatic(newService.getModifiers()) ? null
                    : newService.getDeclaringClass().getDeclaredConstructor().newInstance();
            boxService = newService.invoke(factory, json, platform);
            Method start = findNoArgMethod(boxService.getClass(), "start");
            if (start == null) throw new IllegalStateException("В libbox не найден метод start() сервиса.");
            start.invoke(boxService);
            broadcast("CONNECTED", "Подключено"); updateNotification("Защищённое соединение активно");
        } catch (Throwable e) {
            Log.e(TAG, "sing-box start failed", e);
            saveCrashReport(e);
            stopEngine(); broadcast("ERROR", readable(e)); stopForeground(true); stopSelf();
        }
    }

    private Method findServiceFactory(String config, Class<?> platformClass) throws Exception {
        String[] candidates = {
                "io.nekohasekai.libbox.Libbox",
                "io.nekohasekai.libbox.BoxService"
        };
        for (String className : candidates) {
            Class<?> owner;
            try { owner = Class.forName(className); }
            catch (ClassNotFoundException ignored) { continue; }
            for (Method method : owner.getMethods()) {
                Class<?>[] p = method.getParameterTypes();
                if (method.getName().equalsIgnoreCase("newService")
                        && p.length == 2 && p[0] == String.class
                        && p[1].isAssignableFrom(platformClass)) {
                    return method;
                }
            }
        }
        return null;
    }

    private Method findNoArgMethod(Class<?> type, String name) {
        for (Method method : type.getMethods()) {
            if (method.getName().equalsIgnoreCase(name) && method.getParameterTypes().length == 0) return method;
        }
        return null;
    }

    private void initializeLibbox(File dir, File cache) throws Exception {
        Class<?> libbox = Class.forName("io.nekohasekai.libbox.Libbox");
        Method setup = null;
        for (Method method : libbox.getMethods()) {
            if (method.getName().equalsIgnoreCase("setup") && method.getParameterTypes().length == 1) {
                setup = method;
                break;
            }
        }
        if (setup == null) throw new IllegalStateException("В libbox не найдена функция setup(SetupOptions).");

        Class<?> optionsClass = setup.getParameterTypes()[0];
        Object options = optionsClass.getDeclaredConstructor().newInstance();

        // These are the exact gomobile SetupOptions property names.
        setRequiredPath(options, "setBasePath", dir);
        setRequiredPath(options, "setWorkingPath", dir);
        setRequiredPath(options, "setTempPath", cache);
        setOptionalOption(options, "setFixAndroidStack", true);
        setOptionalOption(options, "setDebug", false);
        setOptionalOption(options, "setCrashReportSource", "GLOBI");

        setup.invoke(null, options);
        Log.i(TAG, "libbox setup completed: base=" + dir.getAbsolutePath()
                + ", working=" + dir.getAbsolutePath()
                + ", temp=" + cache.getAbsolutePath());
    }

    private void setRequiredPath(Object target, String methodName, File path) throws Exception {
        if (!path.exists() && !path.mkdirs()) {
            throw new IllegalStateException("Не удалось создать каталог: " + path.getAbsolutePath());
        }
        if (!path.isDirectory() || !path.canWrite()) {
            throw new IllegalStateException("Каталог libbox недоступен для записи: " + path.getAbsolutePath());
        }
        boolean applied = false;
        for (Method method : target.getClass().getMethods()) {
            if (method.getName().equals(methodName) && method.getParameterTypes().length == 1
                    && method.getParameterTypes()[0] == String.class) {
                method.invoke(target, path.getAbsolutePath());
                applied = true;
                break;
            }
        }
        if (!applied) {
            throw new IllegalStateException("Эта версия libbox не поддерживает параметр " + methodName
                    + ". Не запускаю VPN с небезопасным системным путём.");
        }
    }

    private void setOptionalOption(Object target, String methodName, Object value) throws Exception {
        for (Method method : target.getClass().getMethods()) {
            if (!method.getName().equals(methodName) || method.getParameterTypes().length != 1) continue;
            Class<?> type = method.getParameterTypes()[0];
            if ((value instanceof String && type == String.class)
                    || (value instanceof Boolean && (type == boolean.class || type == Boolean.class))) {
                method.invoke(target, value);
                return;
            }
        }
        Log.w(TAG, "Optional libbox option unavailable: " + methodName);
    }

    private void saveCrashReport(Throwable error) {
        try {
            File reports = new File(getFilesDir(), "crashreports");
            if (!reports.exists() && !reports.mkdirs()) return;
            File report = new File(reports, "last-crash.txt");
            try (FileOutputStream out = new FileOutputStream(report, false)) {
                String message = Log.getStackTraceString(error);
                out.write(message.getBytes(StandardCharsets.UTF_8));
            }
            Log.e(TAG, "Diagnostic report saved privately: " + report.getAbsolutePath());
        } catch (Exception writeError) {
            Log.e(TAG, "Could not save private diagnostic report", writeError);
        }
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
        try { if (boxService != null) { Method close = findNoArgMethod(boxService.getClass(), "close"); if (close != null) close.invoke(boxService); } } catch (Exception e) { Log.w(TAG,"close",e); }
        boxService = null;
        try { if (tun != null) tun.close(); } catch (Exception ignored) {}
        tun = null;
        broadcast("DISCONNECTED", "Отключено"); stopForeground(true);
    }
    @Override public void onRevoke() { stopEngine(); stopSelf(); super.onRevoke(); }
    @Override public void onDestroy() { stopEngine(); super.onDestroy(); }
}
