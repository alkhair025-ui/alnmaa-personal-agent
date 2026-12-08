package com.alnmaa.agent;
import android.graphics.*;
import java.util.*;

/* Java adaptation of OpenPhoneUse MarkPainter.kt, commit
 * 474af3dc172fb3580f23f5e2a819eb62d79c866d.
 * Copyright (c) 2026 joungminsung; MIT, see third_party/OpenPhoneUse-LICENSE.txt.
 * Local preview only; no model, file or network access. */
final class V4MarkPainter {
 private static final int[] COLORS={0xffe6194b,0xff0082c8,0xff3ca03c,0xfff58230,0xff911eb4,0xff008080,0xffaa6e28,0xff800000};
 static boolean paint(Bitmap bitmap,V4ScreenIndex.Snapshot local){
  if(bitmap==null||bitmap.isRecycled()||!bitmap.isMutable()||local==null||!local.complete||local.size()==0)return false;
  Paint text=new Paint(Paint.ANTI_ALIAS_FLAG);text.setColor(Color.WHITE);
  text.setTextSize(V4MarkLayout.textSize(bitmap.getWidth(),bitmap.getHeight()));text.setFakeBoldText(true);
  List<V4MarkLayout.Tag> tags=V4MarkLayout.place(local,1f,bitmap.getWidth(),bitmap.getHeight(),text::measureText);
  if(tags.size()!=local.size())return false;
  Canvas canvas=new Canvas(bitmap);
  Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);line.setStyle(Paint.Style.STROKE);line.setStrokeWidth(Math.max(1.5f,text.getTextSize()/9));
  Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);fill.setStyle(Paint.Style.FILL);
  for(V4MarkLayout.Tag t:tags){line.setColor(COLORS[(t.index-1)%COLORS.length]);canvas.drawRect(t.box.left,t.box.top,t.box.right,t.box.bottom,line);}
  for(V4MarkLayout.Tag t:tags){
   fill.setColor(COLORS[(t.index-1)%COLORS.length]);canvas.drawRect(t.tag.left,t.tag.top,t.tag.right,t.tag.bottom,fill);
   canvas.drawText(t.label,t.tag.left+t.pad,t.tag.bottom-t.pad-text.descent()/2,text);
  }
  return true;
 }
 private V4MarkPainter(){}
}
