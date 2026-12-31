package com.classicfoo.alarm;
import android.content.*;
import android.media.*;
import android.net.Uri;

/** Local-only global alarm sound. Missing selections fall back to the system alarm. */
final class TonePrefs {
    private static final String PREFS="alarm-tone", KEY="uri";
    static Uri defaultUri(){return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);}
    static Uri chosen(Context c){
        String saved=c.getSharedPreferences(PREFS,0).getString(KEY,"");
        if(saved.isEmpty())return defaultUri();
        Uri uri=Uri.parse(saved);
        return local(uri)?uri:defaultUri();
    }
    static boolean local(Uri uri){
        return uri!=null&&("content".equals(uri.getScheme())||"android.resource".equals(uri.getScheme())||"file".equals(uri.getScheme()));
    }
    static boolean save(Context c,Uri uri){
        // The picker has no Silent option. Null is not accepted as a sound.
        if(!local(uri))return false;
        return c.getSharedPreferences(PREFS,0).edit().putString(KEY,uri.equals(defaultUri())?"":uri.toString()).commit();
    }
    static String title(Context c){
        Uri uri=chosen(c);if(uri.equals(defaultUri()))return "System default";
        try{Ringtone r=RingtoneManager.getRingtone(c,uri);String title=r==null?null:r.getTitle(c);return title==null||title.isEmpty()?"Selected tone":title;}catch(Exception ignored){return "System default";}
    }
    static Ringtone forAlarm(Context c){
        Uri selected=chosen(c);
        if(!selected.equals(defaultUri()))try{Ringtone r=RingtoneManager.getRingtone(c,selected);if(r!=null)return r;}catch(Exception ignored){}
        try{
            Uri system=RingtoneManager.getActualDefaultRingtoneUri(c,RingtoneManager.TYPE_ALARM);
            Ringtone r=RingtoneManager.getRingtone(c,system==null?defaultUri():system);
            if(r!=null)return r;
        }catch(Exception ignored){}
        try{return RingtoneManager.getRingtone(c,RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE));}catch(Exception ignored){return null;}
    }
}
