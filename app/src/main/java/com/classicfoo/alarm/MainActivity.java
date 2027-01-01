package com.classicfoo.alarm;
import android.Manifest;import android.app.*;import android.media.RingtoneManager;import android.content.*;import android.content.pm.PackageManager;import android.graphics.Color;import android.graphics.Typeface;import android.content.res.ColorStateList;import android.graphics.drawable.GradientDrawable;import android.graphics.drawable.RippleDrawable;import android.net.Uri;import android.os.*;import android.provider.Settings;import android.view.*;import android.widget.*;
import java.time.*;import java.time.format.DateTimeFormatter;import java.util.*;
public class MainActivity extends Activity{
 static final int PICK_TONE=42; static final int INK=0xff222222,MUTED=0xff6b6b6b,LINE=0xffe6e6e6;LinearLayout root,rows;TextView status;String sig="";
 final Handler h=new Handler(Looper.getMainLooper());final Runnable tick=new Runnable(){public void run(){refresh();h.postDelayed(this,1500);}};
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView tx(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);l.setOrientation(0);return l;}
 GradientDrawable bg(int c,int line,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));if(line!=0)d.setStroke(dp(1),line);return d;}
 Button button(String s,boolean pri,Runnable action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(pri?Color.WHITE:INK);b.setMinHeight(dp(48));b.setBackground(bg(pri?INK:Color.WHITE,pri?0:LINE,9));b.setOnClickListener(v->action.run());return b;}
 RippleDrawable ripple(GradientDrawable content,int color,int radius){return new RippleDrawable(ColorStateList.valueOf(color),content,bg(Color.WHITE,0,radius));}
 ImageButton overflow(){ImageButton b=new ImageButton(this);b.setImageResource(R.drawable.ic_more);b.setScaleType(ImageView.ScaleType.CENTER);b.setBackground(ripple(null,0x1a000000,24));b.setPadding(0,0,0,0);b.setContentDescription("Alarm settings");b.setOnClickListener(v->menu(b));return b;}
 Button addButton(){Button b=button("+  Add alarm",true,()->edit(null));b.setBackground(ripple(bg(INK,0,25),0x33ffffff,25));b.setElevation(0);b.setStateListAnimator(null);return b;}
 void line(LinearLayout l){View v=new View(this);v.setBackgroundColor(LINE);l.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
 public void onCreate(Bundle b){super.onCreate(b);root=col();root.setPadding(dp(16),dp(12),dp(16),dp(12));root.setBackgroundColor(Color.WHITE);root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(16),dp(12)+i.getSystemWindowInsetTop(),dp(16),dp(12)+i.getSystemWindowInsetBottom());return i;});setContentView(root);
 LinearLayout bar=row();TextView title=tx("Alarm",29,INK);title.setTypeface(null,Typeface.BOLD);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));ImageButton more=overflow();bar.addView(more,new LinearLayout.LayoutParams(dp(48),dp(48)));root.addView(bar);
 status=tx("",13,MUTED);status.setPadding(0,dp(4),0,dp(12));status.setOnClickListener(v->permissions());root.addView(status);
 ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.setHorizontalScrollBarEnabled(false);rows=col();scroll.addView(rows);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
 LinearLayout footer=col();footer.setPadding(0,dp(10),0,0);footer.setBackgroundColor(Color.WHITE);footer.addView(addButton(),new LinearLayout.LayoutParams(-1,dp(50)));root.addView(footer);
 if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!getPreferences(0).getBoolean("asked",false)){getPreferences(0).edit().putBoolean("asked",true).apply();requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},10);}
 }
 @Override public void onResume(){super.onResume();for(Alarms.A a:Alarms.list(this))if(a.enabled&&a.next>System.currentTimeMillis())Alarms.arm(this,a);h.removeCallbacks(tick);h.post(tick);SyncJob.schedule(this);}
 @Override public void onPause(){h.removeCallbacks(tick);super.onPause();}
 @Override public void onDestroy(){h.removeCallbacks(tick);super.onDestroy();}
 void permissions(){
 if(!Alarms.allowed(this)&&Build.VERSION.SDK_INT>=31){try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast("Allow alarms in Settings");}return;}
 if(!Alarms.notifications(this)){try{startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(Exception e){toast("Enable alarm notifications");}return;}
 if(!SyncJob.paired(this))pair();else{SyncJob.schedule(this);toast("Checking for alarms");}}
 LinearLayout clock(Alarms.A a){LocalDateTime f=LocalDateTime.parse(a.first);LinearLayout clock=row();clock.setGravity(Gravity.BOTTOM);clock.setBaselineAligned(true);int c=a.enabled?INK:MUTED;
 TextView digits=tx(f.format(DateTimeFormatter.ofPattern("h:mm",Locale.getDefault())),36,c);digits.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));digits.setLetterSpacing(-0.035f);digits.setIncludeFontPadding(false);
 TextView period=tx(f.format(DateTimeFormatter.ofPattern("a",Locale.getDefault())).toLowerCase(Locale.ROOT),18,c);period.setIncludeFontPadding(false);LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-2,-2);pp.leftMargin=dp(5);pp.gravity=Gravity.BOTTOM;
 clock.addView(digits);clock.addView(period,pp);return clock;}
 String occurrence(Alarms.A a,String days){if(!a.enabled||a.next==0)return days+" · Off"+(a.zone.equals(ZoneId.systemDefault().getId())?"":" · "+a.zone);
 ZonedDateTime f=Instant.ofEpochMilli(a.next).atZone(ZoneId.systemDefault());LocalDate today=LocalDate.now();boolean local=a.zone.equals(ZoneId.systemDefault().getId());String date=f.toLocalDate().equals(today)?"Today":f.toLocalDate().equals(today.plusDays(1))?"Tomorrow":f.format(DateTimeFormatter.ofPattern("EEE d MMM",Locale.getDefault()));
 boolean sameTime=f.toLocalTime().equals(LocalDateTime.parse(a.first).toLocalTime());
 return days+" · "+date+(local&&sameTime?"":" · "+f.format(DateTimeFormatter.ofPattern("h:mm a",Locale.getDefault())))+(local?"":" · "+a.zone);}

 void refresh(){ArrayList<Alarms.A> list=Alarms.list(this);list.sort(Comparator.comparingLong(a->a.enabled&&a.next>0?a.next:Long.MAX_VALUE));if(!Alarms.allowed(this))status.setText("Allow exact alarms in Settings");else if(!Alarms.notifications(this))status.setText("Enable alarm notifications");else if(SyncJob.paired(this))status.setText("Dot connected"+(SyncJob.status.isEmpty()?"":" · "+SyncJob.status));else status.setText("Local alarms · tap to connect Dot");
 StringBuilder s=new StringBuilder(LocalDate.now().toString()).append(ZoneId.systemDefault());for(Alarms.A a:list)s.append(a.id).append(a.next).append(a.label).append(a.enabled).append(a.missed).append(a.first).append(a.count).append(a.zone);
 if(s.toString().equals(sig)&&rows.getChildCount()>0)return;sig=s.toString();rows.removeAllViews();
 for(int index=0;index<list.size();index++){Alarms.A a=list.get(index);LinearLayout r=row();r.setPadding(0,dp(16),0,dp(15));LinearLayout content=col();content.addView(clock(a));String days=a.count==1?"Once":a.count==0?"Daily":"Daily · "+a.count+" days";
 TextView label=tx(a.label,15,a.enabled?INK:MUTED);label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));label.setPadding(0,dp(5),0,dp(2));content.addView(label);
 TextView meta=tx(occurrence(a,days)+(a.missed>0?" · Missed alarm":""),13,MUTED);content.addView(meta);
 content.setBackground(ripple(null,0x10000000,7));content.setOnClickListener(v->edit(a));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1);cp.rightMargin=dp(12);r.addView(content,cp);
 Switch sw=new Switch(this);sw.setThumbResource(R.drawable.alarm_switch_thumb);sw.setTrackResource(R.drawable.alarm_switch_track);sw.setSwitchMinWidth(dp(43));sw.setShowText(false);sw.setMinHeight(dp(48));sw.setMinWidth(dp(48));sw.setThumbTintList(null);sw.setTrackTintList(null);sw.setSplitTrack(false);sw.setChecked(a.enabled);sw.setContentDescription("Enable "+a.label);
 sw.setOnCheckedChangeListener((v,on)->{try{Alarms.toggle(this,a.id,on);if(on&&!Alarms.allowed(this))permissions();sig="";refresh();}catch(Exception e){toast("Alarm could not be saved");sig="";refresh();}});r.addView(sw,new LinearLayout.LayoutParams(dp(48),dp(48)));rows.addView(r);if(index<list.size()-1)line(rows);}

 if(list.isEmpty()){TextView t=tx("No alarms yet",16,MUTED);t.setGravity(Gravity.CENTER);t.setPadding(0,dp(40),0,0);rows.addView(t);}
 }
 void edit(Alarms.A a){LinearLayout l=col();l.setPadding(dp(22),dp(8),dp(22),0);LocalDateTime f=a==null?LocalDateTime.now().plusMinutes(5).withSecond(0).withNano(0):LocalDateTime.parse(a.first);final LocalDateTime[] value={f};
 TextView heading=tx("Time and date",14,MUTED);l.addView(heading);Button tm=button("",false,()->{}),dt=button("",false,()->{});Runnable show=()->{tm.setText(value[0].format(DateTimeFormatter.ofPattern("h:mm a")));dt.setText(value[0].toLocalDate().format(DateTimeFormatter.ofPattern("EEE d MMM yyyy")));};show.run();tm.setOnClickListener(v->new TimePickerDialog(this,(p,h,m)->{value[0]=value[0].withHour(h).withMinute(m);show.run();},value[0].getHour(),value[0].getMinute(),false).show());dt.setOnClickListener(v->new DatePickerDialog(this,(p,y,m,d)->{value[0]=LocalDateTime.of(LocalDate.of(y,m+1,d),value[0].toLocalTime());show.run();},value[0].getYear(),value[0].getMonthValue()-1,value[0].getDayOfMonth()).show());l.addView(tm);l.addView(dt);
 EditText label=new EditText(this);label.setSingleLine(true);label.setHint("Alarm label");label.setText(a==null?"":a.label);l.addView(label);
 TextView repeatLabel=tx("Repeat daily for how many days? 1 = once, 0 = ongoing",13,MUTED);l.addView(repeatLabel);EditText count=new EditText(this);count.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);count.setText(a==null?"1":""+a.count);l.addView(count);
 AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(a==null?"New alarm":"Edit alarm").setView(l).setNegativeButton("Cancel",null).setPositiveButton("Save",null);
 if(a!=null)b.setNeutralButton("Delete",(d,k)->new AlertDialog.Builder(this).setTitle("Delete this alarm?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(x,y)->{try{Alarms.remove(this,a.id);sig="";refresh();}catch(Exception e){toast("Could not delete alarm");}}).show());
 AlertDialog dialog=b.create();dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{int n=Integer.parseInt(count.getText().toString());if(n<0||n>366)throw new IllegalArgumentException();String title=label.getText().toString().trim();if(title.isEmpty())title="Alarm";if(title.length()>80)throw new IllegalArgumentException();String zone=a==null?ZoneId.systemDefault().getId():a.zone;String first=value[0].withSecond(0).withNano(0).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));if(AlarmMath.next(first,zone,n,System.currentTimeMillis())==0){toast("Choose a future alarm time");return;}Alarms.A next=Alarms.make(title,first,zone,n);if(a!=null)next.id=a.id;boolean ok=Alarms.put(this,next);dialog.dismiss();sig="";refresh();if(!ok||!Alarms.notifications(this))permissions();}catch(Exception e){toast("Check label, time and repeat count");}});
 }
 void menu(View v){PopupMenu m=new PopupMenu(this,v);m.getMenu().add("Alarm tone");m.getMenu().add("Connect Dot");m.getMenu().add("Sync now");m.getMenu().add("Alarm permissions");if(SyncJob.paired(this))m.getMenu().add("Disconnect Dot");m.setOnMenuItemClickListener(i->{switch(i.getTitle().toString()){case "Alarm tone":pickTone();break;case "Connect Dot":pair();break;case "Sync now":if(!SyncJob.paired(this))pair();else SyncJob.schedule(this);break;case "Alarm permissions":permissions();break;case "Disconnect Dot":new AlertDialog.Builder(this).setMessage("Disconnect remote scheduling? Local alarms stay on your phone.").setNegativeButton("Cancel",null).setPositiveButton("Disconnect",(d,w)->{SyncJob.disconnect(this);refresh();}).show();break;}return true;});m.show();}
 void pickTone(){
 Intent i=new Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
   .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,RingtoneManager.TYPE_ALARM)
   .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE,"Alarm tone")
   .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT,true)
   .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,TonePrefs.defaultUri())
   .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT,false)
   .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,TonePrefs.chosen(this));
 try{startActivityForResult(i,PICK_TONE);}catch(ActivityNotFoundException ex){toast("No alarm tone picker available on this device");}
 }
 @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
 super.onActivityResult(requestCode,resultCode,data);
 if(requestCode!=PICK_TONE||resultCode!=RESULT_OK||data==null)return;
 Uri selected=data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
 if(TonePrefs.save(this,selected))toast("Alarm tone: "+TonePrefs.title(this));
 else toast("Choose an audible alarm tone");
 }
 void pair(){LinearLayout l=col();l.setPadding(dp(20),dp(10),dp(20),0);l.addView(tx("Enter a one-time code from Dot. This lets Dot schedule alarms and make individual changes or deletions you request to Dot-created alarms. Local edits are protected. Ringing is local once received.",14,MUTED));EditText e=new EditText(this);e.setSingleLine(true);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);e.setHint("Pairing code");l.addView(e);new AlertDialog.Builder(this).setTitle("Connect Dot").setView(l).setNegativeButton("Cancel",null).setPositiveButton("Connect",(d,k)->{String code=e.getText().toString().trim().toLowerCase(Locale.ROOT);if(!code.matches("[0-9a-f]{32}")){toast("Enter the 32-character code");return;}new Thread(()->{try{SyncJob.pair(this,code);runOnUiThread(()->{toast("Connected");refresh();});}catch(Exception ex){runOnUiThread(()->toast("Pairing failed; check internet and code"));}}).start();}).show();}
 void toast(String t){Toast.makeText(this,t,Toast.LENGTH_SHORT).show();}
}
