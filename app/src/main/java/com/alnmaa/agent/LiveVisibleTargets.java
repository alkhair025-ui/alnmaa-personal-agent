package com.alnmaa.agent;

import android.graphics.Rect;
import android.os.Build;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

/** Match a user-requested visible label to its nearest clickable ancestor.
 * Local only. Unknown controls require explicit review. No gesture or coordinate fallback. */
final class LiveVisibleTargets {
 private static final int MAX_NODES=700,MAX_DEPTH=20,MAX_MATCHES=16;
 static final class Target {
  final int[] path;
  final String label,id,cls;
  final Rect bounds;
  Target(int[] p,String l,AccessibilityNodeInfo n){
   path=p;label=l;id=n.getViewIdResourceName();cls=String.valueOf(n.getClassName());
   bounds=new Rect();n.getBoundsInScreen(bounds);
  }
  boolean same(Target o){
   return o!=null&&Arrays.equals(path,o.path)&&label.equals(o.label)&&
     Objects.equals(id,o.id)&&cls.equals(o.cls)&&bounds.equals(o.bounds);
  }
 }
 static final class Result {
  final List<Target> matches=new ArrayList<>();
  int visited;
  boolean incomplete;
  Target unique(){return !incomplete&&matches.size()==1?matches.get(0):null;}
 }
 private static boolean safe(AccessibilityNodeInfo n,String pkg){
  return n.getPackageName()!=null&&pkg.contentEquals(n.getPackageName())&&
   n.isVisibleToUser()&&n.isEnabled()&&!n.isPassword()&&!n.isEditable()&&
   !(Build.VERSION.SDK_INT>=34&&n.isAccessibilityDataSensitive());
 }
 private static boolean clickable(AccessibilityNodeInfo n){
  String c=String.valueOf(n.getClassName());
  return n.isClickable()&&!n.isCheckable()&&!n.isSelected()&&!c.endsWith("Switch")&&
   !c.endsWith("CheckBox")&&!c.endsWith("RadioButton")&&!c.endsWith("ToggleButton");
 }
 static String normalize(String s){
  if(s==null)return "";
  return s.toLowerCase(Locale.ROOT).replaceAll("[\\p{M}\\u0640]","")
   .replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ة','ه').replace('ى','ي')
   .replaceAll("\\s+"," ").trim();
 }
 static boolean permittedLabel(String raw){
  String s=normalize(raw);
  if(s.isEmpty()||s.length()>120||raw.indexOf('\n')>=0||raw.indexOf('\r')>=0)return false;
  for(String word:new String[]{"send","submit","publish","purchase","buy","pay","delete","remove","erase","reset","confirm","approve","allow","accept","install","uninstall","transfer","password","permission","security","sign in","log in","register","share","ارسال","ابعت","ابعث","نشر","شراء","دفع","حذف","ازاله","مسح","تاكيد","موافق","سماح","تثبيت","تحويل","كلمه المرور","صلاحيات","امان","مشاركه","تسجيل الدخول"})
   if(s.contains(word))return false;
  return true;
 }
 private static String matchLabel(AccessibilityNodeInfo n,String wanted){
  for(CharSequence raw:new CharSequence[]{n.getText(),n.getContentDescription()}){
   if(raw==null)continue;
   String s=raw.toString().trim();
   if(permittedLabel(s)&&normalize(s).equals(wanted))return s;
  }
  return "";
 }
 private static void walk(AccessibilityNodeInfo n,String pkg,String wanted,int[] path,
                          AccessibilityNodeInfo parent,int[] parentPath,Result result){
  if(++result.visited>MAX_NODES||path.length>MAX_DEPTH){result.incomplete=true;return;}
  if(!safe(n,pkg))return;
  AccessibilityNodeInfo candidate=clickable(n)?n:parent;
  int[] candidatePath=clickable(n)?path:parentPath;
  String l=matchLabel(n,wanted);
  if(candidate!=null&&!l.isEmpty()){
   // Refuse explicit sensitive labels on the clickable ancestor, even if its child matches.
   CharSequence a=candidate.getText(),b=candidate.getContentDescription();
   if((a==null||a.length()==0||permittedLabel(a.toString()))&&
      (b==null||b.length()==0||permittedLabel(b.toString()))){
    boolean exists=false;
    for(Target t:result.matches)if(Arrays.equals(t.path,candidatePath)){exists=true;break;}
    if(!exists){
     Target t=new Target(candidatePath,l,candidate);
     if(!t.bounds.isEmpty()){
      if(result.matches.size()>=MAX_MATCHES){result.incomplete=true;return;}
      result.matches.add(t);
     }
    }
   }
  }
  for(int i=0;i<n.getChildCount()&&!result.incomplete;i++){
   AccessibilityNodeInfo child=n.getChild(i);if(child==null)continue;
   int[] next=Arrays.copyOf(path,path.length+1);next[path.length]=i;
   try{walk(child,pkg,wanted,next,candidate,candidatePath,result);}finally{child.recycle();}
  }
 }
 static Result find(AccessibilityNodeInfo root,String pkg,String requested){
  Result result=new Result();
  if(root==null||pkg==null||requested==null||!permittedLabel(requested)){result.incomplete=true;return result;}
  walk(root,pkg,normalize(requested),new int[0],null,null,result);return result;
 }
 static boolean click(AccessibilityNodeInfo root,String pkg,String requested,Target expected){
  Target fresh=find(root,pkg,requested).unique();
  if(fresh==null||!fresh.same(expected))return false;
  AccessibilityNodeInfo n=AccessibilityNodeInfo.obtain(root);
  try{
   for(int i:fresh.path){
    if(!safe(n,pkg))return false;
    AccessibilityNodeInfo child=n.getChild(i);n.recycle();n=child;if(n==null)return false;
   }
   if(!safe(n,pkg)||!clickable(n)||!Objects.equals(fresh.id,n.getViewIdResourceName())||
      !fresh.cls.equals(String.valueOf(n.getClassName())))return false;
   Rect b=new Rect();n.getBoundsInScreen(b);
   return fresh.bounds.equals(b)&&n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
  }finally{if(n!=null)n.recycle();}
 }
}
