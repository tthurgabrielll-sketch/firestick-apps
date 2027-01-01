package com.firetv.internet;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.InputType;
import android.text.TextUtils;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

final class HomeView extends ScrollView {
    interface Actions {
        void address(); void search(String query); void google(); void vpn(); void open(int index); void options(int index);
        void add(); void history(); void tabs(); void settings(); void update();
    }
    private final TextView clock;
    private final Button protection;
    HomeView(Context c, BookmarkStore store, SiteIcons icons, Actions a) {
        super(c);
        int w=c.getResources().getConfiguration().screenWidthDp;
        int h=c.getResources().getConfiguration().screenHeightDp;
        setFillViewport(true);setBackground(new Aurora());setVerticalScrollBarEnabled(false);
        LinearLayout body=TvUi.column(c);body.setGravity(Gravity.CENTER_VERTICAL);
        int pad=TvUi.dp(c,Math.max(22,Math.min(44,w/27)));
        body.setPadding(pad,TvUi.dp(c,18),pad,TvUi.dp(c,18));addView(body,new ScrollView.LayoutParams(-1,-2));
        LinearLayout header=TvUi.row(c);
        ImageView globe=new ImageView(c);globe.setImageDrawable(new Globe());header.addView(globe,new LinearLayout.LayoutParams(TvUi.dp(c,33),TvUi.dp(c,33)));
        TvUi.gap(header,9);TextView logo=TvUi.text(c,"Internet",29,TvUi.TEXT);logo.setTypeface(null,Typeface.BOLD);header.addView(logo,new LinearLayout.LayoutParams(0,-2,1));
        clock=TvUi.text(c,"",19,TvUi.TEXT);header.addView(clock);TvUi.gap(header,12);
        protection=flat(c,"◈  VPN",a::vpn);protection.setTextSize(16);header.addView(protection,new LinearLayout.LayoutParams(TvUi.dp(c,104),TvUi.dp(c,42)));
        body.addView(header,new LinearLayout.LayoutParams(-1,-2));tick();
        TvUi.gap(body,h<400?15:28);
        TextView heading=TvUi.text(c,"O que vamos acessar?",Math.max(24,Math.min(43,w/24)),TvUi.TEXT);
        heading.setGravity(Gravity.CENTER);heading.setTypeface(null,Typeface.BOLD);body.addView(heading,new LinearLayout.LayoutParams(-1,-2));
        TvUi.gap(body,17);
        LinearLayout search=TvUi.row(c);search.setBackground(TvUi.shape(0xb40a1428,0xff536785,TvUi.dp(c,12)));
        search.setPadding(TvUi.dp(c,8),0,TvUi.dp(c,7),0);
        Button google=flat(c,"Google",a::google);google.setTextColor(0xff9bc8ff);google.setTextSize(21);search.addView(google,new LinearLayout.LayoutParams(TvUi.dp(c,108),TvUi.dp(c,52)));
        EditText input=new EditText(c);input.setSingleLine(true);input.setTextColor(TvUi.TEXT);input.setHintTextColor(0xffa1b1cd);input.setHint("Pesquisar ou digitar endereço");input.setTextSize(20);
        input.setBackground(TvUi.focus(c,Color.TRANSPARENT));input.setPadding(TvUi.dp(c,12),0,TvUi.dp(c,8),0);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);input.setSelectAllOnFocus(false);
        search.addView(input,new LinearLayout.LayoutParams(0,TvUi.dp(c,54),1));
        Runnable submit=()->{String q=input.getText().toString().trim();if(q.isEmpty())return;((InputMethodManager)c.getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);a.search(q);};
        input.setOnEditorActionListener((v,id,event)->{if(id==EditorInfo.IME_ACTION_SEARCH||id==EditorInfo.IME_ACTION_GO||id==EditorInfo.IME_ACTION_DONE){submit.run();return true;}return false;});
        Button go=flat(c,"⌕",submit);go.setContentDescription("Pesquisar no Google");go.setTextSize(29);search.addView(go,new LinearLayout.LayoutParams(TvUi.dp(c,49),TvUi.dp(c,50)));
        LinearLayout.LayoutParams searchLp=new LinearLayout.LayoutParams(Math.min(TvUi.dp(c,(int)(w*.83)),TvUi.dp(c,1100)),TvUi.dp(c,58));
        searchLp.gravity=Gravity.CENTER_HORIZONTAL;body.addView(search,searchLp);
        TvUi.gap(body,h<400?17:31);
        HorizontalScrollView strip=new HorizontalScrollView(c);strip.setHorizontalScrollBarEnabled(false);strip.setClipToPadding(false);strip.setSmoothScrollingEnabled(true);strip.setFillViewport(false);
        LinearLayout cards=TvUi.row(c);cards.setClipChildren(false);strip.addView(cards,new HorizontalScrollView.LayoutParams(-2,-2));
        int tileW=TvUi.dp(c,Math.max(125,(w-2*(int)(pad/c.getResources().getDisplayMetrics().density)-36)/5));
        int tileH=Math.max(TvUi.dp(c,102),Math.min(TvUi.dp(c,155),(tileW*10)/16));
        View first=null;
        int addIndex=BookmarkOrder.addIndex(store.favorites.size());
        for(int i=0;i<=store.favorites.size();i++){
            final int idx=BookmarkOrder.sourceIndex(i,addIndex);boolean add=idx<0;BookmarkStore.Item item=add?null:store.favorites.get(idx);
            String name=add?"Adicionar":item.name;
            LinearLayout card=TvUi.column(c);card.setGravity(Gravity.CENTER);card.setPadding(TvUi.dp(c,7),TvUi.dp(c,8),TvUi.dp(c,7),TvUi.dp(c,8));
            card.setFocusable(true);card.setClickable(true);card.setBackground(tileState(c,name));card.setContentDescription(name);
            Bitmap icon=add?null:icons.get(item.url);
            if(icon!=null){ImageView image=new ImageView(c);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImageBitmap(icon);card.addView(image,new LinearLayout.LayoutParams(TvUi.dp(c,43),TvUi.dp(c,43)));}
            else {
                String mark=add?"+":name.toLowerCase(Locale.ROOT).startsWith("youtube")?"▶":name.equalsIgnoreCase("Google")?"G":name.substring(0,1).toUpperCase(Locale.ROOT);
                TextView glyph=TvUi.text(c,mark,35,TvUi.TEXT);glyph.setTypeface(null,Typeface.BOLD);glyph.setGravity(Gravity.CENTER);
                glyph.setBackground(TvUi.shape(0x227effff,0,TvUi.dp(c,11)));card.addView(glyph,new LinearLayout.LayoutParams(TvUi.dp(c,48),TvUi.dp(c,48)));
            }
            TvUi.gap(card,7);TextView title=TvUi.text(c,name,17,TvUi.TEXT);title.setGravity(Gravity.CENTER);title.setSingleLine();title.setEllipsize(TextUtils.TruncateAt.END);title.setTypeface(null,Typeface.BOLD);card.addView(title,new LinearLayout.LayoutParams(-1,-2));
            card.setOnClickListener(v->{if(add)a.add();else a.open(idx);});
            if(!add){card.setOnLongClickListener(v->{a.options(idx);return true;});card.setOnKeyListener((v,k,e)->{if(k==KeyEvent.KEYCODE_MENU&&e.getAction()==KeyEvent.ACTION_UP){a.options(idx);return true;}return false;});}
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(tileW,tileH);lp.rightMargin=TvUi.dp(c,9);cards.addView(card,lp);if(first==null)first=card;
        }
        body.addView(strip,new LinearLayout.LayoutParams(-1,-2));
        TvUi.gap(body,h<400?15:28);
        LinearLayout footer=TvUi.row(c);footer.setGravity(Gravity.CENTER);
        Button[] buttons={flat(c,"◷  Histórico",a::history),flat(c,"▣  Abas",a::tabs),flat(c,"⚙  Configurações",a::settings),flat(c,"↻  Atualizar",a::update)};
        for(Button b:buttons){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,TvUi.dp(c,46),1);lp.setMargins(TvUi.dp(c,3),0,TvUi.dp(c,3),0);footer.addView(b,lp);}
        body.addView(footer,new LinearLayout.LayoutParams(-1,-2));
        if(first!=null)first.requestFocus();else google.requestFocus();
    }
    private static Button flat(Context c,String text,Runnable fn){Button b=TvUi.button(c,text,fn);b.setBackground(TvUi.focus(c,0x00000000));b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(TvUi.dp(c,6),0,TvUi.dp(c,6),0);return b;}
    private static Drawable tileState(Context c,String name){
        int[][] palette={{0xff09254e,0xff0d5baf},{0xff062e21,0xff18784b},{0xff221453,0xff5430bd},{0xff4f0a1d,0xffa51f39},{0xff0b3049,0xff147aab}};
        int[] pair=palette[Math.floorMod(name.hashCode(),palette.length)];if(name.toLowerCase(Locale.ROOT).startsWith("youtube"))pair=new int[]{0xff39070c,0xffa71920};
        StateListDrawable d=new StateListDrawable();d.addState(new int[]{android.R.attr.state_focused},tile(c,pair,true));d.addState(new int[]{},tile(c,pair,false));return d;
    }
    private static GradientDrawable tile(Context c,int[] pair,boolean focused){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,pair);d.setCornerRadius(TvUi.dp(c,12));d.setStroke(TvUi.dp(c,focused?3:1),focused?0xff25e6ff:0x334da5de);return d;}
    void updateProtection(){boolean active=DnsVpnService.active;protection.setText(active?"◈  VPN ativa":DnsVpnService.starting?"◈  VPN…":"◈  VPN");protection.setTextColor(active?0xff72f0b0:0xff7edbfa);}
    void tick(){clock.setText(new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()));updateProtection();}
    private static final class Aurora extends Drawable {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        @Override public void draw(Canvas canvas){Rect b=getBounds();float x=b.right,y=b.bottom,r=Math.max(b.width(),b.height())*.87f;canvas.drawColor(0xff050a15);p.setShader(new RadialGradient(x*.92f,y*.96f,r,new int[]{0xff0647b7,0xff08244f,0x00050a15},new float[]{0,.36f,1},Shader.TileMode.CLAMP));canvas.drawRect(b,p);p.setShader(null);}
        @Override public void setAlpha(int a){} @Override public void setColorFilter(ColorFilter f){} @Override public int getOpacity(){return PixelFormat.OPAQUE;}
    }
    private static final class Globe extends Drawable {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        @Override public void draw(Canvas c){Rect b=getBounds();float x=b.exactCenterX(),y=b.exactCenterY(),r=Math.min(b.width(),b.height())*.43f;p.setColor(0xff20b9fa);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,r*.095f));c.drawCircle(x,y,r,p);c.drawOval(x-r*.48f,y-r,x+r*.48f,y+r,p);c.drawLine(x-r,y,x+r,y,p);c.drawLine(x-r*.84f,y-r*.48f,x+r*.84f,y-r*.48f,p);c.drawLine(x-r*.84f,y+r*.48f,x+r*.84f,y+r*.48f,p);}
        @Override public void setAlpha(int a){} @Override public void setColorFilter(ColorFilter f){} @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
