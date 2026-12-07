package com.alnmaa.agent;

import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

/** Local draft writing, never submission. Only a current empty ordinary text field
 * or a unique clearly labeled message composer is eligible. Existing text is preserved. */
final class LiveDraftInput {
 private static final int MAX_NODES=700,MAX_DEPTH=22;
 private static final Set<String> COMPOSERS=new HashSet<>(Arrays.asList(
  "message","type a message","write a message","enter message","enter a message",
  "write message","your message","message text","compose message",
  "رساله","الرساله","اكتب رساله","اكتب رساله هنا","اكتب الرساله","اكتب رسالتك","نص الرساله","رساله نصيه","ادخل رسالتك","ادخل الرساله","اكتب هنا"));
 static final class Selection implements AutoCloseable {
  final String status;
  final AccessibilityNodeInfo node;
  Selection(String status,AccessibilityNodeInfo node){this.status=status;this.node=node;}
  @Override public void close(){if(node!=null)node.recycle();}
 }
 private static Selection fail(String status){return new Selection(status,null);}
 private static String norm(CharSequence s){return s==null?"":LiveVisibleTargets.normalize(s.toString());}
 private static boolean sameWindow(AccessibilityNodeInfo n,String pkg,int window){
  return n.getPackageName()!=null&&pkg.contentEquals(n.getPackageName())&&n.getWindowId()==window;
 }
 private static boolean protectedNode(AccessibilityNodeInfo n){
  return n.isPassword()||(Build.VERSION.SDK_INT>=34&&n.isAccessibilityDataSensitive());
 }
 private static boolean sensitiveLabel(AccessibilityNodeInfo n){
  String meta=norm(n.getHintText())+" "+norm(n.getContentDescription())+" "+norm(n.getViewIdResourceName());
  for(String x:new String[]{"password","passwd","passcode","credential","otp","one time","one-time","verification","security code","security_code","card number","card_number","cvv","cvc","pin code","pin_code","login","sign in","كلمه المرور","كلمه السر","رمز التحقق","رمز الامان","رمز الدخول","رقم البطاقه","رقم سري","تسجيل الدخول"})
   if(meta.contains(x))return true;
  return meta.matches(".*(?:^|[^\\p{L}\\p{N}])pin(?:$|[^\\p{L}\\p{N}]).*");
 }
 private static boolean ordinaryText(AccessibilityNodeInfo n){
  int type=n.getInputType();
  if((type&InputType.TYPE_MASK_CLASS)!=InputType.TYPE_CLASS_TEXT)return false;
  int variation=type&InputType.TYPE_MASK_VARIATION;
  return variation==InputType.TYPE_TEXT_VARIATION_NORMAL
      ||variation==InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE
      ||variation==InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE;
 }
 private static boolean eligible(AccessibilityNodeInfo n,String pkg,int window){
  if(!sameWindow(n,pkg,window)||!n.isVisibleToUser()||!n.isEnabled()||!n.isEditable()
    ||protectedNode(n)||sensitiveLabel(n)||!ordinaryText(n))return false;
  Rect rect=new Rect();n.getBoundsInScreen(rect);if(rect.isEmpty())return false;
  for(AccessibilityNodeInfo.AccessibilityAction a:n.getActionList())
   if(a.getId()==AccessibilityNodeInfo.ACTION_SET_TEXT)return true;
  return false;
 }
 private static boolean composer(AccessibilityNodeInfo n){
  return COMPOSERS.contains(norm(n.getHintText()))||COMPOSERS.contains(norm(n.getContentDescription()))
   ||COMPOSERS.contains(norm(n.getText()));
 }
 private static boolean empty(AccessibilityNodeInfo n){
  CharSequence text=n.getText();
  return text==null||text.length()==0||n.isShowingHintText();
 }
 // Some custom editors expose the placeholder as text but omit isShowingHintText.
 // Do not assume it is empty: offer a one-time, local confirmation of replacement
 // only for a plausible placeholder. Never silently overwrite an existing draft.
 private static boolean possibleHint(AccessibilityNodeInfo n){
  String text=norm(n.getText()),hint=norm(n.getHintText());
  return !text.isEmpty()&&!empty(n)&&
    (COMPOSERS.contains(text)||(!hint.isEmpty()&&hint.equals(text)&&COMPOSERS.contains(hint)));
 }
 private static final class Scan {
  int visited,focusedCount,composerCount;
  boolean incomplete,protectedFocus;
  AccessibilityNodeInfo focused,composer;
  void close(){if(focused!=null)focused.recycle();if(composer!=null)composer.recycle();}
 }
 private static void walk(AccessibilityNodeInfo n,String pkg,int window,int depth,Scan scan){
  if(++scan.visited>MAX_NODES||depth>MAX_DEPTH){scan.incomplete=true;return;}
  if(!sameWindow(n,pkg,window)||!n.isVisibleToUser())return;
  if(protectedNode(n)){
   if(n.isFocused())scan.protectedFocus=true;
   return;
  }
  if(n.isEditable()){
   boolean safe=eligible(n,pkg,window);
   if(n.isFocused()){
    if(!safe)scan.protectedFocus=true;
    else if(++scan.focusedCount==1)scan.focused=AccessibilityNodeInfo.obtain(n);
   }
   if(safe&&composer(n)&&++scan.composerCount==1)scan.composer=AccessibilityNodeInfo.obtain(n);
   return;
  }
  for(int i=0;i<n.getChildCount()&&!scan.incomplete;i++){
   AccessibilityNodeInfo child=n.getChild(i);if(child==null)continue;
   try{walk(child,pkg,window,depth+1,scan);}finally{child.recycle();}
  }
 }
 static Selection select(AccessibilityNodeInfo root,String pkg){
  if(root==null||pkg==null||protectedNode(root))return fail("draft_field_unavailable");
  Scan scan=new Scan();
  try{
   // Never fall back to a different field when the actual input focus is protected.
   AccessibilityNodeInfo focused=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
   if(focused!=null)try{
    if(focused.isEditable()&&!eligible(focused,pkg,root.getWindowId()))return fail("draft_field_protected");
   }finally{focused.recycle();}
   walk(root,pkg,root.getWindowId(),0,scan);
   if(scan.incomplete)return fail("draft_field_scan_incomplete");
   if(scan.protectedFocus)return fail("draft_field_protected");
   if(scan.focusedCount>1)return fail("draft_field_ambiguous");
   if(scan.focusedCount==0&&scan.composerCount>1)return fail("draft_field_ambiguous");
   AccessibilityNodeInfo chosen=scan.focusedCount==1?scan.focused:scan.composerCount==1?scan.composer:null;
   if(chosen==null)return fail("draft_field_focus_required");
   if(!empty(chosen)){
    if(possibleHint(chosen))return new Selection("draft_hint_review_required",AccessibilityNodeInfo.obtain(chosen));
    return fail("draft_field_nonempty");
   }
   return new Selection("draft_field_ready",AccessibilityNodeInfo.obtain(chosen));
  }catch(RuntimeException ex){return fail("draft_field_unavailable");}
  finally{scan.close();}
 }
 private static boolean identical(AccessibilityNodeInfo expected,AccessibilityNodeInfo current){
  if(expected==null||current==null||!expected.equals(current)||expected.getWindowId()!=current.getWindowId()
   ||!Objects.equals(expected.getViewIdResourceName(),current.getViewIdResourceName())
   ||!Objects.equals(expected.getClassName(),current.getClassName()))return false;
  Rect a=new Rect(),b=new Rect();expected.getBoundsInScreen(a);current.getBoundsInScreen(b);
  return a.equals(b);
 }
 static String write(AccessibilityNodeInfo fresh,String pkg,Selection expected,String text){
  return write(fresh,pkg,expected,text,false);
 }
 static String write(AccessibilityNodeInfo fresh,String pkg,Selection expected,String text,boolean confirmedHint){
  if(text==null||text.trim().isEmpty()||text.length()>2000)return "invalid_draft";
  if(expected==null||expected.node==null)return "draft_field_unavailable";
  try(Selection current=select(fresh,pkg)){
   if(current.node==null)return current.status;
   if(!identical(expected.node,current.node)||!current.node.refresh()
      ||!eligible(current.node,pkg,fresh.getWindowId())
      ||(!current.node.isFocused()&&!composer(current.node)))return "draft_field_changed";
   if(!empty(current.node)){
    if(!possibleHint(current.node))return "draft_field_nonempty";
    if(!confirmedHint)return "draft_hint_review_required";
    if(!"draft_hint_review_required".equals(expected.status)
      ||!Objects.equals(String.valueOf(expected.node.getText()),String.valueOf(current.node.getText())))
     return "draft_field_changed";
   }
   Bundle args=new Bundle();args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text);
   if(!current.node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args))return "draft_write_unavailable";
   // Read back only this field; never transmit its contents or trigger IME/send.
   if(current.node.refresh()&&text.contentEquals(current.node.getText()==null?"":current.node.getText()))
    return "draft_text_verified_not_sent";
   return "draft_text_requested_not_verified";
  }catch(RuntimeException ex){return "draft_write_unavailable";}
 }
}
