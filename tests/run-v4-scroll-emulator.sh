#!/usr/bin/env bash
set -euo pipefail
mkdir -p qa-scroll-results
if [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" != 1 && "$(adb shell getprop ro.boot.qemu | tr -d '\r')" != 1 ]]; then
  echo "Refusing to install isolated package probes on a non-emulator device" >&2
  exit 1
fi

# Disposable emulator-only launch targets. They have no permissions, data,
# or vendor code. Use the package IDs consumed by the production app resolver.
probe_dir=$(mktemp -d)
trap 'rm -rf "$probe_dir"' EXIT
build_tools="$ANDROID_HOME/build-tools/35.0.0"
android_jar="$ANDROID_HOME/platforms/android-35/android.jar"
mkdir -p "$probe_dir/classes" "$probe_dir/dex"
cat > "$probe_dir/LaunchProbe.java" <<'JAVA'
package com.alnmaa.launchprobe;
public final class LaunchProbe extends android.app.Activity implements android.view.View.OnClickListener {
 private android.widget.TextView page,clickCount;
 private android.widget.Button[] tabs;
 private String[] labels,keys;
 private int clicks;
 // Real Android clickable controls and selection state, not a mocked
 // accessibility service or a precomputed result from the executor.
 private static final class ProbeTabBar extends android.widget.LinearLayout {
  ProbeTabBar(android.content.Context context){super(context);}
  @Override public CharSequence getAccessibilityClassName(){return "android.widget.TabWidget";}
 }
 @Override public void onCreate(android.os.Bundle state) {
  super.onCreate(state);
  android.widget.LinearLayout root=new android.widget.LinearLayout(this);
  root.setOrientation(android.widget.LinearLayout.VERTICAL);
  android.widget.TextView title = new android.widget.TextView(this);
  title.setText("NAMA isolated launch probe");
  root.addView(title);
  if("com.whatsapp.w4b".equals(getPackageName())){
   labels=new String[]{"Chats","Calls","Updates"};keys=new String[]{"chats","calls","updates"};
  }else if("com.facebook.katana".equals(getPackageName())){
   labels=new String[]{"الرئيسية","الإشعارات","القائمة"};keys=new String[]{"home","notifications","menu"};
  }else{setContentView(root);return;}
  page=new android.widget.TextView(this);clickCount=new android.widget.TextView(this);
  root.addView(page);root.addView(clickCount);
  android.widget.Space space=new android.widget.Space(this);
  root.addView(space,new android.widget.LinearLayout.LayoutParams(-1,0,1f));
  ProbeTabBar bar=new ProbeTabBar(this);bar.setOrientation(android.widget.LinearLayout.HORIZONTAL);
  tabs=new android.widget.Button[labels.length];
  for(int n=0;n<labels.length;n++){
   android.widget.Button button=new android.widget.Button(this);
   button.setAllCaps(false);button.setText(labels[n]);
   button.setContentDescription(labels[n]+" tab "+(n+1)+" of "+labels.length);
   button.setTag(Integer.valueOf(n));button.setOnClickListener(this);
   bar.addView(button,new android.widget.LinearLayout.LayoutParams(0,(int)(56*getResources().getDisplayMetrics().density),1f));
   tabs[n]=button;
  }
  root.addView(bar);setContentView(root);showTab(0);
 }
 private void showTab(int n){
  for(int i=0;i<tabs.length;i++)tabs[i].setSelected(i==n);
  page.setText("QA page: "+keys[n]);
  clickCount.setText("QA tab clicks: "+clicks);
 }
 @Override public void onClick(android.view.View view){
  clicks++;showTab(((Integer)view.getTag()).intValue());
 }
}
JAVA
javac --release 8 -cp "$android_jar" -d "$probe_dir/classes" "$probe_dir/LaunchProbe.java"
"$build_tools/d8" --lib "$android_jar" --min-api 26 --output "$probe_dir/dex" "$probe_dir/classes/com/alnmaa/launchprobe/"*.class
keytool -genkeypair -keystore "$probe_dir/probe.p12" -storetype PKCS12 -storepass android -alias launchprobe \
  -keyalg RSA -keysize 2048 -validity 1 -dname 'CN=NAMA emulator fixture' >/dev/null 2>&1
for probe_package in com.whatsapp.w4b org.telegram.messenger com.facebook.katana; do
  cat > "$probe_dir/AndroidManifest.xml" <<MANIFEST
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$probe_package">
 <application android:label="NAMA QA launch probe" android:theme="@android:style/Theme.Material.Light.NoActionBar">
  <activity android:name="com.alnmaa.launchprobe.LaunchProbe" android:exported="true">
   <intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter>
  </activity>
 </application>
</manifest>
MANIFEST
  "$build_tools/aapt2" link --manifest "$probe_dir/AndroidManifest.xml" -I "$android_jar" \
    --min-sdk-version 26 --target-sdk-version 35 -o "$probe_dir/$probe_package.unsigned.apk"
  zip -jq "$probe_dir/$probe_package.unsigned.apk" "$probe_dir/dex/classes.dex"
  "$build_tools/zipalign" -f 4 "$probe_dir/$probe_package.unsigned.apk" "$probe_dir/$probe_package.aligned.apk"
  "$build_tools/apksigner" sign --ks "$probe_dir/probe.p12" --ks-pass pass:android \
    --out "$probe_dir/$probe_package.apk" "$probe_dir/$probe_package.aligned.apk"
  adb install -r "$probe_dir/$probe_package.apk"
done

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

# The real service is enabled by the emulator-only instrumentation fixture
# after am instrument starts the app process, avoiding the startup force-stop.
adb shell input keyevent 82
adb shell am instrument -w -r com.alnmaa.agent.test/com.alnmaa.agent.QaScrollInstrumentation | tee qa-scroll-results/instrumentation.txt
grep -q 'NAMA_SCROLL_QA_PASS:' qa-scroll-results/instrumentation.txt
grep -q 'NAMA_NAVIGATION_QA_PASS:' qa-scroll-results/instrumentation.txt
grep -q 'NAMA_DRAFT_QA_PASS:' qa-scroll-results/instrumentation.txt
grep -q 'INSTRUMENTATION_RESULT: production_app_launch_cases_passed=4' qa-scroll-results/instrumentation.txt
grep -q 'INSTRUMENTATION_RESULT: production_tab_navigation_cases_passed=2' qa-scroll-results/instrumentation.txt
grep -q 'INSTRUMENTATION_CODE: -1' qa-scroll-results/instrumentation.txt
! grep -q 'NAMA_SCROLL_QA_FAIL:' qa-scroll-results/instrumentation.txt
