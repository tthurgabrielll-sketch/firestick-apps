package br.com.internet.novo;

/** Two intentional OK presses, stationary cursor, same page. First press is dispatched immediately. */
public final class RemoteGesture {
    public static final long DOUBLE_PRESS_MS=500L;
    private RemoteGesture(){}
    public static boolean isDoublePress(long previous,long now,float oldX,float oldY,float newX,float newY,float tolerance,boolean samePage){
        if(!samePage||previous<0L||now<=previous||now-previous>DOUBLE_PRESS_MS||tolerance<0f)return false;
        return Math.abs(oldX-newX)<=tolerance&&Math.abs(oldY-newY)<=tolerance;
    }
}
