package com.alnmaa.agent;
/** Short-lived reference to the user's previous, locally grounded chat mention.
 * Never trust assistant assertions or infer a recipient from model history. */
final class V3ChatReference {
 private String pkg="",title="";
 private long expires;
 void remember(String account,String visibleTitle,long now){
  clear();
  if(account!=null&&!account.isEmpty()&&visibleTitle!=null&&!visibleTitle.isEmpty()){
   pkg=account;title=visibleTitle;expires=now+30000;
  }
 }
 String resolve(String raw,String account,long now){
  if(now>expires||!pkg.equals(account)||!V3SpokenChat.referenceOpen(raw))return "";
  return title;
 }
 void clear(){pkg="";title="";expires=0;}
}
