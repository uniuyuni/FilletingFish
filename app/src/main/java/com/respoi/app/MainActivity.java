package com.respoi.app;
import android.app.*;import android.os.*;import android.content.*;import android.provider.Settings;import android.widget.*;import android.view.*;import org.json.*;import java.util.*;
public class MainActivity extends InboxWindowActivity {
 private static final String REDUCE_MOTION = "reduceMotion";
 private static final String LEFT_FLICK_SPEED = "gesture.leftSpeed";
 private static final String RIGHT_FLICK_SPEED = "gesture.rightSpeed";
 private static final String[] FLICK_SPEED_LABELS = {"1.0×", "2.0×", "4.0×"};
 private static final long[] FLICK_EXIT_DURATIONS_MS = {200, 100, 50};
 private Set<String> renderedRecords;
 private Set<String> freshRecords = Collections.emptySet();
 private Button undoButton;
 private Button activeTab;
 private int departingFlicks;
 private TextView connectionLabel;
 private final Runnable connectionChanged=()->{
  if(connectionLabel!=null)connectionLabel.setText(InboxListener.isConnected()?"接続中":"未接続");
 };
 private boolean animateFlickReflow;
 private final Set<String> expandedRecords=new HashSet<>();
 private final Set<String> selectedApps=new HashSet<>();

 private boolean animateChanges() {
  return android.animation.ValueAnimator.areAnimatorsEnabled()
      && !Store.rules(this).getBoolean(REDUCE_MOTION,false);
 }

 private void fade(View view, float startAlpha, long duration) {
  if (!animateChanges()) return;
  view.setAlpha(startAlpha);
  view.animate().alpha(1f).setDuration(duration).start();
 }

 private boolean darkCards() {
  return (getResources().getConfiguration().uiMode
      & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
      == android.content.res.Configuration.UI_MODE_NIGHT_YES;
 }

 private boolean closeGesture;
 private float closeX,closeY;
 private boolean containsPoint(View view,float x,float y){
  int[] location=new int[2];view.getLocationOnScreen(location);
  return view.getVisibility()==View.VISIBLE&&x>=location[0]&&x<location[0]+view.getWidth()&&y>=location[1]&&y<location[1]+view.getHeight();
 }
 @Override public boolean dispatchTouchEvent(MotionEvent event){
  int action=event.getActionMasked();
  if(action==MotionEvent.ACTION_DOWN){
   closeGesture=!configuring&&scroll!=null&&rows!=null&&!scroll.canScrollVertically(1)&&containsPoint(scroll,event.getRawX(),event.getRawY());
   if(closeGesture)for(int i=0;i<rows.getChildCount();i++)if(containsPoint(rows.getChildAt(i),event.getRawX(),event.getRawY())){closeGesture=false;break;}
   closeX=event.getRawX();closeY=event.getRawY();
  }else if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_CANCEL)closeGesture=false;
  else if(action==MotionEvent.ACTION_MOVE&&closeGesture&&scroll.canScrollVertically(1))closeGesture=false;
  else if(action==MotionEvent.ACTION_UP){
   float dx=event.getRawX()-closeX,dy=event.getRawY()-closeY;
   boolean close=closeGesture&&!configuring&&!scroll.canScrollVertically(1)&&dy < -dp(64)&&-dy>1.5f*Math.abs(dx);
   closeGesture=false;
   if(close){super.dispatchTouchEvent(event);finish();return true;}
  }
  return super.dispatchTouchEvent(event);
 }
 LinearLayout root,rows; ScrollView scroll; String tab="new",selected; boolean configuring, touching, dirty; int generation;
 final ArrayDeque<String[]> undo=new ArrayDeque<>();
 final Handler handler=new Handler(Looper.getMainLooper());
 boolean sourceOpenResumed;
 int sourceOpenSerial;
 Runnable activeLongPress;
 void cancelLongPress(){if(activeLongPress!=null){handler.removeCallbacks(activeLongPress);activeLongPress=null;}}
 final Runnable refresh=()->{
  if(touching||configuring||departingFlicks!=0||!dirty)return;
  if(animateFlickReflow&&animateChanges())renderAfterFlick();
  else render();
 };
 final SharedPreferences.OnSharedPreferenceChangeListener observer=(p,k)->{dirty=true;handler.removeCallbacks(refresh);handler.postDelayed(refresh,150);};
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 public void onCreate(Bundle b){super.onCreate(b);selected=getIntent().getStringExtra("id");if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);}
 protected void onResume(){super.onResume();sourceOpenResumed=true;InboxListener.connectionObservers.add(connectionChanged);InboxListener.reconnectIfNeeded(this);Store.prune(this);Store.prefs(this).registerOnSharedPreferenceChangeListener(observer);render();}
 protected void onPause(){closeGesture=false;sourceOpenResumed=false;InboxListener.connectionObservers.remove(connectionChanged);sourceOpenSerial++;cancelLongPress();touching=false;Store.prefs(this).unregisterOnSharedPreferenceChangeListener(observer);handler.removeCallbacks(refresh);super.onPause();}
 protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);selected=i.getStringExtra("id");if("com.respoi.app.OPEN_SUMMARY".equals(i.getAction())){tab="new";configuring=false;}render();}
 void text(LinearLayout l,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setPadding(0,dp(4),0,dp(4));l.addView(t);}
 private android.graphics.drawable.GradientDrawable controlSurface(boolean selected) {
  boolean dark=darkCards();
  android.graphics.drawable.GradientDrawable surface=new android.graphics.drawable.GradientDrawable();
  surface.setCornerRadius(dp(12));
  surface.setColor(selected?(dark?0xff31465d:0xffdceaff):(dark?0xff20252c:0xfffafbff));
  surface.setStroke(1,dark?0xff40546b:0xffd1dff0);
  return surface;
 }
 private Button control(String label,boolean selected) {
  Button button=new Button(this);
  button.setText(label);
  button.setAllCaps(false);
  button.setMinWidth(0);
  button.setMinimumWidth(0);
  button.setMinHeight(dp(48));
  button.setTextColor(darkCards()?0xfff3f6ff:0xff162233);
  button.setBackgroundTintList(null);
  button.setStateListAnimator(null);
  button.setBackground(new android.graphics.drawable.InsetDrawable(
      new android.graphics.drawable.RippleDrawable(
      android.content.res.ColorStateList.valueOf(darkCards()?0x22ffffff:0x160c3454),
      controlSurface(selected),null),0,dp(6),0,dp(6)));
  button.setPadding(dp(3),dp(8),dp(3),dp(8));
  return button;
 }
 private final class InboxDialogBuilder extends AlertDialog.Builder {
  InboxDialogBuilder() {
   super(MainActivity.this);
  }

  @Override public AlertDialog show() {
   AlertDialog dialog=super.show();
   Window window=dialog.getWindow();
   if(window!=null)window.setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(
       controlSurface(false),dp(12)));
   for(int which:new int[]{DialogInterface.BUTTON_POSITIVE,DialogInterface.BUTTON_NEGATIVE,
       DialogInterface.BUTTON_NEUTRAL}){
    Button action=dialog.getButton(which);
    if(action!=null){
     action.setAllCaps(false);
     action.setTextColor(darkCards()?0xffb8d4f6:0xff294e79);
    }
   }
   return dialog;
  }
 }

 private void renderAfterFlick(){
  Map<String,Float> previousPositions=new HashMap<>();
  int previousScroll=scroll.getScrollY();
  for(int i=0;i<rows.getChildCount();i++){
   View card=rows.getChildAt(i);
   if(card.getTag() instanceof String id&&card.getVisibility()==View.VISIBLE){
    previousPositions.put(id,card.getY()-previousScroll);
   }
  }
  render();
  LinearLayout newRows=rows;
  ScrollView newScroll=scroll;
  newRows.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
   @Override public boolean onPreDraw(){
    newRows.getViewTreeObserver().removeOnPreDrawListener(this);
    if(rows!=newRows||configuring||!animateChanges())return true;
    for(int i=0;i<newRows.getChildCount();i++){
     View card=newRows.getChildAt(i);
     Float previous=previousPositions.get(card.getTag());
     if(previous==null)continue;
     float current=card.getTop()-newScroll.getScrollY();
     if(previous<=current||current>=newScroll.getHeight()||previous+card.getHeight()<0)continue;
     card.setTranslationY(previous-current);
     card.animate().translationY(0f).setDuration(220)
         .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }
    return true;
   }
  });
 }

 private void appListLabel(LinearLayout layout,String pkg,String label) {
  TextView view=new TextView(this);
  view.setText(label);
  view.setTextSize(14);
  view.setPadding(dp(4),dp(4),dp(4),dp(4));
  android.graphics.drawable.Drawable icon;
  try {
   icon=getPackageManager().getApplicationIcon(pkg);
  } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
   icon=getPackageManager().getDefaultActivityIcon();
  }
  icon.setBounds(0,0,dp(26),dp(26));
  view.setCompoundDrawablesRelative(icon,null,null,null);
  view.setCompoundDrawablePadding(dp(8));
  view.setGravity(Gravity.CENTER_VERTICAL);
  layout.addView(view);
 }

 private LinearLayout.LayoutParams controlLayout(int width,float weight) {
  LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(width,-2,weight);
  params.setMargins(dp(2),dp(2),dp(2),dp(2));
  return params;
 }
 void button(LinearLayout layout,String label,Runnable action){
  Button button=control(label,false);
  button.setOnClickListener(v->action.run());
  int width=layout.getOrientation()==LinearLayout.VERTICAL?-1:-2;
  layout.addView(button,controlLayout(width,0));
 }
 void appInfo(){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}
 LinearLayout settingsPage(){
  closeGesture=false;
  configuring=true;
  setOpaqueWindowBackground(true);
  root.removeAllViews();
  ScrollView view=new ScrollView(this);
  LinearLayout page=new LinearLayout(this);
  page.setOrientation(LinearLayout.VERTICAL);
  view.addView(page);
  root.addView(view);
  return page;
 }
 void render(){
 closeGesture=false;
 setOpaqueWindowBackground(false);
 animateFlickReflow=false;departingFlicks=0;dirty=false;configuring=false;touching=false;cancelLongPress();generation++;int pos=scroll==null?0:scroll.getScrollY();root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(8),dp(8),dp(8),dp(8));root.setOnApplyWindowInsetsListener((v,in)->{v.setPadding(dp(8),in.getSystemWindowInsetTop()+dp(8),dp(8),in.getSystemWindowInsetBottom()+dp(8));return in;});setContentView(root);root.requestApplyInsets();
 LinearLayout head=new LinearLayout(this);root.addView(head);head.setGravity(Gravity.CENTER_VERTICAL);head.setBackground(controlSurface(false));head.setPadding(dp(10),0,0,0);TextView countLabel=new TextView(this);
 countLabel.setTextSize(16);
 head.addView(countLabel,new LinearLayout.LayoutParams(0,-2,1));
 connectionLabel=new TextView(this);
 connectionLabel.setTextSize(14);
 head.addView(connectionLabel);
 connectionChanged.run();
 ImageButton settingsButton=new ImageButton(this);
 settingsButton.setImageResource(R.drawable.ic_settings);
 settingsButton.setColorFilter(darkCards()?0xfff3f6ff:0xff162233);
 settingsButton.setContentDescription("設定");
 settingsButton.setTooltipText("設定");
 android.util.TypedValue borderless=new android.util.TypedValue();
 getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless,borderless,true);
 settingsButton.setBackgroundResource(borderless.resourceId);
 settingsButton.setOnClickListener(v->settings());
 head.addView(settingsButton,new LinearLayout.LayoutParams(dp(48),dp(48)));
 Set<String> records=new HashSet<>(Store.prefs(this).getAll().keySet());
 records.removeIf(HistoryCleanup::isMarker);
 Set<String> newRecords=new HashSet<>(records);
 if(renderedRecords==null)newRecords.clear();
 else newRecords.removeAll(renderedRecords);
 freshRecords=newRecords;
 renderedRecords=new HashSet<>(records);
 Map<String,JSONObject> cached=new HashMap<>();
 ArrayList<String> ids=new ArrayList<>();
 int count=0;
 for(String id:records){JSONObject j=Store.get(this,id);String state=j.optString("state");if("new".equals(state))count++;if(state.equals(tab)||id.equals(selected)){cached.put(id,j);ids.add(id);}}
 ids.sort((a,b)->Long.compare(cached.get(b).optLong("time"),cached.get(a).optLong("time")));
 countLabel.setText("未処理 "+count+"件");
 scroll=new ScrollView(this);rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);scroll.addView(rows);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
 for(String id:ids)addRow(id,cached.get(id));
 LinearLayout bottom=new LinearLayout(this);root.addView(bottom);undoButton=control("元に戻す",false);
 undoButton.setPaddingRelative(dp(9),undoButton.getPaddingTop(),dp(9),undoButton.getPaddingBottom());
 undoButton.setEnabled(!undo.isEmpty());
 undoButton.setAlpha(undoButton.isEnabled()?1f:0.55f);
 undoButton.setOnClickListener(v->restore());
 bottom.addView(undoButton,controlLayout(-2,0));
 LinearLayout nav=new LinearLayout(this);root.addView(nav);String[] labels={"未処理","保存","あとで","履歴"},states={"new","saved","later","hidden"};for(int i=0;i<4;i++){final String s=states[i];Button b=control(labels[i],s.equals(tab));b.setSelected(s.equals(tab));b.setEnabled(!s.equals(tab));if(s.equals(tab))activeTab=b;b.setOnClickListener(v->{tab=s;selected=null;scroll=null;render();fade(activeTab,0.62f,120);});nav.addView(b,controlLayout(0,1));}
 ScrollView renderedScroll=scroll;
 renderedScroll.post(()->renderedScroll.scrollTo(0,pos));
 }
 String appName(String pkg){try{return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg,0)).toString();}catch(Exception e){return pkg;}}
 String tapAction(SharedPreferences config){String action=config.getString("gesture.tap","open");return "detail".equals(action)?"open":action;}
 void addRow(String id,JSONObject j){
 String title=j.optString("title"),body=j.optString("body");
 String fullBody=j.optString("fullBody",body);
 boolean sourceUnavailable=Store.TAKEOVER_UNAVAILABLE.equals(j.optString("takeover"));
 boolean dark=darkCards();
 LinearLayout t=new LinearLayout(this);

 t.setOrientation(LinearLayout.VERTICAL);
 t.setMinimumHeight(dp(56));
 t.setGravity(Gravity.CENTER_VERTICAL);
 android.graphics.drawable.GradientDrawable card=new android.graphics.drawable.GradientDrawable();
 card.setColor(dark?0xff20252c:0xfffafbff);
 card.setCornerRadius(dp(12));
 int unavailableColor=dark?0xffff9d9d:0xffb3261e;
 card.setStroke(dp(sourceUnavailable?2:1),sourceUnavailable?unavailableColor:(dark?0xff3a444e:0xffe2e8f0));
 t.setBackground(animateChanges()?new android.graphics.drawable.RippleDrawable(
     android.content.res.ColorStateList.valueOf(dark?0x22ffffff:0x160c3454),card,null):card);
 t.setPadding(dp(12),dp(7),dp(12),dp(7));

 TextView metadata=new TextView(this);
 metadata.setTextSize(11);
 metadata.setTextColor(dark?0xffb6c7d7:0xff46576d);
 metadata.setMaxLines(1);
 metadata.setEllipsize(android.text.TextUtils.TruncateAt.END);
 long receivedAt=j.optLong("time");
 String app=appName(j.optString("pkg"));
 if(receivedAt>0)metadata.setText(app+" · "+android.text.format.DateUtils.formatDateTime(
     this,receivedAt,android.text.format.DateUtils.FORMAT_SHOW_TIME));
 else metadata.setText(app);
 TextView indicator=new TextView(this);
 indicator.setTextColor(dark?0xffb6c7d7:0xff46576d);
 indicator.setText(expandedRecords.contains(id)?"▲":"▼");
 LinearLayout header=new LinearLayout(this);
 header.setMinimumHeight(dp(32));
 header.setGravity(Gravity.CENTER_VERTICAL);
 header.addView(metadata,new LinearLayout.LayoutParams(0,-2,1));
 header.addView(indicator);
 t.addView(header);

 TextView heading=new TextView(this);
 heading.setTextSize(15);
 heading.setTextColor(dark?0xfff3f6ff:0xff162233);
 heading.setTypeface(null,android.graphics.Typeface.BOLD);
 if(!expandedRecords.contains(id)){heading.setMaxLines(2);heading.setEllipsize(android.text.TextUtils.TruncateAt.END); }
 heading.setText(title);
 t.addView(heading);
 if(!body.isEmpty()||!fullBody.isEmpty()){
  TextView preview=new TextView(this);
  preview.setTextSize(10);
  preview.setTextColor(dark?0xffd0dbe6:0xff38485a);
  preview.setMinLines(2);
  if(!expandedRecords.contains(id)){preview.setMaxLines(2);preview.setEllipsize(android.text.TextUtils.TruncateAt.END);}
  preview.setText(expandedRecords.contains(id)?fullBody:body);
  t.addView(preview);
 }
 if(sourceUnavailable){
  TextView status=new TextView(this);
  status.setText("元の画面を開けません");
  status.setTextSize(11);
  status.setTextColor(unavailableColor);
  t.addView(status);
 }
 LinearLayout.LayoutParams cardLayout=new LinearLayout.LayoutParams(-1,-2);
 cardLayout.setMargins(0,dp(2),0,dp(2));
 FrameLayout touchArea=new FrameLayout(this);
 touchArea.setTag(id);
 touchArea.addView(t,new FrameLayout.LayoutParams(-1,-2));
 rows.addView(touchArea,cardLayout);
 if(freshRecords.contains(id)&&animateChanges()){
  t.setScaleX(0.78f);
  t.setScaleY(0.78f);
  t.animate().scaleX(1f).scaleY(1f).setDuration(280).start();
 }
 touchArea.setAccessibilityDelegate(new View.AccessibilityDelegate(){
  @Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){
   super.onInitializeAccessibilityNodeInfo(host,info);
   info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(R.id.action_toggle_body,expandedRecords.contains(id)?"本文を閉じる":"本文を展開"));
  }
  @Override public boolean performAccessibilityAction(View host,int action,Bundle args){
   if(action==R.id.action_toggle_body){toggleExpanded(id,true);return true;}
   return super.performAccessibilityAction(host,action,args);
  }
 });
 touchArea.setContentDescription(app+"、"+title+"。本文"+(expandedRecords.contains(id)?"展開中":"折りたたみ中"));
 touchArea.setOnClickListener(v->tapCard(id,tapAction(Store.rules(this))));touchArea.setOnLongClickListener(v->{perform(id,Store.rules(this).getString("gesture.long","saved"));return true;});
 touchArea.setOnTouchListener(new View.OnTouchListener(){
  float x,y; boolean vertical,horizontal,moved,canceled,longFired,headerTap;
  String left,right,tap,longAction;
  final int slop=ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
  public boolean onTouch(View v,MotionEvent e){
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:
     cancelLongPress();x=e.getRawX();y=e.getRawY();headerTap=e.getY()>=header.getTop()&&e.getY()<header.getBottom();vertical=horizontal=moved=canceled=longFired=false;touching=true;
     SharedPreferences config=Store.rules(MainActivity.this);
     left=config.getString("gesture.left","hidden");right=config.getString("gesture.right","hidden");
     tap=tapAction(config);longAction=config.getString("gesture.long","saved");
     activeLongPress=()->{
      activeLongPress=null;
      if(!touching||moved||canceled||!v.isAttachedToWindow())return;
      longFired=true;
      v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
      perform(id,longAction);
     };
     handler.postDelayed(activeLongPress,config.getInt("gesture.ms",350));return true;
    case MotionEvent.ACTION_POINTER_DOWN:
     canceled=true;cancelLongPress();v.setTranslationX(0);if(v.getParent()!=null)v.getParent().requestDisallowInterceptTouchEvent(false);return true;
    case MotionEvent.ACTION_MOVE:
     if(canceled||longFired)return true;
     float dx=e.getRawX()-x,dy=e.getRawY()-y;
     if(Math.max(Math.abs(dx),Math.abs(dy))>slop){moved=true;cancelLongPress();}
     if(canceled){v.setTranslationX(0);return true;}
     if(!horizontal&&!vertical&&moved){
      if(Math.abs(dx)>1.3f*Math.abs(dy)){horizontal=true;v.getParent().requestDisallowInterceptTouchEvent(true);}
      else if(Math.abs(dy)>1.3f*Math.abs(dx))vertical=true;
     }
     if(horizontal)v.setTranslationX(dx);return true;
    case MotionEvent.ACTION_CANCEL:
     cancelLongPress();v.setTranslationX(0);touching=false;handler.post(refresh);return true;
    case MotionEvent.ACTION_UP:
     cancelLongPress();float d=e.getRawX()-x;v.setTranslationX(0);if(v.getParent()!=null)v.getParent().requestDisallowInterceptTouchEvent(false);touching=false;
     if(!canceled&&!vertical&&!longFired){
      if(horizontal&&Math.abs(d)>Math.max(dp(40),v.getWidth()*.15f))perform(id,d<0?left:right,d);
      else if(!moved){if(headerTap)toggleExpanded(id,false);else tapCard(id,tap);}
     }
     handler.post(refresh);return true;
   }
   return true;
  }
 });
 if(id.equals(selected)){
 TextView detail=new TextView(this);
 detail.setText(body.isEmpty()?"本文は取得できませんでした":body);
 detail.setTextSize(16);
 detail.setBackground(controlSurface(false));
 detail.setPadding(dp(12),dp(8),dp(12),dp(8));
 rows.addView(detail,controlLayout(-1,0));
 LinearLayout actions=new LinearLayout(this);rows.addView(actions);button(actions,"保存",()->decide(id,"saved"));button(actions,"ポイ",()->decide(id,"hidden"));button(actions,"あとで",()->decide(id,"later"));button(actions,"復元",()->decide(id,"new"));}
 }
 private void toggleExpanded(String id,boolean accessibility){
  if(!expandedRecords.add(id))expandedRecords.remove(id);
  render();
  if(accessibility){View row=rows.findViewWithTag(id);if(row!=null)row.post(()->row.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,null));}
 }
 private void tapCard(String id,String action){
  JSONObject record=Store.get(this,id);
  if(Store.TAKEOVER_UNAVAILABLE.equals(record.optString("takeover"))){
   sourceOpenSerial++;
   showUnavailableBody(id,record);
  }else perform(id,action);
 }

 private void showUnavailableBody(String id,JSONObject record){
  String body=record.optString("fullBody",record.optString("body"));
  TextView text=new TextView(this);
  text.setText(body.isEmpty()?"通知本文を取得できませんでした。":body);
  text.setTextSize(16);
  text.setTextIsSelectable(true);
  text.setPadding(dp(24),dp(12),dp(24),dp(12));
  ScrollView content=new ScrollView(this);
  content.addView(text);
  new InboxDialogBuilder().setTitle("元の画面を開けません").setView(content)
   .setNegativeButton("閉じる",null)
   .setPositiveButton("元アプリを開く",(dialog,which)->openSourceApp(id)).show();
 }

 private void openSourceApp(String id){
  if(!InboxListener.openSourceApp(this,id))Toast.makeText(this,"元アプリを開けませんでした",Toast.LENGTH_SHORT).show();
 }

 void addUndo(String id,String before,String after,long revision){undo.addLast(new String[]{id,before,after,Long.toString(revision),Long.toString(revision)});while(undo.size()>50)Store.release(undo.removeFirst()[0]);}
 protected void onDestroy(){while(!undo.isEmpty())Store.release(undo.removeFirst()[0]);super.onDestroy();}
 void perform(String id,String action){perform(id,action,0f);}
 void perform(String id,String action,float flickOffset){
  if("open".equals(action)){
   int requestSerial=++sourceOpenSerial;
   long originalRevision=Store.openRevision(this,id);
   InboxListener.openSource(this,id,()->sourceOpenResumed&&sourceOpenSerial==requestSerial,result->{
    if(result==InboxListener.OpenResult.OPENED){
     Store.protect(id);
     Store.OpenTransition transition; long undoRevision;
     synchronized(Store.class){transition=Store.completeOpen(this,id,originalRevision);undoRevision=Store.get(this,id).optLong("revision",0);}
     if(transition!=Store.OpenTransition.CHANGED)Store.release(id);
     if(transition==Store.OpenTransition.CHANGED){if(id.equals(selected))selected=null;addUndo(id,"new","hidden",undoRevision);render();}
     else if(transition==Store.OpenTransition.SAVE_FAILED)Toast.makeText(this,"開き先の送信は受理されましたが、履歴への保存に失敗しました。状態を確認してください",Toast.LENGTH_LONG).show();
     return;
    }
    JSONObject record=Store.get(this,id);
    if(Store.TAKEOVER_UNAVAILABLE.equals(record.optString("takeover"))){
     showUnavailableBody(id,record);
     return;
    }
    String message;
    switch(result){
     case NOT_CONNECTED: message="通知アクセスに接続できませんでした。Android の設定で Filleting Fish の通知アクセスをご確認ください。";break;
     case NO_MATCH: message="この通知の開き先を復元できませんでした。元の通知が既に消えている場合があります。";break;
     case NO_INTENT: message="元の通知に開き先がありません。";break;
     case EXPIRED: message="通知の開き先は失効しました。";break;
     default: message="通知の開き先を確認または送信できませんでした。";
    }
    new InboxDialogBuilder().setMessage(message+" 元アプリを開きますか？")
     .setNegativeButton("キャンセル",null)
     .setPositiveButton("アプリを開く",(dialog,which)->openSourceApp(id)).show();
   });
  }else if("detail".equals(action)){selected=id.equals(selected)?null:id;render();}
  else if(!"none".equals(action))decide(id,action,flickOffset);
 }
 private android.graphics.drawable.BitmapDrawable snapshotRow(String id) {
  if (!animateChanges()) return null;
  View row=rows.findViewWithTag(id);
  android.graphics.Rect visible=new android.graphics.Rect();
  if(row==null||!row.getLocalVisibleRect(visible)||visible.isEmpty())return null;
  android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(
      visible.width(),visible.height(),android.graphics.Bitmap.Config.ARGB_8888);
  android.graphics.Canvas canvas=new android.graphics.Canvas(bitmap);
  canvas.translate(-visible.left,-visible.top);
  row.draw(canvas);
  int[] rowLocation=new int[2];
  int[] rootLocation=new int[2];
  row.getLocationInWindow(rowLocation);
  root.getLocationInWindow(rootLocation);
  visible.offset(rowLocation[0]-rootLocation[0],rowLocation[1]-rootLocation[1]);
  android.graphics.drawable.BitmapDrawable snapshot=new android.graphics.drawable.BitmapDrawable(
      getResources(),bitmap);
  snapshot.setBounds(visible);
  return snapshot;
 }

 private boolean animateDismissal(android.graphics.drawable.BitmapDrawable snapshot,float flickOffset,Runnable after) {
  if(snapshot==null)return false;
  ViewOverlay overlay=root.getOverlay();
  android.graphics.Rect bounds=snapshot.copyBounds();
  android.animation.ValueAnimator animation;
  if(flickOffset!=0f){
   int end=flickOffset<0?-bounds.right:root.getWidth()-bounds.left;
   int start=Math.round(flickOffset);
   if(flickOffset<0?start<=end:start>=end)return false;
   snapshot.setBounds(bounds.left+start,bounds.top,bounds.right+start,bounds.bottom);
   animation=android.animation.ValueAnimator.ofInt(start,end);
   String speedKey=flickOffset<0?LEFT_FLICK_SPEED:RIGHT_FLICK_SPEED;
   animation.setDuration(FLICK_EXIT_DURATIONS_MS[flickSpeedIndex(speedKey)]);
   animation.addUpdateListener(frame->{
    int offset=(Integer)frame.getAnimatedValue();
    snapshot.setBounds(bounds.left+offset,bounds.top,bounds.right+offset,bounds.bottom);
   });
  }else{
   animation=android.animation.ValueAnimator.ofFloat(1f,0f);
   animation.setDuration(360);
   animation.addUpdateListener(frame->{
    float scale=(Float)frame.getAnimatedValue();
    int halfWidth=Math.round(bounds.width()*scale/2f);
    int halfHeight=Math.round(bounds.height()*scale/2f);
    snapshot.setBounds(bounds.centerX()-halfWidth,bounds.centerY()-halfHeight,
        bounds.centerX()+halfWidth,bounds.centerY()+halfHeight);
   });
  }
  overlay.add(snapshot);
  animation.addListener(new android.animation.AnimatorListenerAdapter(){
   @Override public void onAnimationEnd(android.animation.Animator finished){
    overlay.remove(snapshot);
    if(after!=null)after.run();
   }
  });
  animation.start();
  return true;
 }

 void decide(String id,String state){decide(id,state,0f);}
 void decide(String id,String state,float flickOffset){
  String before=Store.get(this,id).optString("state");
  if(before.isEmpty()||before.equals(state))return;
  Store.protect(id);
  boolean changed; long undoRevision;
  synchronized(Store.class){new Decision().onReceive(this,new Intent().putExtra("id",id).putExtra("state",state)); JSONObject after=Store.get(this,id); changed=state.equals(after.optString("state")); undoRevision=after.optLong("revision",0);}
  android.graphics.drawable.BitmapDrawable snapshot=changed&&!state.equals(tab)?snapshotRow(id):null;
  if(changed){
   addUndo(id,before,state,undoRevision);
  }
  if(!changed){Store.release(id);Toast.makeText(this,"状態の保存に失敗しました。もう一度お試しください",Toast.LENGTH_LONG).show();}
  selected=null;
  if(snapshot!=null&&flickOffset!=0f){
   View row=rows.findViewWithTag(id);
   LinearLayout originalRoot=root;
   departingFlicks++;
   if(animateDismissal(snapshot,flickOffset,()->{
    if(root!=originalRoot)return;
    departingFlicks--;
    animateFlickReflow=true;
    refresh.run();
   })){
    // Keep the row's space until the overlay has moved off screen.
    row.setVisibility(View.INVISIBLE);
    dirty=true;
    undoButton.setEnabled(true);
    undoButton.setAlpha(1f);
    return;
   }
   departingFlicks--;
  }
  render();
  animateDismissal(snapshot,flickOffset,null);
  if(changed)fade(undoButton,0.62f,120);
 }
 void restore(){while(!undo.isEmpty()){String[] a=undo.peekLast();Store.OpenTransition result;long revision;
  synchronized(Store.class){result=Store.restore(this,a[0],a[2],Long.parseLong(a[3]),a[1]);revision=Store.get(this,a[0]).optLong("revision",0);}
  if(result==Store.OpenTransition.SAVE_FAILED){Toast.makeText(this,"元に戻す操作の保存に失敗しました",Toast.LENGTH_LONG).show();break;}
  undo.removeLast();Store.release(a[0]);
  if(result==Store.OpenTransition.UNCHANGED){Toast.makeText(this,"通知の状態が変わったため、元に戻せませんでした",Toast.LENGTH_LONG).show();break;}
  if(result==Store.OpenTransition.CHANGED){Iterator<String[]> it=undo.descendingIterator();while(it.hasNext()){String[] previous=it.next();if(previous[0].equals(a[0])){if(previous[2].equals(a[1])&&Long.parseLong(previous[3])+1==Long.parseLong(a[4]))previous[3]=Long.toString(revision);break;}}break;}
 }render();}
 private int flickSpeedIndex(String key) {
  int index=Store.rules(this).getInt(key,0);
  return index>=0&&index<FLICK_SPEED_LABELS.length?index:0;
 }

 private void flickSpeedButton(LinearLayout page,String label,String key) {
  int current=flickSpeedIndex(key);
  button(page,label+": "+FLICK_SPEED_LABELS[current],()->new InboxDialogBuilder()
      .setTitle(label)
      .setSingleChoiceItems(FLICK_SPEED_LABELS,current,(dialog,choice)->{
       Store.rules(this).edit().putInt(key,choice).apply();
       dialog.dismiss();
       gestureSettings();
      }).show());
 }

 void gestureSettings(){LinearLayout page=settingsPage();button(page,"戻る",()->settings());String[] keys={"left","right","long","tap"},names={"左フリック","右フリック","長押し","タップ"},defs={"hidden","hidden","saved","open"},values={"hidden","saved","open","later","new","none","detail"},labels={"ポイ","保存","元アプリを開く","あとで","復元","何もしない","詳細"};for(int i=0;i<keys.length;i++){final String key="gesture."+keys[i];button(page,names[i]+": "+("gesture.tap".equals(key)?tapAction(Store.rules(this)):Store.rules(this).getString(key,defs[i])),()->new InboxDialogBuilder().setItems("gesture.tap".equals(key)?java.util.Arrays.copyOf(labels,6):labels,(d,k)->{Store.rules(this).edit().putString(key,values[k]).apply();gestureSettings();}).show());}
  flickSpeedButton(page,"左フリックの速度",LEFT_FLICK_SPEED);
  flickSpeedButton(page,"右フリックの速度",RIGHT_FLICK_SPEED);
  button(page,"長押し時間",()->new InboxDialogBuilder().setItems(new String[]{"250ms","350ms","500ms","700ms"},(d,i)->{Store.rules(this).edit().putInt("gesture.ms",new int[]{250,350,500,700}[i]).apply();gestureSettings();}).show());
 }
 void notificationDiagnostics(){
  LinearLayout page=settingsPage();
  text(page,"通知診断",18);
  text(page,"記録対象の通知について、アプリごとに情報の有無を記録します。通知本文・URL・IDの値は保持しません。記録はプロセス終了時に消えます。",14);
  CheckBox enabled=new CheckBox(this);
  enabled.setText("診断を有効にする");
  enabled.setChecked(NotificationDiagnostics.isEnabled());
  enabled.setOnCheckedChangeListener((view,checked)->NotificationDiagnostics.setEnabled(checked));
  enabled.setMinHeight(dp(48));
  enabled.setBackground(controlSurface(false));
  page.addView(enabled,controlLayout(-1,0));
  button(page,"更新",()->notificationDiagnostics());
  button(page,"消去",()->{NotificationDiagnostics.clear();notificationDiagnostics();});
  button(page,"戻る",()->settings());
  java.util.List<String> entries=NotificationDiagnostics.snapshot();
  if(entries.isEmpty())text(page,"診断記録はありません",14);
  else for(String entry:entries)text(page,entry,14);
 }
 String appVersion(){
  try{
   String version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
   return version==null?"不明":version;
  }catch(android.content.pm.PackageManager.NameNotFoundException e){return "不明";}
 }
 private void selectNotificationMode(String title,String key,boolean channel,int current,
     String[] modes,String[] labels,ScrollView settingsScroll){
  String[] choices=labels;
  if(channel){
   choices=new String[labels.length+1];
   choices[0]="アプリ設定に従う";
   System.arraycopy(labels,0,choices,1,labels.length);
  }
  new InboxDialogBuilder().setTitle(title).setSingleChoiceItems(choices,current,(dialog,index)->{
   dialog.dismiss();
   String mode=channel&&index==0?null:modes[channel?index-1:index];
   Runnable save=()->{
    SharedPreferences.Editor edit=Store.rules(this).edit();
    if(mode==null)edit.remove(key);
    else edit.putString(key,mode);
    edit.apply();
    settings(settingsScroll.getScrollY());
   };
   if(Store.MODE_TEMPORARY.equals(mode)){
    new InboxDialogBuilder().setTitle("一時的な開き先でも引き取る")
     .setMessage("対象の新着通知を標準通知欄から消します。再起動や Filleting Fish の終了などで、元の画面を開けなくなることがあります。")
     .setNegativeButton("キャンセル",null).setPositiveButton("設定する",(d,which)->save.run()).show();
   }else if(Store.MODE_DURABLE.equals(mode)){
    new InboxDialogBuilder().setTitle("開き先を保持して引き取る（実験）")
     .setMessage("対象の新着通知を記録し、標準通知欄から消します。開き先はメモリ内に保持され、Filleting Fish が終了すると開けなくなることがあります。")
     .setNegativeButton("キャンセル",null).setPositiveButton("設定する",(d,which)->save.run()).show();
   }else save.run();
  }).show();
 }

 String settingsQuery="";
 void batchMode(String[] modes,String[] labels,ScrollView settingsScroll){
  if(selectedApps.isEmpty())return;
  String[] apps=selectedApps.toArray(new String[0]);
  new InboxDialogBuilder().setTitle(apps.length+"アプリに一括適用").setMessage("チャンネル別の明示設定は保持されます。変更は新着通知に適用されます。").setNegativeButton("キャンセル",null).setPositiveButton("続ける",(d,w)->new InboxDialogBuilder().setTitle("通知の扱い").setItems(labels,(d2,index)->{
   Runnable save=()->{if(Store.setAppModes(this,Arrays.asList(apps),modes[index])){selectedApps.clear();settings(settingsScroll.getScrollY());}else Toast.makeText(this,"設定の保存に失敗しました。設定を確認してください",Toast.LENGTH_LONG).show();};
   if(Store.MODE_TEMPORARY.equals(modes[index])||Store.MODE_DURABLE.equals(modes[index]))new InboxDialogBuilder().setTitle("引き取りの確認").setMessage("対象の新着通知を標準通知欄から消します。Filleting Fish の終了などで元の画面を開けなくなることがあります。").setNegativeButton("キャンセル",null).setPositiveButton("設定する",(d3,w3)->save.run()).show();else save.run();
  }).show()).show();
 }
 void settings(){settings(0);}
 void settings(int position){LinearLayout page=settingsPage();ScrollView settingsScroll=(ScrollView)page.getParent();text(page,"Filleting Fish  " + appVersion(),12);button(page,"戻る",()->render());button(page,"ジェスチャー設定",()->gestureSettings());button(page,"通知診断",()->notificationDiagnostics());
 int retentionDays=Store.retentionDays(this);
 button(page,"履歴の保存期間: "+(retentionDays<0?"設定を確認してください":retentionDays==0?"オフ":retentionDays+"日"),()->{
  String[] labels={"オフ","1日","3日","7日","30日"};
  int[] days={0,1,3,7,30};
  new InboxDialogBuilder().setTitle("履歴の保存期間").setItems(labels,(dialog,index)->{
   if(Store.setRetentionDays(this,days[index])){Store.prune(this);settings(settingsScroll.getScrollY());}
   else Toast.makeText(this,"保存期間の設定に失敗しました",Toast.LENGTH_LONG).show();
  }).setNegativeButton("キャンセル",null).show();
 });
 text(page,"変更はこれから履歴に移す項目に適用されます。オフ中は期限切れの項目も削除されず、オフ中に履歴へ移した項目には期限が付きません。再びオンにすると、以前に期限が付いた項目は期限後に削除対象になります。自動削除は元に戻せず、実行が遅れる場合があります。",14);
 SummaryNotification.ensureChannel(this);
 text(page,"集約通知: "+(SummaryNotification.available(this)?"送信可能":"送信できません。通知送信と集約チャンネルを確認してください。"),14);
 button(page,"アプリの通知設定を開く",()->startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
     .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())));
 button(page,"集約通知の設定を開く",()->startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
     .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID,SummaryNotification.CHANNEL)));
 text(page,"常駐実験の通知が別に表示される場合があります。チャンネルをオフにした場合の動作は端末によって異なります。",14);
 RetentionService.ensureChannel(this);
 button(page,"常駐通知の設定を開く",()->startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
     .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID,RetentionService.CHANNEL)));
 TextView retentionStatus=new TextView(this);
 retentionStatus.setText(RetentionService.isRunning()?"常駐実験: 実行中":"常駐実験: 停止中");
 page.addView(retentionStatus);
 button(page,"常駐実験を開始",()->{
  if(RetentionService.start(this)){
   retentionStatus.setText("常駐実験: 開始を確認中");
   retentionStatus.postDelayed(()->retentionStatus.setText(RetentionService.isRunning()
       ?"常駐実験: 実行中":"常駐実験: 開始できませんでした"),1000);
  }else retentionStatus.setText("常駐実験: 開始できませんでした");
 });
 button(page,"常駐実験を停止",()->{
  RetentionService.stop(this);
  retentionStatus.postDelayed(()->retentionStatus.setText(RetentionService.isRunning()
      ?"常駐実験: 実行中":"常駐実験: 停止中"),500);
 });
 text(page,"背景ぼかし: "+backgroundBlurStatus(),14);
 text(page,"通知を読み取るには通知アクセスが必要です。通知の送信許可とは別です。",14);
 button(page,"通知アクセス設定を開く",()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
 text(page,"「制限付き設定」と表示された場合は、アプリ情報の右上メニューから「制限付き設定を許可」を選び、通知アクセスに戻ってください。表示や手順は端末によって異なります。",14);
 button(page,"アプリ情報を開く",()->appInfo());
 text(page,"通知アクセスを許可し、対象アプリの扱いを下で選んでください。初期状態は対象外です。起動可能なアプリと、通知を受け取ったアプリを表示します。一覧にないアプリは通知アクセス許可後に通知を一度表示してください。設定変更後、新しい通知で確認してください。",14);
 text(page,"チャンネルの個別設定はアプリ全体の設定より優先されます。",14);
 button(page,"再通知: "+Store.rules(this).getInt("snooze",60)+"分",()->new InboxDialogBuilder().setItems(new String[]{"15分","60分","180分"},(d,i)->{Store.rules(this).edit().putInt("snooze",new int[]{15,60,180}[i]).apply();settings();}).show());
 CheckBox reduceMotion=new CheckBox(this);
 reduceMotion.setText("アニメーションを減らす");
 reduceMotion.setChecked(Store.rules(this).getBoolean(REDUCE_MOTION,false));
 reduceMotion.setOnCheckedChangeListener((button,checked)->
     Store.rules(this).edit().putBoolean(REDUCE_MOTION,checked).apply());
 reduceMotion.setMinHeight(dp(48));
 reduceMotion.setBackground(controlSurface(false));
 page.addView(reduceMotion,controlLayout(-1,0));
 String[] modes={"original","record",Store.MODE_DURABLE,Store.MODE_TEMPORARY};
 String[] labels={"対象外","記録のみ","開き先を保持して引き取る（実験）","一時的な開き先でも引き取る"};
 java.util.TreeSet<String> keys=new java.util.TreeSet<>();
 Intent launch=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
 for(android.content.pm.ResolveInfo info:getPackageManager().queryIntentActivities(launch,0))if(info.activityInfo!=null&&!getPackageName().equals(info.activityInfo.packageName))keys.add(info.activityInfo.packageName);
 for(String k:Store.rules(this).getAll().keySet())if(k.startsWith("seen:")){String key=k.substring(5),pkg=key.split("\\|",2)[0];if(!pkg.equals(getPackageName())){keys.add(key);keys.add(pkg);}}
 EditText search=new EditText(this);search.setSingleLine(true);search.setHint("アプリ名・パッケージ名で検索");search.setText(settingsQuery);search.setBackground(controlSurface(false));search.setMinHeight(dp(48));search.setPadding(dp(12),dp(4),dp(12),dp(4));page.addView(search,controlLayout(-1,0));
 Button batch=control("選択したアプリに適用（"+selectedApps.size()+"件）",false);page.addView(batch,controlLayout(-1,0));batch.setOnClickListener(v->batchMode(modes,labels,settingsScroll));
 LinearLayout results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);page.addView(results);
 Runnable updateResults=()->{results.removeAllViews();String query=search.getText().toString().trim().toLowerCase(Locale.ROOT);int count=0;
 for(String key:keys){String[] parts=key.split("\\|",2);String pkg=parts[0];boolean channel=parts.length==2;String name=appName(pkg);
  if(!name.toLowerCase(Locale.ROOT).contains(query)&&!pkg.toLowerCase(Locale.ROOT).contains(query))continue;count++;
  if(!channel){CheckBox choice=new CheckBox(this);choice.setText("選択: "+name);choice.setChecked(selectedApps.contains(pkg));choice.setOnCheckedChangeListener((v,checked)->{if(checked)selectedApps.add(pkg);else selectedApps.remove(pkg);batch.setText("選択したアプリに適用（"+selectedApps.size()+"件）");});results.addView(choice);}
  appListLabel(results,pkg,name+(channel?" · チャンネル: "+parts[1]:" · アプリ全体")+"\n"+pkg);
  String mode=channel?Store.mode(this,pkg,parts[1]):Store.rules(this).getString(key,"original");
  int index=Arrays.asList(modes).indexOf(mode);
  boolean inherited=channel&&!Store.rules(this).contains(key);
  String modeLabel=index<0?"旧設定（記録されます）":labels[index];
  if(inherited)modeLabel="アプリ設定に従う（"+modeLabel+"）";
  int current=inherited?0:(channel&&index>=0?index+1:index);
  button(results,modeLabel,()->selectNotificationMode(channel?name+" · "+parts[1]:name,
      key,channel,current,modes,labels,settingsScroll));
 }
 if(count==0)text(results,"一致するアプリがありません",14);
 };
 search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){settingsQuery=s.toString();updateResults.run();}public void afterTextChanged(android.text.Editable s){}});updateResults.run();
 text(page,"履歴の自動削除は安全性確認のため停止中です",14);
 settingsScroll.post(()->settingsScroll.scrollTo(0,position));
 }
}
