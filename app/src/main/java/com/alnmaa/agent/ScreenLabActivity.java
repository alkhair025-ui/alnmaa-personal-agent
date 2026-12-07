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
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,70,24,24);
  TextView title=new TextView(this);title.setText("Screen Lab / مختبر الشاشة");title.setTextSize(25);l.addView(title);
  TextView desc=new TextView(this);desc.setText("جلسة تنقّل مرئية. يسمح لخدمة النظام بقراءة عناصر الواجهة. بعد موافقتك اختر تطبيقاً غير حساس مثل الحاسبة. تُعرض أسماء الأزرار فقط عند طلبك. يمكنك الضغط على الميكروفون وقول اسم الزر؛ قد يعالج مزود التعرف الصوتي في هاتفك الصوت عبر الشبكة. المطابقة العادية محلية. في الحاسبة يمكنك طلب خطة حسابية. وفي التطبيقات المؤهلة الأخرى يمكنك طلب اقتراح تنقّل واحد؛ ستراجع الأمر وأسماء الأزرار وتوافق على إرسالها إلى Cloudflare وGemini، ثم تؤكد الضغطة المقترحة. لا ترسل بيانات خاصة. لا تصوير، لا تسجيل، لا قراءة خلفية. تنتهي الجلسة بعد دقيقتين. يمكنك إيقافها أو تعطيل الخدمة في إعدادات Android. لا تستخدم تطبيقات الحسابات أو الدفع أو كلمات المرور أو الرسائل الخاصة.");l.addView(desc);
  Button enable=new Button(this);enable.setText("فتح إعدادات إمكانية الوصول");l.addView(enable);
  enable.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("إذن قراءة الشاشة").setMessage("إذا وافقت، يمكنك تفعيل Alnmaa Screen Lab من إعدادات Android. قد يرفض جهازك منح الإذن. لا تحاول تجاوز قيود النظام.").setNegativeButton("إلغاء",null).setPositiveButton("أوافق",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).show());
  Button choose=new Button(this);choose.setText("اختيار تطبيق للتجربة");l.addView(choose);choose.setOnClickListener(v->chooseApp());
  Button direct=new Button(this);direct.setText("تفعيل التنقّل المباشر مع Live");l.addView(direct);
  direct.setOnClickListener(v->{
   if(!LiveVoiceService.voiceRunning()){Toast.makeText(this,"ابدأ الصوت أو Live من المحادثة أولاً.",Toast.LENGTH_LONG).show();return;}
   chooseApp(true);
  });
  ScrollView sc=new ScrollView(this);sc.addView(l);setContentView(sc);
 }
 void chooseApp(){chooseApp(false);}
 void chooseApp(boolean direct){
  if(ScreenLabService.active==null){new AlertDialog.Builder(this).setMessage("الخدمة غير مفعّلة. افتح إعدادات إمكانية الوصول أولاً.").setPositiveButton("OK",null).show();return;}
  Intent q=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  Map<String,ResolveInfo> unique=new LinkedHashMap<>();
  for(ResolveInfo r:getPackageManager().queryIntentActivities(q,0)){
   if(r.activityInfo==null)continue;
   String pkg=r.activityInfo.packageName;
   if(ScreenLabService.allowed(pkg,getPackageName()))unique.putIfAbsent(pkg,r);
  }
  List<ResolveInfo> apps=new ArrayList<>(unique.values());apps.sort(Comparator.comparing(r->r.loadLabel(getPackageManager()).toString(),String.CASE_INSENSITIVE_ORDER));
  if(apps.isEmpty()){Toast.makeText(this,"No visible apps",Toast.LENGTH_LONG).show();return;}
  String[] labels=new String[apps.size()];
  for(int i=0;i<apps.size();i++){ResolveInfo r=apps.get(i);labels[i]=r.loadLabel(getPackageManager()).toString()+"\n"+r.activityInfo.packageName;}
  new AlertDialog.Builder(this).setTitle("اختر تطبيقاً غير حساس").setItems(labels,(d,i)->{
   ResolveInfo r=apps.get(i);String pkg=r.activityInfo.packageName;String label=r.loadLabel(getPackageManager()).toString();
   new AlertDialog.Builder(this).setTitle(direct?"إذن تنقّل مباشر لمدة خمس دقائق":"جلسة اختبار مرئية لمدة دقيقتين").setMessage("التطبيق: "+label+(direct?"\nتسمح للمساعد أثناء المحادثة الحالية بطلب التمرير والضغط على أزرار التنقّل المحددة أو مفاتيح الحاسبة استجابة لأوامرك. لا إرسال رسائل أو دفع أو حذف أو كتابة بيانات تلقائياً. يمكنك الإيقاف من اللوحة في أي لحظة.":"\nتأكد من عدم وجود بيانات خاصة على الشاشة. اختر عناصر الواجهة بنفسك؛ لا تنفذ إجراءات دفع أو إرسال أو تغيير أذونات.")).setNegativeButton("إلغاء",null).setPositiveButton("بدء الجلسة",(a,b)->{
    ScreenLabService service=ScreenLabService.active;if(service==null)return;
    try{if(service.begin(pkg,label,direct)){startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(pkg,r.activityInfo.name));}
    else Toast.makeText(this,"التطبيق غير مؤهل للتنقّل المباشر أو الجلسة غير جاهزة.",Toast.LENGTH_LONG).show();}
    catch(Exception e){service.stopSession();Toast.makeText(this,"Cannot open app",Toast.LENGTH_LONG).show();}
   }).show();
  }).setNegativeButton("إلغاء",null).show();
 }
}
