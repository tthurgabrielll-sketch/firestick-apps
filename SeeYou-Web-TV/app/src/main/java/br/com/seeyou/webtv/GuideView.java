package br.com.seeyou.webtv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;

/** An opaque, fixed-cost TV surface. Only the visible rows are drawn. */
final class GuideView extends View {
    private static final int BG=0xff08111e, CARD=0xff132336, MUTED=0xffaec2d9,
        WHITE=0xfff4f9ff, CYAN=0xff70e1ff, INK=0xff071a2c, CURRENT=0xff183c55;
    private final GuideState data;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable logo;
    String status="";
    GuideView(Context context,GuideState state){
        super(context);
        data=state;
        setVisibility(GONE);
        setClickable(true);
        setFocusable(false);
        logo=context.getDrawable(R.mipmap.ic_seeyou_site);
        if(logo!=null)logo.setBounds(38,19,106,87);
    }
    @Override public boolean isOpaque(){return true;}
    private void box(Canvas c,float x,float y,float w,float h,int color){
        paint.setColor(color);
        c.drawRoundRect(x,y,x+w,y+h,10,10,paint);
    }
    private void text(Canvas c,String s,float x,float y,float size,float width,int color,boolean bold){
        paint.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
        paint.setTextSize(size);paint.setColor(color);
        int length=paint.breakText(s,true,width,null);
        if(length<s.length()){
            length=paint.breakText(s,true,width-paint.measureText("…"),null);
            c.drawText(s,0,length,x,y,paint);
            c.drawText("…",x+paint.measureText(s,0,length),y,paint);
        }else c.drawText(s,x,y,paint);
    }
    @Override protected void onDraw(Canvas c){
        c.drawColor(BG);
        float scale=Math.min(getWidth()/1280f,getHeight()/720f);
        c.save();
        c.translate((getWidth()-1280*scale)/2,(getHeight()-720*scale)/2);
        c.scale(scale,scale);
        if(logo!=null)logo.draw(c);
        text(c,"Ao vivo",117,64,36,240,WHITE,true);
        boolean searching=data.column==GuideState.SEARCH;
        box(c,394,24,846,59,searching?CYAN:CARD);
        int ink=searching?INK:WHITE;
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3);paint.setColor(ink);
        c.drawCircle(425,50,10,paint);c.drawLine(432,57,442,67,paint);
        paint.setStyle(Paint.Style.FILL);
        text(c,data.query.isEmpty()?"Buscar canal":"Buscar canal   •   "+data.query,460,62,25,680,ink,true);
        text(c,"OK",1175,61,20,54,searching?INK:CYAN,true);
        text(c,"CATEGORIAS",42,123,18,310,MUTED,true);
        text(c,data.query.isEmpty()?"CANAIS":"RESULTADOS",397,123,18,300,MUTED,true);
        text(c,"PROGRAMAÇÃO",803,123,18,250,MUTED,true);
        text(c,(data.count==0?0:data.channel+1)+" / "+data.count,1090,123,18,150,CYAN,true);
        for(int line=0;line<GuideState.PAGE;line++){
            int y=140+line*62;
            int g=data.firstGroup+line;
            if(g<data.groups.length){
                boolean focus=data.column==GuideState.GROUPS&&data.group==g;
                boolean current=data.activeGroup==g&&data.query.isEmpty();
                box(c,40,y,334,56,focus?CYAN:current?CURRENT:CARD);
                text(c,data.groups[g],56,y+36,21,305,focus?INK:current?CYAN:WHITE,current||focus);
            }
            int i=data.firstChannel+line;
            if(i>=data.count)continue;
            int index=data.sourceIndex(i);
            boolean focus=data.column==GuideState.CHANNELS&&data.channel==i;
            box(c,394,y,846,56,focus?CYAN:data.channel==i?CURRENT:CARD);
            text(c,data.names[index],412,y+37,25,365,focus?INK:WHITE,true);
            text(c,data.programs[index],803,y+36,20,419,focus?INK:MUTED,false);
        }
        if(data.count==0&&status.isEmpty()){
            text(c,"Nenhum canal encontrado",415,223,30,790,WHITE,true);
            text(c,"OK para buscar novamente. Voltar para limpar a busca.",415,266,22,790,MUTED,false);
        }
        String footer=data.query.isEmpty()?"OK   Selecionar       ←   Categorias e busca       Voltar   Menu do SeeYou":
            "OK   Selecionar       ←   Categorias e busca       Voltar   Limpar busca";
        text(c,status.isEmpty()?footer:status,42,682,21,1194,status.isEmpty()?MUTED:CYAN,false);
        c.restore();
    }
}
