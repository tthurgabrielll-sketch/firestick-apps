package com.firetv.internet;
import android.content.Context;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

final class HomeView extends ScrollView {
    interface Actions{void address();void open(int index);void options(int index);void add();void history();void tabs();void settings();void update();}
    private final TextView clock;
    HomeView(Context c,BookmarkStore store,Actions a){
        super(c);setFillViewport(true);setBackgroundColor(TvUi.BG);setClipToPadding(false);
        LinearLayout body=TvUi.column(c);body.setPadding(TvUi.dp(c,32),TvUi.dp(c,22),TvUi.dp(c,32),TvUi.dp(c,25));addView(body);
        LinearLayout header=TvUi.row(c);
        TextView logo=TvUi.text(c,"Internet",36,TvUi.TEXT);logo.setTypeface(null,Typeface.BOLD);header.addView(logo,new LinearLayout.LayoutParams(0,-2,1));
        clock=TvUi.text(c,"",20,TvUi.SUB);header.addView(clock);body.addView(header);tick();
        TvUi.gap(body,18);
        Button search=TvUi.button(c,"⌕   Pesquisar ou digitar endereço",a::address);search.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);search.setTextSize(21);body.addView(search,new LinearLayout.LayoutParams(-1,TvUi.dp(c,62)));
        TvUi.gap(body,16);
        LinearLayout actions=TvUi.row(c);
        for(Button b:new Button[]{TvUi.button(c,"+ Favorito",a::add),TvUi.button(c,"Abas",a::tabs),TvUi.button(c,"Histórico",a::history),TvUi.button(c,"Configurações",a::settings),TvUi.button(c,"Central • Atualizar",a::update)}){
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,TvUi.dp(c,47),1);p.setMargins(0,0,TvUi.dp(c,8),0);actions.addView(b,p);
        }
        body.addView(actions);TvUi.gap(body,19);
        TextView label=TvUi.text(c,"Favoritos",24,TvUi.TEXT);label.setTypeface(null,Typeface.BOLD);body.addView(label);TvUi.gap(body,8);
        int cols=4;LinearLayout line=null;
        for(int i=0;i<store.favorites.size();i++){
            if(i%cols==0){line=TvUi.row(c);body.addView(line);TvUi.gap(body,9);}
            final int idx=i;BookmarkStore.Item item=store.favorites.get(i);
            LinearLayout tile=TvUi.column(c);tile.setGravity(Gravity.CENTER_VERTICAL);tile.setPadding(TvUi.dp(c,13),0,TvUi.dp(c,8),0);
            tile.setFocusable(true);tile.setClickable(true);tile.setBackground(TvUi.focus(c,TvUi.CARD));
            TextView title=TvUi.text(c,item.name,19,TvUi.TEXT);title.setSingleLine();title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setTypeface(null,Typeface.BOLD);tile.addView(title);
            TextView host=TvUi.text(c,Urls.host(item.url),13,TvUi.SUB);host.setSingleLine();host.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(host);
            tile.setContentDescription(item.name+", "+Urls.host(item.url));tile.setOnClickListener(v->a.open(idx));tile.setOnLongClickListener(v->{a.options(idx);return true;});
            tile.setOnKeyListener((v,k,e)->{if(k==KeyEvent.KEYCODE_MENU&&e.getAction()==KeyEvent.ACTION_UP){a.options(idx);return true;}return false;});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,TvUi.dp(c,75),1);lp.setMargins(0,0,TvUi.dp(c,8),0);line.addView(tile,lp);
        }
        if(line!=null)for(int i=store.favorites.size()%cols;i>0&&i<cols;i++)line.addView(new View(c),new LinearLayout.LayoutParams(0,1,1));
        TvUi.gap(body,6);body.addView(TvUi.text(c,"OK abre  ·  Menu ou OK longo edita e move favoritos",15,TvUi.SUB));search.requestFocus();
    }
    void tick(){clock.setText(new SimpleDateFormat("EEE, dd MMM  ·  HH:mm",new Locale("pt","BR")).format(new Date()));}
}
