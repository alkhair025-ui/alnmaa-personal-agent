package com.alnmaa.agent;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.*;

/** Local, revocable opt-in: use the foreground app during an active Live session. */
final class LiveControlPreferences {
 private static final String FILE="live_control_preferences_v1", ENABLED="foreground_control_enabled", EXCLUDED="excluded_packages";
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences(FILE,Context.MODE_PRIVATE);}
 static boolean enabled(Context c){return prefs(c).getBoolean(ENABLED,false);}
 static void setEnabled(Context c,boolean value){prefs(c).edit().putBoolean(ENABLED,value).apply();}
 static Set<String> exclusions(Context c){return new HashSet<>(prefs(c).getStringSet(EXCLUDED,Collections.emptySet()));}
 static void saveExclusions(Context c,Set<String> values){prefs(c).edit().putStringSet(EXCLUDED,new HashSet<>(values)).apply();}
 static boolean allowed(Context c,String pkg){
  if(!enabled(c)||!ScreenLabService.allowed(pkg,c.getPackageName())||exclusions(c).contains(pkg))return false;
  String name=pkg.toLowerCase(Locale.ROOT);
  for(String word:new String[]{"inputmethod","keyboard","keyguard","lockscreen","credential","biometric","authenticator","permission","security","packageinstaller","systemui","bank","wallet","payment","paypal","password"})
   if(name.contains(word))return false;
  return true;
 }
}
