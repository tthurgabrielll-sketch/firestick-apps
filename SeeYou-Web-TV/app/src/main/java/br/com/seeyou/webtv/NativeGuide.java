package br.com.seeyou.webtv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import static br.com.seeyou.webtv.GuideState.*;

/** Android D-pad handling for the live guide. Only read or activate the page on
 * entry, search, category change, idle refresh or OK. No JavaScript interface. */
final class NativeGuide {
    interface Host { boolean available(); }
    private final Activity activity;
    private final WebView web;
    private final Host host;
    private final GuideState data=new GuideState();
    private final GuideView view;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable checkRoute=()->checkPage();
    private void checkPage(){
        if(host.available())route(web.getUrl());
    }
    // Some WebView versions omit history callbacks on single-page navigation.
    void afterActivation(){
        handler.removeCallbacks(checkRoute);
        handler.postDelayed(checkRoute,500);
    }
    private AlertDialog editor;
    private int generation, serial;
    private boolean onLive, busy, playing, closingKey, menuReturn, userOpened;
    private long lastInput;
    private String resumeChannel="";
    private static final String JS="window.__tvGuide && window.__tvGuide(";
    private static final int IDLE_REFRESH=60000;

    NativeGuide(Activity owner,WebView browser,FrameLayout root,Host ownerState){
        activity=owner; web=browser; host=ownerState;
        view=new GuideView(owner,data);
        root.addView(view,new FrameLayout.LayoutParams(-1,-1));
    }
    boolean shown(){return view.getVisibility()==View.VISIBLE;}
    private boolean allowed(){
        return onLive&&host.available()&&WebPolicy.livePage(web.getUrl());
    }
    void route(String url){
        boolean live=WebPolicy.livePage(url);
        if(!live){if(onLive)reset();return;}
        if(onLive)return;
        onLive=true;
        open(false);
    }
    private void cancel(){
        generation++;
        handler.removeCallbacksAndMessages(null);
        busy=false;
        view.status="";
    }
    private void hide(){
        cancel();
        if(editor!=null)editor.dismiss();
        view.setVisibility(View.GONE);
        data.released();
    }
    void reset(){
        hide();
        onLive=playing=menuReturn=closingKey=false;
        resumeChannel="";
        data.load(new String[0],0,new String[0],new String[0],"","");
    }
    void suspend(){
        if(shown()&&allowed())web.evaluateJavascript(JS+"'release')",null);
        hide();
    }
    void open(boolean explicit){
        if(explicit)onLive=WebPolicy.livePage(web.getUrl());
        if(!onLive)return;
        userOpened=explicit;
        menuReturn=false;
        request(explicit?0:160,null,resumeChannel,false);
    }
    private void request(long delay,String term,String previous,boolean background){
        cancel();
        final int ticket=generation;
        if(!background){
            busy=true;
            handler.postDelayed(()->timeout(ticket),12500);
            view.status="Carregando canais…";
            view.invalidate();
        }
        handler.postDelayed(()->read(ticket,term,previous,background,0),delay);
    }
    private void timeout(int ticket){
        if(ticket!=generation||!busy)return;
        hide();
        toast("O guia não respondeu. Use Menu para reabrir os canais.");
    }
    private void read(int ticket,String term,String previous,boolean background,int attempt){
        if(ticket!=generation)return;
        if(!allowed()){
            if(!host.available()||attempt>=5){hide();return;}
            handler.postDelayed(()->read(ticket,term,previous,background,attempt+1),300);
            return;
        }
        web.evaluateJavascript(JS+"'read')",result->{
            if(ticket!=generation)return;
            if(!allowed()){hide();return;}
            JSONObject response=parse(result);
            if(response==null||!"ready".equals(response.optString("state"))){
                if((background||response!=null&&"unsupported".equals(response.optString("state"))||attempt>=15)){
                    boolean notify=userOpened||shown();
                    hide();
                    if(notify)toast("Guia indisponível. Use a lista da página.");
                }else handler.postDelayed(()->read(ticket,term,previous,false,attempt+1),attempt<5?200:650);
                return;
            }
            JSONArray items=response.optJSONArray("items"), groups=response.optJSONArray("groups");
            if(items==null||groups==null||items.length()>4000||groups.length()>300){hide();return;}
            String query=term==null?response.optString("term",""):term;
            if(items.length()==0&&query.isEmpty()&&attempt<10){
                handler.postDelayed(()->read(ticket,term,previous,background,attempt+1),350);
                return;
            }
            String[] cats=new String[groups.length()], names=new String[items.length()], details=new String[items.length()];
            for(int i=0;i<cats.length;i++)cats[i]=groups.optString(i,"");
            for(int i=0;i<names.length;i++){
                JSONArray item=items.optJSONArray(i);
                if(item==null){hide();return;}
                names[i]=item.optString(0,"");details[i]=item.optString(1,"");
            }
            int oldColumn=data.column,oldGroup=data.group;
            data.load(cats,response.optInt("active"),names,details,query,background?data.selected():previous);
            if(background&&shown()&&data.count>0){
                if(oldColumn==SEARCH)data.column=SEARCH;
                if(oldColumn==GROUPS&&cats.length>0)data.selectGroup(oldGroup);
            }
            serial=response.optInt("serial");
            busy=playing=userOpened=false;
            view.status="";
            view.setVisibility(View.VISIBLE);
            view.invalidate();
            handler.postDelayed(refresh,IDLE_REFRESH);
        });
    }
    private final Runnable refresh=new Runnable(){
        @Override public void run(){
            if(!shown()||busy)return;
            if(editor!=null||SystemClock.uptimeMillis()-lastInput<3000){handler.postDelayed(this,4000);return;}
            request(0,data.query,data.selected(),true);
        }
    };
    private static JSONObject parse(String s){
        if(s==null||s.length()>1600000||!s.startsWith("{"))return null;
        try{return new JSONObject(s);}catch(Exception ignored){return null;}
    }
    private void toast(String text){Toast.makeText(activity,text,Toast.LENGTH_SHORT).show();}
    private void action(String op,int index,String query){
        if(busy||!shown())return;
        if(!allowed()){hide();return;}
        cancel();
        busy=true;
        view.status=op.equals("prepare")?"Abrindo canal…":"Atualizando canais…";
        view.invalidate();
        final int ticket=generation;
        handler.postDelayed(()->timeout(ticket),8000);
        String code=JS+JSONObject.quote(op)+","+serial+","+index+","+JSONObject.quote(query)+")";
        web.evaluateJavascript(code,s->{
            if(ticket!=generation)return;
            if(!allowed()){hide();return;}
            JSONObject reply=parse(s);
            String state=reply==null?"":reply.optString("state");
            if("prepared".equals(state)&&op.equals("prepare")){
                resumeChannel=data.selected();
                hide();
                playing=true;
                web.requestFocus();
                // Deliver only one hardware-style Enter pair to the focused row,
                // never a sequence of key presses for the intermediate channels.
                long now=SystemClock.uptimeMillis();
                for(int k:new int[]{KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP}){
                    web.dispatchKeyEvent(new KeyEvent(now,now,k,KeyEvent.KEYCODE_ENTER,0,0,
                        android.view.KeyCharacterMap.VIRTUAL_KEYBOARD,0,0,android.view.InputDevice.SOURCE_KEYBOARD));
                }
                return;
            }
            if("changed".equals(state)||"local".equals(state)){
                resumeChannel="";
                request("local".equals(state)?0:320,query,"",false);
            }else{
                toast("A lista mudou. Escolha o canal novamente.");
                request(80,null,data.selected(),false);
            }
        });
    }
    boolean afterPlayer(){
        if(!playing||!allowed())return false;
        playing=false;open(true);return true;
    }
    boolean back(){
        if(!shown())return false;
        if(!data.query.isEmpty()&&!busy){action("search",0,"");return true;}
        resumeChannel=data.selected();
        hide();
        menuReturn=true;
        web.requestFocus();
        web.evaluateJavascript(JS+"'menu')",null);
        return true;
    }
    private void search(){
        if(editor!=null||busy||!shown())return;
        final EditText field=new EditText(activity);
        field.setSingleLine(true);
        field.setHint("Nome do canal");
        field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        field.setText(data.query);field.selectAll();
        final AlertDialog dialog=new AlertDialog.Builder(activity)
            .setTitle("Buscar canal").setView(field)
            .setPositiveButton("Buscar",(d,w)->action("search",0,field.getText().toString().trim()))
            .setNeutralButton("Limpar",(d,w)->action("search",0,""))
            .setNegativeButton("Cancelar",null).create();
        editor=dialog;
        dialog.setOnDismissListener(d->editor=null);
        field.setOnEditorActionListener((v,actionId,event)->{
            if(event!=null&&event.getAction()!=KeyEvent.ACTION_DOWN)return true;
            if(actionId==EditorInfo.IME_ACTION_SEARCH||actionId==EditorInfo.IME_ACTION_DONE||
                    actionId==EditorInfo.IME_NULL||actionId==EditorInfo.IME_ACTION_GO){
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();return true;
            }
            return false;
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.show();field.requestFocus();
        field.post(()->{
            if(editor==dialog&&dialog.isShowing())
                ((InputMethodManager)activity.getSystemService(Context.INPUT_METHOD_SERVICE))
                    .showSoftInput(field,InputMethodManager.SHOW_IMPLICIT);
        });
    }
    private static int direction(int code){
        switch(code){
            case KeyEvent.KEYCODE_DPAD_LEFT:return LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT:return RIGHT;
            case KeyEvent.KEYCODE_DPAD_UP:return UP;
            case KeyEvent.KEYCODE_DPAD_DOWN:return DOWN;
            default:return 0;
        }
    }
    boolean key(KeyEvent e){
        int code=e.getKeyCode(),dir=direction(code);
        boolean ok=code==KeyEvent.KEYCODE_DPAD_CENTER||code==KeyEvent.KEYCODE_ENTER||code==KeyEvent.KEYCODE_NUMPAD_ENTER;
        boolean down=e.getAction()==KeyEvent.ACTION_DOWN;
        if(ok&&closingKey){
            if(!down)closingKey=false;
            if(!down||e.getRepeatCount()>0)return true;
            closingKey=false;
        }
        if(!shown()){
            if(menuReturn&&dir==DOWN&&down&&e.getRepeatCount()==0&&allowed()){open(true);return true;}
            if(down&&e.getRepeatCount()==0)menuReturn=false;
            return false;
        }
        if(dir==0&&!ok&&code!=KeyEvent.KEYCODE_SEARCH)return false;
        if(!down){if(dir!=0)data.released();return true;}
        if(busy)return true;
        lastInput=SystemClock.uptimeMillis();
        if(dir!=0){
            data.move(dir,e.getRepeatCount()>0,lastInput,e.getEventTime()-e.getDownTime());
            view.postInvalidateOnAnimation();
        }else if(e.getRepeatCount()==0){
            if(code==KeyEvent.KEYCODE_SEARCH||data.column==SEARCH)search();
            else if(data.column==GROUPS&&data.groups.length>0)action("category",data.group,"");
            else if(data.count>0){
                closingKey=true;
                action("prepare",data.sourceIndex(data.channel),"");
            }
        }
        return true;
    }
}
