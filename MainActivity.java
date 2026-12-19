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
    LinearLayout pageRoot, connectionCard, profileCard, monitorCard;
    TextView powerOrb;
    int accent=0xffb65cff, accentDark=0xff542080;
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
        int white=Color.WHITE, muted=0xffbdaed2, panelColor=0xff1b1230;
        accent=getPreferences(MODE_PRIVATE).getInt("accent_color",0xffb65cff);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout root=new LinearLayout(this); pageRoot=root; root.setOrientation(1);
        root.setPadding(22,30,22,28);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff32115b,0xff10091e,0xff080611}));
        scroll.addView(root); setContentView(scroll);

        LinearLayout header=new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand=text("GLOBI",28,white,true); brand.setLetterSpacing(0.08f);
        TextView vpn=text("  VPN",18,0xffc58aff,true);
        header.addView(brand); header.addView(vpn);
        TextView badge=text("●  PREMIUM SECURITY",9,0xffa8f4cf,true);
        badge.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT);
        header.addView(badge,new LinearLayout.LayoutParams(0,-2,1));
        TextView settings=text("⚙",25,white,true); settings.setGravity(Gravity.CENTER);
        settings.setBackground(shape(0xff35204b,44,0xff68418b));
        LinearLayout.LayoutParams setp=new LinearLayout.LayoutParams(48,48); setp.leftMargin=8; header.addView(settings,setp);
        settings.setOnClickListener(v -> showAppearanceSettings());
        root.addView(header);
        TextView tagline=text("ТВОЙ ИНТЕРНЕТ. ТВОИ ПРАВИЛА.",10,muted,true);
        tagline.setLetterSpacing(0.12f); add(root,tagline,-1,5,0,0);

        LinearLayout stateCard=new LinearLayout(this); connectionCard=stateCard; stateCard.setOrientation(1);
        stateCard.setGravity(Gravity.CENTER); stateCard.setPadding(18,18,18,20);
        stateCard.setBackground(shape(0xff1b1230,26,0xff59317d));
        add(root,stateCard,-1,28,0,0);
        TextView stateTitle=text("СОЕДИНЕНИЕ НЕ АКТИВНО",12,0xffffb8d7,true);
        stateTitle.setGravity(Gravity.CENTER); stateCard.addView(stateTitle);
        TextView orb=text("⏻",62,white,true); powerOrb=orb; orb.setGravity(Gravity.CENTER);
        GradientDrawable orbBg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xffb65cff,0xff6a27b5,0xff3b176d});
        orbBg.setShape(GradientDrawable.OVAL); orbBg.setStroke(3,0xffd6a5ff);
        orb.setBackground(orbBg); orb.setElevation(16);
        LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(176,176); op.topMargin=18; op.bottomMargin=14;
        stateCard.addView(orb,op); orb.setOnClickListener(v -> toggleVpn());
        status=stateTitle;
        TextView tap=text("НАЖМИ, ЧТОБЫ ПОДКЛЮЧИТЬСЯ",10,muted,true);
        tap.setGravity(Gravity.CENTER); stateCard.addView(tap);

        LinearLayout serverCard=new LinearLayout(this); profileCard=serverCard; serverCard.setOrientation(1);
        serverCard.setPadding(17,16,17,16); serverCard.setBackground(shape(panelColor,20,0xff4c2b6b));
        add(root,serverCard,-1,18,0,0);
        TextView sl=text("ТВОЙ ПРОФИЛЬ",11,0xffc58aff,true); serverCard.addView(sl);
        key=new EditText(this); key.setTextColor(white); key.setHintTextColor(0xff8f7ba8);
        key.setHint("Вставь VLESS, VMess или WireGuard конфиг");
        key.setTextSize(13); key.setSingleLine(false); key.setMinLines(3); key.setGravity(Gravity.TOP);
        key.setPadding(14,13,14,13); key.setBackground(shape(0xff100b1b,14,0xff68418b));
        LinearLayout.LayoutParams kp=new LinearLayout.LayoutParams(-1,-2); kp.topMargin=10; serverCard.addView(key,kp);
        LinearLayout actions=new LinearLayout(this); actions.setGravity(Gravity.CENTER_VERTICAL);
        Button save=new Button(this); save.setText("СОХРАНИТЬ"); save.setTextColor(white);
        save.setBackground(shape(0xff7936b8,14,0));
        actions.addView(save,new LinearLayout.LayoutParams(0,52,1));
        Button servers=new Button(this); servers.setText("СЕРВЕРЫ"); servers.setTextColor(white);
        servers.setBackground(shape(0xff302044,14,0xff8051aa));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(0,52,1); sp.leftMargin=10; actions.addView(servers,sp);
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,-2); ap.topMargin=12; serverCard.addView(actions,ap);
        save.setOnClickListener(v -> {
            String value=key.getText().toString().trim();
            if(value.isEmpty()) Toast.makeText(this,"Сначала вставь профиль",Toast.LENGTH_SHORT).show();
            else { getPreferences(MODE_PRIVATE).edit().putString("last_profile",value).apply(); Toast.makeText(this,"Профиль сохранён",Toast.LENGTH_SHORT).show(); }
        });
        servers.setOnClickListener(v -> showReadyServers());
        String saved=getPreferences(MODE_PRIVATE).getString("last_profile",null);
        if(saved!=null) key.setText(saved);

        TextView statHead=text("МОНИТОРИНГ",11,0xffc58aff,true); add(root,statHead,-1,22,0,0);
        LinearLayout stats=new LinearLayout(this); monitorCard=stats; stats.setPadding(8,16,8,16);
        stats.setBackground(shape(panelColor,18,0xff40265a));
        stats.addView(stat("0 KB/s","DOWNLOAD"),new LinearLayout.LayoutParams(0,-2,1));
        stats.addView(stat("0 KB/s","UPLOAD"),new LinearLayout.LayoutParams(0,-2,1));
        stats.addView(stat("00:00","ВРЕМЯ"),new LinearLayout.LayoutParams(0,-2,1));
        root.addView(stats);
        TextView note=text("Шифрование • Защита трафика • Без лишних настроек",10,muted,false);
        note.setGravity(Gravity.CENTER); add(root,note,-1,20,0,0);

        applyAppearance();
        vpnReceiver=new BroadcastReceiver(){ @Override public void onReceive(Context c,Intent i){
            String state=i.getStringExtra(GlobiVpnService.EXTRA_STATE), detail=i.getStringExtra("detail");
            if("CONNECTED".equals(state)){ connected=true; status.setText("●  ЗАЩИЩЁННОЕ СОЕДИНЕНИЕ"); status.setTextColor(0xff8cffc1); }
            else if("ERROR".equals(state)){ connected=false; status.setText("●  ОШИБКА ПОДКЛЮЧЕНИЯ"); status.setTextColor(0xffff8caa);
                new AlertDialog.Builder(MainActivity.this).setTitle("GLOBI VPN").setMessage(detail).setPositiveButton("OK",null).show(); }
            else { connected=false; status.setText("СОЕДИНЕНИЕ НЕ АКТИВНО"); status.setTextColor(0xffffb8d7); }
        }};
        IntentFilter filter=new IntentFilter(GlobiVpnService.STATE);
        if(Build.VERSION.SDK_INT>=33) registerReceiver(vpnReceiver,filter,Context.RECEIVER_NOT_EXPORTED); else registerReceiver(vpnReceiver,filter);
    }


    void showAppearanceSettings() {
        final String[] names={"Фиолетовый","Синий","Зелёный","Красный","Голубой","Оранжевый","Розовый","Золотой"};
        final int[] colors={0xffb65cff,0xff3988ff,0xff22c978,0xffff405e,0xff00c9e8,0xffff922e,0xffff55b8,0xffffc247};
        int selected=0; for(int i=0;i<colors.length;i++) if(colors[i]==accent) selected=i;
        new AlertDialog.Builder(this).setTitle("Цвет интерфейса")
            .setSingleChoiceItems(names,selected,(dialog,which)->{
                accent=colors[which];
                getPreferences(MODE_PRIVATE).edit().putInt("accent_color",accent).apply();
                applyAppearance();
                dialog.dismiss();
                Toast.makeText(this,"Цвет интерфейса изменён",Toast.LENGTH_SHORT).show();
            }).setNegativeButton("ЗАКРЫТЬ",null).show();
    }

    void applyAppearance() {
        accentDark=blend(accent,Color.BLACK,0.58f);
        if(pageRoot!=null) pageRoot.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{blend(accent,0xff10091e,0.58f),0xff10091e,0xff080611}));
        if(connectionCard!=null) connectionCard.setBackground(shape(0xff1b1230,26,accentDark));
        if(powerOrb!=null) {
            GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{blend(accent,Color.WHITE,0.12f),accent,accentDark});
            g.setShape(GradientDrawable.OVAL); g.setStroke(3,blend(accent,Color.WHITE,0.35f));
            powerOrb.setBackground(g);
        }
        if(profileCard!=null) profileCard.setBackground(shape(0xff1b1230,20,accentDark));
        if(monitorCard!=null) monitorCard.setBackground(shape(0xff1b1230,18,accentDark));
        if(pageRoot!=null) tintControls(pageRoot);
    }

    void tintControls(View view) {
        if(view instanceof Button) {
            Button b=(Button)view;
            b.setBackground(shape(blend(accent,0xff211331,0.24f),14,accentDark));
            b.setTextColor(Color.WHITE);
        } else if(view instanceof EditText) {
            EditText e=(EditText)view;
            e.setBackground(shape(0xff100b1b,14,accentDark));
        } else if(view instanceof LinearLayout) {
            LinearLayout group=(LinearLayout)view;
            for(int i=0;i<group.getChildCount();i++) tintControls(group.getChildAt(i));
        } else if(view instanceof ScrollView) {
            ScrollView group=(ScrollView)view;
            if(group.getChildCount()>0) tintControls(group.getChildAt(0));
        }
    }

    int blend(int a,int b,float amount) {
        int r=(int)(Color.red(a)*(1-amount)+Color.red(b)*amount);
        int g=(int)(Color.green(a)*(1-amount)+Color.green(b)*amount);
        int bl=(int)(Color.blue(a)*(1-amount)+Color.blue(b)*amount);
        return Color.rgb(r,g,bl);
    }

    void toggleVpn() {
        if(connected) { Intent i=new Intent(this,GlobiVpnService.class); i.setAction(GlobiVpnService.ACTION_STOP); startService(i); return; }
        String profile=key.getText().toString().trim();
        if(profile.isEmpty()) { Toast.makeText(this,"Сначала вставь или выбери VPN-ключ",Toast.LENGTH_SHORT).show(); return; }
        connectProfile(profile);
    }
    void connectProfile(String profile) {
        try { SingBoxConfig.fromShareLink(profile); }
        catch(Exception e) {
            new AlertDialog.Builder(this).setTitle("Профиль не подходит")
                .setMessage(e.getMessage()).setPositiveButton("OK",null).show();
            return;
        }
        Intent permission=VpnService.prepare(this);
        if(permission!=null) startActivityForResult(permission,VPN_REQUEST);
        else startVpnService(profile);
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
        TextView hint = text("Нажми на сервер — GLOBI VPN сразу начнёт подключение", 12, 0xffc7a6ed, false);
        hint.setPadding(0, 6, 0, 12); panel.addView(hint);

        final AlertDialog[] dialogRef = new AlertDialog[1];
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
                key.setText(server.config);
                getPreferences(MODE_PRIVATE).edit().putString("last_profile",server.config).apply();
                if(dialogRef[0]!=null) dialogRef[0].dismiss();
                status.setText("ПОДКЛЮЧЕНИЕ К " + server.country.toUpperCase());
                connectProfile(server.config);
            });
            card.addView(select);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.bottomMargin = 9;
            list.addView(card, cp);
        }
        listScroll.addView(list);
        panel.addView(listScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(panel).setNegativeButton("ЗАКРЫТЬ", null).create();
        dialogRef[0]=dialog;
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
