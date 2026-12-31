package com.classicfoo.alarm;
import android.app.*;import android.content.*;import android.net.Uri;import android.os.*;import org.json.*;import java.util.*;import java.time.*;
final class Alarms{
    static final String FIRE="com.classicfoo.alarm.FIRE",RING="com.classicfoo.alarm.RING",STOP="com.classicfoo.alarm.STOP",SNOOZE="com.classicfoo.alarm.SNOOZE";
    static final int FLAGS=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
    static class A{
        String id,label,first,zone;int count;boolean enabled=true;long next=0,missed=0;
        JSONObject json()throws Exception{return new JSONObject().put("id",id).put("label",label).put("first",first).put("zone",zone).put("count",count).put("enabled",enabled).put("next",next).put("missed",missed);}
        static A from(JSONObject j)throws Exception{A a=new A();a.id=j.getString("id");a.label=j.getString("label");a.first=j.getString("first");a.zone=j.getString("zone");a.count=j.getInt("count");a.enabled=j.optBoolean("enabled",true);a.next=j.optLong("next");a.missed=j.optLong("missed");if(!a.id.matches("[0-9a-f]{32}")||a.label.length()>80||a.count<0||a.count>366)throw new IllegalArgumentException();LocalDateTime.parse(a.first);ZoneId.of(a.zone);return a;}
    }
    static synchronized ArrayList<A> list(Context c){ArrayList<A> out=new ArrayList<>();try{JSONArray x=new JSONArray(c.getSharedPreferences("alarms",0).getString("list","[]"));for(int i=0;i<x.length();i++)out.add(A.from(x.getJSONObject(i)));}catch(Exception e){android.util.Log.e("Alarm","Cannot read alarms",e);}return out;}
    static synchronized void save(Context c,ArrayList<A> a)throws Exception{JSONArray j=new JSONArray();for(A x:a)j.put(x.json());if(!c.getSharedPreferences("alarms",0).edit().putString("list",j.toString()).commit())throw new java.io.IOException();}
    static A find(ArrayList<A> a,String id){for(A x:a)if(x.id.equals(id))return x;return null;}
    static synchronized A get(Context c,String id){return find(list(c),id);}
    static boolean allowed(Context c){return Build.VERSION.SDK_INT<31||c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
    static boolean notifications(Context c){return c.getSystemService(NotificationManager.class).areNotificationsEnabled();}
    static PendingIntent show(Context c){return PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),FLAGS);}
    static Intent fireIntent(Context c,A a){return new Intent(c,AlarmReceiver.class).setAction(FIRE).setData(Uri.parse("alarm://"+a.id)).putExtra("id",a.id).putExtra("at",a.next);}
    static PendingIntent trigger(Context c,A a){return PendingIntent.getBroadcast(c,0,fireIntent(c,a),FLAGS);}
    static void cancel(Context c,A a){c.getSystemService(AlarmManager.class).cancel(trigger(c,a));}
    static boolean arm(Context c,A a){
        if(!allowed(c)||a.next<=System.currentTimeMillis()||!a.enabled)return false;
        try{c.getSystemService(AlarmManager.class).setAlarmClock(new AlarmManager.AlarmClockInfo(a.next,show(c)),trigger(c,a));return true;}catch(Exception e){return false;}
    }
    static synchronized boolean put(Context c,A a)throws Exception{
        ArrayList<A> all=list(c);A old=find(all,a.id);if(old!=null){cancel(c,old);all.remove(old);}
        a.next=a.enabled?AlarmMath.next(a.first,a.zone,a.count,System.currentTimeMillis()):0;
        if(a.next==0)a.enabled=false;all.add(a);save(c,all);return !a.enabled||arm(c,a);
    }
    static synchronized boolean importRemote(Context c,A a)throws Exception{
        android.content.SharedPreferences receipts=c.getSharedPreferences("remote-receipts",0);
        if(receipts.getBoolean(a.id,false))return true;
        A existing=get(c,a.id);
        if(existing!=null){if(existing.next>System.currentTimeMillis()&&existing.enabled&&allowed(c)&&notifications(c)&&arm(c,existing))return receipts.edit().putBoolean(a.id,true).commit();return false;}
        if(!allowed(c)||!notifications(c)||AlarmMath.next(a.first,a.zone,a.count,System.currentTimeMillis())==0||LocalDateTime.parse(a.first).atZone(ZoneId.of(a.zone)).toInstant().toEpochMilli()<=System.currentTimeMillis())return false;
        return put(c,a)&&receipts.edit().putBoolean(a.id,true).commit();
    }
    // Remote changes apply only to alarms previously created and acknowledged by this paired app.
    // Expected fields guard against overwriting a user's local edits. The local enabled state is never overridden.
    static boolean matches(A a,JSONObject j)throws Exception{return a!=null&&a.label.equals(j.getString("label"))&&a.first.equals(j.getString("first"))&&a.zone.equals(j.getString("zone"))&&a.count==j.getInt("count");}
    static synchronized String applyRemoteChange(Context c,JSONObject j)throws Exception{
        String key=j.getString("id"),id=j.getString("target"),op=j.getString("op");
        if(!key.matches("[0-9a-f]{32}")||!id.matches("[0-9a-f]{32}"))throw new IllegalArgumentException();
        android.content.SharedPreferences receipts=c.getSharedPreferences("change-receipts",0);
        String previous=receipts.getString(key,"");if(!previous.isEmpty())return previous;
        if(j.getDouble("expires")*1000<=System.currentTimeMillis())return null;
        String result;
        if(!c.getSharedPreferences("remote-receipts",0).getBoolean(id,false))result="missing";
        else{
            ArrayList<A> all=list(c);A old=find(all,id);JSONObject expected=j.getJSONObject("expected");
            if(old==null)result="delete".equals(op)?"applied":"missing";
            else if("edit".equals(op)){
                JSONObject replacement=j.getJSONObject("replacement");A changed=A.from(new JSONObject(replacement.toString()).put("id",id));
                if(matches(old,replacement))result="applied"; // idempotent after an interrupted ACK.
                else if(!matches(old,expected))result="conflict";
                else if(old.first.equals(changed.first)&&old.zone.equals(changed.zone)&&old.count==changed.count){
                    // Label-only updates do not cancel, reschedule or create a new alarm.
                    old.label=changed.label;save(c,all);result="applied";
                }else{
                    // Schedule changes preserve a local disable and never reactivate a completed alarm.
                    if(!old.enabled||!allowed(c)||!notifications(c)||AlarmMath.next(changed.first,changed.zone,changed.count,System.currentTimeMillis())==0)return null;
                    if(LocalDateTime.parse(changed.first).atZone(ZoneId.of(changed.zone)).toInstant().toEpochMilli()<=System.currentTimeMillis())return null;
                    changed.enabled=old.enabled;changed.missed=old.missed;
                    try{if(!put(c,changed))throw new java.io.IOException("Arm failed");}
                    catch(Exception e){try{put(c,old);}catch(Exception ignored){}return null;}
                    result="applied";
                }
            }else if("delete".equals(op)){
                if(!matches(old,expected))result="conflict";
                else{all.remove(old);save(c,all);cancel(c,old);result="applied";}
            }else throw new IllegalArgumentException();
        }
        if(!receipts.edit().putString(key,result).commit())throw new java.io.IOException("Receipt could not be saved");
        return result;
    }
    static synchronized void toggle(Context c,String id,boolean enable)throws Exception{A a=get(c,id);if(a==null)return;a.enabled=enable;put(c,a);}
    static synchronized void remove(Context c,String id)throws Exception{ArrayList<A> all=list(c);A a=find(all,id);if(a!=null){cancel(c,a);all.remove(a);save(c,all);}}
    static synchronized void rearm(Context c){
        try{ArrayList<A> all=list(c);long now=System.currentTimeMillis();for(A a:all)if(a.enabled){if(a.next>0&&a.next<now)a.missed=a.next;a.next=AlarmMath.next(a.first,a.zone,a.count,now);if(a.next==0)a.enabled=false;}save(c,all);for(A a:all)if(a.enabled)arm(c,a);}catch(Exception ignored){}
    }
    static synchronized A fired(Context c,String id,long at){
        try{ArrayList<A> all=list(c);A a=find(all,id);long now=System.currentTimeMillis();if(a==null||!a.enabled||a.next!=at||at>now+2000)return null;
            boolean late=now-at>15*60000;if(late)a.missed=at;
            a.next=AlarmMath.next(a.first,a.zone,a.count,Math.max(now,at));a.enabled=a.next>0;save(c,all);if(a.enabled)arm(c,a);return late?null:a;
        }catch(Exception e){return null;}
    }
    static A make(String label,String first,String zone,int count){A a=new A();a.id=UUID.randomUUID().toString().replace("-","");a.label=label;a.first=first;a.zone=zone;a.count=count;return a;}
    static void snooze(Context c,String label){try{LocalDateTime when=LocalDateTime.now().plusMinutes(5).withSecond(0).withNano(0);put(c,make(label,when.toString(),ZoneId.systemDefault().getId(),1));}catch(Exception ignored){}}
}
