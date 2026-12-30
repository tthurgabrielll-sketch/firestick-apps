package com.firetv.central;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.*;

public final class MainActivity extends Activity {
    private final Handler handler=new Handler();
    private TextView status,permission;
    private EditText endpoint,token;
    private final Runnable refresh=new Runnable(){
        @Override public void run(){
            status.setText(BridgeService.status);
            permission.setText(Dispatcher.canLaunchBackground(MainActivity.this)?"Abertura em segundo plano disponível":"Permita abertura em segundo plano no Fire OS");
            handler.postDelayed(this,1000);
        }
    };
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int size,int color){
        TextView t=new TextView(this);t.setText(value);t.setTextColor(color);t.setTextSize(size);return t;
    }
    private GradientDrawable bg(int color,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(9));if(stroke!=0)d.setStroke(dp(2),stroke);return d;
    }
    private Button button(String caption,Runnable action){
        Button b=new Button(this);b.setText(caption);b.setTextColor(Color.WHITE);b.setAllCaps(false);b.setTextSize(17);
        StateListDrawable s=new StateListDrawable();s.addState(new int[]{android.R.attr.state_focused},bg(0xff315d71,0xff67d9d1));s.addState(new int[]{},bg(0xff263b52,0));b.setBackground(s);
        b.setOnClickListener(v->action.run());return b;
    }
    private void add(LinearLayout box,View v,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);box.addView(v,p);
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(35),dp(20),dp(35),dp(24));root.setBackgroundColor(0xff101b2d);sc.addView(root);setContentView(sc);
        TextView heading=text("Central da TV",30,Color.WHITE);heading.setTypeface(null,Typeface.BOLD);add(root,heading,0);
        add(root,text("YouTube • Internet • SeeYou",16,0xff9eb4c9),2);
        status=text(BridgeService.status,20,0xff67d9d1);add(root,status,14);
        Config cfg=Config.load(this);
        add(root,text("Endereço HTTPS do serviço",15,0xffd2deeb),12);
        endpoint=new EditText(this);endpoint.setSingleLine(true);endpoint.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);endpoint.setText(cfg.endpoint);endpoint.setHint("https://seu-servico.onrender.com");add(root,endpoint,0);
        add(root,text("Token privado do aparelho",15,0xffd2deeb),10);
        token=new EditText(this);token.setSingleLine(true);token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);token.setText(cfg.token);token.setHint("32 caracteres hexadecimais");add(root,token,0);
        LinearLayout actions=new LinearLayout(this);
        actions.addView(button("Salvar e conectar",this::connect),new LinearLayout.LayoutParams(0,dp(50),1));
        LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,dp(50),1);right.leftMargin=dp(10);
        actions.addView(button("Desconectar",()->{stopService(new Intent(this,BridgeService.class));}),right);add(root,actions,12);
        permission=text("",15,0xffafc6da);add(root,permission,14);
        add(root,button("Autorizar abertura em segundo plano",this::permission),4);
        add(root,text("Testar abertura local (sem Alexa)",16,0xffd2deeb),14);
        LinearLayout tests=new LinearLayout(this);
        for(String[] item:new String[][]{{"YouTube","youtube"},{"Internet","internet"},{"SeeYou","tv"}}){
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(50),1);p.rightMargin=dp(8);
            tests.addView(button(item[0],()->{
                String result=Dispatcher.launch(this,Dispatcher.intent(item[1],"open",""));
                if(!"dispatched".equals(result))Toast.makeText(this,"Instale a versão compatível de "+item[0],Toast.LENGTH_LONG).show();
            }),p);
        }
        add(root,tests,6);
        add(root,text("Vincule a skill no primeiro uso. O serviço precisa estar conectado e o Fire Stick acordado.",14,0xff9eb4c9),12);
    }
    private void connect(){
        Config cfg=new Config(endpoint.getText().toString(),token.getText().toString());
        if(!cfg.valid()){Toast.makeText(this,"Confira o endereço HTTPS do serviço e o token de 32 caracteres.",Toast.LENGTH_LONG).show();return;}
        if(BridgeService.running){Toast.makeText(this,"Desconecte antes de alterar a configuração.",Toast.LENGTH_SHORT).show();return;}
        cfg.save(this);
        try{Intent i=new Intent(this,BridgeService.class);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);}catch(RuntimeException e){Toast.makeText(this,"O Fire OS não permitiu iniciar o serviço.",Toast.LENGTH_LONG).show();return;}
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},7);
    }
    private void permission(){
        try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
        catch(RuntimeException e){Toast.makeText(this,"Esta versão do Fire OS não oferece esta autorização. Use o teste local ou a notificação.",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onStart(){super.onStart();handler.post(refresh);}
    @Override protected void onStop(){handler.removeCallbacks(refresh);super.onStop();}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);super.onDestroy();}
}
