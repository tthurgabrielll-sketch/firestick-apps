package br.navegador;
import android.app.AlertDialog;
import android.content.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

final class Lists {
    private static final String[] LABELS={"Somente a lista original","EasyList","EasyPrivacy","AdGuard • servidores de anúncios","uBlock Origin • sites perigosos"};
    private static final String[] URLS={"","https://easylist.to/easylist/easylist.txt","https://easylist.to/easylist/easyprivacy.txt",
        "https://adguardteam.github.io/AdguardFilters/BaseFilter/sections/adservers.txt",
        "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/badware.txt"};
    private static final ExecutorService io=Executors.newSingleThreadExecutor();
    private static final Rules.Additions EMPTY=new Rules.Additions();
    private static volatile Rules base;
    static volatile Rules active=new Rules(null,Collections.emptySet(),EMPTY);
    static volatile String js="",state="Carregando";
    static void load(MainActivity owner){
        Context app=owner.getApplicationContext();
        io.execute(()->{
            if(base==null){
                Set<String> first=new HashSet<>();
                try(BufferedReader in=reader(app.getAssets().open("bloqueados.txt"))){
                    for(String l;(l=in.readLine())!=null;)first.add(l.trim());
                }catch(IOException ignored){}
                try(InputStream data=app.getAssets().open("lista.txt")){
                    Rules.Index idx=new Rules.Index(data);
                    if(idx.count!=154233)throw new IOException();
                    active=base=new Rules(idx,first,EMPTY); state="Original";
                }catch(IOException e){active=new Rules(null,first,EMPTY); state="Falha na base. Proteção reduzida";}
                try(BufferedReader in=reader(app.getAssets().open("protecao.js"))){
                    StringBuilder buf=new StringBuilder();
                    for(String l;(l=in.readLine())!=null;)buf.append(l).append('\n');
                    js=buf.toString();
                }catch(IOException ignored){state+=" • falha no script";}
                if(base!=null)readSaved(app);
            }
            owner.runOnUiThread(()->{
                if(!owner.alive())return;
                if(base==null||js.isEmpty())owner.toast("Proteção parcial. Consulte o diagnóstico.");
                owner.controls.loaded();
            });
        });
    }
    private static BufferedReader reader(InputStream s){return new BufferedReader(new InputStreamReader(s,StandardCharsets.UTF_8));}
    private static int choice(Context c){int n=c.getSharedPreferences("voz23",0).getInt("listaExtra",0);return n>=0&&n<LABELS.length?n:0;}
    private static File target(Context c,int i){return new File(c.getFilesDir(),"regras-"+i+".txt");}
    private static Rules.Additions parse(File file)throws IOException {
        Rules.Additions add=new Rules.Additions();
        try(BufferedReader in=reader(new FileInputStream(file))){add.parse(in,base.index);}
        if(add.block.size()<5)throw new IOException();
        return add;
    }
    private static void apply(int n,Rules.Additions extra){
        active=new Rules(base.index,base.permanent,extra);
        state=LABELS[n]+" • "+extra.block.size()+" adicionais, "+extra.ignored+" ignoradas";
    }
    private static void readSaved(Context app){
        int n=choice(app);
        if(n==0){active=base;state="Original";return;}
        try{apply(n,parse(target(app,n)));}catch(IOException e){active=base;state=LABELS[n]+" • usando a base";}
    }
    static void refresh(Context c,boolean manual){
        Context app=c.getApplicationContext();
        io.execute(()->{
            if(base==null)return;
            int n=choice(app);
            if(n==0){readSaved(app);return;}
            File dst=target(app,n),temp=target(app,-1);
            if(!manual&&dst.exists()&&System.currentTimeMillis()-dst.lastModified()<86400000L)return;
            state="Atualizando "+LABELS[n];
            HttpsURLConnection conn=null;
            try{
                conn=(HttpsURLConnection)new URL(URLS[n]).openConnection();
                conn.setConnectTimeout(7000);conn.setReadTimeout(12000);conn.setInstanceFollowRedirects(false);
                if(conn.getResponseCode()!=200)throw new IOException();
                long bytes=0;
                try(InputStream in=conn.getInputStream();FileOutputStream file=new FileOutputStream(temp)){
                    byte[] buf=new byte[32768];
                    for(int len;(len=in.read(buf))!=-1;){
                        if((bytes+=len)>8500000)throw new IOException();file.write(buf,0,len);
                    }file.getFD().sync();
                }
                long expected=conn.getContentLengthLong();
                if(expected>0&&bytes!=expected ||dst.exists()&&bytes<dst.length()/2)throw new IOException();
                Rules.Additions next=parse(temp);
                if(choice(app)!=n)return;
                if(!temp.renameTo(dst))throw new IOException();
                apply(n,next);
            }catch(Exception e){if(choice(app)==n)state="Falha em "+LABELS[n]+" • mantida a lista válida";}
            finally{if(conn!=null)conn.disconnect();temp.delete();}
        });
    }
    static void menu(MainActivity a){
        new AlertDialog.Builder(a).setTitle("Lista complementar • atualização diária")
            .setSingleChoiceItems(LABELS,choice(a),(d,n)->{
                d.dismiss();
                a.controls.prefs.edit().putInt("listaExtra",n).apply();
                Context app=a.getApplicationContext();
                io.execute(()->{if(base!=null)readSaved(app);});refresh(app,true);
                a.toast(n==0?"Base original selecionada":"Buscando regras de domínio. Consulte Diagnóstico.");
            }).setNegativeButton("Fechar",null).setNeutralButton("Atualizar agora",(d,i)->refresh(a,true)).show();
    }
}
