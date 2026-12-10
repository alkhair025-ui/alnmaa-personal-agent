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
  return label!=null&&Arrays.asList("saved messages","saved message","الرسايل المحفوظه","رسايل محفوظه","الرسايل محفوظه","المحفوظات","رساله محفوظه","رساله محفوظة","رسائل محفوظة","الرسائل المحفوظه","رسائل محفوظه").contains(label);
 }
 static boolean knownNavigation(String normalizedLabel){
  return normalizedLabel!=null&&NAV.contains(normalizedLabel);
 }
 /** Action capability, not app identity. A generic forward/backward action
  * is safe for vertical lists/scroll views or a one-column collection with
  * multiple rows, but not for a horizontal container or unknown orientation. */
 static int verticalScrollAction(String cls,boolean scrollable,boolean directional,
                                 boolean generic,boolean horizontal,int rows,int columns){
  if(!scrollable)return 0;
  if(directional)return 1;
  if(!generic||horizontal||cls==null)return 0;
  String simple=cls.substring(cls.lastIndexOf('.')+1);
  if(simple.contains("Horizontal")||simple.contains("Pager"))return 0;
  boolean knownVertical=Arrays.asList("ScrollView","NestedScrollView","ListView","AbsListView","ExpandableListView").contains(simple);
  return knownVertical||(rows>1&&columns==1)?2:0;
 }
 static boolean scrollDirection(String direction){
  return "up".equals(direction)||"down".equals(direction);
 }
}
