package com.alnmaa.agent;
/** Temporary QA-only restriction. Tester must independently verify the identity
 * of two unique dedicated test contacts; a title is not proof of identity. */
final class WhatsAppBusinessTrial {
 static final String PACKAGE="com.whatsapp.w4b";
 static boolean allowed(String pkg,String title){
  if(!PACKAGE.equals(pkg)||title==null)return false;
  String t=title.trim();
  return t.equals("اختبار النماء 1")||t.equals("اختبار النماء 2")
      ||t.equals("اختبار النماء ١")||t.equals("اختبار النماء ٢");
 }
}
