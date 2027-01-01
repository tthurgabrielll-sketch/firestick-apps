package com.firetv.internet;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

final class TvUi {
    static final int BG=0xff080f1c,PANEL=0xff101e31,CARD=0xff152941,FOCUS=0xff62d7ff,TEXT=0xfff5f9ff,SUB=0xffa8bad0;
    static int dp(Context c,float n){return (int)(n*c.getResources().getDisplayMetrics().density+.5f);}
    static GradientDrawable shape(int color,int stroke,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);if(stroke!=0)d.setStroke(3,stroke);return d;}
    static StateListDrawable focus(Context c,int fill){
        StateListDrawable s=new StateListDrawable();s.addState(new int[]{android.R.attr.state_focused},shape(0xff234963,FOCUS,dp(c,14)));s.addState(new int[]{},shape(fill,0,dp(c,14)));return s;
    }
    static TextView text(Context c,String text,int size,int color){TextView v=new TextView(c);v.setText(text);v.setTextSize(size);v.setTextColor(color);return v;}
    static Button button(Context c,String text,Runnable click){
        Button b=new Button(c);b.setText(text);b.setAllCaps(false);b.setTextSize(17);b.setTypeface(null,android.graphics.Typeface.BOLD);b.setTextColor(TEXT);b.setBackground(focus(c,CARD));b.setMinHeight(dp(c,48));b.setMinimumHeight(dp(c,48));b.setPadding(dp(c,12),0,dp(c,12),0);b.setFocusable(true);b.setOnClickListener(v->click.run());return b;
    }
    static GradientDrawable homeBackground(){return new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff142c47,BG,BG});}
    static LinearLayout column(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    static void gap(LinearLayout l,int px){View v=new View(l.getContext());l.addView(v,l.getOrientation()==LinearLayout.VERTICAL?new LinearLayout.LayoutParams(1,dp(l.getContext(),px)):new LinearLayout.LayoutParams(dp(l.getContext(),px),1));}
}
