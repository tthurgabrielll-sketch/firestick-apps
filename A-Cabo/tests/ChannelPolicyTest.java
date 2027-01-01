package com.acabo.tv;
import java.util.*;
import java.io.*;
public final class ChannelPolicyTest {
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static M3u.Channel ch(String id,String name,String group,String language,String country,String url)throws Exception{
  String s="#EXTM3U\n#EXTINF:-1 tvg-id=\""+id+"\" group-title=\""+group+"\" tvg-language=\""+language+"\" tvg-country=\""+country+"\","+name+"\nhttps://example.invalid/"+url+"\n";
  return M3u.parse(new StringReader(s),"https://example.invalid/list.m3u").get(0);
 }
 public static void main(String[] args)throws Exception{
  M3u.Channel bad=ch("GloboSaoPaulo.br","Globo SP HD","Abertos","","BR","other.m3u8"),direct=ch("GloboSaoPaulo.br","Globo São Paulo Full HD","Abertos","Portuguese","BR","direct.m3u8");
  M3u.Channel culture=ch("Cultura.br","Cultura FAST","Abertos","Portuguese","BR","cultura.m3u8");
  M3u.Channel tennis=ch("TennisChannel.us","Tennis Channel","Sports","English","US","tennis.m3u8");
  M3u.Channel espn=ch("ESPN.mx","ESPN Deportes","Sports","Spanish","MX","espn.m3u8");
  M3u.Channel chinese=ch("CCTV.cn","CCTV 1","China","Chinese","CN","china.m3u8");
  M3u.Channel russian=ch("Russia.ru","Первый канал","Russia","","","ru.m3u8");
  M3u.Channel german=ch("ZDF.de","ZDF","General","","","de.m3u8");
  M3u.Channel regional=ch("Regional.br","TV Regional MG","Abertos","","BR","local.m3u8");
  M3u.Channel mixed=ch("English.de","English News","News","English","DE","eng.m3u8");
  M3u.Channel unknown=ch("","Milan TV","Sports","","IT","milan.m3u8");
  M3u.Channel discovery=ch("Discovery.br","Discovery HD","Cinema","","BR","discovery.m3u8");
  M3u.Channel film=ch("","Filme Exemplo (2024)","Drama","German","DE","movie/one.mp4");
  List<Unified.Source> src=Arrays.asList(new Unified.Source(0,0,Arrays.asList(bad,chinese,russian,german,mixed)),new Unified.Source(17,0,Arrays.asList(direct,regional)),new Unified.Source(1,0,Arrays.asList(culture)),new Unified.Source(18,0,Arrays.asList(tennis,espn,unknown)),new Unified.Source(19,0,Arrays.asList(discovery)),new Unified.Source(8,1,Arrays.asList(film)));
  List<Unified.Entry> live=Unified.combine(src,false);List<M3u.Channel> channels=Unified.liveChannels(live);
  check(channels.size()==8,"filter and known-language override: "+channels.size());
  check(channels.get(0).name.equals("Globo SP")&&channels.get(0).streams.get(0).url.endsWith("direct.m3u8"),"user-confirmed direct list priority");
  check(channels.stream().noneMatch(c->c.id.endsWith(".cn")||c.id.endsWith(".ru")||c.id.equals("ZDF.de")),"foreign exclusion");
  check(channels.stream().anyMatch(c->c.name.equals("Milan TV")),"reported sports channel with ambiguous language");
  check(channels.stream().anyMatch(c->c.name.equals("TV Regional MG")),"regional retained");
  check(Unified.combine(src,true).stream().anyMatch(e->e.kind==Unified.FILM),"VOD never removed by language rule");
  check(ChannelPolicy.rank(culture)<1000&&ChannelPolicy.rank(discovery)<1000&&ChannelPolicy.rank(tennis)<1000,"user priority names");
  // Large synthetic catalog; only live materialized in the startup index.
  List<M3u.Channel> big=new ArrayList<>();for(int i=0;i<10000;i++){M3u.Channel c=new M3u.Channel("","Filme "+i,"Drama","");c.streams.add(new M3u.Stream("https://example.invalid/movie/"+i+".mp4",Collections.emptyMap()));big.add(c);}
  check(Unified.combine(Collections.singletonList(new Unified.Source(8,1,big)),false).isEmpty(),"defer 10,000 VOD titles");
  System.out.println("PASS: language filtering, reported source priorities, regional, lazy VOD and large fixture");
 }
}
