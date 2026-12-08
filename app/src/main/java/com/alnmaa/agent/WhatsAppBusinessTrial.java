package com.alnmaa.agent;

/** QA scope is WhatsApp Business, not an allowlist of contact names.
 * The tester chooses the actual conversation. The live service still requires
 * a unique visible header, a verified draft, and an explicit send command. */
final class WhatsAppBusinessTrial {
 static final String PACKAGE="com.whatsapp.w4b";
 static boolean allowed(String pkg,String title){
  return PACKAGE.equals(pkg)&&title!=null&&!title.trim().isEmpty();
 }
 static boolean sameChat(String pkg,String expected,String actual){
  return allowed(pkg,expected)&&expected.equals(actual);
 }
}
