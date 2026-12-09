package com.alnmaa.agent;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.function.IntSupplier;

/** Instrumented adapter regression: real Android accessibility trees, no
 * Gemini connection, permissions change, production navigation or personal app. */
public final class QaScrollInstrumentation extends Instrumentation {
 private UiAutomation ui;
 private QaScrollFixtureActivity fixture;
 private String pkg;
 @Override public void onCreate(Bundle arguments){super.onCreate(arguments);start();}
 private static void require(boolean value,String reason){if(!value)throw new AssertionError(reason);}
 @Override public void onStart(){
  Bundle result=new Bundle();
  try{
   ui=getUiAutomation();
   pkg=getTargetContext().getPackageName();
   fixture=(QaScrollFixtureActivity)startActivitySync(new Intent(getTargetContext(),QaScrollFixtureActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   mode("native");
   ScreenLabService.ScrollScan first=scan("down");
   require(first.complete&&first.unique()!=null,"native ListView must expose one vertical target");
   dispatch(first.unique(),"down");
   waitValue(()->fixture.nativeList.getFirstVisiblePosition(),true,"native list did not move");
   mode("nested");
   ScreenLabService.ScrollScan nested=scan("down");
   require(nested.complete&&nested.unique()!=null,"vertical child hidden under horizontal parent");
   require(nested.unique().androidAction==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD,"vertical collection must use generic forward");
   dispatch(nested.unique(),"down");waitValue(()->fixture.forwardList.row,true,"nested collection did not move");
   ScreenLabService.ScrollScan back=scan("up");
   require(back.complete&&back.unique()!=null,"backward collection action missing");
   dispatch(back.unique(),"up");waitValue(()->fixture.forwardList.row,false,"nested collection did not return");
   mode("ambiguous");
   ScreenLabService.ScrollScan ambiguous=scan("down");
   require(ambiguous.complete&&ambiguous.unique()==null&&ambiguous.matches.size()==2,"multiple vertical lists must be rejected");
   mode("horizontal");
   ScreenLabService.ScrollScan horizontal=scan("down");
   require(horizontal.complete&&horizontal.matches.isEmpty(),"horizontal collection must not be selected");
   result.putString("stream","\nNAMA_SCROLL_QA_PASS: native list, nested collection down/up, ambiguous and horizontal rejection\n");
   finish(Activity.RESULT_OK,result);
  }catch(Throwable failure){
   StringWriter sw=new StringWriter();failure.printStackTrace(new PrintWriter(sw));
   result.putString("stream","\nNAMA_SCROLL_QA_FAIL: "+sw+"\n");finish(Activity.RESULT_CANCELED,result);
  }
 }
 private void mode(String mode){runOnMainSync(()->fixture.showMode(mode));waitForIdleSync();SystemClock.sleep(400);}
 private AccessibilityNodeInfo root(){
  for(int i=0;i<30;i++){
   AccessibilityNodeInfo r=ui.getRootInActiveWindow();
   if(r!=null){if(pkg.contentEquals(String.valueOf(r.getPackageName())))return r;r.recycle();}
   SystemClock.sleep(100);
  }
  throw new AssertionError("fixture not foreground");
 }
 private ScreenLabService.ScrollScan scan(String direction){
  AccessibilityNodeInfo r=root();try{return ScreenLabService.scrollScan(r,pkg,direction);}finally{r.recycle();}
 }
 private void dispatch(ScreenLabService.ScrollTarget target,String direction){
  AccessibilityNodeInfo r=root(),node=null;
  try{
   ScreenLabService.ScrollTarget fresh=ScreenLabService.scrollScan(r,pkg,direction).unique();
   require(target.same(fresh),"fixture target changed before dispatch");
   node=AccessibilityNodeInfo.obtain(r);
   for(int index:fresh.element.path()){
    AccessibilityNodeInfo child=node.getChild(index);node.recycle();node=child;
    require(node!=null,"fixture target missing");
   }
   require(node.refresh()&&node.performAction(fresh.androidAction),"Android rejected scroll action");
  }finally{if(node!=null)node.recycle();r.recycle();}
 }
 private void waitValue(IntSupplier read,boolean positive,String reason){
  for(int i=0;i<30;i++){
   int[] v={-1};runOnMainSync(()->v[0]=read.getAsInt());
   if(positive?v[0]>0:v[0]==0)return;
   SystemClock.sleep(100);
  }
  throw new AssertionError(reason);
 }
}
