package com.alnmaa.agent;

/** Session-only user-requested share draft. Never stores or searches media files. */
final class LiveShareRequest {
 final String kind,text,destination;
 private LiveShareRequest(String kind,String text,String destination){
  this.kind=kind;this.text=text;this.destination=destination;
 }
 static LiveShareRequest create(String kind,String text,String destination){
  if(kind==null||text==null||destination==null)return null;
  if(!("text".equals(kind)||"image".equals(kind)||"video".equals(kind)||"file".equals(kind)))return null;
  if(text.length()>2000||destination.length()>160||("text".equals(kind)&&text.trim().isEmpty()))return null;
  return new LiveShareRequest(kind,text,destination);
 }
 String label(){
  switch(kind){case "image":return "صورة";case "video":return "فيديو";case "file":return "ملف";default:return "نص";}
 }
 String mime(){
  switch(kind){case "image":return "image/*";case "video":return "video/*";case "file":return "*/*";default:return "text/plain";}
 }
 boolean acceptsMime(String type){
  if("text".equals(kind))return "text/plain".equals(type);
  if(type==null||!type.matches("[A-Za-z0-9!#$&^_.+-]+/[A-Za-z0-9!#$&^_.+-]+"))return false;
  if("image".equals(kind))return type.startsWith("image/");
  if("video".equals(kind))return type.startsWith("video/");
  return "file".equals(kind);
 }
}
