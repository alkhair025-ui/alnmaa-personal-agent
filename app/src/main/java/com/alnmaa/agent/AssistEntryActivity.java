package com.alnmaa.agent;

import android.app.KeyguardManager;
import android.app.role.RoleManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

/** Visible, user-invoked assistant entry, without reading assist context. */
public class AssistEntryActivity extends MainActivity {
 private boolean requested;
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  requested=state!=null;
 }
 @Override protected void onNewIntent(Intent i){
  super.onNewIntent(i);
  setIntent(i);
  requested=false;
 }
 @Override protected void onResume(){
  super.onResume();
  if(requested)return;
  requested=true;
  if(!Intent.ACTION_ASSIST.equals(getIntent().getAction())){
   say("استدعاء غير معروف؛ اضغط زر أمر صوتي.");return;
  }
  KeyguardManager k=getSystemService(KeyguardManager.class);
  if(k==null||k.isKeyguardLocked()){say("افتح قفل الهاتف أولاً.");return;}
  if(Build.VERSION.SDK_INT>=29){
   try{
    RoleManager roles=getSystemService(RoleManager.class);
    if(roles==null||!roles.isRoleHeld(RoleManager.ROLE_ASSISTANT)){
     say("لم يؤكد النظام دور المساعد؛ جرّب زر أمر صوتي.");return;
    }
   }catch(Exception e){say("تعذر التحقق من دور المساعد.");return;}
  }
  say("تم استدعاء المساعد؛ عم افتح الميكروفون...");
  getWindow().getDecorView().post(()->{
   if(!isFinishing()&&!isDestroyed())requestVoice();
  });
 }
}
