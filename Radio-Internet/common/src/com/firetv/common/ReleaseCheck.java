package com.firetv.common;
import android.app.Activity;
/** The release address is intentionally unset until the owner publishes the new builds. */
public final class ReleaseCheck {
 public static void check(Activity a,String file,boolean manual){
  if(manual)Ui.toast(a,"Atualização pelo GitHub disponível após a publicação do novo repositório.");
 }
}
