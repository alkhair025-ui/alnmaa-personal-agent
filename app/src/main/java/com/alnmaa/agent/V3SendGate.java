package com.alnmaa.agent;
/** A model proposal is not permission to send. Android must independently
 * revalidate the previously verified draft and recipient screen. */
final class V3SendGate {
 static boolean allowed(boolean ready,boolean explicitCurrentSend,boolean noArguments,boolean attachmentActive,boolean alreadyActed,boolean taskPending){
  return ready&&explicitCurrentSend&&noArguments&&!attachmentActive&&!alreadyActed&&!taskPending;
 }
}
