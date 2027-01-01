package com.firetv.internet;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.webkit.WebView;

/** Cursor desenhado sobre a página, sem adicionar controles HTML ao site. */
final class PointerLayer extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float x=-1,y=-1;
    PointerLayer(Context c){super(c);setFocusable(false);setClickable(false);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(x<0){x=getWidth()/2f;y=getHeight()/2f;}
        p.setColor(0xd950c9ff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(TvUi.dp(getContext(),2));c.drawCircle(x,y,TvUi.dp(getContext(),9),p);
        p.setStyle(Paint.Style.FILL);p.setColor(0xffffffff);c.drawCircle(x,y,TvUi.dp(getContext(),2),p);
    }
    void move(int key,int repeat,View target){
        if(getWidth()==0)return;
        if(x<0){x=getWidth()/2f;y=getHeight()/2f;}
        float step=TvUi.dp(getContext(),repeat>10?48:repeat>3?29:14);
        if(key==KeyEvent.KEYCODE_DPAD_UP)y-=step;if(key==KeyEvent.KEYCODE_DPAD_DOWN)y+=step;
        if(key==KeyEvent.KEYCODE_DPAD_LEFT)x-=step;if(key==KeyEvent.KEYCODE_DPAD_RIGHT)x+=step;
        int edge=TvUi.dp(getContext(),16);x=Math.max(edge,Math.min(getWidth()-edge,x));y=Math.max(edge,Math.min(getHeight()-edge,y));
        if(target!=null){
            int sy=key==KeyEvent.KEYCODE_DPAD_DOWN&&y>=getHeight()-edge?(int)step*3:key==KeyEvent.KEYCODE_DPAD_UP&&y<=edge?-(int)step*3:0;
            int sx=key==KeyEvent.KEYCODE_DPAD_RIGHT&&x>=getWidth()-edge?(int)step*2:key==KeyEvent.KEYCODE_DPAD_LEFT&&x<=edge?-(int)step*2:0;
            if(sx!=0||sy!=0)target.scrollBy(sx,sy);
        }invalidate();
    }
    float fractionX(){return x<0||getWidth()==0?.5f:x/getWidth();}
    float fractionY(){return y<0||getHeight()==0?.5f:y/getHeight();}
    void click(View target){
        if(target==null||getWidth()==0)return;
        if(x<0){x=getWidth()/2f;y=getHeight()/2f;}
        long t=SystemClock.uptimeMillis();
        MotionEvent d=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,x,y,0),u=MotionEvent.obtain(t,t,MotionEvent.ACTION_UP,x,y,0);
        d.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);u.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        try{target.dispatchTouchEvent(d);target.dispatchTouchEvent(u);}finally{d.recycle();u.recycle();}
    }
}
