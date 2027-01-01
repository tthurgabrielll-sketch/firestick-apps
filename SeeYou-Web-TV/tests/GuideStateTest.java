package br.com.seeyou.webtv;
import static br.com.seeyou.webtv.GuideState.*;

public class GuideStateTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args){
        GuideState state=new GuideState();
        String[] groups={"Esportes","Notícias","Filmes"};
        for(int size:new int[]{55,1500,2500}){
            String[] rows=new String[size];
            for(int i=0;i<size;i++)rows[i]="Canal "+i;
            rows[16]="São Paulo HD";
            rows[19]="São Paulo FHD";
            state.load(groups,1,rows,rows,"","");
            for(int i=0;i<10;i++)state.move(DOWN,false,i*12,0);
            check(state.channel==10&&state.firstChannel==3,"ten rapid taps");
            for(int t=100;t<=5000;t+=10)state.move(DOWN,true,150+t,t);
            check(state.channel>40&&state.channel<size,"bounded repeat");
            int stopped=state.channel;
            state.released();
            state.move(DOWN,true,5400,5400);
            check(state.channel==stopped,"release drops late repeats");
            state.move(LEFT,false,5500,0);
            check(state.column==GROUPS&&state.group==1,"category remembered");
            state.move(LEFT,false,5510,0);
            check(state.column==SEARCH,"quick access to search");
            state.move(RIGHT,false,5520,0);
            check(state.channel==stopped&&state.column==CHANNELS,"return to previous selection");
            state.load(groups,0,rows,rows,"sao paulo","");
            check(state.count==2&&state.sourceIndex(0)==16,"accent folding");
            state.move(DOWN,false,5550,0);
            check(state.sourceIndex(state.channel)==19,"map filtered result to original channel");
            state.load(groups,0,rows,rows,"xxyyzz","");
            check(state.count==0&&state.column==SEARCH&&state.selected().equals(""),"empty results");
            state.load(groups,0,rows,rows,"","São Paulo FHD");
            check(state.channel==19&&state.firstChannel==12,"restore previously opened channel");
            state.load(groups,0,rows,rows,"","");
            state.move(UP,false,6000,0);
            check(state.column==SEARCH,"search above channels");
            state.move(DOWN,false,6100,0);
            state.move(LEFT,false,6200,0);
            state.move(UP,false,6300,0);
            check(state.column==SEARCH,"search above categories");
            System.out.println("PASS Android guide navigation and search, "+size+" channels");
        }
    }
}
