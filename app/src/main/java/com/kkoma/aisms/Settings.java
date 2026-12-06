package com.kkoma.aisms;

import android.Manifest;
import android.app.job.JobScheduler;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.telephony.PhoneNumberUtils;
import android.telephony.TelephonyManager;
import android.util.Base64;
import java.security.KeyStore;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class Settings {
    static final String PREFIX = "[AI 자동응답] ";
    static final String[] SMS = {Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS};
    private static final String ALIAS = "ai_sms_key_v1";
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
    static boolean permissions(Context c) { for (String p : SMS) if (c.checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED) return false; return true; }
    static boolean enabled(Context c) { return prefs(c).getBoolean("enabled", false) && permissions(c); }
    static int revision(Context c) { return prefs(c).getInt("revision",0); }
    static Set<String> contacts(Context c) { return new HashSet<>(prefs(c).getStringSet("contacts", Collections.emptySet())); }
    static int count(Context c) { return Math.max(0,Math.min(100,prefs(c).getInt("count",10))); }
    static boolean allPeople(Context c){return prefs(c).getBoolean("all_people",false);}
    static synchronized void setAllPeople(Context c,boolean all){
        if(all==allPeople(c))return;
        // Invalidate requests queued for a different recipient policy.
        prefs(c).edit().putBoolean("all_people",all).putInt("revision",revision(c)+1).putLong("enabled_since",System.currentTimeMillis()).remove("error").commit();
        c.getSystemService(JobScheduler.class).cancelAll();
        if(!all&&contacts(c).isEmpty())toggle(c,false);
    }
    static boolean accepts(Context c,String number){
        if(number==null||number.isEmpty())return false;
        if(contacts(c).contains(number))return true;
        // Unknown senders must have an ordinary, identifiable phone number.
        return allPeople(c)&&number.matches("\\+?[0-9]{8,15}");
    }
    static boolean safeMessage(String message){
        if(message==null||message.trim().isEmpty())return false;
        String s=message.toLowerCase(Locale.ROOT);
        // Heuristic, not a guarantee: exclude verification and automated advertising notices.
        return !s.matches("(?s).*(인증\\s*(번호|코드)|일회용\\s*(비밀번호|암호)|보안\\s*코드|verification\\s*code|one[ -]?time\\s*(password|code|pin)|\\botp\\b|\\[광고\\]|무료\\s*수신거부|\\bdo not reply\\b|\\bno[ -]?reply\\b).*");
    }
    static org.json.JSONArray safeHistory(org.json.JSONArray input)throws org.json.JSONException{
        org.json.JSONArray result=new org.json.JSONArray();
        for(int i=0;i<input.length();i++){org.json.JSONObject row=input.optJSONObject(i);if(row!=null&&safeMessage(row.optString("text")))result.put(row);}
        return result;
    }
    static final String[] TONE_LABELS={"코미디","일반","슬픈","진지한","풍자"};
    static final String SATIRE_DEFAULT_PROMPT="정치인들에 대한 유머스럽고 웃긴";
    static final int MAX_CUSTOM_PROMPT=1500;
    static String customPrompt(Context c){
        String value=prefs(c).getString("custom_prompt","");
        if(value==null)return "";
        return value.length()<=MAX_CUSTOM_PROMPT?value:value.substring(0,MAX_CUSTOM_PROMPT);
    }
    static void saveCustomPrompt(Context c,String value){
        if(value==null)value="";
        if(value.length()>MAX_CUSTOM_PROMPT)value=value.substring(0,MAX_CUSTOM_PROMPT);
        prefs(c).edit().putString("custom_prompt",value).apply();
    }
    static int tone(Context c){int v=prefs(c).getInt("reply_tone",1);return v>=0&&v<TONE_LABELS.length?v:1;}
    static void setTone(Context c,int tone){if(tone>=0&&tone<TONE_LABELS.length)prefs(c).edit().putInt("reply_tone",tone).apply();}
    static int minimum(Context c){return Math.max(0,Math.min(700,prefs(c).getInt("min_chars",0)));}
    // Notification-based RCS and MMS handling is always on when the user grants Android notification access.
    static boolean notificationMode(Context c){return notificationAccess(c);}
    static boolean notificationAccess(Context c){
        if(android.os.Build.VERSION.SDK_INT<30)return false;
        android.app.NotificationManager nm=c.getSystemService(android.app.NotificationManager.class);
        return nm!=null&&nm.isNotificationListenerAccessGranted(new android.content.ComponentName(c,MessageNotificationService.class));
    }
    static synchronized void toggle(Context c, boolean b) {
        prefs(c).edit().putBoolean("enabled",b).putInt("revision",revision(c)+1).putLong("enabled_since",System.currentTimeMillis()).remove("error").commit();
        if(!b) c.getSystemService(JobScheduler.class).cancelAll();
    }
    static String canonical(Context c,String n) {
        if(n==null) return "";
        String region="KR";
        try { TelephonyManager tm=c.getSystemService(TelephonyManager.class); String r=tm.getSimCountryIso(); if(r!=null && r.length()==2) region=r.toUpperCase(Locale.ROOT); }catch(Exception ignored){}
        String normalized=PhoneNumberUtils.normalizeNumber(n);
        if(!normalized.matches("\\+?[0-9]{5,15}")) return "";
        String e164=PhoneNumberUtils.formatNumberToE164(normalized,region);
        return e164!=null?e164:normalized;
    }
    static Set<String> aliases(Context c,String from) {
        Set<String> s=new HashSet<>(); String a=PhoneNumberUtils.normalizeNumber(from), b=canonical(c,from);
        if(!a.isEmpty()) s.add(a); if(!b.isEmpty()) s.add(b);
        if(b.startsWith("+82")) { s.add("0"+b.substring(3)); s.add("82"+b.substring(3)); s.add("0082"+b.substring(3)); }
        if(b.startsWith("+1")) {s.add(b.substring(2));s.add(b.substring(1));}
        return s;
    }
    static void error(Context c,String e) { prefs(c).edit().putString("error",e).apply(); }
    private static SecretKey secret() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS)) return (SecretKey)ks.getKey(ALIAS,null);
        KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());return kg.generateKey();
    }
    // Populate a fresh install once; never overwrite an existing or deliberately cleared key.
    static synchronized void preloadBundledKey(Context c){
        SharedPreferences p=prefs(c);
        if(p.getBoolean("api_key_user_chosen",false))return;
        if(p.contains("key")){
            p.edit().putBoolean("api_key_user_chosen",true).apply();
            return;
        }
        String initial=BuildConfig.DEFAULT_GEMINI_API_KEY;
        if(initial==null||initial.trim().isEmpty())return;
        try{saveKey(c,initial.trim());}
        catch(Exception e){error(c,"기본 API 키 저장 실패");}
    }
    static synchronized void saveKey(Context c,String key) throws Exception {
        if(key.isEmpty()){prefs(c).edit().remove("key").putBoolean("api_key_user_chosen",true).commit();return;}
        Cipher ci=Cipher.getInstance("AES/GCM/NoPadding");ci.init(Cipher.ENCRYPT_MODE,secret());
        byte[] encrypted=ci.doFinal(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        prefs(c).edit().putString("key",Base64.encodeToString(ci.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(encrypted,Base64.NO_WRAP)).putBoolean("api_key_user_chosen",true).commit();
    }
    static synchronized String key(Context c) {
        String val=prefs(c).getString("key","");if(val.isEmpty())return "";
        try {String[] a=val.split(":",2);Cipher ci=Cipher.getInstance("AES/GCM/NoPadding");ci.init(Cipher.DECRYPT_MODE,secret(),new GCMParameterSpec(128,Base64.decode(a[0],Base64.DEFAULT)));return new String(ci.doFinal(Base64.decode(a[1],Base64.DEFAULT)),java.nio.charset.StandardCharsets.UTF_8);}catch(Exception e){return "";}
    }
}
