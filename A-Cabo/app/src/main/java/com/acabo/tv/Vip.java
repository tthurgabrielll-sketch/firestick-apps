package com.acabo.tv;

import android.app.AlertDialog;
import java.io.*;
import java.net.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

// Data-only reader for TVBox live indexes and AppleCMS JSON catalogs.
final class Vip {
    static final String PATH="Extras/vip.json";
    static final String[] LIVE={"http://118.89.172.248:8025/jar/zb.php",
        "https://cdn.jsdelivr.net/gh/Guovin/iptv-api@gd/output/result.m3u",
        "http://62.210.89.250:24696/?list=txt"};
    static final String[] API={"http://ffzy5.tv/api.php/provide/vod",
        "https://api.dyttcj.com/api.php/provide/vod","https://api.juliang.live/api.php/provide/vod"};
    static String get(String url)throws IOException {
        HttpURLConnection c=Catalog.connect(url);
        c.setConnectTimeout(6000);c.setReadTimeout(10000);
        try {
            if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
            return new String(Catalog.read(c.getInputStream(),Catalog.MAX_BYTES),StandardCharsets.UTF_8)
                .replace("\uFEFF","").trim();
        }finally{c.disconnect();}
    }
    static String clean(String s){return s.replace('"',' ').replace('\r',' ').replace('\n',' ').trim();}
    static String playlist(String s,String base)throws IOException {
        if(s.startsWith("#EXTM3U")||s.startsWith("#EXTINF:")){
            StringBuilder out=new StringBuilder("#EXTM3U\n");
            try(BufferedReader reader=new BufferedReader(new StringReader(s))){
                String line;
                while((line=reader.readLine())!=null){
                    line=line.trim();
                    if(line.startsWith("#EXTM3U")||line.isEmpty())continue;
                    if(!line.startsWith("#")&&!line.contains("://"))line=new URL(new URL(base),line).toString();
                    out.append(line).append('\n');
                }
            }
            return out.toString();
        }
        StringBuilder out=new StringBuilder("#EXTM3U\n");
        String group="Ao vivo";
        try(BufferedReader reader=new BufferedReader(new StringReader(s))){
            String line;
            while((line=reader.readLine())!=null){
                int sep=line.indexOf(',');
                if(sep<1)continue;
                String name=clean(line.substring(0,sep)),value=line.substring(sep+1).trim();
                if(value.equalsIgnoreCase("#genre#")){group=name;continue;}
                for(String part:value.split("#(?=(?:https?|rtsp)://)")){
                    String link=part.split("\\$",2)[0].trim();
                    if(link.startsWith("https://")||link.startsWith("http://")||link.startsWith("rtsp://"))
                        out.append("#EXTINF:-1 group-title=\"").append(group).append("\",").append(name).append('\n').append(link).append('\n');
                }
            }
        }
        if(out.length()<=8)throw new IOException("Formato de lista indisponível");
        return out.toString();
    }
    final MainActivity a;
    Vip(MainActivity a){this.a=a;}
    interface Request { Runnable load() throws Exception; }
    void fetch(Request request){
        final int g=++a.generation;
        a.status.setText("Consultando catálogo VIP…");
        a.io.submit(()->{
            Runnable result;
            try{result=request.load();}
            catch(Exception e){result=()->a.status.setText("Fonte indisponível ou formato incompatível • tente outra fonte");}
            Runnable next=result;
            a.ui.post(()->{if(!a.destroyed&&!a.background&&g==a.generation){a.status.setText("VIP • escolha uma fonte");next.run();}});
        });
    }
    void menu(){
        fetch(()->{
            JSONObject config=new JSONObject(get(Catalog.source(PATH)));
            List<String> names=new ArrayList<>();List<Runnable> choices=new ArrayList<>();
            for(String key:new String[]{"lives","sites"}){
                JSONArray list=config.optJSONArray(key);if(list==null)continue;
                for(int i=0;i<list.length()&&i<500;i++){
                    JSONObject o=list.optJSONObject(i);if(o==null)continue;
                    String label=o.optString("name","VIP"),url=o.optString("url",""),api=o.optString("api","");
                    int index=Arrays.asList(LIVE).indexOf(url);
                    if(key.equals("lives")&&index>=0){
                        names.add("Ao vivo • "+label);
                        choices.add(()->a.choosePath("VIP/"+index+".m3u"));
                    }else if(Arrays.asList(API).contains(api)){
                        names.add("Filmes e séries • "+label);
                        choices.add(()->page(api,label,1));
                    }else{
                        names.add(label+" • requer extensão");
                        choices.add(()->new AlertDialog.Builder(a).setTitle(label)
                            .setMessage("Esta entrada exige um serviço ou plugin externo sem lista direta compatível.")
                            .setPositiveButton("Voltar",(d,w)->menu()).show());
                    }
                }
            }
            return ()->new AlertDialog.Builder(a).setTitle("VIP • TV e catálogos")
                .setItems(names.toArray(new String[0]),(d,w)->choices.get(w).run()).show();
        });
    }
    void page(String api,String label,int page){
        fetch(()->{
            JSONObject root=new JSONObject(get(api+"?ac=detail&pg="+page));
            JSONArray list=root.getJSONArray("list");
            List<M3u.Channel> channels=new ArrayList<>();
            for(int i=0;i<list.length();i++){
                JSONObject video=list.optJSONObject(i);if(video==null)continue;
                String title=video.optString("vod_name","Vídeo");
                Map<String,M3u.Channel> episodes=new LinkedHashMap<>();
                for(String source:video.optString("vod_play_url","").split("\\$\\$\\$")){
                    for(String item:source.split("#")){
                        String[] pair=item.split("\\$",2);String url=pair[pair.length-1].trim();
                        if(!url.matches("(?i)https?://[^\\s]+\\.(m3u8|mp4|mkv|ts|webm|mpd)([?#].*)?"))continue;
                        String episode=pair.length==2?pair[0]:"";
                        M3u.Channel ch=episodes.get(episode);
                        if(ch==null){ch=new M3u.Channel("",title+" "+episode,label,"");episodes.put(episode,ch);}
                        ch.streams.add(new M3u.Stream(url,Collections.emptyMap()));
                    }
                }
                channels.addAll(episodes.values());
            }
            List<String> titles=new ArrayList<>();
            for(M3u.Channel c:channels)titles.add(c.name);
            int count=titles.size();
            if(page<root.optInt("pagecount",page))titles.add("Próxima página →");
            if(page>1)titles.add("← Página anterior");
            return ()->new AlertDialog.Builder(a).setTitle(label+" • "+page+(count==0?" • sem links diretos":""))
                .setItems(titles.toArray(new String[0]),(d,w)->{
                    if(w>=count){page(api,label,page+(titles.get(w).startsWith("Próxima")?1:-1));return;}
                    a.section="channels";a.favoriteMode=false;a.group="Todos";a.search.setText("");
                    a.selectedPath=PATH;a.all=channels;a.renderGroups();a.renderChannels();a.rows.setSelection(w);a.openPlayer(w);
                }).setNegativeButton("Fontes",(d,w)->menu()).show();
        });
    }
}
