package com.alnmaa.agent;

import android.graphics.Rect;
import android.os.Build;
import android.view.accessibility.AccessibilityNodeInfo;
import java.text.Normalizer;
import java.util.*;

/** Visible labels and collection rows: ranked local name matching, followed by
 * explicit local review and fresh-node validation. No arbitrary gestures,
 * screen coordinates, submission, or extraction of message previews. */
final class LiveVisibleTargets {
 private static final int MAX_NODES=1200,MAX_DEPTH=28,MAX_MATCHES=24,MAX_ANCESTOR_DISTANCE=7;
 private static final String[] BLOCKED={"send","submit","publish","purchase","buy","pay","delete","remove","erase","reset","confirm","approve","allow","accept","install","uninstall","transfer","password","permission","security","sign in","log in","register","share","ارسال","ابعت","ابعث","نشر","شراء","دفع","حذف","ازاله","مسح","تاكيد","موافق","سماح","تثبيت","تحويل","كلمه المرور","صلاحيات","امان","مشاركه","تسجيل الدخول"};
 static final class Target {
  final int[] path;
  final String label,id,cls;
  final Rect bounds;
  final int score,window;
  final boolean chatTitle;
  Target(int[] p,String l,int rank,AccessibilityNodeInfo n,boolean chatTitle){
   this.chatTitle=chatTitle;
   path=p.clone();label=l;score=rank;id=n.getViewIdResourceName();cls=String.valueOf(n.getClassName());window=n.getWindowId();
   bounds=new Rect();n.getBoundsInScreen(bounds);
  }
  boolean same(Target o){
   return o!=null&&chatTitle==o.chatTitle&&window==o.window&&Arrays.equals(path,o.path)&&label.equals(o.label)&&
     Objects.equals(id,o.id)&&cls.equals(o.cls)&&bounds.equals(o.bounds);
  }
 }
 static final class Result {
  final List<Target> matches=new ArrayList<>();
  boolean chatOnly,exactOnly,spokenOnly;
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
  if(!n.isClickable()||n.isScrollable()||n.isCheckable()||n.isSelected()||n.getCollectionInfo()!=null)return false;
  return !c.endsWith("Switch")&&!c.endsWith("CheckBox")&&!c.endsWith("RadioButton")&&!c.endsWith("ToggleButton");
 }
 static String normalize(String s){
  if(s==null)return "";
  String x=Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
   .replaceAll("[\\p{M}\\u0640\\p{Cf}]","")
   .replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ة','ه').replace('ى','ي').replace('ؤ','و').replace('ئ','ي');
  StringBuilder b=new StringBuilder();
  for(int i=0;i<x.length();i++){
   char c=x.charAt(i);int d=Character.digit(c,10);
   b.append(d>=0?(char)('0'+d):c);
  }
  return b.toString().replaceAll("\\s+"," ").trim();
 }
 private static boolean blockedLabel(String s){
  String x=" "+normalize(s).replaceAll("[^\\p{L}\\p{N}]+"," ").trim()+" ";
  for(String word:BLOCKED){
   String w=normalize(word);
   if(x.contains(" "+w+" "))return true;
  }
  // Arabic commands may carry an attached article or pronoun.
  for(String prefix:new String[]{"ارسال","الارسال","احذف","الحذف","حذف","تثبيت","الدفع","دفع","شراء","الشراء","ابعت","ابعث","السماح","سماح","تاكيد","التاكيد","كلمه المرور","رمز التحقق","مشاركه","المشاركه"})
   if(x.startsWith(" "+prefix+" ")||x.startsWith(" "+prefix+":"))return true;
  return false;
 }
 static boolean permittedLabel(String raw){
  if(raw==null||raw.indexOf('\n')>=0||raw.indexOf('\r')>=0)return false;
  String s=normalize(raw);
  return !s.isEmpty()&&s.length()<=120&&!blockedLabel(s);
 }
 /** Composite accessibility descriptions frequently contain the title on the first
  * line followed by a preview or time. Never match the remaining lines. */
 private static String primary(CharSequence raw){
  if(raw==null)return "";
  String s=raw.toString().trim();
  int end=s.length();
  for(char separator:new char[]{'\n','\r','\u2028','\u2029'}){
   int p=s.indexOf(separator);if(p>=0)end=Math.min(end,p);
  }
  s=s.substring(0,end).trim();
  return permittedLabel(s)?s:"";
 }
 private static boolean hasLabel(CharSequence raw){return raw!=null&&raw.length()>0;}
 private static boolean allowedAncestor(AccessibilityNodeInfo n){
  String cls=String.valueOf(n.getClassName());
  for(CharSequence raw:new CharSequence[]{n.getText(),n.getContentDescription()}){
   if(!hasLabel(raw))continue;
   String s=raw.toString();
   if(permittedLabel(s))continue;
   // Permit a composite title only on a non-button row. A multiline control
   // must not turn a forbidden action into a navigable item.
   if(cls.endsWith("Button")||cls.endsWith("ImageButton")||primary(s).isEmpty()||
      !(s.contains("\n")||s.contains("\r")||s.indexOf('\u2028')>=0||s.indexOf('\u2029')>=0))return false;
  }
  return true;
 }
 private static String numbers(String x){
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("[0-9]+").matcher(x);
  StringBuilder b=new StringBuilder();while(m.find())b.append('|').append(m.group());return b.toString();
 }
 private static int rank(String actual,String wanted){
  String a=normalize(actual),b=normalize(wanted);
  if(a.equals(b))return 0;
  // Do not blur the digits in a person's name, contact number, or file name.
  if(!numbers(b).isEmpty()&&!numbers(b).equals(numbers(a)))return AppNameMatcher.NONE;
  if(!numbers(a).isEmpty()&&!numbers(b).isEmpty()&&!numbers(a).equals(numbers(b)))return AppNameMatcher.NONE;
  if(a.length()<3||b.length()<3)return AppNameMatcher.NONE;
  String aa=a.replaceAll("[^\\p{L}\\p{N}]+"," ").trim(),bb=b.replaceAll("[^\\p{L}\\p{N}]+"," ").trim();
  if(!bb.isEmpty()&&(" "+aa+" ").contains(" "+bb+" "))return 6;
  int score=AppNameMatcher.score(a,b);
  return score==AppNameMatcher.NONE?score:score+1;
 }
 private static final class Match {
  final String label;final int score;
  Match(String l,int s){label=l;score=s;}
 }
 private static String rowDescriptionTitle(AccessibilityNodeInfo n){
  CharSequence raw=n.getContentDescription();
  if(raw==null||String.valueOf(n.getClassName()).endsWith("Button"))return primary(raw);
  String s=raw.toString();
  int end=s.length();
  for(char delimiter:new char[]{',','،','·','\n','\r','\u2028','\u2029'}){
   int at=s.indexOf(delimiter);
   if(at>=0)end=Math.min(end,at);
  }
  return primary(s.substring(0,end));
 }
 static boolean telegram(String pkg){return "org.telegram.messenger".equals(pkg)||"org.telegram.messenger.web".equals(pkg);}
 static boolean savedMessagesLabel(String normalized){
  return LiveNavigationPolicy.savedMessagesLabel(normalized);
 }
 private static Match matchLabel(AccessibilityNodeInfo n,String wanted,boolean exactOnly){
  Match best=null;
  String textTitle=primary(n.getText());
  String descriptionTitle=rowDescriptionTitle(n);
  for(String title:new String[]{textTitle,descriptionTitle}){
   if(title.isEmpty())continue;
   int score=exactOnly?(normalize(title).equals(wanted)?0:AppNameMatcher.NONE):rank(title,wanted);
   if(score!=0 && telegram(String.valueOf(n.getPackageName()))
      && savedMessagesLabel(wanted) && savedMessagesLabel(normalize(title)))score=1;
   if(score<AppNameMatcher.NONE&&(best==null||score<best.score))best=new Match(title,score);
  }
  return best;
 }
 private static void record(Result result,Target t){
  for(int i=0;i<result.matches.size();i++){
   Target old=result.matches.get(i);
   if(Arrays.equals(old.path,t.path)){
    if(t.score<old.score||(t.score==old.score&&t.chatTitle&&!old.chatTitle))result.matches.set(i,t);
    return;
   }
  }
  if(result.matches.size()>=MAX_MATCHES){result.incomplete=true;return;}
  if(!t.bounds.isEmpty())result.matches.add(t);
 }
 private static void walk(AccessibilityNodeInfo n,String pkg,String wanted,int[] path,
                          AccessibilityNodeInfo parent,int[] parentPath,Result result){
  if(++result.visited>MAX_NODES||path.length>MAX_DEPTH){result.incomplete=true;return;}
  if(!safe(n,pkg))return;
  boolean direct=path.length>0&&clickable(n);
  // Never walk a label through a checkable control or a scrollable/list container
  // to an unrelated clickable ancestor.
  boolean boundary=n.isCheckable()||n.isScrollable()||n.getCollectionInfo()!=null;
  AccessibilityNodeInfo candidate=direct?n:boundary?null:parent;
  int[] candidatePath=direct?path:boundary?null:parentPath;
  Match match=result.chatOnly?null:matchLabel(n,wanted,result.exactOnly);
  boolean titleNode=(pkg.equals("com.whatsapp")||pkg.equals("com.whatsapp.w4b"))&&
    (pkg+":id/conversations_row_contact_name").equals(n.getViewIdResourceName());
  String rowTitle=titleNode?primary(n.getText()):"";
  if(result.chatOnly){
   match=null;
   if(!rowTitle.isEmpty()){
    int score=result.spokenOnly?(V3SpokenChat.compatible(wanted,rowTitle)?0:AppNameMatcher.NONE):directChatTitle(rowTitle,wanted)?0:result.exactOnly?AppNameMatcher.NONE:rank(rowTitle,wanted);
    String digits=numbers(normalize(wanted));
    if(!result.exactOnly&&score==AppNameMatcher.NONE&&digits.matches("\\|[0-9]{3,}")&&digits.equals(numbers(normalize(rowTitle))))score=20;
    if(score<AppNameMatcher.NONE)match=new Match(rowTitle,score);
   }
  }
  if(candidate!=null&&candidatePath!=null&&path.length-candidatePath.length<=MAX_ANCESTOR_DISTANCE&&
     match!=null&&allowedAncestor(candidate)){
   boolean chatTitle=(pkg.equals("com.whatsapp")||pkg.equals("com.whatsapp.w4b"))
     &&(pkg+":id/conversations_row_contact_name").equals(n.getViewIdResourceName())
     &&normalize(match.label).equals(normalize(primary(n.getText())))
     &&!String.valueOf(candidate.getClassName()).endsWith("Button");
   if(!chatTitle||oneChatTitle(candidate,pkg,match.label))record(result,new Target(candidatePath,match.label,match.score,candidate,chatTitle));
  }
  for(int i=0;i<n.getChildCount()&&!result.incomplete;i++){
   AccessibilityNodeInfo child=n.getChild(i);if(child==null)continue;
   int[] next=Arrays.copyOf(path,path.length+1);next[path.length]=i;
   try{walk(child,pkg,wanted,next,candidate,candidatePath,result);}finally{child.recycle();}
  }
 }
 static String conversationTitle(String normalized){
  for(String prefix:new String[]{"محادثه مع ","دردشه مع ","محادثه ","دردشه ","شات مع ","شات ","chat with ","conversation with "}){
   if(normalized.startsWith(prefix))return normalized.substring(prefix.length()).trim();
  }
  return normalized;
 }
 static Result find(AccessibilityNodeInfo root,String pkg,String requested){
  return find(root,pkg,requested,false);
 }
 static Result find(AccessibilityNodeInfo root,String pkg,String requested,boolean chatOnly){return findInternal(root,pkg,requested,chatOnly,false);}
 static Result findExact(AccessibilityNodeInfo root,String pkg,String requested,boolean chatOnly){return findInternal(root,pkg,requested,chatOnly,true);}
 static Result findSpoken(AccessibilityNodeInfo root,String pkg,String spoken){
  Result result=new Result();result.chatOnly=true;result.exactOnly=true;result.spokenOnly=true;
  if(root==null||pkg==null||!permittedLabel(spoken)){result.incomplete=true;return result;}
  walk(root,pkg,spoken,new int[0],null,null,result);
  return result;
 }
 private static Result findInternal(AccessibilityNodeInfo root,String pkg,String requested,boolean chatOnly,boolean exactOnly){
  Result result=new Result();result.chatOnly=chatOnly;result.exactOnly=exactOnly;
  if(root==null||pkg==null||!permittedLabel(requested)){result.incomplete=true;return result;}
  String wanted=chatOnly?requested:normalize(requested);
  walk(root,pkg,wanted,new int[0],null,null,result);
  if(!result.incomplete&&result.matches.isEmpty()&&!(chatOnly&&exactOnly)){
   String title=conversationTitle(normalize(wanted));
   if(!title.equals(wanted)&&permittedLabel(title)){
    result=new Result();result.chatOnly=chatOnly;result.exactOnly=exactOnly;
    walk(root,pkg,title,new int[0],null,null,result);
   }
  }
  result.matches.sort(Comparator.comparingInt((Target t)->t.score).thenComparingInt(t->t.bounds.top).thenComparingInt(t->t.bounds.left));
  // A full exact title has priority over approximate matches. Other plausible
  // alternatives are retained for explicit user choice.
  if(!result.matches.isEmpty()&&result.matches.get(0).score==0)
   result.matches.removeIf(t->t.score!=0);
  return result;
 }
 /** Do not use a clickable parent spanning multiple conversation titles. */
 private static boolean oneChatTitle(AccessibilityNodeInfo row,String pkg,String title){
  List<AccessibilityNodeInfo> nodes=row.findAccessibilityNodeInfosByViewId(pkg+":id/conversations_row_contact_name");
  if(nodes==null)return false;
  int count=0;boolean match=false;
  for(AccessibilityNodeInfo node:nodes)try{
   if(safe(node,pkg)&&node.getWindowId()==row.getWindowId()){
    count++;match=V3ChatIdentity.exact(node.getText()==null?"":node.getText().toString(),title);
   }
  }finally{node.recycle();}
  return count==1&&match;
 }
 static boolean directChatTitle(String label,String requested){return V3ChatIdentity.exact(label,requested);}
 static boolean openChatHeader(AccessibilityNodeInfo tree,String pkg,String title){
  List<AccessibilityNodeInfo> headers=tree.findAccessibilityNodeInfosByViewId(pkg+":id/conversation_contact_name");
  if(headers==null)return false;
  int count=0;boolean match=false;
  for(AccessibilityNodeInfo node:headers)try{
   if(safe(node,pkg)&&node.getWindowId()==tree.getWindowId()){
    count++;match=node.getText()!=null&&directChatTitle(node.getText().toString(),title);
   }
  }finally{node.recycle();}
  return count==1&&match;
 }
 static boolean click(AccessibilityNodeInfo root,String pkg,String requested,Target expected){
  Result scan=expected!=null&&expected.score==0?findExact(root,pkg,requested,expected.chatTitle):find(root,pkg,requested,expected!=null&&expected.chatTitle);
  return clickMatched(root,pkg,scan,expected);
 }
 static boolean clickSpoken(AccessibilityNodeInfo root,String pkg,String spoken,Target expected){return clickMatched(root,pkg,findSpoken(root,pkg,spoken),expected);}
 /** The V4 pilot only uses the existing unique chat resolver. Check the
  * one-use planning ticket after refreshing the resolved Android node, at
  * the final dispatch boundary; never fall back to a generic click. */
 static boolean clickV4Chat(AccessibilityNodeInfo root,String pkg,String requested,Target expected,boolean spoken,
                             java.util.function.Predicate<Target> beforeClick){
  if(expected==null||!expected.chatTitle||expected.score!=0||beforeClick==null)return false;
  Result scan=spoken?findSpoken(root,pkg,requested):findExact(root,pkg,requested,true);
  if(scan.unique()==null)return false;
  return clickMatched(root,pkg,scan,expected,beforeClick);
 }
 /** Preserve unique exact local label resolution and bind the fresh
  * resolved node to a V4 ticket. No generic index exposed to the model. */
 enum NavigationAttempt {
  REQUESTED, INVALID, AMBIGUOUS, STALE_SCAN, STALE_PATH, STALE_NODE,
  STALE_FINAL_SCAN, STALE_BOUNDS, GATE_DENIED, ANDROID_REJECTED;
  boolean refreshable(){
   return this==STALE_SCAN||this==STALE_PATH||this==STALE_NODE||
          this==STALE_FINAL_SCAN||this==STALE_BOUNDS;
  }
 }
 static boolean clickV4Navigation(AccessibilityNodeInfo root,String pkg,String requested,Target expected,
                                   java.util.function.Predicate<Target> beforeClick){
  return attemptV4Navigation(root,pkg,requested,expected,beforeClick)==NavigationAttempt.REQUESTED;
 }
 /** A scrolling collection may briefly publish an obsolete accessibility
  * snapshot. Refresh once only after a proven pre-dispatch failure. Keep the
  * original full identity, package and window; a different target must be
  * offered through a new planning ticket, not silently substituted here.
  * A denied gate or an attempted Android action is never retried. */
 static NavigationAttempt attemptV4Navigation(AccessibilityNodeInfo root,String pkg,String requested,Target expected,
                                   java.util.function.Predicate<Target> beforeClick){
  if(root==null||pkg==null||expected==null||expected.chatTitle||expected.score!=0||beforeClick==null||
     !normalize(requested).equals(normalize(expected.label)))return NavigationAttempt.INVALID;
  NavigationAttempt first=attemptExact(root,pkg,requested,expected,beforeClick);
  if(!first.refreshable()||!root.refresh()||!safe(root,pkg)||root.getWindowId()!=expected.window)return first;
  return attemptExact(root,pkg,requested,expected,beforeClick);
 }
 private static NavigationAttempt attemptExact(AccessibilityNodeInfo root,String pkg,String requested,Target expected,
                                   java.util.function.Predicate<Target> beforeClick){
  if(!safe(root,pkg)||root.getWindowId()!=expected.window)return NavigationAttempt.INVALID;
  Result scan=findExact(root,pkg,requested,false);
  if(scan.matches.size()>1)return NavigationAttempt.AMBIGUOUS;
  if(scan.unique()==null||!expected.same(scan.unique()))return NavigationAttempt.STALE_SCAN;
  return attemptMatched(root,pkg,scan,expected,beforeClick);
 }
 private static boolean clickMatched(AccessibilityNodeInfo root,String pkg,Result scan,Target expected){
  return clickMatched(root,pkg,scan,expected,null);
 }
 private static boolean clickMatched(AccessibilityNodeInfo root,String pkg,Result scan,Target expected,
                                     java.util.function.Predicate<Target> beforeClick){
  return attemptMatched(root,pkg,scan,expected,beforeClick)==NavigationAttempt.REQUESTED;
 }
 private static NavigationAttempt attemptMatched(AccessibilityNodeInfo root,String pkg,Result scan,Target expected,
                                     java.util.function.Predicate<Target> beforeClick){
  if(expected==null)return NavigationAttempt.INVALID;
  if(scan.incomplete)return NavigationAttempt.STALE_SCAN;
  if(expected.chatTitle&&expected.score==0&&scan.unique()==null)return NavigationAttempt.AMBIGUOUS;
  Target fresh=null;
  for(Target t:scan.matches)if(t.same(expected)){if(fresh!=null)return NavigationAttempt.AMBIGUOUS;fresh=t;}
  if(fresh==null)return NavigationAttempt.STALE_SCAN;
  AccessibilityNodeInfo n=AccessibilityNodeInfo.obtain(root);
  try{
   for(int i:fresh.path){
    if(!safe(n,pkg))return NavigationAttempt.STALE_PATH;
    AccessibilityNodeInfo child=n.getChild(i);n.recycle();n=child;if(n==null)return NavigationAttempt.STALE_PATH;
   }
   if(beforeClick!=null&&!n.refresh())return NavigationAttempt.STALE_NODE;
   if(!safe(n,pkg)||!clickable(n)||!allowedAncestor(n)||n.getWindowId()!=fresh.window||
      !Objects.equals(fresh.id,n.getViewIdResourceName())||!fresh.cls.equals(String.valueOf(n.getClassName())))return NavigationAttempt.STALE_NODE;
   if(beforeClick!=null&&!fresh.chatTitle){
    Result finalScan=findExact(root,pkg,fresh.label,false);
    if(finalScan.matches.size()>1)return NavigationAttempt.AMBIGUOUS;
    Target stillUnique=finalScan.unique();
    if(stillUnique==null||!fresh.same(stillUnique))return NavigationAttempt.STALE_FINAL_SCAN;
   }
   Rect b=new Rect();n.getBoundsInScreen(b);
   if(!fresh.bounds.equals(b))return NavigationAttempt.STALE_BOUNDS;
   if(fresh.chatTitle&&!oneChatTitle(n,pkg,fresh.label))return NavigationAttempt.STALE_NODE;
   if(beforeClick!=null&&!beforeClick.test(fresh))return NavigationAttempt.GATE_DENIED;
   return n.performAction(AccessibilityNodeInfo.ACTION_CLICK)?NavigationAttempt.REQUESTED:NavigationAttempt.ANDROID_REJECTED;
  }finally{if(n!=null)n.recycle();}
 }
}
