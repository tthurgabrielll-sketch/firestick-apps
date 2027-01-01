package com.firetv.internet;
import android.content.*;
import org.json.*;
import java.util.*;

/** Favoritos e histórico são separados do perfil WebView. */
final class BookmarkStore {
    static class Item {
        final String name,url;
        Item(String name,String url){this.name=name==null||name.trim().isEmpty()?Urls.host(url):name.trim();this.url=url;}
    }
    final SharedPreferences prefs;
    final ArrayList<Item> favorites,history;
    BookmarkStore(Context c){
        prefs=c.getSharedPreferences("browser_v1",Context.MODE_PRIVATE);
        favorites=load("favorites");history=load("history");
        if(!prefs.contains("favorites")){
            Collections.addAll(favorites,new Item("Google","https://www.google.com"),new Item("YouTube","https://www.youtube.com"),
                new Item("Pobreflix • 1","https://www.pobreflixtv.poker"),new Item("Pobreflix • 2","https://www.pobreflixtv.services"),new Item("Pobreflix • 3","https://www.pobreflix.mba"),
                new Item("FuteMAX • 1","https://futemax.channel"),new Item("FuteMAX • 2","https://futemaxz.org"),
                new Item("Multicanais • 1","https://multicanaistv.bid"),new Item("Multicanais • 2","https://multicanaishd.ad"));
            save("favorites",favorites);
        }
        if(!prefs.getBoolean("favorite_order_104",false)){
            BookmarkOrder.prioritize(favorites,item->item.name);save("favorites",favorites);prefs.edit().putBoolean("favorite_order_104",true).apply();
        }
    }
    private ArrayList<Item> load(String key){
        ArrayList<Item> a=new ArrayList<>();try{JSONArray arr=new JSONArray(prefs.getString(key,"[]"));
            for(int i=0;i<arr.length()&&a.size()<(key.equals("favorites")?80:100);i++){JSONObject o=arr.optJSONObject(i);if(o==null)continue;String u=o.optString("url","");if(Urls.web(u))a.add(new Item(o.optString("name",""),u));}
        }catch(Exception ignored){}return a;
    }
    private void save(String key,List<Item> a){
        JSONArray arr=new JSONArray();for(Item i:a){try{arr.put(new JSONObject().put("name",i.name).put("url",i.url));}catch(JSONException ignored){}}
        prefs.edit().putString(key,arr.toString()).apply();
    }
    void put(int index,Item item){if(index>=0&&index<favorites.size())favorites.set(index,item);else if(favorites.size()<80)favorites.add(item);save("favorites",favorites);}
    void move(int index,int delta){int dest=index+delta;if(index>=0&&index<favorites.size()&&dest>=0&&dest<favorites.size()){Collections.swap(favorites,index,dest);save("favorites",favorites);}}
    void delete(int index){if(index>=0&&index<favorites.size()){favorites.remove(index);save("favorites",favorites);}}
    void visit(String title,String url){
        if(!Urls.web(url))return;for(Iterator<Item> it=history.iterator();it.hasNext();)if(it.next().url.equals(url))it.remove();history.add(0,new Item(title==null||title.isEmpty()?Urls.host(url):title,url));while(history.size()>100)history.remove(history.size()-1);save("history",history);
    }
    void clearHistory(){history.clear();save("history",history);}
}
