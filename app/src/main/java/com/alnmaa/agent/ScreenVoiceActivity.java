package com.alnmaa.agent;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.speech.RecognizerIntent;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Locale;

// Foreground, one-shot system speech dialog. No background microphone.
public class ScreenVoiceActivity extends Activity {
 private long id;
 private boolean completed=false;
 @Override public void onCreate(Bundle state){
  super.onCreate(state);id=getIntent().getLongExtra("session",-1);
  TextView t=new TextView(this);t.setText("Voice command / أمر صوتي");setContentView(t);
  ScreenLabService service=ScreenLabService.active;
  if(service==null||!service.validVoiceSession(id)){finish();return;}
  if(state!=null)return;
  try{
   Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
   i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
   i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,Locale.getDefault().toLanguageTag());
   i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
   i.putExtra(RecognizerIntent.EXTRA_PROMPT,"Say the button name / قل اسم الزر");
   startActivityForResult(i,73);
  }catch(Exception e){complete(null);}
 }
 void complete(String text){
  if(completed)return;completed=true;
  ScreenLabService s=ScreenLabService.active;
  finish();
  if(s!=null)s.voiceResult(id,text);
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=73)return;
  String text=null;
  if(result==RESULT_OK&&data!=null){
   ArrayList<String> list=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
   if(list!=null&&!list.isEmpty())text=list.get(0);
  }
  complete(text);
 }
 @Override public void onBackPressed(){complete(null);}
 @Override protected void onDestroy(){if(isFinishing()&&!completed){completed=true;ScreenLabService s=ScreenLabService.active;if(s!=null)s.voiceResult(id,null);}super.onDestroy();}
}
