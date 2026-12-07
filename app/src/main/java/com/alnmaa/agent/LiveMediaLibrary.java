package com.alnmaa.agent;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.ContentResolver;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.provider.MediaStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** On-device metadata search; no upload, background indexing, or raw filesystem traversal. */
final class LiveMediaLibrary {
 static final int LIMIT=40;
 static final class Entry {
  final Uri uri;final String name,mime;
  Entry(Uri u,String n,String m){uri=u;name=n;mime=m;}
 }
 private static boolean granted(Context c,String p){return c.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
 static boolean visual(String kind){return "image".equals(kind)||"video".equals(kind);}
 static boolean canSearch(Context c,String kind){
  if(!visual(kind))return false;
  if(Build.VERSION.SDK_INT<33)return granted(c,Manifest.permission.READ_EXTERNAL_STORAGE);
  return granted(c,"image".equals(kind)?Manifest.permission.READ_MEDIA_IMAGES:Manifest.permission.READ_MEDIA_VIDEO)
    ||(Build.VERSION.SDK_INT>=34&&granted(c,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED));
 }
 static String[] permissions(String kind){
  if(!visual(kind))return new String[0];
  if(Build.VERSION.SDK_INT<33)return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
  String p="image".equals(kind)?Manifest.permission.READ_MEDIA_IMAGES:Manifest.permission.READ_MEDIA_VIDEO;
  return Build.VERSION.SDK_INT>=34?new String[]{p,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED}:new String[]{p};
 }
 static List<Entry> search(Context c,String kind,String query,CancellationSignal cancel){
  if(!canSearch(c,kind))throw new SecurityException("Media permission not granted");
  if(query==null||query.length()>160)throw new IllegalArgumentException("Invalid search");
  Uri base="image".equals(kind)?MediaStore.Images.Media.EXTERNAL_CONTENT_URI:MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
  String id=MediaStore.MediaColumns._ID,name=MediaStore.MediaColumns.DISPLAY_NAME,mime=MediaStore.MediaColumns.MIME_TYPE;
  Bundle args=new Bundle();
  String term=query.trim().toLowerCase(Locale.ROOT);
  if(!term.isEmpty()){
   String escaped=term.replace("\\","\\\\").replace("%","\\%").replace("_","\\_");
   args.putString(ContentResolver.QUERY_ARG_SQL_SELECTION,name+" LIKE ? ESCAPE '\\'");
   args.putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,new String[]{"%"+escaped+"%"});
  }
  args.putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS,new String[]{MediaStore.MediaColumns.DATE_ADDED,id});
  args.putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION,ContentResolver.QUERY_SORT_DIRECTION_DESCENDING);
  args.putInt(ContentResolver.QUERY_ARG_LIMIT,LIMIT);
  List<Entry> results=new ArrayList<>();
  try(Cursor cur=c.getContentResolver().query(base,new String[]{id,name,mime},args,cancel)){
   if(cur==null)return results;
   while(results.size()<LIMIT&&cur.moveToNext()){
    if(cancel!=null)cancel.throwIfCanceled();
    String n=cur.getString(1),m=cur.getString(2);
    if(n==null||m==null||!m.startsWith(kind+"/"))continue;
    // Recheck the filter locally in case a media provider ignores query arguments.
    if(!term.isEmpty()&&!n.toLowerCase(Locale.ROOT).contains(term))continue;
    results.add(new Entry(ContentUris.withAppendedId(base,cur.getLong(0)),n,m));
   }
  }
  return results;
 }
}
