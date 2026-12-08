package com.alnmaa.agent;

import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

/** Local draft writing, never submission. Append to the active ordinary text field
 * or a unique clearly identified editor. Existing text is preserved. */
final class LiveDraftInput {
 private static final int MAX_NODES=1200,MAX_DEPTH=28,MAX_TEXT=16000,MAX_DRAFT=64000;
 private static final Set<String> COMPOSERS=new HashSet<>(Arrays.asList(
  "message","type a message","write a message","enter message","enter a message",
  "write message","your message","message text","compose message",
  "رساله","الرساله","اكتب رساله","اكتب رساله هنا","اكتب الرساله","اكتب رسالتك","نص الرساله","رساله نصيه","ادخل رسالتك","ادخل الرساله","اكتب هنا"));
 static final class Selection implements AutoCloseable {
  final String status;
  final AccessibilityNodeInfo node;
  final String existing;
  final boolean showingHint;
  Selection(String status,AccessibilityNodeInfo node){this.status=status;this.node=node;
   this.existing=node==null||node.getText()==null?"":node.getText().toString();
   this.showingHint=node!=null&&node.isShowingHintText();
  }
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
 static boolean eligible(AccessibilityNodeInfo n,String pkg,int window){
  if(!sameWindow(n,pkg,window)||!n.isVisibleToUser()||!n.isEnabled()||!n.isEditable()
    ||protectedNode(n)||sensitiveLabel(n)||!ordinaryText(n))return false;
  Rect rect=new Rect();n.getBoundsInScreen(rect);if(rect.isEmpty())return false;
  for(AccessibilityNodeInfo.AccessibilityAction a:n.getActionList())
   if(a.getId()==AccessibilityNodeInfo.ACTION_SET_TEXT)return true;
  return false;
 }
 private static boolean composer(AccessibilityNodeInfo n){
  return COMPOSERS.contains(norm(n.getHintText()))||COMPOSERS.contains(norm(n.getContentDescription()))
   ||(n.isShowingHintText()&&COMPOSERS.contains(norm(n.getText())));
 }
 // Only a reported hint (or no text) is treated as empty. If an app fails to
 // report its hint state, preserve the exposed string rather than deleting text.
 private static String value(AccessibilityNodeInfo n){
  CharSequence raw=n.getText();
  return raw==null||n.isShowingHintText()?"":raw.toString();
 }
 private static boolean whatsappEmptyComposer(AccessibilityNodeInfo root,AccessibilityNodeInfo editor,String pkg,String value){
  if(!("com.whatsapp".equals(pkg)||"com.whatsapp.w4b".equals(pkg))
     ||!(pkg+":id/entry").equals(editor.getViewIdResourceName())
     ||!COMPOSERS.contains(norm(value))||editor.getTextSelectionEnd()>0)return false;
  // WhatsApp displays its voice-note control in place of Send for an empty composer.
  List<AccessibilityNodeInfo> controls=root.findAccessibilityNodeInfosByViewId(pkg+":id/voice_note_btn");
  if(controls==null)return false;
  boolean visible=false;
  for(AccessibilityNodeInfo control:controls){
   try{if(control.isVisibleToUser()&&control.isEnabled()&&sameWindow(control,pkg,editor.getWindowId()))visible=true;}
   finally{control.recycle();}
  }
  return visible;
 }
 static String composerValue(AccessibilityNodeInfo root,String pkg,Selection field){
  if(field==null||field.node==null)return null;
  String before=value(field.node);
  return !before.isEmpty()&&whatsappEmptyComposer(root,field.node,pkg,before)?"":before;
 }
 static String expectedText(AccessibilityNodeInfo root,String pkg,Selection field,String addition){
  String before=composerValue(root,pkg,field);return before==null?null:merge(before,addition);
 }
 private static String merge(String before,String addition){return V4DraftText.merge(before,addition);}
 static boolean validRequest(String text){return V4DraftText.validRequest(text);}
 private static final class Scan {
  int visited,focusedCount,composerCount,eligibleCount;
  boolean incomplete,protectedFocus;
  AccessibilityNodeInfo focused,composer,onlyEditor;
  void close(){if(focused!=null)focused.recycle();if(composer!=null)composer.recycle();if(onlyEditor!=null)onlyEditor.recycle();}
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
   if(safe){
    if(++scan.eligibleCount==1)scan.onlyEditor=AccessibilityNodeInfo.obtain(n);
    if(composer(n)&&++scan.composerCount==1)scan.composer=AccessibilityNodeInfo.obtain(n);
   }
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
   if(WhatsAppBusinessTrial.PACKAGE.equals(pkg)){
    List<AccessibilityNodeInfo> nodes=root.findAccessibilityNodeInfosByViewId(pkg+":id/entry");
    AccessibilityNodeInfo composer=null;int count=0;
    if(nodes!=null)for(AccessibilityNodeInfo n:nodes){
     try{if(eligible(n,pkg,root.getWindowId())&&++count==1)composer=AccessibilityNodeInfo.obtain(n);}
     finally{n.recycle();}
    }
    if(count==1)return new Selection("draft_field_ready",composer);
    if(composer!=null)composer.recycle();
    return fail(count>1?"draft_field_ambiguous":"draft_field_focus_required");
   }
   walk(root,pkg,root.getWindowId(),0,scan);
   if(scan.incomplete)return fail("draft_field_scan_incomplete");
   if(scan.protectedFocus)return fail("draft_field_protected");
   if(scan.focusedCount>1)return fail("draft_field_ambiguous");
   if(scan.focusedCount==0&&scan.composerCount>1)return fail("draft_field_ambiguous");
   AccessibilityNodeInfo chosen=scan.focusedCount==1?scan.focused:scan.composerCount==1?scan.composer:scan.eligibleCount==1?scan.onlyEditor:null;
   if(chosen==null)return fail(scan.eligibleCount>1?"draft_field_ambiguous":"draft_field_focus_required");
   return new Selection("draft_field_ready",AccessibilityNodeInfo.obtain(chosen));
  }catch(RuntimeException ex){return fail("draft_field_unavailable");}
  finally{scan.close();}
 }
 private static boolean identical(AccessibilityNodeInfo expected,AccessibilityNodeInfo current){
  if(expected==null||current==null||!expected.equals(current)||expected.getWindowId()!=current.getWindowId()
   ||!Objects.equals(expected.getViewIdResourceName(),current.getViewIdResourceName())
   ||!Objects.equals(expected.getClassName(),current.getClassName()))return false;
  return true; // The same editor can move when its keyboard or line count changes.
 }
 /** Invoked after the writer's final field refresh, value comparison and
  * length check, immediately before the one actual Android mutation. */
 interface WriteBoundary {boolean allow(Selection current,String combined);}
 static String write(AccessibilityNodeInfo fresh,String pkg,Selection expected,String text){
  return write(fresh,pkg,expected,text,(WriteBoundary)null);
 }
 static String write(AccessibilityNodeInfo fresh,String pkg,Selection expected,String text,WriteBoundary boundary){
  if(!validRequest(text))return "invalid_draft";
  if(expected==null||expected.node==null)return "draft_field_unavailable";
  try(Selection current=select(fresh,pkg)){
   if(current.node==null)return current.status;
   if(!identical(expected.node,current.node)||!current.node.refresh()
      ||!eligible(current.node,pkg,fresh.getWindowId()))return "draft_field_changed";
   // The fresh selection must still represent the same contents as the first
   // selection. Never overwrite text typed by the user between the two reads.
   String actual=current.node.getText()==null?"":current.node.getText().toString();
   if(!expected.existing.equals(actual)||!current.existing.equals(actual)
      ||expected.showingHint!=current.node.isShowingHintText()
      ||current.showingHint!=current.node.isShowingHintText())return "draft_field_changed";
   String before=value(current.node);
   if(!before.isEmpty()&&whatsappEmptyComposer(fresh,current.node,pkg,before))before="";
   String combined=merge(before,text);
   int max=current.node.getMaxTextLength();
   if(!V4DraftText.withinLimit(combined,max))
    return "draft_length_limit_preserved";
   Bundle args=new Bundle();args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,combined);
   if(boundary!=null&&!boundary.allow(current,combined))return "draft_field_changed";
   if(!current.node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args))return "draft_write_unavailable";
   // Read back the edited field locally. Never send or submit the draft.
   if(current.node.refresh()&&combined.contentEquals(current.node.getText()==null?"":current.node.getText()))
    return before.isEmpty()?"draft_text_verified_not_sent":"draft_appended_verified_not_sent";
   return "draft_text_requested_not_verified";
  }catch(RuntimeException ex){return "draft_write_unavailable";}
 }
 // Compatibility for the previous review handler during migration. It cannot
 // erase an existing value and uses the same append-only writer.
 static String write(AccessibilityNodeInfo fresh,String pkg,Selection expected,String text,boolean unused){
  return write(fresh,pkg,expected,text);
 }
}
