package com.alnmaa.agent;

import android.app.KeyguardManager;
import android.app.role.RoleManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

/** Each explicit system assist invocation starts a new visible command session. */
public class AssistEntryActivity extends MainActivity {
 private boolean requested;
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  requested=state!=null;
  if(state!=null)say("اضغط أمر صوتي لبدء جلسة جديدة.");
 }
 @Override protected void onNewIntent(Intent i){
  super.onNewIntent(i);
  setIntent(i);
  // Never revive a previous command when the system reuses this activity.
  if(Intent.ACTION_ASSIST.equals(i.getAction())){
   if(!speechPending){resetAssistantCommand();requested=false;}
   else requested=true;
  }else requested=true;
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
  resetAssistantCommand();
  say("جلسة صوتية جديدة...");
  getWindow().getDecorView().post(()->{
   if(!isFinishing()&&!isDestroyed()){startActivity(new Intent(this,LiveVoiceActivity.class).putExtra("assistant_shortcut",true));finish();}
  });
 }
 @Override void onActionLaunched(){
  // External launches use NEW_TASK. Remove only this assistant entry activity.
  // No automatic replay or background listening when returning from another app.
  resetAssistantCommand();
  finish();
 }
}
