package br.com.seeyou.webtv;

import java.text.Normalizer;
import java.util.Locale;

/** In-memory navigation only. No Views, WebView calls, network or disk on cursor moves. */
final class GuideState {
    static final int SEARCH=0, GROUPS=1, CHANNELS=2;
    static final int UP=1, DOWN=2, LEFT=3, RIGHT=4;
    static final int PAGE=8;
    String[] groups=new String[0], names=new String[0], programs=new String[0];
    private int[] matches=new int[0];
    int column=CHANNELS, activeGroup, group, channel, count, firstGroup, firstChannel;
    String query="";
    private int lastDirection;
    private long lastMove;

    static String fold(String text){
        String s=Normalizer.normalize(text.toLowerCase(Locale.ROOT),Normalizer.Form.NFD);
        StringBuilder b=new StringBuilder(s.length());
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(Character.isLetterOrDigit(c))b.append(c);
        }
        return b.toString();
    }
    int sourceIndex(int visible){return matches[visible];}
    String selected(){return count==0?"":names[matches[channel]];}

    void load(String[] cats,int active,String[] rows,String[] details,String term,String previous){
        groups=cats;
        activeGroup=group=Math.max(0,Math.min(active,cats.length-1));
        names=rows;
        programs=details;
        query=term.trim();
        String filter=fold(query);
        matches=new int[rows.length];
        count=channel=firstGroup=firstChannel=0;
        for(int i=0;i<rows.length;i++){
            if(!filter.isEmpty()&&!fold(rows[i]).contains(filter))continue;
            if(rows[i].equals(previous))channel=count;
            matches[count++]=i;
        }
        column=count>0?CHANNELS:SEARCH;
        lastDirection=0;
        updateWindows();
    }
    private static int start(int cursor,int first){
        return Math.max(0,Math.min(cursor,Math.max(first,cursor-PAGE+1)));
    }
    private void updateWindows(){
        firstGroup=start(group,firstGroup);
        firstChannel=start(channel,firstChannel);
    }
    void selectGroup(int index){column=GROUPS;group=Math.max(0,Math.min(index,groups.length-1));updateWindows();}
    void released(){lastDirection=0;}
    void move(int dir,boolean repeat,long now,long held){
        // The platform supplies repeats. Never enqueue catch-up work after key-up.
        if(repeat&&(dir!=lastDirection||now-lastMove<85||dir==LEFT||dir==RIGHT))return;
        lastDirection=dir;
        lastMove=now;
        int jump=!repeat?1:held>=2300?5:held>=900?3:1;
        if(dir==LEFT){
            column=column==CHANNELS&&groups.length>0?GROUPS:SEARCH;
        }else if(dir==RIGHT){
            column=count>0?CHANNELS:SEARCH;
        }else if(column==SEARCH){
            if(dir==DOWN&&!repeat)column=count>0?CHANNELS:groups.length>0?GROUPS:SEARCH;
        }else{
            int pos=column==GROUPS?group:channel;
            int size=column==GROUPS?groups.length:count;
            if(dir==UP&&pos==0&&!repeat)column=SEARCH;
            else {
                pos=Math.max(0,Math.min(size-1,pos+(dir==UP?-jump:jump)));
                if(column==GROUPS)group=pos;
                else channel=pos;
            }
        }
        updateWindows();
    }
}
