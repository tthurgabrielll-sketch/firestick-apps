package com.acabo.tv;

import java.io.*;
import java.net.URI;
import java.util.*;
import java.util.regex.*;

public final class M3u {
    static final Pattern VOD_LIST=Pattern.compile(".*(?:/filmes(?:-hd)?|/series(?:-hd)?|/dorama)\\.m3u(?:[?#].*)?$"), EPISODE_LABEL=Pattern.compile("(?i).*(?:S\\d+\\s*E\\d+|\\d+x\\d+|epis[oó]dio\\s*\\d+).*");
    static final Pattern ATTR = Pattern.compile("([\\w-]+)\\s*=\\s*\"([^\"]*)\"|([\\w-]+)\\s*=\\s*([^\\s,]+)");
    public static final class Stream {
        public final String url; public final Map<String,String> headers; final int preference;
        Stream(String url, Map<String,String> headers) {
            this(url,headers,100);
        }
        Stream(String url,Map<String,String> headers,int preference){this.url=url;this.headers=headers.isEmpty()?Collections.emptyMap():Collections.unmodifiableMap(new LinkedHashMap<>(headers));this.preference=preference;
        }
    }
    public static final class Channel {
        public final String id, name, group, logo; String normalizedLabel,preferredName; public String synopsis="",year="",rating="",language="",country="";
        public final List<Stream> streams=new ArrayList<>(1);
        Channel(String id,String name,String group,String logo) {
            this.id=id; this.name=name; this.group=group; this.logo=logo;
        }
    }
    public static List<Channel> parse(Reader reader,String base) throws IOException {return parse(reader,base,c->true);}
    static List<Channel> parse(Reader reader,String base,java.util.function.Predicate<Channel> keep) throws IOException {
        BufferedReader br=new BufferedReader(reader);
        LinkedHashMap<String,Channel> channels=new LinkedHashMap<>();
        String line,name="",id="",group="",logo="";
        String lowerBase=base==null?"":base.toLowerCase(Locale.ROOT);boolean vodList=VOD_LIST.matcher(lowerBase).matches();
        Map<String,String> headers=new LinkedHashMap<>();
        String synopsis="",year="",rating="",language="",country="";boolean info=false,radio=false;
        while((line=br.readLine())!=null){
            line=line.replace("\uFEFF","").trim();
            if(line.isEmpty()) continue;
            if(line.startsWith("#EXTINF:")){
                int c=commaOutsideQuotes(line);
                String tags=c<0?line:line.substring(0,c);
                Map<String,String> a=new HashMap<>();
                Matcher m=ATTR.matcher(tags);
                while(m.find())a.put(m.group(1)!=null?m.group(1).toLowerCase(Locale.ROOT):m.group(3).toLowerCase(Locale.ROOT),m.group(2)!=null?m.group(2):m.group(4));
                name=c<0?"":line.substring(c+1).trim(); id=a.getOrDefault("tvg-id","");
                if(name.isEmpty()) name=a.getOrDefault("tvg-name",id);
                radio="radio".equalsIgnoreCase(a.get("tvg-type"))||"true".equalsIgnoreCase(a.get("radio"))||"1".equals(a.get("radio"));
                group=a.getOrDefault("group-title","Outros"); logo=a.getOrDefault("tvg-logo","");
                synopsis=a.getOrDefault("description",a.getOrDefault("tvg-description",a.getOrDefault("plot","")));
                year=a.getOrDefault("year",a.getOrDefault("tvg-year",""));rating=a.getOrDefault("rating","");language=a.getOrDefault("tvg-language",a.getOrDefault("language",""));country=a.getOrDefault("tvg-country",a.getOrDefault("country",""));headers.clear(); info=true; continue;
            }
            if(line.startsWith("#EXTGRP:")){ group=line.substring(8).trim(); continue; }
            if(line.startsWith("#EXTVLCOPT:")){
                int eq=line.indexOf('=');
                if(eq>0){
                    String key=line.substring(11,eq).toLowerCase(Locale.ROOT);
                    String val=line.substring(eq+1).trim();
                    if(key.equals("http-user-agent")) header(headers,"User-Agent",val);
                    if(key.equals("http-referrer")||key.equals("http-referer")) header(headers,"Referer",val);
                    if(key.equals("http-origin")) header(headers,"Origin",val);
                }
                continue;
            }
            if(line.startsWith("#")) continue;
            // Orphan lines and missing names cannot be shown as channel names (may contain tokens).
            if(!info||radio||name.trim().isEmpty()){info=false;headers.clear();continue;}
            String url=line;
            int pipe=url.indexOf('|');
            if(pipe>0) {
                for(String part:url.substring(pipe+1).split("&")) {
                    int eq=part.indexOf('=');
                    if(eq>0){
                        String k=part.substring(0,eq).toLowerCase(Locale.ROOT);
                        String v=part.substring(eq+1);
                        try {v=java.net.URLDecoder.decode(v,"UTF-8");}catch(Exception ignored){}
                        if(k.equals("user-agent"))header(headers,"User-Agent",v);
                        if(k.equals("referer")||k.equals("referrer"))header(headers,"Referer",v);
                        if(k.equals("origin"))header(headers,"Origin",v);
                    }
                }
                url=url.substring(0,pipe);
            }
            try {
                URI u=new URI(url);
                if(!u.isAbsolute()&&base!=null)u=new URI(base).resolve(u);
                String scheme=u.getScheme();
                if(scheme==null||!(scheme.equalsIgnoreCase("http")||scheme.equalsIgnoreCase("https")||scheme.equalsIgnoreCase("rtsp"))||u.getHost()==null){info=false;headers.clear();continue;}
                url=u.toString();
                if(u.getRawFragment()!=null)url=url.substring(0,url.indexOf('#'));
            }catch(Exception e){info=false;headers.clear();continue;}
            String label=name;

            boolean vod=vodList||EPISODE_LABEL.matcher(label).matches();
            String key=vod?label.toLowerCase(Locale.ROOT)+"|"+group.toLowerCase(Locale.ROOT):id.isEmpty()?label.toLowerCase(Locale.ROOT)+"|"+group.toLowerCase(Locale.ROOT):id.toLowerCase(Locale.ROOT)+"|"+label.toLowerCase(Locale.ROOT);
            Channel ch=channels.get(key);boolean newChannel=ch==null;
            if(ch==null){ch=new Channel(id,label,group.isEmpty()?"Outros":group,logo);if(info){ch.synopsis=synopsis;ch.year=year;ch.rating=rating;ch.language=language;ch.country=country;}}
            boolean duplicate=false;for(Stream s:ch.streams)if(s.url.equals(url)&&s.headers.equals(headers)){duplicate=true;break;}
            if(!duplicate)ch.streams.add(new Stream(url,headers));if(newChannel&&keep.test(ch))channels.put(key,ch);
            info=false; name="";id="";group="";logo="";headers.clear();
        }
        return new ArrayList<>(channels.values());
    }
    static void header(Map<String,String> headers,String key,String value){if(!value.isEmpty()&&!value.contains("\n")&&!value.contains("\r"))headers.put(key,value);}
    static int commaOutsideQuotes(String s){boolean q=false;for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c=='"')q=!q;else if(c==','&&!q)return i;}return -1;}
}
