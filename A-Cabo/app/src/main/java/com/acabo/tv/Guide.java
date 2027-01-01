package com.acabo.tv;
import android.app.*;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.net.*;
import java.io.*;
import java.text.*;
import org.xmlpull.v1.XmlPullParser;

// Lê XMLTV em fluxo e conserva somente a janela de duas horas.
final class Guide{
 static final class Slot{long start,end;String title;Slot(long s,long e,String t){start=s;end=e;title=t;}}
 final MainActivity a;final List<M3u.Channel> channels;final String path;final long now=System.currentTimeMillis(),end=now+7200000;
 final Map<String,List<Slot>> shows=new HashMap<>();
 Guide(MainActivity m){a=m;channels=m.visible;path=m.selectedPath;}
 String id(String s){return s.toLowerCase(Locale.ROOT).split("@",-1)[0];}
 void open(){
    if(channels.isEmpty()){Toast.makeText(a,"Selecione uma lista de canais",0).show();return;}
    AlertDialog dialog=new AlertDialog.Builder(a).setTitle("Guia   ·   "+clock(now)+"   —   "+clock(end)).setMessage("Buscando programação…").setNegativeButton("Cancelar",null).show();
    a.directory.submit(()->{
      try{read();}catch(Exception ignored){}
      a.ui.post(()->{if(a.destroyed||!dialog.isShowing())return;dialog.dismiss();if(a.visible==channels)show();});
    });
 }
 String clock(long t){return new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(t));}
 void read()throws Exception{
    String url=path.equals(Catalog.PICKS[7])?"https://dearbulut.github.io/iptv/epg/guide.xml.gz":path.equals(Catalog.PICKS[15])?"https://raw.githubusercontent.com/rmf191084-byte/lista-iptv-brasil-gratuita/main/epg.xml.gz":"https://raw.githubusercontent.com/0uand/iptv-mundial/main/epg/guide.xml.gz";
    Set<String> keys=new HashSet<>();for(M3u.Channel c:channels)if(!c.id.isEmpty())keys.add(id(c.id));
    HttpURLConnection h=Catalog.connect(url);
    try(InputStream in=new GZIPInputStream(h.getInputStream())){
      XmlPullParser p=android.util.Xml.newPullParser();p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);p.setInput(in,"UTF-8");
      SimpleDateFormat fmt=new SimpleDateFormat("yyyyMMddHHmmss Z",Locale.US);int count=0;
      while(p.next()!=XmlPullParser.END_DOCUMENT&&++count<2500000&&System.currentTimeMillis()-now<30000){
        if(p.getEventType()!=XmlPullParser.START_TAG||!"programme".equals(p.getName()))continue;
        String key=p.getAttributeValue(null,"channel");if(key==null||!keys.contains(id(key)))continue;
        try{long s=fmt.parse(p.getAttributeValue(null,"start")).getTime(),e=fmt.parse(p.getAttributeValue(null,"stop")).getTime();
          if(s>=end||e<=now||e<=s)continue;
          while(p.next()!=XmlPullParser.END_DOCUMENT){if(p.getEventType()==XmlPullParser.END_TAG&&"programme".equals(p.getName()))break;
            if(p.getEventType()==XmlPullParser.START_TAG&&"title".equals(p.getName())){shows.computeIfAbsent(id(key),k->new ArrayList<>()).add(new Slot(s,e,p.nextText()));break;}}
        }catch(ParseException|NullPointerException ignored){}
      }
    }finally{h.disconnect();}
 }
 void show(){
    ListView list=new ListView(a);list.setBackgroundColor(MainActivity.BG);list.setDrawSelectorOnTop(true);list.setSelector(a.shape(0,MainActivity.ACCENT,6));
    list.setAdapter(new BaseAdapter(){
      public int getCount(){return channels.size();}public long getItemId(int i){return i;}public Object getItem(int i){return channels.get(i);}
      public View getView(int i,View old,ViewGroup parent){
        M3u.Channel c=channels.get(i);LinearLayout line=a.linear(0);line.setLayoutParams(new AbsListView.LayoutParams(-1,a.dp(66)));
        cell(line,c.name,0.30f,true);List<Slot> slots=shows.get(id(c.id));long cursor=now;
        if(slots!=null){slots.sort(Comparator.comparingLong(x->x.start));for(Slot x:slots){
          long s=Math.max(cursor,x.start),e=Math.min(end,x.end);if(e<=s)continue;
          if(s>cursor)cell(line,"",(s-cursor)/7200000f,false);
          cell(line,clock(x.start)+"  "+x.title,(e-s)/7200000f,x.start<=now);cursor=e;}}
        if(cursor<end)cell(line,"Sem programação",(end-cursor)/7200000f,false);return line;
      }
    });
    AlertDialog box=new AlertDialog.Builder(a).setTitle("Agora  "+clock(now)+"      •      "+clock(now+3600000)+"      •      "+clock(end)).setView(list).setNegativeButton("Voltar",null).show();
    box.getWindow().setLayout((int)(a.getResources().getDisplayMetrics().widthPixels*.94), (int)(a.getResources().getDisplayMetrics().heightPixels*.86));
    list.setOnItemClickListener((p,v,i,k)->{box.dismiss();if(channels==a.visible){a.rows.setSelection(i);a.openPlayer(i);a.expand(true);}});list.requestFocus();
 }
 void cell(LinearLayout l,String text,float weight,boolean highlight){TextView t=a.text(text,14,highlight?MainActivity.ACCENT:Color.WHITE);t.setMaxLines(2);t.setPadding(a.dp(6),0,a.dp(6),0);t.setBackground(a.shape(highlight?0xff183849:MainActivity.CARD,0,4));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,weight);p.setMargins(2,2,2,2);l.addView(t,p);}
}
