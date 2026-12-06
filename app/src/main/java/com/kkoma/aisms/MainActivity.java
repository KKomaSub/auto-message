package com.kkoma.aisms;

import android.Manifest;
import android.app.*;
import android.animation.ValueAnimator;
import android.animation.ArgbEvaluator;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.view.animation.DecelerateInterpolator;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.ContactsContract;
import android.text.*;
import android.text.method.PasswordTransformationMethod;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int BG=0xfff3f5f9, INK=0xff17233b, SUB=0xff657189, BLUE=0xff355bea, WHITE=Color.WHITE;
    private static final int CONTACT_REQUEST=101,SMS_REQUEST=102;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Switch toggle;private TextView state,contactsText,contactSelect;private Switch allPeople;private EditText key,count,minChars,customPrompt;private TextView connection;private boolean awaitingAccess=false;
    private ScrollView mainScroll;private LinearLayout chatMmsCard;
    private ValueAnimator spotlightScroll,spotlightGlow;
    private android.os.CountDownTimer firstOpenTimer;private boolean quiet=false,keyDirty=false;private Runnable keySave=()->saveKey();
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->{if("error".equals(k)||"enabled".equals(k))handler.post(this::refreshState);};
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(22),dp(24),dp(22),dp(24));root.setFocusableInTouchMode(true);
        if(Build.VERSION.SDK_INT>=30)scroll.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets a=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()); android.graphics.Insets ime=insets.getInsets(WindowInsets.Type.ime());v.setPadding(a.left,a.top,a.right,Math.max(a.bottom,ime.bottom));return insets;});
        scroll.addView(root,new ScrollView.LayoutParams(-1,-1));setContentView(scroll);mainScroll=scroll;
        TextView title=text("AI 문자",32,INK,true);root.addView(title);gap(root,30);
        LinearLayout status=card(root);LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);line.setOrientation(LinearLayout.HORIZONTAL);status.addView(line,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout info=new LinearLayout(this);info.setOrientation(LinearLayout.VERTICAL);line.addView(info,new LinearLayout.LayoutParams(0,-2,1));info.addView(text("자동 응답",17,INK,true));state=text("OFF",13,SUB,false);info.addView(state);toggle=new Switch(this);toggle.setShowText(false);toggle.setContentDescription("자동 응답");line.addView(toggle);toggle.setOnCheckedChangeListener((button,checked)->{if(quiet)return;if(!checked){Settings.toggle(this,false);refreshState();}else attemptEnable();});
        gap(root,14);LinearLayout contactsCard=card(root);contactsCard.addView(text("응답 대상",16,INK,true));gap(contactsCard,12);
        LinearLayout allLine=new LinearLayout(this);allLine.setGravity(Gravity.CENTER_VERTICAL);contactsCard.addView(allLine,new LinearLayout.LayoutParams(-1,-2));TextView allTitle=text("모든 사람",15,INK,true);allLine.addView(allTitle,new LinearLayout.LayoutParams(0,-2,1));
        allPeople=new Switch(this);allPeople.setShowText(false);allPeople.setContentDescription("저장되지 않은 번호 포함 모든 사람에게 응답");allLine.addView(allPeople);
        allPeople.setChecked(Settings.allPeople(this));
        allPeople.setOnCheckedChangeListener((button,checked)->{if(quiet)return;if(!checked){Settings.setAllPeople(this,false);refreshContacts();refreshState();return;}
            quiet=true;allPeople.setChecked(false);quiet=false;
            new AlertDialog.Builder(this).setTitle("모든 사람에게 자동 응답").setMessage("미등록 번호에도 답장합니다. 메시지는 Gemini에 전송되며 요금이 발생할 수 있습니다.").setNegativeButton("취소",null).setPositiveButton("사용",(d,w)->{Settings.setAllPeople(this,true);refreshContacts();refreshState();}).show();
        });gap(contactsCard,12);LinearLayout contactLine=new LinearLayout(this);contactLine.setGravity(Gravity.CENTER_VERTICAL);contactsCard.addView(contactLine,new LinearLayout.LayoutParams(-1,-2));contactsText=text("선택된 연락처 없음",14,SUB,false);contactsText.setMaxLines(4);contactLine.addView(contactsText,new LinearLayout.LayoutParams(0,-2,1));contactSelect=action("선택  ›");contactLine.addView(contactSelect);contactLine.setOnClickListener(v->{if(!Settings.allPeople(this))chooseContacts();});contactSelect.setOnClickListener(v->{if(!Settings.allPeople(this))chooseContacts();});
        gap(root,14);LinearLayout history=card(root);history.addView(text("이전 문자 개수",16,INK,true));gap(history,12);LinearLayout numberLine=new LinearLayout(this);numberLine.setGravity(Gravity.CENTER_VERTICAL);history.addView(numberLine,new LinearLayout.LayoutParams(-1,-2));TextView less=action("−");less.setTextSize(24);less.setGravity(Gravity.CENTER);numberLine.addView(less,new LinearLayout.LayoutParams(dp(48),dp(48)));count=new EditText(this);count.setSingleLine(true);count.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);count.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});count.setTextColor(INK);count.setTextSize(20);count.setGravity(Gravity.CENTER);count.setBackground(shape(BG,12));count.setPadding(dp(8),0,dp(8),0);count.setText(Integer.toString(Settings.count(this)));numberLine.addView(count,new LinearLayout.LayoutParams(0,dp(48),1));TextView more=action("+");more.setGravity(Gravity.CENTER);more.setTextSize(24);numberLine.addView(more,new LinearLayout.LayoutParams(dp(48),dp(48)));less.setOnClickListener(v->setCount(Settings.count(this)-1));more.setOnClickListener(v->setCount(Settings.count(this)+1));count.addTextChangedListener(watch(s->{try{int n=Integer.parseInt(s);if(n>=0&&n<=100)Settings.prefs(this).edit().putInt("count",n).apply();}catch(Exception ignored){}}));count.setOnFocusChangeListener((v,f)->{if(!f)setCount(parseCount());});
        gap(root,14);LinearLayout minimumCard=card(root);minimumCard.addView(text("최소 응답 글자 수",16,INK,true));gap(minimumCard,12);
        LinearLayout minimumLine=new LinearLayout(this);minimumLine.setGravity(Gravity.CENTER_VERTICAL);minimumCard.addView(minimumLine,new LinearLayout.LayoutParams(-1,-2));
        TextView minusChars=action("−");minusChars.setTextSize(24);minusChars.setGravity(Gravity.CENTER);minimumLine.addView(minusChars,new LinearLayout.LayoutParams(dp(48),dp(48)));
        minChars=new EditText(this);minChars.setSingleLine(true);minChars.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);minChars.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});minChars.setTextColor(INK);minChars.setTextSize(20);minChars.setGravity(Gravity.CENTER);minChars.setBackground(shape(BG,12));minChars.setText(Integer.toString(Settings.minimum(this)));minimumLine.addView(minChars,new LinearLayout.LayoutParams(0,dp(48),1));
        TextView plusChars=action("+");plusChars.setTextSize(24);plusChars.setGravity(Gravity.CENTER);minimumLine.addView(plusChars,new LinearLayout.LayoutParams(dp(48),dp(48)));
        minusChars.setOnClickListener(v->setMinimum(Settings.minimum(this)-10));plusChars.setOnClickListener(v->setMinimum(Settings.minimum(this)+10));minChars.addTextChangedListener(watch(s->{try{int n=Integer.parseInt(s);if(n>=0&&n<=700)Settings.prefs(this).edit().putInt("min_chars",n).apply();}catch(Exception ignored){}}));minChars.setOnFocusChangeListener((v,focused)->{if(!focused)setMinimum(parseMinimum());});
        gap(root,14);LinearLayout toneCard=card(root);toneCard.addView(text("응답 성격",16,INK,true));gap(toneCard,12);
        LinearLayout toneLine=new LinearLayout(this);toneLine.setOrientation(LinearLayout.HORIZONTAL);toneCard.addView(toneLine,new LinearLayout.LayoutParams(-1,-2));
        TextView[] toneButtons=new TextView[Settings.TONE_LABELS.length];
        for(int i=0;i<toneButtons.length;i++){final int choice=i;TextView chip=text(Settings.TONE_LABELS[i],14,INK,true);chip.setGravity(Gravity.CENTER);chip.setPadding(dp(2),0,dp(2),0);chip.setSingleLine(true);chip.setContentDescription(Settings.TONE_LABELS[i]);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(46),1);if(i>0)lp.leftMargin=dp(5);toneLine.addView(chip,lp);toneButtons[i]=chip;chip.setOnClickListener(v->{Settings.setTone(this,choice);applyTonePrompt(choice);paintTone(toneButtons);});}
        paintTone(toneButtons);
        gap(root,14);
        LinearLayout promptCard=card(root);
        promptCard.addView(text("커스텀 프롬프트",16,INK,true));gap(promptCard,8);
        gap(promptCard,10);
        customPrompt=new EditText(this);
        customPrompt.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        customPrompt.setSingleLine(false);
        customPrompt.setGravity(Gravity.TOP|Gravity.START);
        customPrompt.setMinLines(4);customPrompt.setMaxLines(8);
        customPrompt.setFilters(new InputFilter[]{new InputFilter.LengthFilter(Settings.MAX_CUSTOM_PROMPT)});
        customPrompt.setTextSize(14);customPrompt.setTextColor(INK);customPrompt.setHintTextColor(SUB);
        customPrompt.setHint("원하는 응답 방식 입력");
        customPrompt.setBackground(shape(BG,12));customPrompt.setPadding(dp(14),dp(12),dp(14),dp(12));
        customPrompt.setText(Settings.customPrompt(this));
        promptCard.addView(customPrompt,new LinearLayout.LayoutParams(-1,-2));
        customPrompt.addTextChangedListener(watch(s->Settings.saveCustomPrompt(this,s)));
        if(Settings.tone(this)==4)applyTonePrompt(4);
        gap(root,14);
        LinearLayout modeCard=card(root);chatMmsCard=modeCard;
        LinearLayout modeLine=new LinearLayout(this);modeLine.setGravity(Gravity.CENTER_VERTICAL);
        modeCard.addView(modeLine,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout modeText=new LinearLayout(this);modeText.setOrientation(LinearLayout.VERTICAL);
        modeLine.addView(modeText,new LinearLayout.LayoutParams(0,-2,1));
        modeText.addView(text("채팅+ · MMS",16,INK,true));
        connection=text("알림 접근 권한 확인 중",13,SUB,false);
        modeText.addView(connection);
        modeLine.setOnClickListener(v->requestNotificationAccess());
        gap(root,14);LinearLayout api=card(root);api.addView(text("Gemini API 키",16,INK,true));gap(api,12);LinearLayout keyLine=new LinearLayout(this);keyLine.setGravity(Gravity.CENTER_VERTICAL);keyLine.setBackground(shape(BG,12));api.addView(keyLine,new LinearLayout.LayoutParams(-1,dp(54)));key=new EditText(this);key.setSingleLine(true);key.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);key.setTextColor(INK);key.setTextSize(15);key.setHintTextColor(0xff8b96a8);key.setHint("API 키 입력");key.setBackgroundColor(Color.TRANSPARENT);key.setPadding(dp(13),0,dp(8),0);Settings.preloadBundledKey(this);key.setText(Settings.key(this));key.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);keyLine.addView(key,new LinearLayout.LayoutParams(0,-1,1));TextView show=action("보기");show.setPadding(dp(10),0,dp(13),0);show.setGravity(Gravity.CENTER);keyLine.addView(show,new LinearLayout.LayoutParams(-2,-1));show.setOnClickListener(v->{boolean hidden=key.getTransformationMethod() instanceof PasswordTransformationMethod;key.setTransformationMethod(hidden?null:PasswordTransformationMethod.getInstance());key.setSelection(key.length());show.setText(hidden?"숨기기":"보기");});
        key.addTextChangedListener(watch(s->{if(!keyDirty&&Settings.enabled(this))Settings.toggle(this,false);keyDirty=true;handler.removeCallbacks(keySave);handler.postDelayed(keySave,400);refreshState();}));root.requestFocus();refreshContacts();refreshState();Settings.prefs(this).registerOnSharedPreferenceChangeListener(listener);
        root.post(this::showFirstOpenNotice);
    }
    private interface Changed{void accept(String s);}
    private TextWatcher watch(Changed changed){return new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int start,int before,int count){changed.accept(s.toString());}public void afterTextChanged(Editable e){}};}
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    private TextView action(String s){TextView t=text(s,14,BLUE,true);t.setPadding(dp(12),dp(12),dp(4),dp(12));return t;}
    private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private LinearLayout card(LinearLayout root){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(18),dp(18),dp(18),dp(18));c.setBackground(shape(WHITE,18));root.addView(c,new LinearLayout.LayoutParams(-1,-2));return c;}
    private void gap(LinearLayout l,int v){l.addView(new View(this),new LinearLayout.LayoutParams(1,dp(v)));}
    private void applyTonePrompt(int tone){
        if(customPrompt==null)return;
        String current=customPrompt.getText().toString();
        if(tone==4&&current.trim().isEmpty()){
            customPrompt.setText(Settings.SATIRE_DEFAULT_PROMPT);
            customPrompt.setSelection(customPrompt.length());
        }else if(tone!=4&&Settings.SATIRE_DEFAULT_PROMPT.equals(current)){
            customPrompt.setText("");
        }
    }
    private void showFirstOpenNotice(){
        if(isFinishing())return;
        if(Settings.prefs(this).getBoolean("chat_plus_notice_confirmed",false)){
            showChatMmsSpotlight();
            return;
        }
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(24),dp(8),dp(24),dp(10));
        LinearLayout header=new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView blueBubble=text("●",32,BLUE,true);
        blueBubble.setContentDescription("파란색 말풍선");
        header.addView(blueBubble,new LinearLayout.LayoutParams(dp(38),dp(46)));
        TextView heading=text("채팅+ 자동 응답 안내",19,INK,true);
        header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        panel.addView(header,new LinearLayout.LayoutParams(-1,-2));
        gap(panel,14);
        TextView warning=text("채팅+(파란색 말풍선)의 경우 메시지창을 나가 있어야 자동 응답이 가능합니다. 또한, 새 메시지 알림이 와도 누르지 않아야 응답이 됩니다.",16,INK,true);
        warning.setLineSpacing(dp(5),1f);
        panel.addView(warning,new LinearLayout.LayoutParams(-1,-2));
        AlertDialog dialog=new AlertDialog.Builder(this)
            .setView(panel)
            .setCancelable(false)
            .setPositiveButton("확인",(d,w)->{
                Settings.prefs(this).edit().putBoolean("chat_plus_notice_confirmed",true).commit();
                if(Settings.enabled(this))handler.postDelayed(this::offerNotificationAccess,3000L);
            })
            .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(d->{
            if(firstOpenTimer!=null){firstOpenTimer.cancel();firstOpenTimer=null;}
            if(Settings.prefs(this).getBoolean("chat_plus_notice_confirmed",false))
                handler.postDelayed(this::showChatMmsSpotlight,240L);
        });
        dialog.show();
        final android.widget.Button confirm=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        confirm.setEnabled(false);
        confirm.setText("확인 (5초)");
        firstOpenTimer=new CountDownTimer(5000L,1000L){
            @Override public void onTick(long left){
                if(!dialog.isShowing())return;
                confirm.setText("확인 ("+Math.max(1,(left+999L)/1000L)+"초)");
            }
            @Override public void onFinish(){
                if(!dialog.isShowing())return;
                confirm.setEnabled(true);
                confirm.setText("확인");
            }
        };
        firstOpenTimer.start();
    }
    private void showChatMmsSpotlight(){
        if(isFinishing()||mainScroll==null||chatMmsCard==null)return;
        if(Settings.prefs(this).getBoolean("chat_mms_spotlight_seen_v110",false))return;
        // Run only once, including after the first-use modal's five-second confirmation.
        Settings.prefs(this).edit().putBoolean("chat_mms_spotlight_seen_v110",true).apply();
        mainScroll.post(()->{
            if(isFinishing()||chatMmsCard.getHeight()==0)return;
            if(spotlightScroll!=null)spotlightScroll.cancel();
            if(spotlightGlow!=null)spotlightGlow.cancel();
            int start=mainScroll.getScrollY();
            int max=Math.max(0,mainScroll.getChildAt(0).getHeight()-mainScroll.getHeight());
            int centerOffset=(mainScroll.getHeight()-chatMmsCard.getHeight())/2;
            int target=Math.max(0,Math.min(max,chatMmsCard.getTop()-centerOffset));
            spotlightScroll=ValueAnimator.ofInt(start,target);
            spotlightScroll.setDuration(1050L);
            spotlightScroll.setInterpolator(new DecelerateInterpolator(1.5f));
            spotlightScroll.addUpdateListener(a->{
                if(!isFinishing())mainScroll.scrollTo(0,(Integer)a.getAnimatedValue());
            });
            spotlightScroll.start();

            final GradientDrawable outline=shape(WHITE,18);
            final ArgbEvaluator colors=new ArgbEvaluator();
            chatMmsCard.setBackground(outline);
            spotlightGlow=ValueAnimator.ofFloat(0f,1f,0f);
            spotlightGlow.setStartDelay(280L);
            spotlightGlow.setDuration(850L);
            spotlightGlow.setRepeatCount(2);
            spotlightGlow.setInterpolator(new DecelerateInterpolator());
            spotlightGlow.addUpdateListener(a->{
                float intensity=(Float)a.getAnimatedValue();
                outline.setColor((Integer)colors.evaluate(intensity,WHITE,0xffedf2ff));
                outline.setStroke(dp(2),Color.argb((int)(210*intensity),53,91,234));
                chatMmsCard.setElevation(dp(2f+7f*intensity));
                float scale=1f+0.012f*intensity;
                chatMmsCard.setScaleX(scale);
                chatMmsCard.setScaleY(scale);
            });
            spotlightGlow.addListener(new AnimatorListenerAdapter(){
                @Override public void onAnimationEnd(Animator animation){
                    if(chatMmsCard!=null){
                        chatMmsCard.setBackground(shape(WHITE,18));
                        chatMmsCard.setElevation(0);
                        chatMmsCard.setScaleX(1f);chatMmsCard.setScaleY(1f);
                    }
                }
            });
            spotlightGlow.start();
        });
    }
    private void paintTone(TextView[] buttons){int selected=Settings.tone(this);for(int i=0;i<buttons.length;i++){boolean on=selected==i;buttons[i].setBackground(shape(on?BLUE:BG,12));buttons[i].setTextColor(on?WHITE:INK);buttons[i].setSelected(on);}}
    private int parseMinimum(){try{return Integer.parseInt(minChars.getText().toString());}catch(Exception e){return Settings.minimum(this);}}
    private void setMinimum(int n){n=Math.max(0,Math.min(700,n));Settings.prefs(this).edit().putInt("min_chars",n).apply();String s=Integer.toString(n);if(!s.contentEquals(minChars.getText())){minChars.setText(s);minChars.setSelection(s.length());}}
    private int parseCount(){try{return Integer.parseInt(count.getText().toString());}catch(Exception e){return Settings.count(this);}}
    private void setCount(int n){n=Math.max(0,Math.min(100,n));Settings.prefs(this).edit().putInt("count",n).apply();String s=Integer.toString(n);if(!s.contentEquals(count.getText())){count.setText(s);count.setSelection(s.length());}}
    private void saveKey(){if(!keyDirty)return;handler.removeCallbacks(keySave);try{Settings.saveKey(this,key.getText().toString().trim());keyDirty=false;}catch(Exception e){Toast.makeText(this,"API 키 저장 실패",Toast.LENGTH_SHORT).show();}}
    private void refreshState(){
        if(toggle==null)return;
        boolean enabled=Settings.enabled(this);
        quiet=true;toggle.setChecked(enabled);quiet=false;
        if(connection!=null){
            if(Build.VERSION.SDK_INT<30)connection.setText("Android 11 이상에서 알림 연동 가능");
            else connection.setText(Settings.notificationAccess(this)?"기본 연결됨":"알림 접근 권한 허용하기 ›");
            connection.setTextColor(Settings.notificationAccess(this)?SUB:BLUE);
        }
        String err=Settings.prefs(this).getString("error","");
        state.setText(enabled?(err.isEmpty()?"ON · 문자 수신 대기":"ON · "+err):"OFF");
        state.setTextColor(enabled?(err.contains("실패")||err.contains("오류")||err.contains("초과")?0xffac5b22:BLUE):SUB);
    }
    private void attemptEnable(){quiet=true;toggle.setChecked(false);quiet=false;saveKey();setCount(parseCount());setMinimum(parseMinimum());if(keyDirty||Settings.key(this).isEmpty()){notice("Gemini API 키를 입력하세요");return;}if(!Settings.allPeople(this)&&Settings.contacts(this).isEmpty()){notice("연락처를 선택하세요");return;}
        if(!Settings.prefs(this).getBoolean("consent_v12",false)){new AlertDialog.Builder(this).setTitle("자동 응답 사용").setMessage("설정한 응답 대상의 메시지가 Google Gemini API에 전송되며 AI가 자동 답장합니다. 선택한 연락처에는 미리 AI 자동 응답임을 알려 주세요. 모든 사람 모드는 모르는 상대에게 AI임을 알리도록 설정됩니다. 문자 및 API 요금이 발생할 수 있습니다.").setNegativeButton("취소",null).setPositiveButton("동의 및 계속",(d,w)->{Settings.prefs(this).edit().putBoolean("consent_v12",true).apply();permissionEnable();}).show();}else permissionEnable();}
    private void permissionEnable(){
        if(!Settings.permissions(this)){requestPermissions(Settings.SMS,SMS_REQUEST);return;}
        Settings.toggle(this,true);
        refreshState();
        offerNotificationAccess();
    }
    private void requestNotificationAccess(){
        if(Build.VERSION.SDK_INT<30){notice("Android 11 이상에서 사용할 수 있습니다");return;}
        if(Settings.notificationAccess(this)){notice("채팅+ · MMS 알림 접근이 이미 허용되었습니다");return;}
        awaitingAccess=true;
        try{startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
        catch(Exception ex){awaitingAccess=false;notice("알림 접근 설정을 열 수 없습니다");}
    }
    private void offerNotificationAccess(){
        if(Build.VERSION.SDK_INT<30||Settings.notificationAccess(this)||Settings.prefs(this).getBoolean("notification_access_asked_v18",false))return;
        Settings.prefs(this).edit().putBoolean("notification_access_asked_v18",true).apply();
        new AlertDialog.Builder(this).setTitle("채팅+ · MMS 사용")
            .setMessage("추가 선택 없이 기본으로 연동됩니다. 채팅+ 답장을 위해 알림 접근을 허용해 주세요. 일반 SMS는 권한 없이도 계속 작동합니다.")
            .setNegativeButton("나중에",null)
            .setPositiveButton("권한 허용",(d,w)->requestNotificationAccess()).show();
    }
    private void notice(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void chooseContacts(){if(checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},CONTACT_REQUEST);return;}showContacts();}
    private static final class Person{String name,phone,id;Person(String n,String p,String i){name=n;phone=p;id=i;}}
    private List<Person> readContacts(){List<Person> people=new ArrayList<>();Set<String> seen=new HashSet<>();try(Cursor c=getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,ContactsContract.CommonDataKinds.Phone.NUMBER},null,null,ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME+" ASC")){if(c!=null)while(c.moveToNext()){String n=c.getString(0),p=c.getString(1),id=Settings.canonical(this,p);if(!id.isEmpty()&&seen.add(id))people.add(new Person(n==null?"":n,p,id));}}catch(Exception ignored){}return people;}
    private void refreshContacts(){boolean all=Settings.allPeople(this);quiet=true;if(allPeople!=null)allPeople.setChecked(all);quiet=false;if(contactSelect!=null){contactSelect.setEnabled(!all);contactSelect.setVisibility(all?View.GONE:View.VISIBLE);}if(all){contactsText.setText("저장되지 않은 번호 포함");return;}Set<String> selected=Settings.contacts(this);if(selected.isEmpty()){contactsText.setText("선택된 연락처 없음");return;}ArrayList<String> labels=new ArrayList<>();if(checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED){for(Person p:readContacts())if(selected.contains(p.id))labels.add(p.name.isEmpty()?p.phone:p.name);}String label=selected.size()+"명 선택";if(!labels.isEmpty())label+=" · "+String.join(", ",labels.subList(0,Math.min(labels.size(),3)))+(labels.size()>3?" 외":"");contactsText.setText(label);}
    private void showContacts(){List<Person> all=readContacts();Set<String> selected=Settings.contacts(this);Set<String> available=new HashSet<>();for(Person p:all)available.add(p.id);selected.retainAll(available);LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(18),0,dp(18),0);EditText search=new EditText(this);search.setSingleLine(true);search.setHint("이름 또는 전화번호 검색");panel.addView(search,new LinearLayout.LayoutParams(-1,dp(52)));
        ListView list=new ListView(this);list.setChoiceMode(ListView.CHOICE_MODE_NONE);panel.addView(list,new LinearLayout.LayoutParams(-1,Math.min(dp(400),getResources().getDisplayMetrics().heightPixels/2)));List<Person> shown=new ArrayList<>(all);
        BaseAdapter adapter=new BaseAdapter(){public int getCount(){return shown.size();}public Object getItem(int i){return shown.get(i);}public long getItemId(int i){return i;}public View getView(int i,View convert,android.view.ViewGroup parent){Person p=shown.get(i);CheckedTextView row=new CheckedTextView(MainActivity.this);row.setText(p.name+"\n"+p.phone);row.setTextColor(INK);row.setTextSize(15);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(8),dp(12),dp(8));row.setMinHeight(dp(62));android.util.TypedValue value=new android.util.TypedValue();getTheme().resolveAttribute(android.R.attr.listChoiceIndicatorMultiple,value,true);row.setCheckMarkDrawable(value.resourceId);row.setChecked(selected.contains(p.id));return row;}};list.setAdapter(adapter);list.setOnItemClickListener((a,v,pos,id)->{String number=shown.get(pos).id;if(!selected.add(number))selected.remove(number);adapter.notifyDataSetChanged();});search.addTextChangedListener(watch(s->{shown.clear();String q=s.trim().toLowerCase(Locale.ROOT);for(Person p:all)if((p.name+" "+p.phone+" "+p.id).toLowerCase(Locale.ROOT).contains(q))shown.add(p);adapter.notifyDataSetChanged();}));AlertDialog d=new AlertDialog.Builder(this).setTitle("연락처 선택").setView(panel).setNegativeButton("취소",null).setPositiveButton("완료",(dlg,w)->{synchronized(Settings.class){if(!selected.equals(Settings.contacts(this))){Settings.prefs(this).edit().putStringSet("contacts",new HashSet<>(selected)).putInt("revision",Settings.revision(this)+1).commit();getSystemService(android.app.job.JobScheduler.class).cancelAll();if(selected.isEmpty()&&!Settings.allPeople(this))Settings.toggle(this,false);}}refreshContacts();refreshState();}).create();d.show();d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);list.requestFocus();}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){super.onRequestPermissionsResult(code,permissions,results);if(code==CONTACT_REQUEST){if(checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED)showContacts();else notice("연락처 권한이 필요합니다");}if(code==SMS_REQUEST){if(Settings.permissions(this)){Settings.toggle(this,true);offerNotificationAccess();}else{Settings.toggle(this,false);notice("문자 권한이 허용되지 않았습니다");}refreshState();}}
    @Override protected void onResume(){super.onResume();if(toggle!=null){if(awaitingAccess)awaitingAccess=false;if(Settings.enabled(this)&&!Settings.prefs(this).getBoolean("consent_v12",false))Settings.toggle(this,false);refreshState();refreshContacts();}}
    @Override protected void onPause(){super.onPause();if(key!=null)saveKey();if(count!=null)setCount(parseCount());if(minChars!=null)setMinimum(parseMinimum());if(customPrompt!=null)Settings.saveCustomPrompt(this,customPrompt.getText().toString());}
    @Override protected void onDestroy(){if(firstOpenTimer!=null){firstOpenTimer.cancel();firstOpenTimer=null;}if(spotlightScroll!=null)spotlightScroll.cancel();if(spotlightGlow!=null)spotlightGlow.cancel();Settings.prefs(this).unregisterOnSharedPreferenceChangeListener(listener);handler.removeCallbacksAndMessages(null);super.onDestroy();}
}
