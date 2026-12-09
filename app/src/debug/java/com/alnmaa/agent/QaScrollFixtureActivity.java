package com.alnmaa.agent;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;

/** Debug APK only: synthetic data, no network, no real user accounts. */
public final class QaScrollFixtureActivity extends Activity {
 ListView nativeList;
 ForwardList forwardList;
 @Override public void onCreate(Bundle b){super.onCreate(b);showMode("native");}
 void showMode(String mode){
  nativeList=null;forwardList=null;
  FrameLayout root=new FrameLayout(this);
  root.setBackgroundColor(Color.WHITE);
  if("native".equals(mode)){
   nativeList=new ListView(this);
   ArrayList<String> rows=new ArrayList<>();
   for(int i=0;i<100;i++)rows.add("Synthetic row "+i);
   nativeList.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,rows));
   root.addView(nativeList,new FrameLayout.LayoutParams(-1,-1));
  }else if("nested".equals(mode)){
   HorizontalParent outer=new HorizontalParent();
   forwardList=new ForwardList(true);
   outer.addView(forwardList,new FrameLayout.LayoutParams(-1,-1));
   root.addView(outer,new FrameLayout.LayoutParams(-1,-1));
  }else if("ambiguous".equals(mode)){
   LinearLayout pair=new LinearLayout(this);pair.setOrientation(LinearLayout.VERTICAL);
   pair.addView(new ForwardList(true),new LinearLayout.LayoutParams(-1,0,1));
   pair.addView(new ForwardList(true),new LinearLayout.LayoutParams(-1,0,1));
   root.addView(pair,new FrameLayout.LayoutParams(-1,-1));
  }else{
   forwardList=new ForwardList(false);
   root.addView(forwardList,new FrameLayout.LayoutParams(-1,-1));
  }
  setContentView(root);
 }
 final class HorizontalParent extends FrameLayout {
  HorizontalParent(){super(QaScrollFixtureActivity.this);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);}
  @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
   super.onInitializeAccessibilityNodeInfo(info);
   info.setClassName("android.widget.HorizontalScrollView");info.setScrollable(true);
   info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT);
   info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT);
   info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
  }
 }
 final class ForwardList extends TextView {
  final boolean vertical;int row=0;
  ForwardList(boolean vertical){
   super(QaScrollFixtureActivity.this);this.vertical=vertical;
   setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
   setTextSize(24);setTextColor(Color.BLACK);setText("Synthetic collection row 0");
  }
  @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
   super.onInitializeAccessibilityNodeInfo(info);
   info.setClassName("androidx.recyclerview.widget.RecyclerView");
   info.setScrollable(true);
   info.setCollectionInfo(AccessibilityNodeInfo.CollectionInfo.obtain(vertical?100:1,vertical?1:100,false));
   info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
   if(row>0)info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
   if(!vertical)info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT);
  }
  @Override public boolean performAccessibilityAction(int action,Bundle args){
   if(action==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD&&row<99)row++;
   else if(action==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD&&row>0)row--;
   else return super.performAccessibilityAction(action,args);
   setText("Synthetic collection row "+row);sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SCROLLED);return true;
  }
 }
}
