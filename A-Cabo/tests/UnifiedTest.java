package com.acabo.tv;
import java.util.*;
import java.io.*;
public final class UnifiedTest {
 static void check(boolean condition,String text){if(!condition)throw new AssertionError(text);}
 static List<M3u.Channel> source(String... values)throws Exception{StringBuilder p=new StringBuilder("#EXTM3U\n");for(String value:values)p.append(value).append('\n');return M3u.parse(new StringReader(p.toString()),"https://example.invalid/playlist.m3u");}
 static String ch(String name,String group,String file){return "#EXTINF:-1 group-title=\""+group+"\","+name+"\nhttps://example.invalid/"+file;}
 public static void main(String[] args)throws Exception{
  List<M3u.Channel> liveA=source(ch("Globo Minas HD","Abertos","a.m3u8"),ch("Globo RJ FHD","Abertos","b.m3u8"),ch("Combate","Esportes","c.m3u8"),ch("Band","Abertos","d.m3u8"),ch("SporTV 2","Esportes","e.m3u8"),ch("TNT","Filmes e Séries","f.m3u8"),ch("Globo São Paulo HD","Abertos","g.m3u8"));
  List<M3u.Channel> liveB=source(ch("Globo SP FHD","TV aberta","h.m3u8"),ch("SBT","Abertos","i.m3u8"),ch("SporTV","Esportes","j.m3u8"),ch("Premiere 2","Esportes","k.m3u8"),ch("Premiere","Esportes","l.m3u8"),ch("SBT Rio","Abertos","m.m3u8"),ch("Band News","Notícias","n.m3u8"),ch("Record TV HD","Abertos","record.m3u8"),ch("Record News","Notícias","rnews.m3u8"),ch("Record SP HD ¹","Abertos","record2.m3u8"),ch("ESPN Brasil HD","Esportes","espn.m3u8"),ch("ESPN HD ¹","Esportes","espn1.m3u8"),ch("ESPN 2 FHD","Esportes","espn2.m3u8"),ch("ESPN Deportes","Esportes","espnd.m3u8"),ch("X Sports HD","Esportes","xs.m3u8"),ch("Xports FHD*","Esportes","xs2.m3u8"),ch("Globo RJ Alto Litoral HD","Abertos","altolitoral.m3u8"),ch("Globo EPTV Sul de Minas HD","Abertos","eptv.m3u8"),ch("SBT FHD ²","Abertos","sbt2.m3u8"));
  List<M3u.Channel> filmsA=source(ch("O Teste (2020) HD","Aventura","movie/a.mp4"),ch("O Teste (2023)","Aventura","movie/b.mp4"),ch("Outro Filme","Drama","movie/c.mp4"));
  List<M3u.Channel> filmsB=source(ch("O Teste (2020) FHD","Aventura","movie/d.mp4"),ch("Outro Filme HD","Drama","movie/e.mp4"),ch("Mais Um","Drama","movie/f.mp4"));
  List<M3u.Channel> seriesA=source(ch("A Série S02 E03 HD","Drama","series/3.mp4"),ch("A Série S01 E02","Drama","series/2.mp4"),ch("Desenho S01E01","Animes","series/anime.mp4"));
  List<M3u.Channel> seriesB=source(ch("A Série 1x02 FHD","Drama","series/2b.mp4"),ch("A Série S01E01","Drama","series/1.mp4"),ch("Um Dorama T01E01","Doramas","series/dorama.mp4"));
  List<Unified.Entry> all=Unified.combine(Arrays.asList(new Unified.Source(0,0,liveA),new Unified.Source(1,0,liveB),new Unified.Source(8,1,filmsA),new Unified.Source(13,1,filmsB),new Unified.Source(9,2,seriesA),new Unified.Source(12,2,seriesB)));
  List<M3u.Channel> live=Unified.liveChannels(all);
  String[] order={"Globo SP","Globo RJ","Globo MG","SporTV 1","SporTV 2","SBT","Record","Band","Premiere 1","Premiere 2","ESPN","ESPN 2","X Sports","Combate"};
  for(int n=0;n<order.length;n++)check(live.get(n).name.equals(order[n]),"priority "+n+" expected "+order[n]+" got "+live.get(n).name);
  check(live.get(0).streams.size()==2,"merge regional fallback");
  for(String name:Arrays.asList("Record","ESPN","X Sports"))check(live.stream().anyMatch(x->x.name.equals(name)&&x.streams.size()==2),"alternative "+name);
  check(live.stream().anyMatch(x->x.name.equals("SBT")&&x.streams.size()==2),"SBT numbered alternative");
  check(live.stream().anyMatch(x->x.name.equals("Globo RJ Alto Litoral"))&&live.stream().anyMatch(x->x.name.equals("Globo EPTV Sul de Minas")),"regional affiliates separate");
  check(live.stream().anyMatch(x->x.name.equals("Record News")),"Record News is distinct");
  check(live.stream().anyMatch(x->x.name.equals("ESPN Deportes")),"international ESPN separate");
  check(live.stream().anyMatch(x->x.name.equals("TNT")),"linear movie channel remains live");
  check(live.stream().anyMatch(x->x.name.equals("SBT Rio")),"regional SBT stays separate");
  List<Unified.Entry> f=new ArrayList<>(),s=new ArrayList<>();for(Unified.Entry e:all){if(e.kind==1)f.add(e);if(e.kind==2)s.add(e);}
  check(f.size()==4,"film dedup and distinct years "+f.size());
  check(f.stream().anyMatch(e->e.channel.name.startsWith("Outro Filme")&&e.channel.streams.size()==2),"film fallback");
  List<Unified.Entry> same=new ArrayList<>();for(Unified.Entry e:s)if(e.groupKey.equals("a serie"))same.add(e);
  check(same.size()==3,"episodes grouped and deduped "+same.size());check(Unified.episode(same.get(0).channel)[1]==1,"chronological episode order");check(same.get(1).channel.streams.size()==2,"episode stream fallback");
  check(s.stream().anyMatch(e->e.facet.equals("Animes")),"anime classification");check(s.stream().anyMatch(e->e.facet.equals("Doramas")),"dorama classification");
  check(Unified.kind(source(ch("Drama S01E01","Outros","video.m3u8")).get(0),0)==2,"mixed playlist episode");
  M3u.Channel pt=new M3u.Channel("SportTV1.pt","Sport TV 1","Portugal","");M3u.Channel br=new M3u.Channel("SporTV.br","SporTV 1","Esportes","");
  check(!Unified.liveKey(pt).equals(Unified.liveKey(br)),"Portuguese Sport TV distinct from Brazilian SporTV");
  System.out.println("PASS: unified catalog, dedup, episodes, groups and priority");
 }
}
