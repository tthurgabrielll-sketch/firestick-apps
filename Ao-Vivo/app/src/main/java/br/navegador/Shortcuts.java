package br.navegador;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.Uri;
import android.text.*;
import android.util.Base64;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

final class Shortcuts {
    static final String KEY="atalhos_v2";
    static final String[][] ORIGINAL={
        {"Google","https://www.google.com"},{"YouTube","https://www.youtube.com"},
        {"Twitch","https://www.twitch.tv"},{"PobreFlix","https://www.pobreflixtv.support"},
        {"Multicanais HD","https://multicanaishd.solutions"},{"Multicanais IM","https://multicanais.im"},
        {"FuteMAX","https://futemax.consulting"}};
    private static final ExecutorService icons=Executors.newSingleThreadExecutor();
    final MainActivity a;
    final SharedPreferences prefs;
    final ArrayList<Item> items=new ArrayList<>();
    int selected=0;
    private int generation;
    private String lastIcon="";
    static final class Item {
        String name,url; int icon;
        Item(String name,String url,int icon){this.name=name;this.url=url;this.icon=icon;}
        JSONArray export(){return new JSONArray().put(name).put(url).put(icon);}
    }
    Shortcuts(MainActivity owner,SharedPreferences settings) {
        a=owner;prefs=settings;
        // O modo privado renderiza somente os originais pelo HTML.
        try{
            if(!prefs.contains(KEY))throw new JSONException("Migrar");
            JSONArray data=new JSONArray(prefs.getString(KEY,"[]"));
            for(int i=0;i<data.length()&&items.size()<100;i++){
                JSONArray r=data.getJSONArray(i);
                if(MainActivity.isWeb(Uri.parse(r.getString(1))))
                    items.add(new Item(r.getString(0),r.getString(1),r.optInt(2,0)));
            }
        }catch(JSONException e){defaults(true);}
    }
    private void defaults(boolean migrate){
        items.clear();
        for(int i=1;i<=ORIGINAL.length;i++){
            String[] site=ORIGINAL[i-1];
            String old=migrate?prefs.getString("url"+i,""):"";
            if(!old.isEmpty()&&MainActivity.isWeb(Uri.parse(old)))
                items.add(new Item(prefs.getString("name"+i,"Site"),old,0));
            else items.add(new Item(site[0],site[1],i));
        }
    }
    private void save(int focus){
        if(a.privateMode)return;
        JSONArray data=new JSONArray();
        for(Item item:items)data.put(item.export());
        prefs.edit().putString(KEY,data.toString()).apply();
        selected=Math.max(0,Math.min(focus,items.size()));
        if(a.home())render();else a.toHome();
    }
    private File cache(String url){
        String host=Rules.host(Uri.parse(url).getHost());
        if(host.length()>180 || !Rules.DOMAIN.matcher(host).matches()||!url.startsWith("https://"))return null;
        return new File(a.getCacheDir(),"site-"+host+".png");
    }
    // Ícones vistos em navegações reais, sem enviar a lista de sites a um serviço externo.
    void received(String url,Bitmap icon){
        if(a.privateMode||url==null||icon==null||icon.isRecycled()||url.equals(lastIcon))return;
        File f=cache(url);if(f==null)return;
        boolean known=false;
        for(Item i:items)if(i.icon==0&&f.equals(cache(i.url))){known=true;break;}
        if(!known&&!url.equals(a.web.getUrl()))return;
        if(!known){currentIcon=icon;iconPage=url;return;}
        lastIcon=url;
        icons.execute(()->{
            try{
                Bitmap small=Bitmap.createScaledBitmap(icon,56,56,true);
                try(FileOutputStream out=new FileOutputStream(f)){small.compress(Bitmap.CompressFormat.PNG,100,out);}
            }catch(Exception ignored){}
        });
    }
    private Bitmap currentIcon;
    private String iconPage;
    void render(){
        if(!a.home())return;
        if(a.privateMode){a.js("if(location.href==='"+MainActivity.HOME+"') privateHome()");return;}
        JSONArray rows=new JSONArray();
        int token=++generation;
        Map<Integer,File> files=new HashMap<>();
        for(int i=0;i<items.size();i++){
            Item item=items.get(i);
            rows.put(new JSONArray().put(item.name).put(item.icon));
            File f=item.icon==0?cache(item.url):null;
            if(f!=null)files.put(i+1,f);
        }
        String json=rows.toString().replace("\u2028","\\u2028").replace("\u2029","\\u2029");
        a.js("if(location.href==='"+MainActivity.HOME+"') render("+json+","+selected+")");
        if(files.isEmpty())return;
        icons.execute(()->{
            for(Map.Entry<Integer,File> e:files.entrySet()){
                File f=e.getValue();
                if(f.length()<=0||f.length()>24576)continue;
                try(DataInputStream in=new DataInputStream(new FileInputStream(f))){
                    byte[] b=new byte[(int)f.length()];in.readFully(b);
                    String value=Base64.encodeToString(b,Base64.NO_WRAP);
                    a.runOnUiThread(()->{
                        if(a.alive()&&a.home()&&generation==token)
                            a.js("if(location.href==='"+MainActivity.HOME+"') badge("+e.getKey()+",'"+value+"')");
                    });
                }catch(IOException ignored){}
            }
        });
    }
    void open(int index){
        if(a.privateMode)return;
        if(index>=1&&index<=items.size()){selected=index;a.go(items.get(index-1).url);}
    }
    void manage(){
        if(a.privateMode)return;
        ArrayList<String> labels=new ArrayList<>();
        labels.add("+ Adicionar atalho");
        labels.add("Adicionar página atual");
        for(int i=0;i<items.size();i++)labels.add((i+1)+"   "+items.get(i).name);
        labels.add("Restaurar atalhos originais");
        new AlertDialog.Builder(a).setTitle("Editar atalhos").setItems(labels.toArray(new String[0]),(d,i)->{
            if(i<=1)edit(-1,i==1);
            else if(i==labels.size()-1)confirm("Restaurar os sete sites originais e remover personalizações?",()->{defaults(false);save(0);});
            else options(i-2);
        }).show();
    }
    private void confirm(String title,Runnable act){
        new AlertDialog.Builder(a).setTitle(title).setNegativeButton("Cancelar",null)
            .setPositiveButton("Confirmar",(d,w)->act.run()).show();
    }
    private void options(int pos){
        Item item=items.get(pos);
        new AlertDialog.Builder(a).setTitle(item.name).setItems(new String[]{"Abrir","Editar nome ou endereço","Mover para…","Remover","Usar página atual"},(d,i)->{
            if(i==0)open(pos+1);
            else if(i==1||i==4)edit(pos,i==4);
            else if(i==3)confirm("Remover "+item.name+"?",()->{items.remove(pos);save(pos+1);});
            else{
                String[] target=new String[items.size()];
                for(int j=0;j<target.length;j++)target[j]=(j+1)+"  •  "+items.get(j).name;
                new AlertDialog.Builder(a).setTitle("Escolher posição").setItems(target,(dlg,index)->{
                    items.remove(pos);items.add(index,item);save(index+1);
                }).show();
            }
        }).show();
    }
    void edit(int pos,boolean here){
        if(a.privateMode)return;
        if(pos<0&&items.size()>=100){a.toast("Limite de 100 sites. Remova um para adicionar.");return;}
        String current=a.web.getUrl();
        if(here&&!a.controls.saveable(current)){a.toast("Abra uma página pública para salvar.");return;}
        Item old=pos>=0?items.get(pos):null;
        LinearLayout layout=new LinearLayout(a);layout.setOrientation(LinearLayout.VERTICAL);
        int px=(int)(a.dp*22);layout.setPadding(px,0,px,0);
        EditText name=new EditText(a),url=new EditText(a);
        name.setSingleLine();url.setSingleLine();name.setHint("Nome do site");url.setHint("Endereço • exemplo.com");
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(36)});
        url.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        name.setText(here?Uri.parse(current).getHost():old==null?"":old.name);
        url.setText(here?current:old==null?"":old.url);
        CheckBox letter=new CheckBox(a);letter.setText("Usar a inicial em vez do ícone do site");
        letter.setChecked(old!=null&&old.icon<0);
        layout.addView(name);layout.addView(url);layout.addView(letter);
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle(old==null?"Adicionar atalho":"Editar atalho")
            .setView(layout).setPositiveButton("Salvar",null).setNegativeButton("Cancelar",null).create();
        dialog.show();name.requestFocus();
        dialog.getButton(-1).setOnClickListener(v->{
            String n=name.getText().toString().trim().replaceAll("[\\p{Cc}\\p{Cf}]","");
            String u=url.getText().toString().trim();
            if(!u.contains("://"))u="https://"+u;
            if(n.isEmpty()){name.setError("Digite um nome");name.requestFocus();return;}
            if(!a.controls.ready||!a.controls.saveable(u)){url.setError("Verifique o endereço. Não salve links de acesso privado.");url.requestFocus();return;}
            Item next=new Item(n,u,letter.isChecked()?-1:old!=null&&u.equals(old.url)?Math.max(0,old.icon):0);
            if(pos<0)items.add(next);else items.set(pos,next);
            if(currentIcon!=null&&u.equals(iconPage))received(u,currentIcon);
            dialog.dismiss();save(pos<0?items.size():pos+1);
        });
    }
}
