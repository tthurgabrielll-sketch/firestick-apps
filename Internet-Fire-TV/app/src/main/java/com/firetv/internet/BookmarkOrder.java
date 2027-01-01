package com.firetv.internet;
import java.util.*;
import java.util.function.Function;
/** One-time stable ordering. Unlisted saved favorites remain in their original relative order. */
final class BookmarkOrder {
    private static final List<String> ORDER=Arrays.asList("Google","YouTube","Pobreflix • 2","Multicanais • 1","FuteMAX • 1","Multicanais • 2");
    static int rank(String name){for(int i=0;i<ORDER.size();i++)if(ORDER.get(i).equalsIgnoreCase(name))return i;return ORDER.size();}
    static <T> void prioritize(List<T> items,Function<T,String> name){items.sort(Comparator.comparingInt(v->rank(name.apply(v))));}
    static int addIndex(int size){return Math.min(ORDER.size(),Math.max(0,size));}
    static int sourceIndex(int position,int addIndex){return position==addIndex?-1:position<addIndex?position:position-1;}
}
