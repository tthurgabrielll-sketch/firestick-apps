package com.firetv.internet;
import java.util.*;

/** One-time stable ordering. Unlisted saved favorites remain in their original relative order. */
final class BookmarkOrder {
    private static final List<String> ORDER=Arrays.asList("Google","YouTube","Pobreflix • 2","Multicanais • 1","FuteMAX • 1","Multicanais • 2");
    static int rank(String name){for(int i=0;i<ORDER.size();i++)if(ORDER.get(i).equalsIgnoreCase(name))return i;return ORDER.size();}
    interface Name<T>{String apply(T item);}
    static <T> void prioritize(List<T> items,Name<T> name){Collections.sort(items,(a,b)->Integer.compare(rank(name.apply(a)),rank(name.apply(b))));}
    static int addIndex(int size){return Math.min(ORDER.size(),Math.max(0,size));}
    static int sourceIndex(int position,int addIndex){return position==addIndex?-1:position<addIndex?position:position-1;}
}
