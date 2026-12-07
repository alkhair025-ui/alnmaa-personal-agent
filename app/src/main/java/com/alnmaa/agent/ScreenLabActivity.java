package com.alnmaa.agent;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.provider.Settings;
import android.widget.*;
import android.view.*;
import java.util.*;

public class ScreenLabActivity extends Activity {
 private TextView state,excludedCount;
 private Button global;
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,70,24,24);
  TextView title=new TextView(this);title.setText("التنقّل والتحكّم بالتطبيقات");title.setTextSize(25);l.addView(title);
  TextView desc=new TextView(this);desc.setText("فعّل إمكانية الوصول من Android مرة واحدة، ثم اسمح بالتنقّل العام. يعمل المساعد داخل التطبيق المفتوح أثناء Live عند طلبك، بدون اختيار كل تطبيق مسبقاً. يمكنك استثناء أي تطبيق أو إيقاف التنقّل العام. تظل الشاشات الحساسة محمية، والإجراءات ذات الأثر الخارجي تحتاج تأكيداً. مشاركة الشاشة إذن منفصل.");l.addView(desc);
  state=new TextView(this);l.addView(state);
  Button enable=new Button(this);enable.setText("إعدادات إمكانية الوصول");l.addView(enable);
  enable.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("إذن إمكانية الوصول").setMessage("فعّل خدمة Alnmaa Screen Lab إذا كنت توافق على استخدامها لمطابقة عناصر الواجهة وتنفيذ طلباتك. لا تُمنح الصلاحية تلقائياً.").setNegativeButton("إلغاء",null).setPositiveButton("فتح الإعدادات",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).show());
  global=new Button(this);l.addView(global);
  global.setOnClickListener(v->{
   if(LiveControlPreferences.enabled(this)){
    LiveControlPreferences.setEnabled(this,false);revoke();refresh();return;
   }
   if(ScreenLabService.active==null){Toast.makeText(this,"فعّل خدمة إمكانية الوصول أولاً.",Toast.LENGTH_LONG).show();return;}
   new AlertDialog.Builder(this).setTitle("تفعيل التنقّل العام")
    .setMessage("أوافق على استخدام المساعد للتطبيق المفتوح أثناء جلسة Live عند إعطاء أمر. يمكنني استثناء التطبيقات أو إيقاف هذا الإذن في أي وقت. لن ينفّذ إرسال الرسائل أو الشراء أو الحذف أو تغيير الأذونات تلقائياً.")
    .setNegativeButton("إلغاء",null).setPositiveButton("تفعيل",(d,w)->{LiveControlPreferences.setEnabled(this,true);refresh();}).show();
  });
  Button exclusions=new Button(this);exclusions.setText("استثناء تطبيقات من التنقّل");l.addView(exclusions);
  excludedCount=new TextView(this);l.addView(excludedCount);
  exclusions.setOnClickListener(v->chooseExclusions());
  ScrollView sc=new ScrollView(this);sc.addView(l);setContentView(sc);refresh();
 }
 @Override protected void onResume(){super.onResume();refresh();}
 private void revoke(){ScreenLabService service=ScreenLabService.active;if(service!=null)service.revokeDirectNavigation();}
 private void refresh(){
  if(state==null)return;
  boolean connected=ScreenLabService.active!=null,enabled=LiveControlPreferences.enabled(this);
  state.setText("إمكانية الوصول: "+(connected?"مفعّلة":"غير مفعّلة")+"\nالتنقّل العام: "+(enabled?"مفعّل":"متوقف"));
  global.setText(enabled?"إيقاف التنقّل العام":"تفعيل التنقّل العام");
  excludedCount.setText("عدد التطبيقات المستثناة: "+LiveControlPreferences.exclusions(this).size());
 }
 private void chooseExclusions(){
  Intent q=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  Map<String,ResolveInfo> unique=new LinkedHashMap<>();
  for(ResolveInfo r:getPackageManager().queryIntentActivities(q,0)){
   if(r.activityInfo!=null&&ScreenLabService.allowed(r.activityInfo.packageName,getPackageName()))unique.putIfAbsent(r.activityInfo.packageName,r);
  }
  List<ResolveInfo> apps=new ArrayList<>(unique.values());
  apps.sort(Comparator.comparing(r->r.loadLabel(getPackageManager()).toString(),String.CASE_INSENSITIVE_ORDER));
  Set<String> selected=LiveControlPreferences.exclusions(this);
  String[] labels=new String[apps.size()];boolean[] checked=new boolean[apps.size()];
  for(int i=0;i<apps.size();i++){
   ResolveInfo r=apps.get(i);String pkg=r.activityInfo.packageName;
   labels[i]=r.loadLabel(getPackageManager()).toString()+"\n"+pkg;
   checked[i]=selected.contains(pkg);
  }
  new AlertDialog.Builder(this).setTitle("ضع علامة أمام التطبيقات المستثناة")
   .setMultiChoiceItems(labels,checked,(d,i,on)->{String pkg=apps.get(i).activityInfo.packageName;if(on)selected.add(pkg);else selected.remove(pkg);})
   .setNegativeButton("إلغاء",null)
   .setPositiveButton("حفظ",(d,w)->{LiveControlPreferences.saveExclusions(this,selected);revoke();refresh();})
   .show();
 }
}
