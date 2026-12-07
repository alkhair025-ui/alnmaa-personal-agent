package com.alnmaa.agent;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Explicit navigation only. Unknown controls require review, never automatic clicks. */
final class LiveNavigationPolicy {
 private static final Set<String> NAV=new HashSet<>(Arrays.asList(
  "menu","open menu","navigation menu","open navigation drawer","main menu",
  "more options","search","home","back","navigate up","categories","all categories",
  "القائمه","فتح القائمه","القائمه الرئيسيه","خيارات اضافيه","المزيد من الخيارات",
  "بحث","البحث","الرئيسيه","الصفحه الرئيسيه","رجوع","الرجوع","الفئات","الاقسام"));
 static boolean knownNavigation(String normalizedLabel){
  return normalizedLabel!=null&&NAV.contains(normalizedLabel);
 }
 static boolean scrollDirection(String direction){
  return "up".equals(direction)||"down".equals(direction);
 }
}
