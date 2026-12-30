package br.com.internet.novo;
public final class RemoteGestureTest{
    private static int n;
    static void check(boolean v,String label){if(!v)throw new AssertionError(label);n++;}
    public static void main(String[] args){
        check(RemoteGesture.isDoublePress(100,300,10,20,10,20,10,true),"two presses");
        check(RemoteGesture.isDoublePress(100,600,10,20,15,29,10,true),"500ms limits");
        check(!RemoteGesture.isDoublePress(100,601,10,20,10,20,10,true),"slow presses");
        check(!RemoteGesture.isDoublePress(-1,100,10,20,10,20,10,true),"first press");
        check(!RemoteGesture.isDoublePress(100,250,10,20,90,20,10,true),"cursor moved");
        check(!RemoteGesture.isDoublePress(100,250,10,20,10,20,10,false),"page changed");
        check(!RemoteGesture.isDoublePress(100,100,10,20,10,20,10,true),"same timestamp");
        System.out.println(n+" remote gesture checks passed");
    }
}
