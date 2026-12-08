package com.alnmaa.agent;
/** Pure verification policy: selected tab or positive chat-row structure,
 * never the mere disappearance of a header. */
final class V3ScreenEvidence {
 static boolean tabVerified(boolean authorizedWhatsApp,boolean header,boolean composer,String tab,boolean selected,boolean rows){
  return authorizedWhatsApp&&!header&&!composer&&(selected||("chats".equals(tab)&&rows));
 }
 static boolean attachmentKind(String kind){return "menu".equals(kind)||"image".equals(kind)||"file".equals(kind);}
}
