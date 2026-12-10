package com.alnmaa.agent;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Intent;
import android.os.Bundle;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.function.IntSupplier;

/** Instrumented adapter regression: real Android accessibility trees, no
 * Gemini connection, permissions change, production navigation or personal app. */
public final class QaScrollInstrumentation extends Instrumentation {
 private UiAutomation ui;
 private QaScrollFixtureActivity fixture;
 private String pkg,expectedPane;
 @Override public void onCreate(Bundle arguments){super.onCreate(arguments);start();}
 private static void require(boolean value,String reason){if(!value)throw new AssertionError(reason);}
 @Override public void onStart(){
  Bundle result=new Bundle();
  try{
   ui=getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
   pkg=getTargetContext().getPackageName();
   fixture=(QaScrollFixtureActivity)startActivitySync(new Intent(getTargetContext(),QaScrollFixtureActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   mode("native");
   ScreenLabService.ScrollScan first=scan("down");
   require(first.complete&&first.unique()!=null,"native ListView must expose one vertical target");
   dispatch(first.unique(),"down");
   waitValue(()->fixture.nativeList.getFirstVisiblePosition(),true,"native list did not move");
   mode("nested");
   long typedStart = SystemClock.elapsedRealtime();
   V4RequestInput typed = V4RequestInput.capture("انزل شوي", "", true, true, false, false, false);
   V4FastNavigation.TypedScroll scroll = V4FastNavigation.typedScroll(typed);
   require(scroll != null && scroll.app.isEmpty() && "down".equals(scroll.direction),
           "typed Arabic scroll must use the current screen");
   ScreenLabService.ScrollScan nested=scan(scroll.direction);
   require(nested.complete&&nested.unique()!=null,"vertical child hidden under horizontal parent");
   require(nested.unique().androidAction==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD,
           "vertical collection must use generic forward; observed class="+nested.unique().element.cls+
           ", action="+nested.unique().androidAction);
   dispatch(nested.unique(),scroll.direction);waitValue(()->fixture.forwardList.row,true,"nested collection did not move");
   long typedToRowMs = SystemClock.elapsedRealtime() - typedStart;
   // The first visible position is updated before the accessibility tree
   // necessarily publishes the new backward capability. Only reread; never
   // dispatch again to make an observation pass.
   String opening = "اطلع";
   String finalSnapshot = "اطلع شوي لفوق";
   String followup = opening + LiveVoiceService.transcriptDelta(opening, finalSnapshot, true);
   require(finalSnapshot.equals(followup), "short cumulative final transcript duplicated its opening word");
   require(" اطلع".equals(LiveVoiceService.transcriptDelta(opening, " اطلع", true)),
           "incremental repetition must remain intact");
   require("اطلعي".equals(LiveVoiceService.transcriptDelta(opening, "اطلعي", true)),
           "overlap inside a word must not be trimmed");
   require(finalSnapshot.equals(LiveVoiceService.transcriptDelta(opening, finalSnapshot, false)),
           "unfinished fragment treated as a final snapshot");
   V4RequestInput partial = V4RequestInput.capture("", followup, false, false, false, true, true);
   require(V4FastNavigation.parse(partial, false, true) == null,
           "partial transcript must not start a second movement");
   // Replay a synthetic headset interruption. An overlapping transcript must
   // remain ineligible even when the model marks its text as final.
   V3BargeIn interruption = new V3BargeIn();
   interruption.start(true);
   require(interruption.captureDecision(true, true, false, false, 5, 5)
           == V3BargeIn.Capture.OVERLAP, "fixture did not enter headset overlap");
   interruption.overlappingCapture();
   interruption.serverInterrupted();
   interruption.completed(true, true);
   interruption.completed(false, false);
   V4RequestInput stale = V4RequestInput.capture("", followup, false, true, false, true,
           interruption.permitsVoiceAction());
   require(V4FastNavigation.parse(stale, true, true) == null,
           "interrupted transcript produced an executable navigation");
   // A separate clean conversational turn has now completed with new input.
   interruption.completed(false, true);
   long transcriptStart = SystemClock.elapsedRealtime();
   V4RequestInput finished = V4RequestInput.capture("", followup, false, true, false, true,
           interruption.permitsVoiceAction());
   V4FastNavigation next = V4FastNavigation.parse(finished, true, true);
   require(next != null && "scroll".equals(next.operation) && "up".equals(next.value)
           && next.eligible(pkg), "final transcript must resolve to an upward scroll");
   ScreenLabService.ScrollScan back=awaitScroll(next.value);
   require(back.complete&&back.unique()!=null,"backward collection action missing");
   dispatch(back.unique(),next.value);waitValue(()->fixture.forwardList.row,false,"nested collection did not return");
   long transcriptToRowMs = SystemClock.elapsedRealtime() - transcriptStart;
   mode("ambiguous");
   ScreenLabService.ScrollScan ambiguous=scan("down");
   require(ambiguous.complete&&ambiguous.unique()==null&&ambiguous.matches.size()==2,"multiple vertical lists must be rejected");
   mode("horizontal");
   ScreenLabService.ScrollScan horizontal=scan("down");
   require(horizontal.complete&&horizontal.matches.isEmpty(),"horizontal collection must not be selected");
   testNavigation();
   testNestedTabLabel();
   testTabSelection();
   String[] conversationCommands = {"فوت على محادثة فريق العمل", "افتحلي محادثة فريق العمل", "فوت عالدردشة تبع فريق العمل"};
   for (String utterance : conversationCommands) testNamedConversationRow(utterance);
   result.putInt("syrian_named_chat_wordings_verified", conversationCommands.length);
   testNavigationRetryContext();
   testExplicitPageGoal();
   for (int trial = 1; trial <= 4; trial++) {
    boolean inspectBeforeClick = trial % 2 == 0;
    try {
     testOffscreenConversation(inspectBeforeClick);
    } catch (AssertionError failure) {
     throw new AssertionError("offscreen trial " + trial + ", extra scan=" + inspectBeforeClick, failure);
    }
   }
   result.putInt("offscreen_conversation_trials_passed", 4);
   result.putInt("tab_bar_fixtures_passed",3);
   testDraft();
   testDraftAfterScreenChange();
   testReconnectPayload();
   testCapturedAudioFrame();
   result.putInt("synthetic_arabic_pcm_samples", testArabicSpeechFrames());
   long pcmToPlaybackMs = testPcmPlayback();
   result.putLong("typed_fixture_to_observed_row_ms", typedToRowMs);
   result.putLong("final_transcript_fixture_to_observed_row_ms", transcriptToRowMs);
   result.putLong("queued_pcm_to_observed_playback_head_ms", pcmToPlaybackMs);
   testInstalledAppLaunch();
   result.putInt("installed_app_foreground_verified", 1);
   testExternalSettingsPage();
   result.putInt("external_settings_page_verified", 1);
   QaLiveLaunchRegression liveRegression=new QaLiveLaunchRegression(this,ui);
   result.putInt("production_app_launch_cases_passed",liveRegression.run());
   result.putInt("production_tab_navigation_cases_passed",liveRegression.tabCases());
   result.putString("stream","\nNAMA_SCROLL_QA_PASS: native list, nested collection down/up, ambiguous and horizontal rejection\nNAMA_NAVIGATION_QA_PASS: duplicate and blocked label rejection, denied gate, exact click and heading evidence\nNAMA_DRAFT_QA_PASS: preserved append, denied gate, stale input and protected editor\n");
   finish(Activity.RESULT_OK,result);
  }catch(Throwable failure){
   StringWriter sw=new StringWriter();failure.printStackTrace(new PrintWriter(sw));
   result.putString("stream","\nNAMA_SCROLL_QA_FAIL: "+sw+"\n");finish(Activity.RESULT_CANCELED,result);
  }
 }
 private void testInstalledAppLaunch(){
  String settings = "com.android.settings";
  String label = null;
  for (AppDirectory.Entry app : AppDirectory.list(getTargetContext())) {
   if (settings.equals(app.pkg)) label = app.label;
  }
  require(label != null, "emulator Settings launcher missing from inventory");
  V4RequestInput request = V4RequestInput.capture("افتح " + label, "", true, true, false, false, false);
  AppDirectory.Match resolved = AppDirectory.findLiteral(getTargetContext(), request.launchQuery(true));
  require(resolved.exact && resolved.entries.size() == 1 && settings.equals(resolved.entries.get(0).pkg),
          "typed request did not resolve to emulator Settings");
  AccessibilityNodeInfo before = ui.getRootInActiveWindow();
  try { require(before != null && pkg.contentEquals(before.getPackageName()), "fixture was not foreground"); }
  finally { if (before != null) before.recycle(); }
  AppDirectory.Entry app = resolved.entries.get(0);
  Intent open = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
          .setClassName(app.pkg, app.activity.activityInfo.name);
  runOnMainSync(() -> fixture.startActivity(open));
  long deadline = SystemClock.elapsedRealtime() + 5000;
  while (SystemClock.elapsedRealtime() < deadline) {
   AccessibilityNodeInfo current = ui.getRootInActiveWindow();
   try { if (current != null && settings.equals(String.valueOf(current.getPackageName()))) return; }
   finally { if (current != null) current.recycle(); }
   SystemClock.sleep(80);
  }
  throw new AssertionError("Settings was requested but not observed in foreground");
 }
 private void testExternalSettingsPage(){
  String settings = "com.android.settings";
  String command = "اكبس على Connected devices";
  String label = LiveDirectNavigation.clickLabel(command);
  require("Connected devices".equalsIgnoreCase(label), "external page label lost during interpretation");
  String pairing = "Pair new device";
  String preferences = "Connection preferences";
  LiveVisibleTargets.Target target = null;
  long deadline = SystemClock.elapsedRealtime() + 5000;
  while (target == null && SystemClock.elapsedRealtime() < deadline) {
   AccessibilityNodeInfo tree = ui.getRootInActiveWindow();
   try {
    if (tree != null && settings.equals(String.valueOf(tree.getPackageName()))) {
     target = LiveVisibleTargets.findExact(tree, settings, label, false).unique();
     if (target != null)
      require(!hasScreenText(tree, pairing) && !hasScreenText(tree, preferences),
              "destination marker already on starting screen");
    }
   } finally { if (tree != null) tree.recycle(); }
   if (target == null) SystemClock.sleep(100);
  }
  require(target != null, "Settings page row could not be resolved");
  AccessibilityNodeInfo fresh = ui.getRootInActiveWindow();
  try {
   require(fresh != null && LiveVisibleTargets.clickV4Navigation(fresh, settings, label, target, row -> true),
           "Settings page row did not receive one guarded click");
  } finally { if (fresh != null) fresh.recycle(); }
  boolean settingsVisible = false, titleVisible = false, pairingVisible = false, preferencesVisible = false;
  deadline = SystemClock.elapsedRealtime() + 5000;
  while (SystemClock.elapsedRealtime() < deadline) {
   AccessibilityNodeInfo tree = ui.getRootInActiveWindow();
   try {
    settingsVisible = tree != null && settings.equals(String.valueOf(tree.getPackageName()));
    if (settingsVisible) {
     titleVisible = hasScreenText(tree, label);
     pairingVisible = hasScreenText(tree, pairing);
     preferencesVisible = hasScreenText(tree, preferences);
     // Settings can expose both destination-only rows while its toolbar title is absent.
     // Require two independent visible labels in this same tree, including a newly visible row.
     if ((pairingVisible && preferencesVisible) || (titleVisible && (pairingVisible || preferencesVisible))) return;
    }
   } finally { if (tree != null) tree.recycle(); }
   SystemClock.sleep(100);
  }
  throw new AssertionError("Connected devices not verified: settings=" + settingsVisible
          + ", title=" + titleVisible + ", pairing=" + pairingVisible + ", preferences=" + preferencesVisible);
 }
 private boolean hasScreenText(AccessibilityNodeInfo tree, String label){
  java.util.List<AccessibilityNodeInfo> nodes = tree.findAccessibilityNodeInfosByText(label);
  boolean visible = false;
  for (AccessibilityNodeInfo node : nodes) {
   try { visible |= node.isVisibleToUser() && label.equalsIgnoreCase(String.valueOf(node.getText())); }
   finally { node.recycle(); }
  }
  return visible;
 }
 private long testPcmPlayback() throws InterruptedException {
  int rate = 24000;
  int channel = AudioFormat.CHANNEL_OUT_MONO;
  int encoding = AudioFormat.ENCODING_PCM_16BIT;
  int minimum = AudioTrack.getMinBufferSize(rate, channel, encoding);
  require(minimum > 0, "Android reports no 24 kHz mono PCM playback");
  int bytes = (Math.max(19200, minimum * 2) + 1) & ~1;
  AudioTrack track = new AudioTrack(AudioManager.STREAM_MUSIC, rate, channel, encoding,
          bytes, AudioTrack.MODE_STREAM);
  try {
   require(track.getState() == AudioTrack.STATE_INITIALIZED, "PCM track failed to initialize");
   byte[] tone = new byte[bytes];
   for (int frame = 0; frame < bytes / 2; frame++) {
    int sample = (int)(1200 * Math.sin(2 * Math.PI * 440 * frame / rate));
    tone[2 * frame] = (byte)sample;
    tone[2 * frame + 1] = (byte)(sample >> 8);
   }
   LiveAudioQueue queue = new LiveAudioQueue();
   long queuedAt = SystemClock.elapsedRealtime();
   require(queue.offer(tone), "synthetic PCM rejected by the output queue");
   queue.finishTurn();
   LiveAudioQueue.Chunk chunk = queue.take(100);
   require(queue.current(chunk), "completed PCM turn unavailable");
   require(!queue.needsStartupBuffer(chunk, bytes + 2), "completed reply held for more audio");
   playPcmAndObserve(track, chunk, "first reply");
   long firstPlaybackMs = SystemClock.elapsedRealtime() - queuedAt;

   // Interrupt after Android starts consuming PCM. Reset both the app queue
   // and the platform buffer before continuing on the same output track.
   require(queue.offer(tone), "could not stage remaining audio");
   queue.reset();
   track.pause();
   track.flush();
   require(!queue.current(chunk) && queue.take(0) == null, "interrupted audio survived the reset");
   require(queue.offer(tone), "next reply rejected after interruption");
   queue.finishTurn();
   LiveAudioQueue.Chunk resumed = queue.take(100);
   require(queue.current(resumed) && resumed.generation != chunk.generation,
           "next reply reused the interrupted generation");
   playPcmAndObserve(track, resumed, "resumed reply");
   return firstPlaybackMs;
  } finally {
   track.release();
  }
 }
 private void playPcmAndObserve(AudioTrack track, LiveAudioQueue.Chunk chunk, String phase) {
  track.play();
  int baseline = track.getPlaybackHeadPosition();
  int written = 0;
  long deadline = SystemClock.elapsedRealtime() + 5000;
  while (written < chunk.pcm.length && SystemClock.elapsedRealtime() < deadline) {
   int count = track.write(chunk.pcm, written, chunk.pcm.length - written, AudioTrack.WRITE_NON_BLOCKING);
   require(count >= 0, "Android rejected PCM during " + phase);
   if (count == 0) SystemClock.sleep(5);
   written += count;
  }
  require(written == chunk.pcm.length, "incomplete PCM write during " + phase);
  while (track.getPlaybackHeadPosition() <= baseline && SystemClock.elapsedRealtime() < deadline)
   SystemClock.sleep(10);
  require(track.getPlaybackHeadPosition() > baseline, "no Android playback progress during " + phase);
 }

 private LiveVisibleTargets.Result targets(String label){
  AccessibilityNodeInfo r=root();
  try{return LiveVisibleTargets.findExact(r,pkg,label,false);}finally{r.recycle();}
 }
 private boolean navigationClick(LiveVisibleTargets.Target target,boolean allow,int[] gateCalls){
  AccessibilityNodeInfo r=root();
  try{return LiveVisibleTargets.clickV4Navigation(r,pkg,"Library",target,fresh->{gateCalls[0]++;return allow;});}
  finally{r.recycle();}
 }
 private LiveScreenEvidence heading(){
  AccessibilityNodeInfo r=root();
  try{return LiveScreenEvidence.capture(r,"library");}finally{r.recycle();}
 }
 private int clicks(){
  int[] value={-1};runOnMainSync(()->value[0]=fixture.navigationClicks);return value[0];
 }
 /** Test-only independent view evidence. Each scroll must actually move the
  * list and settle before another action. Neither the requested title nor an
  * expected scroll capability is used to decide whether a read is fresh. */
 private static final class ListViewport {
  final int first,last,top,bottom;
  final boolean canDown;
  final java.util.Set<String> visibleRows;
  ListViewport(int first,int last,int top,int bottom,boolean canDown,java.util.Set<String> visibleRows){
   this.first=first;this.last=last;this.top=top;this.bottom=bottom;this.canDown=canDown;this.visibleRows=visibleRows;
  }
  boolean samePosition(ListViewport other){
   return other!=null&&first==other.first&&last==other.last&&top==other.top&&bottom==other.bottom;
  }
  boolean sameObservation(ListViewport other){
   return samePosition(other)&&canDown==other.canDown&&visibleRows.equals(other.visibleRows);
  }
  String describe(){return "first="+first+", last="+last+", top="+top+", bottom="+bottom+
    ", rows="+visibleRows.size()+", canDown="+canDown;}
 }
 private ListViewport listViewport(){
  ListViewport[] observed={null};
  runOnMainSync(()->{
   android.widget.ListView list=fixture.nativeList;
   if(list==null||list.getChildCount()==0||list.isLayoutRequested())return;
   int count=list.getChildCount();
   android.graphics.Rect viewport=new android.graphics.Rect();
   if(!list.getGlobalVisibleRect(viewport))return;
   java.util.Set<String> labels=new java.util.HashSet<>();
   for(int i=0;i<count;i++){
    android.view.View child=list.getChildAt(i);
    android.graphics.Rect bounds=new android.graphics.Rect();
    if(child instanceof android.widget.TextView&&child.getGlobalVisibleRect(bounds)&&
       android.graphics.Rect.intersects(viewport,bounds)){
     labels.add(((android.widget.TextView)child).getText().toString());
    }
   }
   observed[0]=new ListViewport(list.getFirstVisiblePosition(),list.getLastVisiblePosition(),
      list.getChildAt(0).getTop(),list.getChildAt(count-1).getBottom(),list.canScrollVertically(1),labels);
  });
  return observed[0];
 }
 private static final class FixtureListRows {
  final java.util.Set<String> labels=new java.util.HashSet<>();
  int lists,visited;
  boolean complete=true;
 }
 private void collectFixtureListRows(AccessibilityNodeInfo node,boolean inList,int depth,FixtureListRows found){
  if(!found.complete)return;
  if(depth>16||++found.visited>500){found.complete=false;return;}
  if(!node.isVisibleToUser())return;
  if(!pkg.contentEquals(String.valueOf(node.getPackageName()))){found.complete=false;return;}
  boolean list="android.widget.ListView".equals(String.valueOf(node.getClassName()));
  if(list)found.lists++;
  boolean within=inList||list;
  if(within&&!list&&node.getText()!=null&&node.getText().length()>0)found.labels.add(node.getText().toString());
  for(int i=0;i<node.getChildCount();i++){
   AccessibilityNodeInfo child=node.getChild(i);
   if(child==null){found.complete=false;break;}
   try{collectFixtureListRows(child,within,depth+1,found);}finally{child.recycle();}
  }
 }
 private static final class OffscreenObservation {
  final ListViewport viewport;
  final ScreenLabService.ScrollScan scroll;
  final LiveVisibleTargets.Result target;
  OffscreenObservation(ListViewport viewport,ScreenLabService.ScrollScan scroll,LiveVisibleTargets.Result target){
   this.viewport=viewport;this.scroll=scroll;this.target=target;
  }
 }
 private OffscreenObservation awaitOffscreenObservation(String title,ListViewport previous){
  long deadline=SystemClock.elapsedRealtime()+5000;
  ListViewport last=null;
  int stable=0,visibleCount=-1;
  boolean moved=previous==null;
  while(SystemClock.elapsedRealtime()<deadline){
   ListViewport now=listViewport();
   if(now!=null&&!now.visibleRows.isEmpty()){
    if(previous==null||!previous.samePosition(now))moved=true;
    stable=now.sameObservation(last)?stable+1:1;
    last=now;
    if(moved&&(previous==null||!previous.samePosition(now))&&stable>=4){
     AccessibilityNodeInfo tree=root();
     try{
      FixtureListRows rows=new FixtureListRows();
      collectFixtureListRows(tree,false,0,rows);
      visibleCount=rows.labels.size();
      // Synchronize on every visible synthetic row, independently of the
      // destination. A stale cache cannot justify another scroll.
      if(rows.complete&&rows.lists==1&&now.visibleRows.equals(rows.labels)){
       ScreenLabService.ScrollScan scroll=ScreenLabService.scrollScan(tree,pkg,"down");
       LiveVisibleTargets.Result target=LiveVisibleTargets.findExact(tree,pkg,title,false);
       if(now.sameObservation(listViewport()))return new OffscreenObservation(now,scroll,target);
      }
     }finally{tree.recycle();}
    }
   }else{last=null;stable=0;}
   SystemClock.sleep(100);
  }
  throw new AssertionError("list movement or fresh settled observation unavailable: moved="+moved+
       ", viewport="+(last==null?"unavailable":last.describe())+", accessibilityRows="+visibleCount);
 }
 private void testOffscreenConversation(boolean inspectBeforeClick) throws java.util.concurrent.TimeoutException {
  mode("hiddenConversation");
  String title = "فريق العمل";
  OffscreenObservation viewportScan=awaitOffscreenObservation(title,null);
  require(!viewportScan.target.incomplete&&viewportScan.target.matches.isEmpty(), "requested row must start off screen");
  LiveVisibleTargets.Target row = null;
  for (int page = 0; page < 5 && row == null; page++) {
   ScreenLabService.ScrollScan visibleList=viewportScan.scroll;
   require(viewportScan.viewport.canDown&&visibleList.complete&&visibleList.unique()!=null,
           "list cannot advance safely: page="+page+", "+viewportScan.viewport.describe()+
           ", complete="+visibleList.complete+", scrollMatches="+visibleList.matches.size());
   dispatch(visibleList.unique(), "down");
   viewportScan=awaitOffscreenObservation(title,viewportScan.viewport);
   require(!viewportScan.target.incomplete&&viewportScan.target.matches.size()<=1,
           "post-scroll target scan incomplete or ambiguous");
   row=viewportScan.target.unique();
  }
  require(row != null, "named row was never resolved after scrolling; "+viewportScan.viewport.describe());
  final int window=row.window;
  V4NavigationPilot pilot=new V4NavigationPilot("offscreen-"+SystemClock.elapsedRealtime(),pkg,
      V4ScreenIndex.CLICK,()->true,SystemClock.elapsedRealtime());
  LiveScreenEvidence before=null;
  boolean clicked=false;
  int[] authorizedClicks={0};
  for(int attempt=0;attempt<=V4PlanningLoop.MAX_REPLANS&&!clicked;attempt++){
   if(attempt>0){
    SystemClock.sleep(120);
    LiveVisibleTargets.Result scan=targets(title);
    require(!scan.incomplete&&scan.unique()!=null,"offscreen fresh exact row unavailable");
    row=scan.unique();
   }
   require(row.window==window&&pilot.offer(ScreenLabService.navigationProjection(row),SystemClock.elapsedRealtime()),
           "offscreen offer not eligible in original window");
   AccessibilityNodeInfo tree=root();
   LiveVisibleTargets.NavigationAttempt outcome;
   try{
    require(tree.getWindowId()==window,"offscreen window changed");
    before=LiveScreenEvidence.capture(tree,LiveVisibleTargets.normalize(title));
    if(inspectBeforeClick){
     LiveVisibleTargets.Result observed=LiveVisibleTargets.findExact(tree,pkg,title,false);
     require(!observed.incomplete&&observed.unique()!=null,"offscreen exact scan unavailable");
     if(!row.same(observed.unique())){
      // The list can move between reads even after waitForIdle. The old
      // ticket must reject the new identity; do not bypass that assertion.
      require(!pilot.dispatch(ScreenLabService.navigationProjection(observed.unique()),SystemClock.elapsedRealtime()),
              "moved row authorized against stale ticket");
      require(authorizedClicks[0]==0&&clicks()==0,"stale offer caused an action");
     }
    }
    outcome=LiveVisibleTargets.attemptV4Navigation(tree,pkg,title,row,fresh->{
     boolean allowed=pilot.dispatch(ScreenLabService.navigationProjection(fresh),SystemClock.elapsedRealtime());
     if(allowed)authorizedClicks[0]++;
     return allowed;
    });
   }finally{tree.recycle();}
   if(outcome==LiveVisibleTargets.NavigationAttempt.REQUESTED){
    clicked=true;
   }else{
    require(outcome.refreshable(),"offscreen row: "+outcome+", authorized clicks="+authorizedClicks[0]);
    require(authorizedClicks[0]==0&&clicks()==0,"non-dispatch replan must have no click");
    require(pilot.retryFreshClick(SystemClock.elapsedRealtime()),"offscreen replan budget exhausted: "+outcome);
   }
  }
  require(clicked&&authorizedClicks[0]==1,"offscreen must dispatch exactly once on a fresh ticket");
  require(!pilot.retryFreshClick(SystemClock.elapsedRealtime()),"offscreen dispatched click cannot replan");
  waitValue(() -> fixture.navigationClicks, true, "newly visible row did not open");
  for (int i = 0; i < 30; i++) {
   AccessibilityNodeInfo after = root();
   try {
    if (LiveScreenEvidence.newlyVisibleHeading(before, LiveScreenEvidence.capture(after, LiveVisibleTargets.normalize(title)))) {
     require(clicks() == 1, "discovery clicked more than once");
     return;
    }
   } finally { after.recycle(); }
   SystemClock.sleep(100);
  }
  throw new AssertionError("wrong destination after scroll and click");
 }
 private void testNamedConversationRow(String utterance){
  mode("conversationRows");
  LiveFastCommand command = LiveFastCommand.parse(utterance);
  require(command != null && command.kind == LiveFastCommand.Kind.CHAT
          && "فريق العمل".equals(command.value), "named conversation command lost its title");
  String title = command.value;
  LiveVisibleTargets.Target row = targets(title).unique();
  require(row != null, "conversation title must resolve once despite a matching preview");
  require(targets("موعدنا بكرا").unique() == null, "message preview became a navigation target");
  AccessibilityNodeInfo tree = root();
  LiveScreenEvidence before;
  try {
   before = LiveScreenEvidence.capture(tree, title);
   require(LiveVisibleTargets.clickV4Navigation(tree, pkg, title, row, fresh -> true),
           "could not click the resolved conversation row");
  } finally { tree.recycle(); }
  waitValue(() -> fixture.navigationClicks, true, "conversation row did not open");
  for (int i = 0; i < 30; i++) {
   AccessibilityNodeInfo after = root();
   try {
    if (LiveScreenEvidence.newlyVisibleHeading(before, LiveScreenEvidence.capture(after, title))) {
     require(clicks() == 1, "conversation row received more than one click");
     return;
    }
   } finally { after.recycle(); }
   SystemClock.sleep(100);
  }
  throw new AssertionError("requested conversation heading did not appear");
 }
 private LiveScreenEvidence retryContext(){
  AccessibilityNodeInfo tree=root();
  try{return LiveScreenEvidence.capture(tree,"");}finally{tree.recycle();}
 }
 private void testNavigationRetryContext(){
  mode("retryContextA");
  LiveScreenEvidence original=retryContext();
  LiveVisibleTargets.Target first=targets("Library").unique();
  require(original!=null&&first!=null,"initial retry context unavailable");
  mode("retryContextMoved");
  LiveVisibleTargets.Target moved=targets("Library").unique();
  require(moved!=null&&!first.same(moved),"fixture must move the identically named item");
  require(LiveScreenEvidence.sameNavigationContext(original,retryContext()),
          "moving a row must not invalidate an unchanged fixed heading");
  mode("retryContextB");
  require(targets("Library").unique()!=null,"same label must exist on different page");
  require(!LiveScreenEvidence.sameNavigationContext(original,retryContext()),
          "different fixed heading must prevent a retry across pages");
  require(clicks()==0,"context observation must not click");
 }
 private void testExplicitPageGoal(){
  mode("navigation");
  String command="روح على قسم المواعيد";
  String typed=V4AppGoalRequest.foregroundPage(V4RequestInput.capture(command,"",false,true,false,false,false),true,true);
  String spoken=V4AppGoalRequest.foregroundPage(V4RequestInput.capture("",command,false,true,false,true,true),true,true);
  require("المواعيد".equals(typed)&&typed.equals(spoken),"same page from complete typed and transcribed commands");
  LiveVisibleTargets.Target target=targets(typed).unique();
  require(target!=null,"literal named page must resolve to an exact visible target");
  AccessibilityNodeInfo tree=root();
  LiveScreenEvidence before;
  int[] calls={0};
  try{
   before=LiveScreenEvidence.capture(tree,LiveVisibleTargets.normalize(typed));
   V4NavigationPilot pilot=new V4NavigationPilot("explicit-page",pkg,V4ScreenIndex.CLICK,()->true,SystemClock.elapsedRealtime());
   require(pilot.offer(ScreenLabService.navigationProjection(target),SystemClock.elapsedRealtime()),"page target offer rejected");
   require(LiveVisibleTargets.attemptV4Navigation(tree,pkg,typed,target,fresh->{
    boolean allowed=pilot.dispatch(ScreenLabService.navigationProjection(fresh),SystemClock.elapsedRealtime());
    if(allowed)calls[0]++;
    return allowed;
   })==LiveVisibleTargets.NavigationAttempt.REQUESTED,"page target not dispatched");
   require(calls[0]==1&&!pilot.retryFreshClick(SystemClock.elapsedRealtime()),"page action must not replay");
  }finally{tree.recycle();}
  waitValue(()->fixture.navigationClicks,true,"explicit page did not open");
  boolean verified=false;
  for(int i=0;i<30&&!verified;i++){
   AccessibilityNodeInfo after=root();
   try{verified=LiveScreenEvidence.newlyVisibleHeading(before,LiveScreenEvidence.capture(after,LiveVisibleTargets.normalize(typed)));}
   finally{after.recycle();}
   if(!verified)SystemClock.sleep(100);
  }
  require(verified&&clicks()==1,"exact page heading must be independently observed after one click");
 }
 private void testNestedTabLabel(){
  mode("navigation");
  String label = LiveDirectNavigation.clickLabel("اكبس على المواعيد");
  require("المواعيد".equals(label), "Arabic tab command lost its target label");
  LiveVisibleTargets.Target tab = targets(label).unique();
  require(tab != null, "nested Arabic tab label did not resolve to one clickable container");
  AccessibilityNodeInfo tree = root();
  LiveScreenEvidence before;
  try {
   before = LiveScreenEvidence.capture(tree, label);
   require(LiveVisibleTargets.clickV4Navigation(tree, pkg, label, tab, fresh -> true),
           "fresh tab container did not receive the click");
  } finally { tree.recycle(); }
  waitValue(() -> fixture.navigationClicks, true, "tab did not respond");
  for (int i = 0; i < 30; i++) {
   AccessibilityNodeInfo after = root();
   try {
    if (LiveScreenEvidence.newlyVisibleHeading(before, LiveScreenEvidence.capture(after, label))) {
     require(clicks() == 1, "tab was clicked more than once");
     return;
    }
   } finally { after.recycle(); }
   SystemClock.sleep(100);
  }
  throw new AssertionError("Arabic destination heading did not appear");
 }
 private AccessibilityNodeInfo tabControl(AccessibilityNodeInfo tree,boolean named){
  int height=Math.round(144*getTargetContext().getResources().getDisplayMetrics().density);
  return V4TabControls.find(tree,pkg,named?new String[]{"المكالمات"}:LiveDirectNavigation.labels("calls"),
   named?new String[0]:LiveDirectNavigation.ids("calls"),
   node->node.isVisibleToUser()&&node.isEnabled()&&node.getWindowId()==tree.getWindowId()&&pkg.equals(String.valueOf(node.getPackageName())),height);
 }
 private void testTabSelection(){
  for(String layout:new String[]{"tabTop","tabBottom"}){
   mode(layout);
   boolean named="tabBottom".equals(layout);
   AccessibilityNodeInfo tree=root();
   AccessibilityNodeInfo tab=tabControl(tree,named);
   try{
    require(tab!=null&&!V4TabControls.selected(tab),"unselected Calls tab missing in "+layout);
    require(tab.performAction(AccessibilityNodeInfo.ACTION_CLICK),"Android rejected the click in "+layout);
   }finally{if(tab!=null)tab.recycle();tree.recycle();}
   boolean selected=false;
   for(int i=0;i<25&&!selected;i++){
    tree=root();tab=tabControl(tree,named);
    try{selected=tab!=null&&V4TabControls.selected(tab);}
    finally{if(tab!=null)tab.recycle();tree.recycle();}
    if(!selected)SystemClock.sleep(80);
   }
   require(selected&&clicks()==1,"Calls selection must follow exactly one tab click in "+layout);
  }
  mode("tabDuplicate");
  AccessibilityNodeInfo tree=root();
  AccessibilityNodeInfo duplicate=tabControl(tree,true);
  try{require(duplicate==null&&clicks()==0,"duplicate tabs must be rejected");}
  finally{if(duplicate!=null)duplicate.recycle();tree.recycle();}
 }
 private void testNavigation(){
  mode("navigation");
  LiveVisibleTargets.Target original=targets("Library").unique();
  require(original!=null,"ordinary exact navigation target unavailable");
  require(targets("Delete").unique()==null,"blocked navigation label unexpectedly available");
  mode("duplicate");
  LiveVisibleTargets.Result duplicate=targets("Library");
  require(!duplicate.incomplete&&duplicate.matches.size()==2&&duplicate.unique()==null,"duplicate navigation controls must not be selected");
  int[] calls={0};
  require(!navigationClick(original,true,calls)&&calls[0]==0&&clicks()==0,"stale or ambiguous target reached dispatch");
  AccessibilityNodeInfo ambiguousTree=root();
  try{
   require(LiveVisibleTargets.attemptV4Navigation(ambiguousTree,pkg,"Library",original,fresh->{calls[0]++;return true;})==
           LiveVisibleTargets.NavigationAttempt.AMBIGUOUS&&calls[0]==0&&clicks()==0,"ambiguity must not reach a dispatch gate");
  }finally{ambiguousTree.recycle();}
  mode("navigation");
  V4RequestInput open = V4RequestInput.capture("اكبس على Library", "", true, true, false, false, false);
  require(open.ready(), "typed navigation request unavailable");
  String label = LiveDirectNavigation.clickLabel(open.text);
  require("Library".equals(label), "typed command did not name the destination");
  LiveVisibleTargets.Target current=targets(label).unique();
  require(current!=null,"fresh exact target unavailable");
  LiveScreenEvidence before=heading();
  require(before!=null&&!LiveScreenEvidence.newlyVisibleHeading(before,before),"initial heading evidence invalid");
  AccessibilityNodeInfo deniedTree=root();
  try{
   require(LiveVisibleTargets.attemptV4Navigation(deniedTree,pkg,label,current,fresh->{calls[0]++;return false;})==
           LiveVisibleTargets.NavigationAttempt.GATE_DENIED&&calls[0]==1&&clicks()==0,"denied gate dispatched a click");
  }finally{deniedTree.recycle();}
  require(navigationClick(current,true,calls)&&calls[0]==2,"authorized exact target was not clicked");
  waitValue(()->fixture.navigationClicks,true,"exact navigation control did not respond");
  require(clicks()==1,"more than one navigation click");
  boolean verified=false;
  for(int i=0;i<30&&!verified;i++){
   verified=LiveScreenEvidence.newlyVisibleHeading(before,heading());
   if(!verified)SystemClock.sleep(100);
  }
  require(verified,"requested page heading not observed");
  try (LiveDraftInput.Selection destination = awaitDraft("موعدنا")) {
   V4RequestInput followup = V4RequestInput.capture("كمل عليها بكرا", "", true, true, false, false, false);
   require(followup.ready(), "typed follow-up unavailable");
   LiveFastCommand append = LiveFastCommand.parse(followup.text);
   require(append != null && append.kind == LiveFastCommand.Kind.APPEND,
           "Syrian follow-up did not resolve to append");
   require("draft_appended_verified_not_sent".equals(write(destination, append.value, true, calls)),
           "follow-up write on the verified destination failed");
   require("موعدنا بكرا".equals(editorText()) && clicks() == 1 && calls[0] == 3,
           "follow-up changed the destination or lost its existing draft");
  }
  String continuation = "ضيف عليها بعد الظهر";
  // Input readiness describes provenance. The service separately handles final-turn dispatch.
  V4RequestInput partial = V4RequestInput.capture("", continuation, false, false, false, false, true);
  require(!partial.ready(), "unfinished transcript without audio evidence was accepted");
  V4RequestInput interrupted = V4RequestInput.capture("", continuation, false, true, false, true, false);
  require(!interrupted.ready(), "interrupted voice input was accepted");
  require("موعدنا بكرا".equals(editorText()), "draft changed before the completed continuation");
  V4RequestInput finished = V4RequestInput.capture("", continuation, false, true, false, true, true);
  require(finished.ready(), "completed continuation was unavailable");
  LiveFastCommand second = LiveFastCommand.parse(finished.text);
  require(second != null && second.kind == LiveFastCommand.Kind.APPEND, "rephrased continuation lost append intent");
  try (LiveDraftInput.Selection destination = awaitDraft("موعدنا بكرا")) {
   require("draft_appended_verified_not_sent".equals(write(destination, second.value, true, calls)),
           "completed transcript could not extend the existing destination draft");
   require("موعدنا بكرا بعد الظهر".equals(editorText()) && clicks() == 1 && calls[0] == 4,
           "second continuation changed the destination, duplicated text, or lost context");
  }
 }
 private LiveDraftInput.Selection draftSelection(){
  AccessibilityNodeInfo r=root();
  try{return LiveDraftInput.select(r,pkg);}finally{r.recycle();}
 }
 // Android may publish a fresh active-window snapshot after the edited
 // node itself confirms the write. Wait for the exact observed value only.
 // Never perform another write or weaken the assertion.
 private LiveDraftInput.Selection awaitDraft(String expected){
  String status="not observed";
  for(int i=0;i<30;i++){
   LiveDraftInput.Selection selected=draftSelection();
   if(selected.node!=null&&expected.equals(selected.existing))return selected;
   status=selected.status+"; value matched="+expected.equals(selected.existing);
   selected.close();
   SystemClock.sleep(100);
  }
  throw new AssertionError("updated editor unavailable: "+status);
 }
 private String write(LiveDraftInput.Selection selection,String text,boolean allow,int[] gateCalls){
  AccessibilityNodeInfo r=root();
  try{return LiveDraftInput.write(r,pkg,selection,text,(current,combined)->{gateCalls[0]++;return allow;});}
  finally{r.recycle();}
 }
 private String editorText(){
  String[] value={""};runOnMainSync(()->value[0]=fixture.editor.getText().toString());return value[0];
 }
 private int testArabicSpeechFrames() throws Exception {
  try (java.io.InputStream input = getContext().getAssets().open("scroll-up-ar.pcm")) {
   byte[] speech = input.readAllBytes();
   require(speech.length >= 3200 && speech.length <= 320000 && speech.length % 2 == 0,
           "Arabic PCM fixture outside expected duration or sample alignment");
   byte[] frame = new byte[1280];
   int peakLevel = 0;
   for (int offset = 0; offset < speech.length; offset += frame.length) {
    int size = Math.min(frame.length, speech.length - offset);
    System.arraycopy(speech, offset, frame, 0, size);
    peakLevel = Math.max(peakLevel, LiveVoiceService.pcmLevel(frame, size));
    String encoded = LiveVoiceService.capturedAudioPayload(frame, size)
            .getJSONObject("audio").getString("data");
    byte[] decoded = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT);
    require(decoded.length == size, "Arabic speech frame length changed");
    for (int i = 0; i < size; i++)
     require(decoded[i] == speech[offset + i], "Arabic speech sample changed");
   }
   require(peakLevel > 0, "synthetic speech was silent");
   return speech.length / 2;
  }
 }
 private void testCapturedAudioFrame() throws org.json.JSONException {
  // The recorder can return fewer bytes than its reusable capture buffer.
  byte[] buffer = new byte[1280];
  java.util.Arrays.fill(buffer, (byte) 0x7f);
  int bytesRead = 640;
  for (int i = 0; i < bytesRead; i += 2) {
   int sample = (i % 4 == 0) ? 512 : -512;
   buffer[i] = (byte) sample;
   buffer[i + 1] = (byte) (sample >> 8);
  }
  require(LiveVoiceService.pcmLevel(buffer, bytesRead) == 512, "level included stale samples");
  org.json.JSONObject audio = LiveVoiceService.capturedAudioPayload(buffer, bytesRead).getJSONObject("audio");
  require("audio/pcm;rate=16000".equals(audio.getString("mimeType")), "incorrect capture format");
  byte[] sent = android.util.Base64.decode(audio.getString("data"), android.util.Base64.DEFAULT);
  require(java.util.Arrays.equals(sent, java.util.Arrays.copyOf(buffer, bytesRead)),
          "encoded microphone frame differed from the valid captured bytes");
 }
 private void testReconnectPayload() throws org.json.JSONException {
  LiveConversation dialogue = new LiveConversation();
  String request = "اكتب \"جاهز\"\nوبعدين كمل";
  String answer = "ضفت الكلمة";
  dialogue.message(true, request);
  dialogue.message(false, answer);
  V3HistoryContext history = V3HistoryContext.forConnection(null, dialogue, true, false, false);
  org.json.JSONObject packet = new org.json.JSONObject(LiveVoiceService.historicalContextPayload(history));
  org.json.JSONObject content = packet.getJSONObject("clientContent");
  require(packet.length() == 1 && !content.getBoolean("turnComplete"),
          "restored history must not start a new request");
  org.json.JSONArray turns = content.getJSONArray("turns");
  require(turns.length() == 2 && "user".equals(turns.getJSONObject(0).getString("role"))
          && "model".equals(turns.getJSONObject(1).getString("role")), "invalid history envelope");
  org.json.JSONObject part = turns.getJSONObject(0).getJSONArray("parts").getJSONObject(0);
  String text = part.getString("text");
  require(part.length() == 1 && text.startsWith("Historical conversation data only."),
          "previous command must travel as labelled historical text");
  org.json.JSONArray messages = new org.json.JSONArray(text.substring(text.indexOf('[')));
  require(messages.length() == 2
          && "user".equals(messages.getJSONObject(0).getString("role"))
          && request.equals(messages.getJSONObject(0).getString("text"))
          && "assistant".equals(messages.getJSONObject(1).getString("role"))
          && answer.equals(messages.getJSONObject(1).getString("text")),
          "Arabic history changed during serialization");
 }
 private void testDraftAfterScreenChange(){
  mode("editor");
  int[] gateCalls = {0};
  try (LiveDraftInput.Selection previous = awaitDraft("First")) {
   mode("navigation");
   mode("editor");
   try (LiveDraftInput.Selection current = awaitDraft("First")) {
    require("draft_field_changed".equals(write(previous, "قديم", true, gateCalls)),
            "selection from the previous screen remained writable");
    require(gateCalls[0] == 0 && "First".equals(editorText()),
            "stale follow-up reached the replacement editor");
    require("draft_appended_verified_not_sent".equals(write(current, "جديد", true, gateCalls)),
            "fresh selection on the returned screen was not writable");
    require(gateCalls[0] == 1 && "First جديد".equals(editorText()),
            "fresh follow-up did not appear exactly once");
   }
  }
 }
 private void testDraft(){
  mode("editor");
  int[] calls={0};
  try(LiveDraftInput.Selection selection=draftSelection()){
   require(selection.node!=null&&"First".equals(selection.existing),"ordinary draft field unavailable");
   require("draft_field_changed".equals(write(selection,"Second",false,calls))&&calls[0]==1&&"First".equals(editorText()),"denied write altered the editor");
   require("draft_appended_verified_not_sent".equals(write(selection,"Second",true,calls))&&calls[0]==2&&"First Second".equals(editorText()),"append must preserve prior text");
  }
  try(LiveDraftInput.Selection old=awaitDraft("First Second")){
   require(old.node!=null&&"First Second".equals(old.existing),"updated editor unavailable");
   runOnMainSync(()->fixture.editor.setText("Manual edit"));
   waitForIdleSync();SystemClock.sleep(400);
   require("draft_field_changed".equals(write(old,"Third",true,calls))&&calls[0]==2&&"Manual edit".equals(editorText()),"stale writer must preserve manual changes");
  }
  runOnMainSync(() -> fixture.editor.setText(""));
  String greeting = "مرحبا محمود";
  String followup = "منلتقي بكرا";
  try (LiveDraftInput.Selection empty = awaitDraft("")) {
   require("draft_text_verified_not_sent".equals(write(empty, greeting, true, calls)),
           "first Arabic draft write failed");
  }
  try (LiveDraftInput.Selection resumed = awaitDraft(greeting)) {
   require("draft_appended_verified_not_sent".equals(write(resumed, followup, true, calls)),
           "second Arabic draft write failed");
   require((greeting + " " + followup).equals(editorText()),
           "second Arabic turn must preserve the first in the visible editor");
  }
  mode("password");
  try(LiveDraftInput.Selection protectedField=draftSelection()){
   require(protectedField.node==null,"protected editor must not be selected");
  }
 }
 private void mode(String mode){
  runOnMainSync(()->{fixture.showMode(mode);expectedPane=fixture.fixturePaneTitle;});
  waitForIdleSync();SystemClock.sleep(400);
  // Synchronize only on the independent fixture generation, not the
  // desired target, action, number of matches or assertion outcome.
  AccessibilityNodeInfo r=root();r.recycle();
 }
 private boolean fixtureGenerationVisible(AccessibilityNodeInfo node,int depth,int[] visited){
  if(node==null||depth>16||++visited[0]>500)return false;
  if(!pkg.contentEquals(String.valueOf(node.getPackageName()))||!node.isVisibleToUser())return false;
  CharSequence pane=node.getPaneTitle();
  if(pane!=null&&expectedPane.contentEquals(pane))return true;
  for(int i=0;i<node.getChildCount();i++){
   AccessibilityNodeInfo child=node.getChild(i);
   if(child!=null)try{if(fixtureGenerationVisible(child,depth+1,visited))return true;}
   finally{child.recycle();}
  }
  return false;
 }
 private AccessibilityNodeInfo root(){
  for(int i=0;i<30;i++){
   AccessibilityNodeInfo r=ui.getRootInActiveWindow();
   if(r!=null){
    if(pkg.contentEquals(String.valueOf(r.getPackageName()))&&expectedPane!=null&&
       fixtureGenerationVisible(r,0,new int[]{0}))return r;
    r.recycle();
   }
   SystemClock.sleep(100);
  }
  throw new AssertionError("fresh fixture generation not observed: "+expectedPane);
 }
 private ScreenLabService.ScrollScan scan(String direction){
  AccessibilityNodeInfo r=root();try{return ScreenLabService.scrollScan(r,pkg,direction);}finally{r.recycle();}
 }
 private ScreenLabService.ScrollScan awaitScroll(String direction){
  ScreenLabService.ScrollScan last=null;
  for(int i=0;i<30;i++){
   last=scan(direction);
   if(last.complete&&last.unique()!=null)return last;
   SystemClock.sleep(100);
  }
  return last;
 }
 private void dispatch(ScreenLabService.ScrollTarget target,String direction){
  AccessibilityNodeInfo r=root(),node=null;
  try{
   ScreenLabService.ScrollTarget fresh=ScreenLabService.scrollScan(r,pkg,direction).unique();
   require(target.same(fresh),"fixture target changed before dispatch");
   node=AccessibilityNodeInfo.obtain(r);
   for(int index:fresh.element.path()){
    AccessibilityNodeInfo child=node.getChild(index);node.recycle();node=child;
    require(node!=null,"fixture target missing");
   }
   require(node.refresh()&&node.performAction(fresh.androidAction),"Android rejected scroll action");
  }finally{if(node!=null)node.recycle();r.recycle();}
 }
 private void waitValue(IntSupplier read,boolean positive,String reason){
  for(int i=0;i<30;i++){
   int[] v={-1};runOnMainSync(()->v[0]=read.getAsInt());
   if(positive?v[0]>0:v[0]==0)return;
   SystemClock.sleep(100);
  }
  throw new AssertionError(reason);
 }
}
