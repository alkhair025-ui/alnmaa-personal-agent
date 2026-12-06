package com.alnmaa.agent;

import android.app.Activity;
import android.app.KeyguardManager;
import android.app.role.RoleManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

/** Explicit OS assistant entry. No assist context is read or forwarded. */
public class AssistEntryActivity extends Activity {
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);
  try{
   KeyguardManager k=getSystemService(KeyguardManager.class);
   if(!Intent.ACTION_ASSIST.equals(getIntent().getAction())||k==null||k.isKeyguardLocked())return;
   if(Build.VERSION.SDK_INT>=29){
    RoleManager roles=getSystemService(RoleManager.class);
    if(roles==null||!roles.isRoleHeld(RoleManager.ROLE_ASSISTANT))return;
   }
   startActivity(new Intent(this,QuickVoiceActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP));
  }finally{finish();}
 }
}
