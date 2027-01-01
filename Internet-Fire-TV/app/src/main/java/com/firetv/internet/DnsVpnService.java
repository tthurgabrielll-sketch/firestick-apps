package com.firetv.internet;

import android.app.*;
import android.content.*;
import android.net.VpnService;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.*;
import android.system.OsConstants;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.net.ssl.HttpsURLConnection;

/** VPN DNS split tunnel. Only DNS to the virtual resolver is routed here; no TLS interception or remote traffic tunnel. */
public final class DnsVpnService extends VpnService {
    static volatile boolean active=false,starting=false;
    static volatile String lastStatus="Desativada";
    private volatile boolean destroyed=false;
    private Thread preflight;
    static final AtomicInteger blocked=new AtomicInteger();
    private volatile boolean running;
    private volatile FilterEngine rules=new FilterEngine();
    private ParcelFileDescriptor tun;
    private Thread reader;
    private ThreadPoolExecutor pool;
    private ScheduledExecutorService refresh;
    private final AtomicInteger failures=new AtomicInteger();
    private final Handler main=new Handler(Looper.getMainLooper());
    private static final String CHANNEL="internet_dns",STOP="com.firetv.internet.STOP_DNS";
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(i!=null&&STOP.equals(i.getAction())){lastStatus="Desativada pelo usuário";stopSelf();return START_NOT_STICKY;}
        if(running||starting)return START_NOT_STICKY;
        starting=true;lastStatus="Verificando conexão com o DNS";
        try{notification();}catch(Exception e){lastStatus="Notificação VPN indisponível";starting=false;stopSelf();return START_NOT_STICKY;}
        preflight=new Thread(()->{
            byte[] reply=resolve(DnsPacket.probe());
            main.post(()->{if(destroyed||!starting)return;if(!DnsPacket.validProbe(reply)){lastStatus="DNS HTTPS indisponível; escudo mantido";stopSelf();return;}establishTunnel();});
        },"internet-dns-check");preflight.start();
        return START_NOT_STICKY;
    }
    private void establishTunnel(){
        if(destroyed||!starting)return;
        try{
            Builder b=new Builder().setSession("Internet • DNS protegido").setMtu(9000).setBlocking(true)
                .addAddress("10.111.0.2",32).addRoute("10.111.0.1",32).addDnsServer("10.111.0.1")
                .allowFamily(OsConstants.AF_INET6).addAllowedApplication(getPackageName());
            tun=b.establish();
            if(tun==null)throw new IOException("VPN consent required");
            try(java.io.BufferedReader r=new java.io.BufferedReader(new java.io.InputStreamReader(getAssets().open("seed_filters.txt"),"UTF-8"))){rules.read(r);}catch(IOException ignored){}
            blocked.set(0);failures.set(0);running=true;active=true;starting=false;lastStatus="Proteção DNS ativa";
            pool=new ThreadPoolExecutor(4,4,15,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(32),new ThreadPoolExecutor.AbortPolicy());
            refresh=Executors.newSingleThreadScheduledExecutor();
            refresh.scheduleWithFixedDelay(()->{if(running)rules=FilterStore.diskRules(this);},0,10,TimeUnit.MINUTES);
            reader=new Thread(this::readLoop,"internet-dns-tun");reader.start();
        }catch(Exception e){lastStatus="Fire OS não estabeleceu o túnel";starting=false;stopSelf();}
    }
    private void notification(){
        NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Proteção DNS do Internet",NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,DnsVpnService.class).setAction(STOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent open=PendingIntent.getActivity(this,2,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder nb=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        Notification n=nb.setSmallIcon(android.R.drawable.ic_lock_lock).setContentTitle("Internet • Proteção DNS").setContentText("VPN local apenas do navegador").setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Desativar",stop).build()).build();
        startForeground(102,n);
    }
    private void readLoop(){
        ParcelFileDescriptor fd=tun;if(fd==null)return;
        FileInputStream in=new FileInputStream(fd.getFileDescriptor());FileOutputStream out=new FileOutputStream(fd.getFileDescriptor());
        byte[] data=new byte[9216];
        try{
            while(running){
                int n=in.read(data);if(n<0)break;
                if(DnsPacket.tcpDns(data,n)){lastStatus="DNS TCP detectado; VPN desligada para manter a conexão";main.post(this::stopSelf);break;}
                DnsPacket packet=DnsPacket.parse(data,n);if(packet==null)continue;
                try{pool.execute(()->handle(packet,out));}catch(RejectedExecutionException e){write(out,packet.reply(packet.error(2)));}
            }
        }catch(IOException ignored){}finally{if(running)main.post(this::stopSelf);}
    }
    private void handle(DnsPacket p,FileOutputStream out){
        if(!running)return;
        byte[] answer;
        if(rules.blocksDomain(p.name)){blocked.incrementAndGet();answer=p.error(3);}
        else {
            answer=resolve(p.q);
            if(!p.validResponse(answer)){answer=p.error(2);if(failures.incrementAndGet()>=4){lastStatus="DNS indisponível; VPN desligada para manter a conexão";main.post(this::stopSelf);}}
            else failures.set(0);
        }
        write(out,p.reply(answer));
    }
    private void write(FileOutputStream out,byte[] packet){
        if(!running)return;
        try{synchronized(out){out.write(packet);}}catch(IOException ignored){}
    }
    private Network underlying(){
        ConnectivityManager cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);if(cm==null)return null;
        Network activeNetwork=Build.VERSION.SDK_INT>=23?cm.getActiveNetwork():null;if(usable(cm,activeNetwork))return activeNetwork;
        Network fallback=null;for(Network n:cm.getAllNetworks())if(usable(cm,n)){NetworkCapabilities c=cm.getNetworkCapabilities(n);if(c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))return n;if(fallback==null)fallback=n;}return fallback;
    }
    private static boolean usable(ConnectivityManager cm,Network n){if(n==null)return false;NetworkCapabilities c=cm.getNetworkCapabilities(n);return c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN);}
    private byte[] resolve(byte[] q){byte[] first=resolveAt(q,"1.1.1.1");return first!=null?first:resolveAt(q,"1.0.0.1");}
    private byte[] resolveAt(byte[] q,String ip){
        HttpsURLConnection conn=null;
        try{
            // Numeric address avoids recursive DNS lookup. Platform TLS certificate verification remains enabled.
            Network network=underlying();if(network==null)return null;
            conn=(HttpsURLConnection)(Build.VERSION.SDK_INT>=23?network.openConnection(new URL("https://"+ip+"/dns-query"),Proxy.NO_PROXY):network.openConnection(new URL("https://"+ip+"/dns-query")));
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(2000);conn.setReadTimeout(2000);
            conn.setRequestMethod("POST");conn.setDoOutput(true);conn.setUseCaches(false);
            conn.setRequestProperty("Accept","application/dns-message");conn.setRequestProperty("Content-Type","application/dns-message");
            conn.setFixedLengthStreamingMode(q.length);
            try(OutputStream out=conn.getOutputStream()){out.write(q);}
            if(conn.getResponseCode()!=200)return null;
            String type=conn.getContentType();if(type==null||!type.toLowerCase(java.util.Locale.ROOT).startsWith("application/dns-message"))return null;
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[2048];for(int n;(n=in.read(b))!=-1;){if(out.size()+n>DnsPacket.MAX_DNS)return null;out.write(b,0,n);}return out.toByteArray();
            }
        }catch(Exception e){return null;}finally{if(conn!=null)conn.disconnect();}
    }
    @Override public void onRevoke(){lastStatus="Permissão de VPN revogada";stopSelf();}
    @Override public void onDestroy(){
        destroyed=true;running=false;active=false;starting=false;if(preflight!=null)preflight.interrupt();if(lastStatus.equals("Proteção DNS ativa")||lastStatus.equals("Verificando conexão com o DNS"))lastStatus="Desativada";
        if(refresh!=null)refresh.shutdownNow();if(pool!=null)pool.shutdownNow();
        if(tun!=null)try{tun.close();}catch(IOException ignored){}tun=null;
        if(reader!=null)reader.interrupt();stopForeground(true);super.onDestroy();
    }
}
