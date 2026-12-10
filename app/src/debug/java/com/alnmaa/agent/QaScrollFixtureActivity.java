package com.alnmaa.agent;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.text.InputType;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;

/** Debug APK only: synthetic data, no network, no real user accounts. */
public final class QaScrollFixtureActivity extends Activity {
 ListView nativeList;
 ForwardList forwardList;
 EditText editor;
 int navigationClicks;
 private int modeGeneration;
 String fixturePaneTitle;
 @Override public void onCreate(Bundle b){super.onCreate(b);showMode("native");}
 void showMode(String mode){
  nativeList=null;forwardList=null;editor=null;navigationClicks=0;
  FrameLayout root=new FrameLayout(this);
  root.setBackgroundColor(Color.WHITE);
  // Independent identity for the newly installed fixture tree. Do not put
  // the expected scroll capability or result in the marker. Pane titles
  // are separate from visible labels and headings used by the adapters.
  fixturePaneTitle="NAMA QA fixture generation "+(++modeGeneration);
  root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
  root.setAccessibilityPaneTitle(fixturePaneTitle);
  if("native".equals(mode)){
   nativeList=new ListView(this);
   ArrayList<String> rows=new ArrayList<>();
   for(int i=0;i<100;i++)rows.add("Synthetic row "+i);
   nativeList.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,rows));
   root.addView(nativeList,new FrameLayout.LayoutParams(-1,-1));
  }else if("hiddenConversation".equals(mode)){
   nativeList = new ListView(this);
   String[] titles = {"المكتب", "مشاريع", "زيارات", "فريق العمل", "مواعيد", "المخزن"};
   nativeList.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, titles) {
    @Override public View getView(int position, View recycled, android.view.ViewGroup parent) {
     TextView row = (TextView) super.getView(position, recycled, parent);
     String title = getItem(position);
     row.setMinHeight(120);
     row.setOnClickListener(v -> {
      navigationClicks++;
      root.removeAllViews();
      TextView heading = new TextView(QaScrollFixtureActivity.this);
      heading.setText(title);
      heading.setAccessibilityHeading(true);
      root.addView(heading);
     });
     return row;
    }
   });
   root.addView(nativeList, new FrameLayout.LayoutParams(-1, 200));
  }else if("retryContextA".equals(mode)||"retryContextB".equals(mode)||"retryContextMoved".equals(mode)){
   LinearLayout column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);
   TextView heading=new TextView(this);
   heading.setText("retryContextB".equals(mode)?"Different page":"Original page");
   heading.setAccessibilityHeading(true);column.addView(heading);
   if("retryContextMoved".equals(mode)){
    TextView spacer=new TextView(this);spacer.setText("Other row");spacer.setMinHeight(90);column.addView(spacer);
   }
   Button item=new Button(this);item.setText("Library");
   item.setOnClickListener(v->navigationClicks++);column.addView(item);
   root.addView(column,new FrameLayout.LayoutParams(-1,-1));
  }else if("conversationRows".equals(mode)){
   LinearLayout list = new LinearLayout(this);
   list.setOrientation(LinearLayout.VERTICAL);
   root.addView(list);
   String[] names = {"فريق المكتب", "فريق العمل"};
   String[] previews = {"فريق العمل", "موعدنا بكرا"};
   for (int index = 0; index < names.length; index++) {
    String name = names[index];
    TextView row = new TextView(this);
    row.setText(name);
    row.setContentDescription(name + "\n" + previews[index]);
    row.setOnClickListener(view -> {
     navigationClicks++;
     list.removeAllViews();
     TextView heading = new TextView(this);
     heading.setText(name);
     heading.setAccessibilityHeading(true);
     list.addView(heading);
    });
    list.addView(row);
   }
  }else if("navigation".equals(mode)||"duplicate".equals(mode)){
   LinearLayout column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);
   Button library=new Button(this);library.setText("Library");
   library.setOnClickListener(v->{
    navigationClicks++;
    column.removeAllViews();
    TextView heading=new TextView(this);heading.setText("Library");heading.setTextSize(24);
    heading.setAccessibilityHeading(true);
    column.addView(heading,new LinearLayout.LayoutParams(-1,-2));
    editor = new EditText(this);
    editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
    editor.setShowSoftInputOnFocus(false);
    editor.setText("موعدنا");
    column.addView(editor, new LinearLayout.LayoutParams(-1, -2));
    editor.requestFocus();
   });
   column.addView(library,new LinearLayout.LayoutParams(-1,-2));
   if("duplicate".equals(mode)){
    Button duplicate=new Button(this);duplicate.setText("Library");
    duplicate.setOnClickListener(v->navigationClicks++);
    column.addView(duplicate,new LinearLayout.LayoutParams(-1,-2));
   }
   LinearLayout appointments = new LinearLayout(this);
   TextView caption = new TextView(this);
   caption.setText("المواعيد");
   appointments.addView(caption);
   appointments.setOnClickListener(v -> {
    navigationClicks++;
    column.removeAllViews();
    TextView heading = new TextView(this);
    heading.setText("المواعيد");
    heading.setAccessibilityHeading(true);
    column.addView(heading);
   });
   column.addView(appointments, new LinearLayout.LayoutParams(-1, -2));
   Button restricted=new Button(this);restricted.setText("Delete");
   restricted.setOnClickListener(v->navigationClicks++);
   column.addView(restricted,new LinearLayout.LayoutParams(-1,-2));
   root.addView(column,new FrameLayout.LayoutParams(-1,-1));
  }else if("tabTop".equals(mode)||"tabBottom".equals(mode)||"tabDuplicate".equals(mode)){
   LinearLayout bar=new LinearLayout(this);
   bar.setOrientation(LinearLayout.HORIZONTAL);
   bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
   int height=Math.round(56*getResources().getDisplayMetrics().density);
   int gravity="tabBottom".equals(mode)?android.view.Gravity.BOTTOM:android.view.Gravity.TOP;
   root.addView(bar,new FrameLayout.LayoutParams(-1,height,gravity));
   String[] labels={"الدردشات","المكالمات","tabDuplicate".equals(mode)?"المكالمات":"التحديثات"};
   for(int i=0;i<labels.length;i++){
    LinearLayout tab=new LinearLayout(this);
    tab.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    if(!"tabTop".equals(mode))tab.setContentDescription(labels[i]+", tab "+(i+1)+" of "+labels.length);
    TextView caption=new TextView(this);caption.setText(labels[i]);tab.addView(caption);
    tab.setSelected(i==0);
    tab.setOnClickListener(view->{
     navigationClicks++;
     for(int index=0;index<bar.getChildCount();index++){
      View sibling=bar.getChildAt(index);sibling.setSelected(sibling==view);
      sibling.sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
     }
    });
    bar.addView(tab,new LinearLayout.LayoutParams(0,-1,1));
   }
   Button content=new Button(this);content.setText("المكالمات");content.setOnClickListener(v->navigationClicks++);
   root.addView(content,new FrameLayout.LayoutParams(-1,-2,android.view.Gravity.CENTER));
  }else if("editor".equals(mode)||"password".equals(mode)){
   editor=new EditText(this);
   editor.setInputType(InputType.TYPE_CLASS_TEXT|("password".equals(mode)?
     InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_TEXT_FLAG_MULTI_LINE));
   editor.setShowSoftInputOnFocus(false);
   editor.setText("First");
   root.addView(editor,new FrameLayout.LayoutParams(-1,-2));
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
  if(editor!=null)editor.requestFocus();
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
   setText("Synthetic collection row "+row);
   // The synthetic widget's advertised actions change when row moves away
   // from zero. Invalidate the Android accessibility cache, not just its text.
   sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
   sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SCROLLED);
   return true;
  }
 }
}
