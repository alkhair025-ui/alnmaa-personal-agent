package com.alnmaa.agent;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Explicit navigation only. Unknown controls require review, never automatic clicks. */
final class LiveNavigationPolicy {
 private static final Set<String> NAV=new HashSet<>(Arrays.asList(
  "menu","open menu","navigation menu","open navigation drawer","navigation drawer","open side menu","main menu",
  "more options","search","home","back","navigate up","categories","all categories",
  "القائمه","فتح القائمه","القائمه الرئيسيه","فتح قايمه التنقل","قايمه التنقل","فتح قائمه التنقل","قائمه التنقل","القائمه الجانبيه","فتح القائمه الجانبيه","خيارات اضافيه","المزيد من الخيارات",
  "بحث","البحث","الرئيسيه","الصفحه الرئيسيه","رجوع","الرجوع","الفئات","الاقسام"));
 static String alternateLabel(String label){
  switch(label){
   case "بحث":case "البحث":return "Search";
   case "search":return "بحث";
   case "الصفحه الرئيسيه":case "الرئيسيه":return "Home";
   case "home":return "الرئيسية";
   case "رجوع":case "الرجوع":return "Back";
   case "back":return "رجوع";
   default:return null;
  }
 }
 /** Exact navigation commands only, after local Arabic normalization. */
 static boolean backLabel(String label){
  return label!=null&&Arrays.asList("back","go back","navigate up","رجوع","الرجوع","عوده","العوده","ارجع","ارجع للخلف","رجوع للخلف","اطلع من المحادثه","ارجع للمحادثات","ارجع لقائمه المحادثات").contains(label);
 }
 static boolean savedMessagesLabel(String label){
  return label!=null&&Arrays.asList("saved messages","saved message","الرسايل المحفوظه","رسايل محفوظه","الرسايل محفوظه","المحفوظات","رساله محفوظه","رساله محفوظة","رسائل محفوظة").contains(label);
 }
 static boolean knownNavigation(String normalizedLabel){
  return normalizedLabel!=null&&NAV.contains(normalizedLabel);
 }
 static boolean scrollDirection(String direction){
  return "up".equals(direction)||"down".equals(direction);
 }
}
