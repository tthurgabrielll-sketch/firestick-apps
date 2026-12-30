package com.firetv.central;

import android.app.*;
import android.content.*;
import android.os.*;
import org.json.JSONObject;
import java.util.concurrent.*;

public final class BridgeService extends Service {
    static volatile String status="Desconectada";
    static volatile boolean running=false;
    private ScheduledExecutorService executor;
    private static final String CHANNEL="central_tv";
    private volatile long retryAfter;
    private final Handler main=new Handler(Looper.getMainLooper());

    @Override public void onCreate(){
        super.onCreate();
        if(Build.VERSION.SDK_INT>=26){
            getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL,"Central da TV",NotificationManager.IMPORTANCE_LOW));
        }
    }

    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(i!=null&&"stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        Config cfg=Config.load(this);
        if(!cfg.valid()){stopSelf();return START_NOT_STICKY;}
        startForeground(1,notification("Conectando…",null));
        if(executor!=null&&!executor.isShutdown())return START_STICKY;
        running=true;status="Conectando…";
        executor=Executors.newSingleThreadScheduledExecutor();
        executor.scheduleWithFixedDelay(()->poll(cfg),0,5,TimeUnit.SECONDS);
        return START_STICKY;
    }

    private void poll(Config config){
        if(!running||SystemClock.elapsedRealtime()<retryAfter)return;
        try {
            Relay relay=new Relay(config);
            JSONObject data=relay.poll();
            if(!running)return;
            update(data.optBoolean("paired")?"Conectada • aguardando comandos":"Conectada • aguardando vinculação");
            JSONObject command=data.optJSONObject("command");
            if(command==null)return;
            String id=command.optString("id","");
            if(!id.matches("[a-f0-9-]{36}"))return;
            android.content.SharedPreferences prefs=Config.prefs(this);
            String result;
            if(id.equals(prefs.getString("lastId",""))){
                result=prefs.getString("lastResult","error");
            }else{
                // Persist before dispatch so a lost ACK cannot duplicate a play/open request.
                if(!prefs.edit().putString("lastId",id).putString("lastResult","error").commit())return;
                Intent target=Dispatcher.intent(command);
                if(!running)return;
                if(command.optLong("expiresAt",0)<System.currentTimeMillis()/1000L)result="error";
                else result=Dispatcher.launch(this,target);
                prefs.edit().putString("lastResult",result).commit();
                if("needs_permission".equals(result)&&target!=null){
                    main.post(()->{if(running)getSystemService(NotificationManager.class).notify(2,notification("Toque para abrir o aplicativo solicitado",target));});
                }
            }
            relay.ack(id,result);
            switch(result){
                case "dispatched":update("Comando encaminhado ao aplicativo");break;
                case "not_installed":update("Atualize ou instale o aplicativo solicitado");break;
                case "needs_permission":update("Permita abrir apps em segundo plano");break;
                default:update("Não foi possível encaminhar o comando");break;
            }
        }catch(SecurityException e){retryAfter=SystemClock.elapsedRealtime()+60000;update("Token rejeitado • revise a configuração");}
        catch(Exception e){retryAfter=SystemClock.elapsedRealtime()+15000;update("Conexão indisponível • verificando novamente");}
    }

    private void update(String value){
        if(!running||value.equals(status))return;
        status=value;
        main.post(()->{if(running)getSystemService(NotificationManager.class).notify(1,notification(value,null));});
    }

    private Notification notification(String message,Intent target){
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        Intent open=target==null?new Intent(this,MainActivity.class):target;
        PendingIntent content=PendingIntent.getActivity(this,target==null?0:2,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,3,new Intent(this,BridgeService.class).setAction("stop"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Central da TV").setContentText(message)
          .setContentIntent(content).setOngoing(target==null).setOnlyAlertOnce(true)
          .addAction(android.R.drawable.ic_menu_close_clear_cancel,"Desconectar",stop).build();
    }

    @Override public void onDestroy(){
        running=false;status="Desconectada";
        if(executor!=null)executor.shutdownNow();
        main.removeCallbacksAndMessages(null);stopForeground(true);
        getSystemService(NotificationManager.class).cancel(2);
        super.onDestroy();
    }
    @Override public void onTimeout(int startId,int fgsType){stopSelf();}
    @Override public IBinder onBind(Intent i){return null;}
}
