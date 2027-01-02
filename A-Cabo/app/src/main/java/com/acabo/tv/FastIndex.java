package com.acabo.tv;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;

// Private, versioned disk index. No network or artwork required to open cached catalogue.
final class FastIndex {
 static final int MAGIC=0x41434226, MAX_ITEMS=120000,MAX_BYTES=32*1024*1024;
 final File file;
 FastIndex(File cache){this(cache,"unified-v26.bin.gz");}
 FastIndex(File cache,String name){file=new File(cache,name);}
 static void put(DataOutputStream out,String s)throws IOException{byte[] b=(s==null?"":s).getBytes(StandardCharsets.UTF_8);if(b.length>262144)throw new IOException("metadata too long");out.writeInt(b.length);out.write(b);}
 static String get(DataInputStream in)throws IOException{int n=in.readInt();if(n<0||n>262144)throw new IOException("invalid metadata length");byte[] b=new byte[n];in.readFully(b);return new String(b,StandardCharsets.UTF_8);}
 List<Lounge.Item> read(){
  if(!file.exists()||file.length()>MAX_BYTES||System.currentTimeMillis()-file.lastModified()>7*86400000L)return Collections.emptyList();
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(new FileInputStream(file))))){
   if(in.readInt()!=MAGIC)throw new IOException("index version");int n=in.readInt();if(n<0||n>MAX_ITEMS)throw new IOException("index count");
   List<Lounge.Item> list=new ArrayList<>(n);
   for(int i=0;i<n;i++){int src=in.readInt(),kind=in.readInt();if(src<0||src>=Catalog.PICKS.length||kind<0||kind>2)throw new IOException("index source");
    String key=get(in),series=get(in),facet=get(in);M3u.Channel c=new M3u.Channel(get(in),get(in),get(in),get(in));c.year=get(in);c.rating=get(in);c.synopsis=get(in);c.language=get(in);c.country=get(in);
    int streamCount=in.readInt();if(streamCount<1||streamCount>128)throw new IOException("index streams");for(int s=0;s<streamCount;s++){String url=get(in);int preference=in.readInt();int h=in.readInt();if(h<0||h>64)throw new IOException("index headers");Map<String,String> headers=new LinkedHashMap<>();for(int k=0;k<h;k++)headers.put(get(in),get(in));c.streams.add(new M3u.Stream(url,headers,preference));}
    int aliases=in.readInt();if(aliases<0||aliases>128)throw new IOException("index aliases");Set<String> legacy=aliases==1?Collections.singleton(get(in)):new LinkedHashSet<>();if(aliases!=1)for(int k=0;k<aliases;k++)legacy.add(get(in));list.add(new Lounge.Item(src,kind,c,key,series,facet,legacy));
   }return list;
  }catch(Exception ignored){return Collections.emptyList();}
 }
 void write(List<Lounge.Item> list){
  if(list.isEmpty()||list.size()>MAX_ITEMS)return;File temp=new File(file.getParentFile(),file.getName()+".tmp");
  try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(new FileOutputStream(temp))))){
   out.writeInt(MAGIC);out.writeInt(list.size());for(Lounge.Item i:list){out.writeInt(i.index);out.writeInt(i.kind);put(out,i.key);put(out,i.groupKey);put(out,i.facet);M3u.Channel c=i.c;
    for(String s:new String[]{c.id,c.name,c.group,c.logo,c.year,c.rating,c.synopsis,c.language,c.country})put(out,s);
    int count=Math.min(128,c.streams.size());out.writeInt(count);for(int k=0;k<count;k++){M3u.Stream s=c.streams.get(k);put(out,s.url);out.writeInt(s.preference);out.writeInt(Math.min(64,s.headers.size()));int h=0;for(Map.Entry<String,String> v:s.headers.entrySet()){if(h++>=64)break;put(out,v.getKey());put(out,v.getValue());}}
    out.writeInt(Math.min(128,i.legacy.size()));int k=0;for(String alias:i.legacy){if(k++>=128)break;put(out,alias);}
   }
  }catch(Exception e){temp.delete();return;}
  if(temp.length()<=MAX_BYTES&&!temp.renameTo(file))temp.delete();else if(temp.length()>MAX_BYTES)temp.delete();
 }
}
