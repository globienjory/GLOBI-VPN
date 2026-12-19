package com.globi.vpn;

import android.app.Activity;
import android.net.VpnService;
import android.content.Intent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.os.Build;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.text.InputType;

public class MainActivity extends Activity {
    int bg=Color.rgb(16,10,32), purple=Color.rgb(157,78,221), pale=Color.rgb(232,213,255);
    EditText key; TextView status; boolean connected=false;
    static final int VPN_REQUEST = 7401;
    BroadcastReceiver vpnReceiver;
    GradientDrawable shape(int color,int radius,int strokeColor) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(radius);
        if(strokeColor!=0)d.setStroke(2,strokeColor); return d;
    }
    TextView text(String s,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return t;
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(24,38,24,28); root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff241044,bg,0xff090615}));
        scroll.addView(root); setContentView(scroll);

        TextView brand=text("✦ GLOBI VPN",29,Color.WHITE,true); brand.setGravity(Gravity.CENTER); root.addView(brand);
        TextView sub=text("SECURE • PRIVATE • GLOBAL",11,0xffc7a6ed,true); sub.setGravity(Gravity.CENTER); add(root,sub,0,8,0,30);

        LinearLayout orb=new LinearLayout(this); orb.setGravity(Gravity.CENTER); orb.setOrientation(1);
        GradientDrawable glow=shape(0xff29154b,150,0xffb66cff); orb.setBackground(glow);
        TextView symbol=text("⏻",70,Color.WHITE,true); symbol.setGravity(Gravity.CENTER); orb.addView(symbol,new LinearLayout.LayoutParams(-1,115));
        add(root,orb,230,20,0,14);
        orb.setOnClickListener(v -> toggleVpn());
        status=text("ОТКЛЮЧЕНО",15,0xffffb9dc,true); status.setGravity(Gravity.CENTER); root.addView(status);

        TextView label=text("VPN-КЛЮЧ / КОНФИГУРАЦИЯ",12,pale,true); add(root,label,-1,30,0,8);
        key=new EditText(this); key.setTextColor(Color.WHITE); key.setHintTextColor(0xff9d86b6);
        key.setHint("Вставь VLESS / VMess / WireGuard ключ");
        key.setTextSize(13); key.setSingleLine(false); key.setMinLines(2); key.setGravity(Gravity.TOP);
        key.setPadding(16,14,16,14); key.setBackground(shape(0xff211536,18,0xff70449b));
        root.addView(key,new LinearLayout.LayoutParams(-1,-2));

        Button add=new Button(this); add.setText("СОХРАНИТЬ ПРОФИЛЬ"); add.setTextColor(Color.WHITE);
        add.setBackground(shape(0xff7139a8,18,0)); add(root,add,-1,14,0,10);
        add.setOnClickListener(v -> {
            String value=key.getText().toString().trim();
            if(value.isEmpty()) Toast.makeText(this,"Сначала вставь VPN-ключ",Toast.LENGTH_SHORT).show();
            else getPreferences(MODE_PRIVATE).edit().putString("last_profile", value).apply();
            if(!value.isEmpty()) Toast.makeText(this,"Профиль сохранён на устройстве",Toast.LENGTH_SHORT).show();
        });
        String saved = getPreferences(MODE_PRIVATE).getString("last_profile", null);
        if(saved != null) key.setText(saved);

        Button readyServers=new Button(this); readyServers.setText("🌐  ГОТОВЫЕ СЕРВЕРЫ");
        readyServers.setTextColor(Color.WHITE); readyServers.setTextSize(14);
        readyServers.setBackground(shape(0xff39205c,18,0xffa66be8));
        add(root,readyServers,-1,22,0,0);
        readyServers.setOnClickListener(v -> showReadyServers());

        TextView info=text("СТАТИСТИКА",12,pale,true); add(root,info,-1,18,0,8);
        LinearLayout stats=new LinearLayout(this); stats.setPadding(12,18,12,18); stats.setGravity(Gravity.CENTER);
        stats.setBackground(shape(0xff211536,18,0xff51306d));
        stats.addView(stat("↓ 0 KB/s","ЗАГРУЗКА"),new LinearLayout.LayoutParams(0,-2,1));
        stats.addView(stat("↑ 0 KB/s","ОТДАЧА"),new LinearLayout.LayoutParams(0,-2,1));
        stats.addView(stat("00:00","ВРЕМЯ"),new LinearLayout.LayoutParams(0,-2,1));
        root.addView(stats);
        TextView foot=text("Главная     •     Статистика     •     Настройки",12,0xffbca6d4,false);
        foot.setGravity(Gravity.CENTER); add(root,foot,-1,26,0,0);
        vpnReceiver = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
            String state=i.getStringExtra(GlobiVpnService.EXTRA_STATE);
            String detail=i.getStringExtra("detail");
            if("CONNECTED".equals(state)) { connected=true; status.setText("ЗАЩИЩЁННОЕ СОЕДИНЕНИЕ"); status.setTextColor(0xff8cffc1); }
            else if("ERROR".equals(state)) { connected=false; status.setText("ОШИБКА ПОДКЛЮЧЕНИЯ"); status.setTextColor(0xffff8caa); new AlertDialog.Builder(MainActivity.this).setTitle("GLOBI VPN").setMessage(detail).setPositiveButton("OK",null).show(); }
            else { connected=false; status.setText("ОТКЛЮЧЕНО"); status.setTextColor(0xffffb9dc); }
        }};
        IntentFilter filter=new IntentFilter(GlobiVpnService.STATE);
        if(Build.VERSION.SDK_INT>=33) registerReceiver(vpnReceiver,filter,Context.RECEIVER_NOT_EXPORTED); else registerReceiver(vpnReceiver,filter);
    }

    void toggleVpn() {
        if(connected) { Intent i=new Intent(this,GlobiVpnService.class); i.setAction(GlobiVpnService.ACTION_STOP); startService(i); return; }
        String profile=key.getText().toString().trim();
        if(profile.isEmpty()) { Toast.makeText(this,"Сначала вставь или выбери VPN-ключ",Toast.LENGTH_SHORT).show(); return; }
        try { SingBoxConfig.fromShareLink(profile); } catch(Exception e) { new AlertDialog.Builder(this).setTitle("Профиль не подходит").setMessage(e.getMessage()).setPositiveButton("OK",null).show(); return; }
        Intent permission=VpnService.prepare(this);
        if(permission!=null) startActivityForResult(permission,VPN_REQUEST); else startVpnService(profile);
    }
    void startVpnService(String profile) {
        try {
            String config=SingBoxConfig.fromShareLink(profile);
            Intent i=new Intent(this,GlobiVpnService.class); i.setAction(GlobiVpnService.ACTION_START); i.putExtra(GlobiVpnService.EXTRA_CONFIG,config);
            if(Build.VERSION.SDK_INT>=26) startForegroundService(i); else startService(i);
            status.setText("ПОДКЛЮЧЕНИЕ…");
        } catch(Exception e) { Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show(); }
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==VPN_REQUEST) { if(resultCode==RESULT_OK) startVpnService(key.getText().toString().trim()); else Toast.makeText(this,"Разрешение VPN не выдано",Toast.LENGTH_SHORT).show(); }
    }
    @Override protected void onDestroy() { if(vpnReceiver!=null) try { unregisterReceiver(vpnReceiver); } catch(Exception ignored) {} super.onDestroy(); }
    static class ReadyServer {
        final String country, flag, protocol, endpoint, config;
        ReadyServer(String country, String flag, String protocol, String endpoint, String config) {
            this.country=country; this.flag=flag; this.protocol=protocol; this.endpoint=endpoint; this.config=config;
        }
    }

    void showReadyServers() {
        // Repeated fingerprint variants are consolidated; distinct endpoints are kept separately.
        final ReadyServer[] servers = new ReadyServer[] {
            new ReadyServer("Беларусь", "🇧🇾", "VLESS • REALITY", "176.109.108.159:443", "vless://bc91db10-1fa1-4af2-8210-19f289214eb1@176.109.108.159:443?flow=xtls-rprx-vision&security=reality&sni=by2.nfnpx.online&pbk=1oH_VauTGwZz_0J3ccHdhaQGpLkud-V4daxC0KASLD8&sid=105c8ced5e3ffd65&fp=chrome#Belarus"),
            new ReadyServer("Болгария", "🇧🇬", "VLESS • TLS / XHTTP", "185.86.145.118:443", "vless://ecf8ecaa-2a11-43ac-93fb-8b02a11f4668@185.86.145.118:443?encryption=none&security=tls&sni=dearsail.com&type=xhttp&path=%2Fapi%2Fv1%2Fupload&host=dearsail.com&mode=auto&fp=chrome#Bulgaria"),
            new ReadyServer("Болгария • Hysteria 2", "🇧🇬", "Hysteria 2", "189.74.114.179:54183", "hysteria2://a53c42e5-6cce-4238-b894-bf6fa67a410c@189.74.114.179:54183?sni=edge.rivenelo.top#Bulgaria-Hysteria2"),
            new ReadyServer("Чехия", "🇨🇿", "VLESS • gRPC / TLS", "189.74.118.12:443", "vless://a53c42e5-6cce-4238-b894-bf6fa67a410c@189.74.118.12:443?security=tls&sni=api.visteno.site&alpn=h2&type=grpc&serviceName=r7Kp4mN9tQ2v&mode=gun&fp=chrome#Czechia"),
            new ReadyServer("Франция", "🇫🇷", "VLESS • REALITY", "189.74.117.36:443", "vless://a53c42e5-6cce-4238-b894-bf6fa67a410c@189.74.117.36:443?flow=xtls-rprx-vision&security=reality&sni=apiv2.navorel.my&pbk=r5WB5FnSCt4eeBC1FJMfkWHbzsMuabo0Rc6wuAhlZUs&sid=a8&fp=chrome#France"),
            new ReadyServer("Германия", "🇩🇪", "VLESS • TLS / XHTTP", "66.90.96.20:443", "vless://f00e12ff-78e6-4da6-8f4b-d07a47d67618@66.90.96.20:443?security=tls&sni=f00e12ff.wezen.download&alpn=h2&type=xhttp&path=%2F&mode=auto&fp=chrome#Germany"),
            new ReadyServer("Германия • резерв", "🇩🇪", "VLESS • TLS", "45.151.182.110:443", "vless://89f9270f-e8c7-2135-a233-3057be690f15@45.151.182.110:443?flow=xtls-rprx-vision&security=tls&sni=entry16.hagrid-connected.com&alpn=h2%2Chttp%2F1.1&fp=chrome#Germany-2"),
            new ReadyServer("Казахстан", "🇰🇿", "VLESS • TLS", "82.202.157.252:443", "vless://4c3cff55-ea35-487a-88de-074abff4b483@82.202.157.252:443?flow=xtls-rprx-vision&security=tls&sni=kz.greatecloud.com&alpn=h2%2Chttp%2F1.1&fp=chrome#Kazakhstan"),
            new ReadyServer("Польша", "🇵🇱", "VLESS • REALITY", "189.74.116.72:443", "vless://a53c42e5-6cce-4238-b894-bf6fa67a410c@189.74.116.72:443?flow=xtls-rprx-vision&security=reality&sni=vistab2b.top&pbk=r5WB5FnSCt4eeBC1FJMfkWHbzsMuabo0Rc6wuAhlZUs&sid=a8&fp=chrome#Poland"),
            new ReadyServer("Нидерланды", "🇳🇱", "VLESS • TLS / XHTTP", "66.90.96.20:443", "vless://f00e12ff-78e6-4da6-8f4b-d07a47d67618@66.90.96.20:443?security=tls&sni=f00e12ff.wezen.download&alpn=h2&type=xhttp&path=%2F&mode=auto&fp=chrome#Netherlands"),
            new ReadyServer("Нидерланды • gRPC", "🇳🇱", "VLESS • gRPC / TLS", "147.45.212.189:9471", "vless://33483692-86f7-481d-9d2c-c7528fa584af@147.45.212.189:9471?encryption=none&security=tls&sni=videostream.dotameridian.com&alpn=h2&type=grpc&serviceName=grpc&packetEncoding=xudp&fp=chrome#Netherlands-gRPC"),
            new ReadyServer("Нидерланды • резерв", "🇳🇱", "VLESS • gRPC / TLS", "189.74.114.121:443", "vless://a53c42e5-6cce-4238-b894-bf6fa67a410c@189.74.114.121:443?security=tls&sni=portal.noordeno.space&alpn=h2&type=grpc&serviceName=3e99d50d5740985d&mode=gun&fp=chrome#Netherlands-2"),
            new ReadyServer("США", "🇺🇸", "VLESS • REALITY", "45.128.131.16:443", "vless://a53c42e5-6cce-4238-b894-bf6fa67a410c@45.128.131.16:443?flow=xtls-rprx-vision&security=reality&sni=atlanticmesh.top&pbk=r5WB5FnSCt4eeBC1FJMfkWHbzsMuabo0Rc6wuAhlZUs&sid=a8&fp=chrome#United-States"),
            new ReadyServer("Россия", "🇷🇺", "VLESS • WebSocket / TLS", "185.86.145.118:2053", "vless://ecf8ecaa-2a11-43ac-93fb-8b02a11f4668@185.86.145.118:2053?alpn=http%2F1.1&encryption=none&host=smallyak.com&path=%2Fapi%2Fv2%2Fevents&security=tls&sni=smallyak.com&type=ws&fp=chrome#Russia")
        };

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(18, 16, 18, 10);
        panel.setBackground(shape(0xff171025, 22, 0xff8d55c4));
        panel.addView(text("🌐 ГОТОВЫЕ СЕРВЕРЫ", 19, Color.WHITE, true));
        TextView hint = text("Выбери страну — конфигурация добавится в поле VPN-ключа", 12, 0xffc7a6ed, false);
        hint.setPadding(0, 6, 0, 12); panel.addView(hint);

        ScrollView listScroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        for (ReadyServer server : servers) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL); card.setPadding(13, 10, 13, 10);
            card.setBackground(shape(0xff281a3d, 16, 0xff553477));
            card.addView(text(server.flag + "  " + server.country, 15, Color.WHITE, true));
            TextView details = text(server.protocol + "\n" + server.endpoint, 11, 0xffcbb8e4, false);
            details.setPadding(0, 4, 0, 6); card.addView(details);
            Button select = new Button(this); select.setText("ВЫБРАТЬ СЕРВЕР");
            select.setTextColor(Color.WHITE); select.setTextSize(11);
            select.setBackground(shape(0xff7139a8, 14, 0));
            select.setOnClickListener(v -> {
                key.setText(server.config); key.setSelection(key.length());
                Toast.makeText(this, server.country + ": конфигурация добавлена в поле. Сохрани профиль.", Toast.LENGTH_LONG).show();
            });
            card.addView(select);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.bottomMargin = 9;
            list.addView(card, cp);
        }
        listScroll.addView(list);
        panel.addView(listScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(panel).setNegativeButton("ЗАКРЫТЬ", null).create();
        dialog.show();
        dialog.getWindow().setLayout((int)(getResources().getDisplayMetrics().widthPixels * 0.92), (int)(getResources().getDisplayMetrics().heightPixels * 0.82));
    }

    View stat(String value,String name) {
        // Return the container, not its child TextView. Returning v here caused
        // "The specified child already has a parent" during MainActivity.onCreate().
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        TextView v=text(value,14,Color.WHITE,true);
        TextView n=text(name,9,0xffbca6d4,true);
        box.addView(v);
        box.addView(n);
        return box;
    }
    void add(LinearLayout p,View v,int w,int top,int bottom,int left) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(w<0?w:w, w<0?-2:w);
        lp.topMargin=top; lp.bottomMargin=bottom; lp.leftMargin=left; lp.rightMargin=left; p.addView(v,lp);
    }
}
