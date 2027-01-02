package com.acabo.tv;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

// Pure catalog rules. A single entry may have several independently usable streams.
final class Unified {
    static final int LIVE=0, FILM=1, SERIES=2;
    static final Pattern EPISODE=Pattern.compile("(?i)(?:\\b[ST]\\s*(\\d{1,3})\\s*[EX]\\s*(\\d{1,4})|\\b(\\d{1,3})\\s*x\\s*(\\d{1,4})|\\btemporada\\s*(\\d{1,3})\\s*[-: ]*epis[oó]dio\\s*(\\d{1,4})|\\b(?:epis[oó]dio|ep\\.?)\\s*(\\d{1,4}))");
    static final Pattern QUALITY=Pattern.compile("(?i)(?:(?:\\s*[-|]\\s*|\\s+|\\s*\\[|\\s*\\()(?:FHD|UHD|FULL HD|HD|SD|4K|8K|[0-9]{3,4}[pi]|HEVC|H[.]?265|H[.]?264|DUBLADO|LEGENDADO|DUAL AUDIO)(?:\\s*[\\]\\)])?)+\\s*$");
    static final Pattern MARKS=Pattern.compile("\\p{M}+"), NON_ALNUM=Pattern.compile("[^a-z0-9]+");
    static String norm(String s){return NON_ALNUM.matcher(MARKS.matcher(Normalizer.normalize(s==null?"":s,Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT)).replaceAll(" ").trim();}
    static final Pattern SOURCE_SUFFIX=Pattern.compile("(?i)\\s*(?:\\(fonte\\s+\\d+\\)|\\[(?:not 24/7|geo-blocked)\\])\\s*$");
    static final Pattern ALT_SUFFIX=Pattern.compile("[\\s¹²³⁴⁵⁶⁷⁸⁹⁰*]+$");
    static String clean(String s){String last;do{last=s;s=SOURCE_SUFFIX.matcher(s).replaceFirst("");s=QUALITY.matcher(ALT_SUFFIX.matcher(s).replaceFirst("")).replaceFirst("").trim();}while(!last.equals(s));return s.replaceFirst("(?i)^\\s*(?:\\[?(?:FILME|MOVIE|S[ÉE]RIE|SERIES|ANIME|DORAMA)\\]?\\s*[:|–-]\\s*)","").trim();}
    static String regionName(M3u.Channel c){return norm(c.name+" "+c.id);}
    static String preferred(M3u.Channel c){
        if(c.preferredName==null)c.preferredName=identify(c);
        return c.preferredName;
    }
    static String identify(M3u.Channel c){
        String label=ChannelPolicy.label(c);
        if(label.matches("globo alternativo(?: [0-9]+)?"))return "globo nacional";
        if(label.equals("sbt alternativo"))return "sbt";
        String n=regionName(c);String origin=norm(c.group+" "+c.id);
        boolean foreign=origin.matches(".*\\b(?:portugal|eua|usa|mexico|argentina|espanha|spain|deportes)\\b.*")||ChannelPolicy.stationId(c.id).matches(".*[.](?:pt|us|mx|ar|es)$");
        // Match the main metropolitan transmission, not regional affiliates with the same state.
        if(label.matches("(?:tv |rede )?globo (?:sp|sao paulo|paulista)"))return "globo sp";
        if(label.matches("(?:tv |rede )?globo (?:rj|rio de janeiro|rio)"))return "globo rj";
        if(label.matches("(?:tv |rede )?globo (?:mg|minas|belo horizonte|bh)"))return "globo mg";
        if(label.matches("(?:tv |rede )?globo(?: nacional)?")){
            String id=norm(ChannelPolicy.stationId(c.id)).replace(" ","");
            if(id.matches("globo(?:sp|saopaulo)(?:br)?"))return "globo sp";
            if(id.matches("globo(?:rj|riodejaneiro|rio)(?:br)?"))return "globo rj";
            if(id.matches("globo(?:mg|minas|belohorizonte|bh)(?:br)?"))return "globo mg";
            return "globo nacional";
        }
        Matcher m=Pattern.compile("^spor(?:t\\s*)?tv\\s*(\\d{1,2})?$").matcher(label);
        if(m.matches()&&!foreign&&!n.contains("portugal"))return "sportv "+(m.group(1)==null?"1":m.group(1));
        if(label.matches("(?:tv )?sbt(?: nacional| network| sp| sao paulo)?"))return "sbt";
        if(label.matches("(?:tv )?(?:record|rede record|record ?tv)(?: nacional| sp| sao paulo)?"))return "record";
        if(label.matches("(?:tv )?(?:band|rede bandeirantes|bandeirantes)(?: nacional| sp| sao paulo)?"))return "band";
        Matcher espn=Pattern.compile("^(?:espn)\\s*(\\d{1,2})?(?:\\s*(?:brasil|brazil|br))?$").matcher(label);
        if(espn.matches()&&!foreign)return "espn "+(espn.group(1)==null?"1":espn.group(1));
        Matcher xs=Pattern.compile("^(?:x\\s*sports?|xports|xsports)(?:\\s*(\\d{1,2}))?(?: brasil| br)?$").matcher(label);
        if(xs.matches())return "xsports"+(xs.group(1)==null||xs.group(1).equals("1")?"":" "+xs.group(1));
        if(label.matches("premiere(?: clubes| fc)?(?: [0-9]{1,2})?")){
            Matcher p=Pattern.compile("premiere\\s*(?:clubes|fc)?\\s*(\\d{1,2})?").matcher(label);if(p.find())return "premiere "+(p.group(1)==null?"1":p.group(1));
        }
        if(label.matches("combate(?: hd| fhd| 1)?"))return "combate";
        return "";
    }
    static int priority(M3u.Channel c){
        String p=preferred(c);if(p.equals("globo sp"))return 0;if(p.equals("globo rj"))return 1;if(p.equals("globo mg"))return 2;if(p.equals("globo nacional"))return 3;
        if(p.startsWith("sportv "))return 10+number(p,1);if(p.equals("sbt"))return 40;if(p.equals("record"))return 41;if(p.equals("band"))return 42;
        if(p.startsWith("premiere "))return 50+number(p,1);if(p.startsWith("espn "))return 70+number(p,1);if(p.equals("xsports"))return 83;if(p.startsWith("xsports "))return 83+number(p,2)-1;if(p.equals("combate"))return 85;return ChannelPolicy.rank(c);
    }
    static int number(String s,int fallback){try{Matcher m=Pattern.compile("\\d+").matcher(s);return m.find()?Integer.parseInt(m.group()):fallback;}catch(Exception e){return fallback;}}
    static String liveKey(M3u.Channel c){
        String p=preferred(c);if(!p.isEmpty())return "live:"+p;
        String n=norm(clean(c.name));
        if(n.equals("cnn brasil alternativo"))n="cnn brasil";
        if(n.equals("globo news"))n="globonews";
        if(n.equals("band news"))n="bandnews";
        if(n.equals("band sports"))n="bandsports";
        String region=norm(c.group+" "+c.id);if((n.startsWith("sport tv")||n.startsWith("sportv")||n.startsWith("espn"))&&(region.matches(".*\\b(?:portugal|eua|usa|mexico|argentina|espanha|spain|deportes)\\b.*")||ChannelPolicy.stationId(c.id).matches(".*[.](?:pt|us|mx|ar|es)$")))return "live:international:"+n+":"+norm(ChannelPolicy.stationId(c.id));return "live:"+(n.isEmpty()?norm(c.id):n);
    }
    static String liveName(M3u.Channel c){String p=preferred(c);switch(p){case "globo sp":return "Globo SP";case "globo rj":return "Globo RJ";case "globo mg":return "Globo MG";case "sbt":return "SBT";case "band":return "Band";case "record":return "Record";case "globo nacional":return "Globo";case "xsports":return "X Sports";case "combate":return "Combate";default:if(p.startsWith("sportv "))return "SporTV "+p.substring(7);if(p.startsWith("premiere "))return "Premiere "+p.substring(9);if(p.startsWith("espn "))return p.equals("espn 1")?"ESPN":"ESPN "+p.substring(5);if(p.startsWith("xsports "))return "X Sports "+p.substring(8);return clean(c.name);}}
    static int kind(M3u.Channel c,int hint){
        String g=norm(c.group); 
        if(EPISODE.matcher(c.name).find())return SERIES;
        if((hint==LIVE&&(!preferred(c).isEmpty()||ChannelPolicy.reportedLinear(c)))||g.matches(".*\\b(?:canais|channels|ao vivo|live tv|noticias|news|esportes|sports|tv aberta|regional|religioso)\\b.*"))return LIVE;
        boolean series=g.matches(".*\\b(?:series|serie|seriados|tv shows|anime|animes|dorama|doramas|novelas|temporadas)\\b.*"), film=g.matches(".*\\b(?:filme|filmes|movies|vod|cinema|acervo)\\b.*");
        if(hint==LIVE){
            // Genres such as "Filmes e Séries" in linear IPTV are not VOD by themselves.
            boolean direct=false,episodic=false;for(M3u.Stream stream:c.streams){
                String url=stream.url.toLowerCase(Locale.ROOT).split("[?#]",2)[0];
                if(url.contains("/series/")||url.contains("/serie/"))episodic=true;
                if(url.matches(".*\\.(?:mp4|mkv|avi|mov|webm|m4v)$")||url.contains("/movie/")||url.contains("/vod/"))direct=true;
            }
            if(episodic)return SERIES;if(direct||g.matches(".*\\bvod\\b.*"))return series&&!film?SERIES:FILM;
            return LIVE;
        }
        if(series&&!film)return SERIES;if(film&&!series)return FILM;
        return hint;
    }
    static String facet(M3u.Channel c,int source){String g=norm(c.group+" "+c.name);if(g.matches(".*\\b(?:anime|animes)\\b.*"))return "Animes";if(source==12||g.matches(".*\\b(?:dorama|doramas|k drama|kdrama|cdrama)\\b.*"))return "Doramas";return "";}
    static String seriesTitle(M3u.Channel c){String s=clean(c.name);Matcher m=EPISODE.matcher(s);if(m.find()){String title=s.substring(0,m.start()).replaceAll("[\\s:|–-]+$","").trim();if(!title.isEmpty())return title;}return s;}
    static int[] episode(M3u.Channel c){Matcher m=EPISODE.matcher(c.name);if(!m.find())return new int[]{0,0};for(int i=1;i<=5;i+=2)if(m.group(i)!=null)return new int[]{Integer.parseInt(m.group(i)),Integer.parseInt(m.group(i+1))};return new int[]{1,Integer.parseInt(m.group(7))};}
    static String year(M3u.Channel c){if(c.year.matches("(?:19|20)\\d{2}"))return c.year;Matcher m=Pattern.compile("\\(((?:19|20)\\d{2})\\)\\s*$").matcher(clean(c.name));return m.find()?m.group(1):"";}
    static String titleKey(String title){return norm(title.replaceFirst("\\s*\\((?:19|20)\\d{2}\\)\\s*$",""));}
    static String seriesKey(M3u.Channel c){return titleKey(seriesTitle(c));}
    static String contentKey(M3u.Channel c,int kind){if(kind==LIVE)return liveKey(c);if(kind==FILM)return "film:"+titleKey(clean(c.name))+":"+year(c);int[] ep=episode(c);return "series:"+seriesKey(c)+":"+ep[0]+":"+ep[1]+(ep[1]==0?":"+norm(clean(c.name)):"");}
    static String uuid(String s){return UUID.nameUUIDFromBytes(s.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();}
    static String legacyKey(int i,M3u.Channel c){return i+"."+uuid(c.name+"|"+c.id);}
    static class Entry {
        final int index,kind,rank,season,episodeNo; final String sortName; final String key,groupKey; String facet; M3u.Channel channel;
        Set<String> legacy; boolean borrowed;
        Entry(int i,int k,M3u.Channel c,String id){index=i;kind=k;rank=k==LIVE?priority(c):1000;int[] ep=k==SERIES?episode(c):new int[]{0,0};season=ep[0];episodeNo=ep[1];sortName=norm(clean(c.name));key="u."+uuid(id);groupKey=k==SERIES?seriesKey(c):key;facet=facet(c,i);borrowed=k!=LIVE&&clean(c.name).equals(c.name)&&year(c).equals(c.year);
            channel=borrowed?c:copy(c,k,i);legacy=Collections.singleton(legacyKey(i,c));}
    }
    static M3u.Channel copy(M3u.Channel c,int k,int index){
        M3u.Channel r=new M3u.Channel(c.id,k==LIVE?liveName(c):clean(c.name),k==LIVE?ChannelPolicy.group(c):c.group,c.logo);
        r.synopsis=c.synopsis;r.year=year(c);r.rating=c.rating;r.language=c.language;r.country=c.country;for(M3u.Stream stream:c.streams)if(k!=LIVE||ChannelPolicy.include(index,stream.url))r.streams.add(prefer(stream,c,index,k));return r;
    }
    static M3u.Stream prefer(M3u.Stream s,M3u.Channel c,int index,int kind){int rank=kind==LIVE?Math.min(s.preference,ChannelPolicy.sourceRank(index,c)+ChannelPolicy.qualityPenalty(c.name)):s.preference;return rank==s.preference?s:new M3u.Stream(s.url,s.headers,rank);}
    static void merge(Entry e,M3u.Channel src,int index){
        if(e.borrowed){e.channel=copy(e.channel,e.kind,e.index);e.borrowed=false;}
        if(!(e.legacy instanceof LinkedHashSet))e.legacy=new LinkedHashSet<>(e.legacy);
        e.legacy.add(legacyKey(index,src)); if(e.facet.isEmpty())e.facet=facet(src,index); M3u.Channel c=e.channel;
        if(c.logo.isEmpty()&&!src.logo.isEmpty()){M3u.Channel replacement=new M3u.Channel(c.id,c.name,c.group,src.logo);replacement.synopsis=c.synopsis;replacement.year=c.year;replacement.rating=c.rating;replacement.language=c.language;replacement.country=c.country;replacement.streams.addAll(c.streams);e.channel=c=replacement;}
        if(c.synopsis.isEmpty())c.synopsis=src.synopsis;if(c.year.isEmpty())c.year=year(src);if(c.rating.isEmpty())c.rating=src.rating;
        for(M3u.Stream raw:src.streams){if(e.kind==LIVE&&!ChannelPolicy.include(index,raw.url))continue;M3u.Stream s=prefer(raw,src,index,e.kind);boolean exists=false;for(int i=0;i<c.streams.size();i++){M3u.Stream x=c.streams.get(i);if(x.url.equals(s.url)&&x.headers.equals(s.headers)){if(s.preference<x.preference)c.streams.set(i,s);exists=true;break;}}if(!exists)c.streams.add(s);}
    }
    static final class Source {
        final int index,hint;final List<M3u.Channel> channels;Source(int index,int hint,List<M3u.Channel> list){this.index=index;this.hint=hint;channels=list;}
    }
    static List<Entry> combine(Collection<Source> sources){return combine(sources,true);}
    static List<Entry> combine(Collection<Source> sources,boolean includeVod){
        LinkedHashMap<String,Entry> entries=new LinkedHashMap<>();
        Map<String,String> filmYears=new HashMap<>();IdentityHashMap<M3u.Channel,Integer> kinds=new IdentityHashMap<>();
        for(Source source:sources)for(M3u.Channel c:source.channels){int k=kind(c,source.hint);if(k==LIVE&&!ChannelPolicy.allowed(c)||k!=LIVE&&!includeVod)continue;kinds.put(c,k);if(k==FILM&&!year(c).isEmpty())filmYears.merge(titleKey(clean(c.name)),year(c),(a,b)->a.equals(b)?a:"");}
        for(Source source:sources)for(M3u.Channel c:source.channels){if(c.streams.isEmpty()||!kinds.containsKey(c))continue;int kind=kinds.get(c);String key=contentKey(c,kind);if(kind==FILM&&year(c).isEmpty()){String known=filmYears.get(titleKey(clean(c.name)));if(known!=null&&!known.isEmpty())key="film:"+titleKey(clean(c.name))+":"+known;}if(key.isEmpty())continue;
            Entry existing=entries.get(key);
            
            
            if(existing==null)entries.put(key,new Entry(source.index,kind,c,key));else merge(existing,c,source.index);
        }
        ArrayList<Entry> res=new ArrayList<>(entries.values());res.removeIf(e->e.channel.streams.isEmpty());for(Entry e:res)if(e.kind==LIVE)e.channel.streams.sort(Comparator.comparingInt(x->x.preference));res.sort((a,b)->{
            int k=Integer.compare(a.kind,b.kind);if(k!=0)return k;
            if(a.kind==LIVE){k=Integer.compare(a.rank,b.rank);if(k!=0)return k;}
            if(a.kind==SERIES){k=a.groupKey.compareTo(b.groupKey);if(k!=0)return k;k=Integer.compare(a.season,b.season);if(k!=0)return k;k=Integer.compare(a.episodeNo,b.episodeNo);if(k!=0)return k;}
            return a.sortName.compareTo(b.sortName);
        });return res;
    }
    static List<M3u.Channel> liveChannels(List<Entry> all){List<M3u.Channel> res=new ArrayList<>();for(Entry entry:all)if(entry.kind==LIVE)res.add(entry.channel);return res;}
}
