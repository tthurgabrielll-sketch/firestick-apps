package com.acabo.tv;
import android.graphics.*;
import android.graphics.drawable.Drawable;

// Original small, high-contrast navigation glyphs.
final class TvIcon extends Drawable {
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final int kind,size;int color;
 TvIcon(int kind,int color,int size){this.kind=kind;this.color=color;this.size=size;}
 @Override public int getIntrinsicWidth(){return size;}
 @Override public int getIntrinsicHeight(){return size;}
 @Override public void draw(Canvas c){Rect b=getBounds();c.save();c.translate(b.left,b.top);c.scale(b.width()/24f,b.height()/24f);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
  switch(kind){
   case 3:c.drawRoundRect(3,5,21,18,2,2,p);c.drawLine(8,21,16,21,p);c.drawLine(9,2,12,5,p);c.drawLine(15,2,12,5,p);break;
   case 0:Path h=new Path();h.moveTo(3,10);h.lineTo(12,3);h.lineTo(21,10);h.lineTo(19,10);h.lineTo(19,21);h.lineTo(14,21);h.lineTo(14,15);h.lineTo(10,15);h.lineTo(10,21);h.lineTo(5,21);h.lineTo(5,10);h.close();c.drawPath(h,p);break;
   case 1:c.drawRoundRect(3,7,21,21,2,2,p);c.drawLine(3,12,21,12,p);c.drawLine(3,7,21,3,p);c.drawLine(8,6,11,10,p);c.drawLine(15,4,18,8,p);break;
   case 2:c.drawRoundRect(3,6,21,20,2,2,p);c.drawLine(7,3,17,3,p);Path t=new Path();t.moveTo(10,10);t.lineTo(15,13);t.lineTo(10,16);t.close();c.drawPath(t,p);break;
   case 7:Path star=new Path();for(int i=0;i<8;i++){double a=-Math.PI/2+i*Math.PI/4;float r=i%2==0?10:3.8f;float x=12+(float)Math.cos(a)*r,y=12+(float)Math.sin(a)*r;if(i==0)star.moveTo(x,y);else star.lineTo(x,y);}star.close();c.drawPath(star,p);break;
   case 8:Path heart=new Path();heart.moveTo(12,21);heart.cubicTo(3,15,1,10,5,6);heart.cubicTo(8,3,11,5,12,8);heart.cubicTo(13,5,16,3,19,6);heart.cubicTo(23,10,21,15,12,21);c.drawPath(heart,p);break;
   case 4:c.drawRoundRect(6,3,18,21,1,1,p);Path bookmark=new Path();bookmark.moveTo(6,21);bookmark.lineTo(12,16);bookmark.lineTo(18,21);c.drawPath(bookmark,p);break;
   case 5:c.drawCircle(10,10,6,p);c.drawLine(14.5f,14.5f,21,21,p);break;
   default:c.drawCircle(12,8,3.5f,p);c.drawArc(4,13,20,24,180,180,false,p);
  }c.restore();
 }
 @Override public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
 @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
 @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
