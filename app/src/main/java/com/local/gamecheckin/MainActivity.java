package com.local.gamecheckin;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.content.Intent;
import android.content.ClipData;
import android.content.res.ColorStateList;
import android.provider.Settings;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Three small native pages: daily action, diagnostics, and setup. */
public class MainActivity extends Activity {
    private Appearance.Palette palette;
    private CalendarPanel calendar;private String calendarDay;
    private int INK,MUTED,ACCENT,SOFT,BG,SURFACE,LINE,ORANGE;
    private Button appearanceButton;private android.app.AlertDialog appearanceDialog;
    private LinearLayout shell,body; private ScrollView[] pages=new ScrollView[3];
    private TextView readiness,heroHint,date,log,permissionA,permissionO;
    private LinearLayout outcome;private TextView outcomeTitle,outcomeDetail,recordTitle,recordDetail;private Mark outcomeIcon;
    private LinearLayout logBody;private Button logToggle,logFold;private boolean logExpanded,resumed;private android.app.AlertDialog resultDialog;
    private LinearLayout readyStrip;private Mark readinessIcon;
    private TextView[] gameState=new TextView[Store.GAMES.length],gameDetail=new TextView[Store.GAMES.length],roleLabel=new TextView[Store.GAMES.length];
    private LinearLayout[] nav=new LinearLayout[3]; private TextView[] navText=new TextView[3];
    private Mark[] navIcon=new Mark[3];
    private CheckBox[] choices=new CheckBox[Store.GAMES.length];
    private boolean updatingChoices;private TriChoice allChoices;private TriChoice[] communityChoices=new TriChoice[Store.COMMUNITIES.length];private Button[] communityTitles=new Button[Store.COMMUNITIES.length];private GameChoiceRow[] gameRows=new GameChoiceRow[Store.GAMES.length];
    private Button[] roleButtons=new Button[Store.GAMES.length];
    private TextView versionNote,reminderStatus;private TextView[] versionMarks=new TextView[Store.COMMUNITIES.length],installedVersions=new TextView[Store.COMMUNITIES.length];
    private LinearLayout[] communityBodies=new LinearLayout[Store.COMMUNITIES.length];private Button[] communityToggles=new Button[Store.COMMUNITIES.length];
    private android.app.AlertDialog disclosureDialog,shareConsentDialog,privacyDialog;
    private Switch interruptionSwitch;private TextView interruptionStatus;private Button interruptionPermission;private boolean updatingInterruption,pendingInterruption;private static final int INTERRUPT_NOTIFY_REQUEST=43;
    private LinearLayout reminderOptions;private Switch reminderVerifySwitch;
    private Switch reminderSwitch,exactSwitch;private LinearLayout reminderShortcut,reminderCard,permissionCard;private TextView reminderBadge,progressCount;private Button reminderTime,reminderPermission;private TextView accessHint;
    private boolean updatingReminder,pendingReminder;private static final int NOTIFY_REQUEST=42;
    private Button run,stop,verify,diagnostic,share,copy,accessibility,overlay;
    private boolean sharing; private int selected; private String renderedLog;
    private android.app.AlertDialog roleDialog,startDialog;
    private final Handler handler=new Handler();
    private final Runnable refresh=new Runnable(){
        public void run(){
            update();
            CheckinService service=CheckinService.current;
            boolean changing=CheckinService.running()!=null||(service!=null?AccessHealth.connectedMs(service)<10000:"已开启，未连接".equals(CheckinService.accessState(MainActivity.this)));
            handler.postDelayed(this,changing?1000:5000);
        }
    };
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView label(String value,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);v.setIncludeFontPadding(false);if(bold)v.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));return v;}
    private void gap(LinearLayout v,int h){v.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private void divider(LinearLayout v){View d=new View(this);d.setBackgroundColor(LINE);v.addView(d,new LinearLayout.LayoutParams(-1,dp(1)));}
    private TextView paragraph(LinearLayout v,String text){TextView t=label(text,13,MUTED,false);t.setLineSpacing(dp(4),1);v.addView(t);return t;}
    private void title(LinearLayout page,String main,String sub){page.addView(label(main,26,INK,true));gap(page,5);paragraph(page,sub);gap(page,16);}
    private LinearLayout card(LinearLayout parent){LinearLayout c=column();c.setPadding(dp(16),dp(14),dp(16),dp(14));c.setBackground(shape(SURFACE,20));parent.addView(c,new LinearLayout.LayoutParams(-1,-2));return c;}
    private Button button(String text,boolean primary,Runnable action){
        return styleButton(new Button(this),text,primary,action);
    }
    private Button styleButton(Button b,String text,boolean primary,Runnable action){
        b.setText(text);b.setTextSize(14);b.setAllCaps(false);b.setTypeface(Typeface.create("sans-serif-medium",0));
        b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setGravity(Gravity.CENTER);b.setIncludeFontPadding(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(12),0,dp(12),0);b.setStateListAnimator(null);
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{palette.disabled,primary?palette.onPrimary:ACCENT}));
        GradientDrawable enabled=shape(primary?palette.primary:SOFT,14),disabled=shape(palette.disabledBg,14);
        StateListDrawable states=new StateListDrawable();states.addState(new int[]{-android.R.attr.state_enabled},disabled);states.addState(new int[]{},enabled);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(palette.ripple),states,null));b.setOnClickListener(v->action.run());return b;
    }
    private Button textButton(String text,Runnable action){
        return lightButton(styleButton(new Button(this),text,false,action));
    }
    private Button lightButton(Button b){b.setBackground(new RippleDrawable(ColorStateList.valueOf(palette.ripple),shape(Color.TRANSPARENT,12),shape(SURFACE,12)));b.setTag("light_action");return b;}
    private Button headingButton(String text,Runnable action){Button b=textButton(text,action);b.setBackgroundColor(Color.TRANSPARENT);b.setTextColor(INK);b.setTextSize(17);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setPadding(0,0,0,0);return b;}
    private void full(LinearLayout v,Button b){v.addView(b,new LinearLayout.LayoutParams(-1,dp(50)));}
    private void pair(LinearLayout parent,Button a,Button b){LinearLayout r=row();LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,dp(50),1);left.rightMargin=dp(10);r.addView(a,left);r.addView(b,new LinearLayout.LayoutParams(0,dp(50),1));parent.addView(r);}
    private ScrollView page(int index){ScrollView s=new ScrollView(this);s.setFillViewport(true);s.setClipToPadding(false);s.setVerticalScrollBarEnabled(false);LinearLayout content=column();content.setPadding(dp(16),dp(18),dp(16),dp(20));s.addView(content);pages[index]=s;body.addView(s,new LinearLayout.LayoutParams(-1,-1));return s;}
    @Override public void onCreate(Bundle state){
        Store.initializeSelection(this);
        palette=Appearance.palette(this);INK=palette.ink;MUTED=palette.muted;ACCENT=palette.accent;SOFT=palette.soft;BG=palette.bg;SURFACE=palette.surface;LINE=palette.line;ORANGE=palette.orange;
        setTheme(palette.dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(state);calendarDay=state==null?null:state.getString("calendar_day");selected=state==null?0:state.getInt("page",0);logExpanded=state!=null&&state.getBoolean("log_expanded",false);pendingReminder=state!=null&&state.getBoolean("pending_reminder",false);pendingInterruption=state!=null&&state.getBoolean("pending_interruption",false);
        if(!Store.prefs(this).contains("feedback_seen"))Store.prefs(this).edit().putString("feedback_seen",TaskFeedback.key(Store.lastTask(this))).apply();
        shell=column();shell.setBackgroundColor(BG);shell.setForceDarkAllowed(false);setContentView(shell);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        shell.setOnApplyWindowInsetsListener((v,insets)->{Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());shell.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});
        getWindow().getInsetsController().setSystemBarsAppearance(palette.dark?0:WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        body=column();shell.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        home((LinearLayout)page(0).getChildAt(0));tools((LinearLayout)page(1).getChildAt(0));settings((LinearLayout)page(2).getChildAt(0));
        if(state!=null){int[] scroll=state.getIntArray("page_scroll");if(scroll!=null&&scroll.length==pages.length)for(int i=0;i<pages.length;i++){final int y=scroll[i];ScrollView page=pages[i];page.post(()->page.scrollTo(0,y));}}
        divider(shell);LinearLayout bottom=row();bottom.setBackgroundColor(SURFACE);bottom.setPadding(dp(16),dp(4),dp(16),dp(4));shell.addView(bottom,new LinearLayout.LayoutParams(-1,dp(68)));
        String[] names={"今日","记录","设置"};for(int i=0;i<3;i++){final int tab=i;nav[i]=column();nav[i].setGravity(Gravity.CENTER);nav[i].setContentDescription(names[i]);nav[i].setClickable(true);nav[i].setBackground(new RippleDrawable(ColorStateList.valueOf(SOFT),shape(SURFACE,14),null));navIcon[i]=new Mark(i+3,ACCENT);nav[i].addView(navIcon[i],new LinearLayout.LayoutParams(dp(22),dp(22)));gap(nav[i],5);navText[i]=label(names[i],12,ACCENT,true);navText[i].setGravity(Gravity.CENTER);nav[i].addView(navText[i]);nav[i].setOnClickListener(v->select(tab));bottom.addView(nav[i],new LinearLayout.LayoutParams(0,-1,1));}
        select(selected);update();
    }
    private void home(LinearLayout p){
        LinearLayout header=row();LinearLayout words=column();words.addView(label("二游签到助手",getResources().getConfiguration().fontScale>1.2f?20:24,INK,true));gap(words,7);words.addView(label("获取每日二游签到奖励",12,MUTED,false));header.addView(words,new LinearLayout.LayoutParams(0,-2,1));reminderShortcut=row();reminderShortcut.setMinimumHeight(dp(48));reminderShortcut.setMinimumWidth(dp(48));
        reminderShortcut.setGravity(Gravity.CENTER);reminderShortcut.setFocusable(true);
        reminderShortcut.setBackground(new RippleDrawable(ColorStateList.valueOf(palette.ripple),shape(SOFT,18),null));
        reminderShortcut.setPadding(dp(11),0,dp(11),0);
        reminderShortcut.addView(new Mark(7,ACCENT),new LinearLayout.LayoutParams(dp(19),dp(19)));
        reminderBadge=label("",12,ACCENT,true);reminderBadge.setPadding(dp(5),0,0,0);reminderShortcut.addView(reminderBadge);
        reminderShortcut.setOnClickListener(v->showSettings(reminderCard));header.addView(reminderShortcut);
        p.addView(header);gap(p,16);
        LinearLayout ready=row();readyStrip=ready;ready.setPadding(dp(14),dp(12),dp(14),dp(12));ready.setBackground(shape(SOFT,14));readinessIcon=new Mark(0,ACCENT);ready.addView(readinessIcon,new LinearLayout.LayoutParams(dp(19),dp(19)));readiness=label("",13,ACCENT,true);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-2,1);rp.leftMargin=dp(9);ready.addView(readiness,rp);ready.addView(label("查看 ›",12,ACCENT,false));ready.setOnClickListener(v->showSettings(permissionCard));ready.setContentDescription("查看权限和运行准备状态");ready.setMinimumHeight(dp(48));LinearLayout.LayoutParams alertParams=new LinearLayout.LayoutParams(-1,-2);alertParams.bottomMargin=dp(10);p.addView(ready,alertParams);
        LinearLayout hero=column();hero.setBackground(new Twilight(palette.dark,dp(24)));
        hero.setPadding(dp(20),dp(18),dp(20),dp(15));p.addView(hero,new LinearLayout.LayoutParams(-1,-2));
        date=label("",13,0xfff0efff,false);hero.addView(date);gap(hero,5);
        progressCount=label("",getResources().getConfiguration().fontScale>1.2f?18:23,Color.WHITE,true);hero.addView(progressCount);gap(hero,22);
        run=button("一键签到",true,()->{if(TaskContinuation.remaining(this).length>0)start(TaskContinuation.verify(this),false,true);else start(false);});run.setTextSize(getResources().getConfiguration().fontScale>1.2f?17:20);run.setPadding(dp(4),0,dp(4),0);run.setTypeface(Typeface.DEFAULT_BOLD);
        run.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xff67658a,0xff36328b}));
        run.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33524db8),shape(0xfffcfcff,28),null));
        LinearLayout.LayoutParams main=new LinearLayout.LayoutParams(-1,dp(56));main.gravity=Gravity.CENTER;
        main.leftMargin=main.rightMargin=dp(14);hero.addView(run,main);
        gap(hero,11);heroHint=label("签到后自动返回助手",12,0xfff6f6ff,false);
        heroHint.setGravity(Gravity.CENTER);heroHint.setLineSpacing(dp(2),1);hero.addView(heroHint,new LinearLayout.LayoutParams(-1,-2));
        stop=button("停止当前任务",false,()->{CheckinService s=CheckinService.current;if(s!=null)s.cancel("助手首页");});LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(dp(180),dp(48));sp.gravity=Gravity.CENTER;sp.topMargin=dp(12);p.addView(stop,sp);
        outcome=card(p);((LinearLayout.LayoutParams)outcome.getLayoutParams()).topMargin=dp(12);outcome.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);LinearLayout resultRow=row();outcomeIcon=new Mark(0,ACCENT);resultRow.addView(outcomeIcon,new LinearLayout.LayoutParams(dp(32),dp(32)));LinearLayout resultWords=column();outcomeTitle=label("",18,INK,true);outcomeDetail=label("",12,MUTED,false);outcomeDetail.setLineSpacing(dp(3),1);resultWords.addView(outcomeTitle);gap(resultWords,7);resultWords.addView(outcomeDetail);LinearLayout.LayoutParams resultParams=new LinearLayout.LayoutParams(0,-2,1);resultParams.leftMargin=dp(12);resultRow.addView(resultWords,resultParams);outcome.addView(resultRow);
        gap(p,9);LinearLayout section=row();section.addView(label("签到游戏",18,INK,true),new LinearLayout.LayoutParams(0,-2,1));allChoices=new TriChoice(null);section.addView(allChoices,new LinearLayout.LayoutParams(-2,dp(48)));p.addView(section);gap(p,4);
        
        for(int community=0;community<Store.COMMUNITIES.length;community++){
            final int index=community;final String communityGame=Store.COMMUNITIES[index];LinearLayout outer=card(p),group=row();
            outer.setPadding(dp(14),dp(6),dp(10),dp(6));communityTitles[index]=headingButton(Store.communityName(communityGame),()->toggleCommunity(index));communityTitles[index].setTextSize(16);group.addView(communityTitles[index],new LinearLayout.LayoutParams(0,dp(48),1));
            communityChoices[index]=new TriChoice(communityGame);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-2,dp(48));cp.setMarginStart(dp(2));cp.setMarginEnd(dp(2));group.addView(communityChoices[index],cp);
            communityToggles[index]=lightButton(styleButton(new FoldButton(),"",false,()->toggleCommunity(index)));communityToggles[index].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);communityToggles[index].setFocusable(false);group.addView(communityToggles[index],new LinearLayout.LayoutParams(dp(48),dp(48)));outer.addView(group);
            LinearLayout c=column();communityBodies[index]=c;outer.addView(c);divider(c);
            for(int i=0;i<Store.GAMES.length;i++){
            if(!Store.pkg(Store.GAMES[i]).equals(Store.pkg(communityGame)))continue;
            LinearLayout item=row();item.setPadding(0,dp(7),0,dp(7));c.addView(item);
            final String game=Store.GAMES[i];GameChoiceRow top=new GameChoiceRow(game);gameRows[i]=top;TextView icon=label(Store.glyph(game),18,palette.glyph(game,false),true);
            icon.setGravity(Gravity.CENTER);icon.setBackground(shape(palette.glyph(game,true),12));
            top.addView(icon,new LinearLayout.LayoutParams(dp(36),dp(36)));
            LinearLayout labels=column();labels.addView(label(Store.label(game),15,INK,true));gap(labels,3);roleLabel[i]=label("",11,MUTED,false);roleLabel[i].setMaxLines(1);roleLabel[i].setEllipsize(android.text.TextUtils.TruncateAt.END);labels.addView(roleLabel[i]);
            gameState[i]=label("",11,ACCENT,true);gameState[i].setPadding(0,dp(3),0,0);labels.addView(gameState[i]);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(12);top.addView(labels,lp);
            choices[i]=new CheckBox(this);choices[i].setButtonTintList(ColorStateList.valueOf(ACCENT));choices[i].setContentDescription("每日签到 · "+Store.label(game));choices[i].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);choices[i].setFocusable(false);choices[i].setChecked(Store.selected(this,game));choices[i].setOnCheckedChangeListener((v,checked)->{if(updatingChoices)return;if(!editable()){update();return;}Store.prefs(this).edit().putBoolean(game+"_selected",checked).apply();Reminder.refreshVisible(this);update();});top.addView(choices[i],new LinearLayout.LayoutParams(dp(48),dp(48)));item.addView(top,new LinearLayout.LayoutParams(0,-2,1));
            roleButtons[i]=textButton("绑定角色",()->readRole(game));roleButtons[i].setTextSize(13);
            roleButtons[i].setPadding(0,0,0,0);
            item.addView(roleButtons[i],new LinearLayout.LayoutParams(dp(56),dp(48)));
            gameDetail[i]=label("",12,MUTED,false);gameDetail[i].setPadding(dp(48),0,dp(10),dp(8));c.addView(gameDetail[i]);
            }
            paintCommunity(index);gap(p,10);
        }
        gap(p,8);TextView note=label("签到日按北京时间 00:00 刷新",11,MUTED,false);note.setGravity(Gravity.CENTER);p.addView(note);
    }
    private void toggleSelection(String community){
        if(!editable())return;String[] games=community==null?Store.GAMES:Store.communityGames(community);if(games.length==0)return;boolean all=true;for(String game:games)all&=Store.selected(this,game);selectGames(community,!all);
    }
    private void selectGames(String community,boolean checked){
        if(!editable())return;android.content.SharedPreferences.Editor edit=Store.prefs(this).edit();for(String game:community==null?Store.GAMES:Store.communityGames(community))edit.putBoolean(game+"_selected",checked);edit.apply();Reminder.refreshVisible(this);update();
    }
    private void paintSelectionActions(TriChoice choice,String[] games,boolean enabled){int count=0;for(String game:games)if(Store.selected(this,game))count++;choice.paint(count,games.length,enabled);}
    private void toggleGame(String game){if(!editable()){update();return;}Store.prefs(this).edit().putBoolean(game+"_selected",!Store.selected(this,game)).apply();Reminder.refreshVisible(this);update();}
    private void toggleCommunity(int index){String key=Store.pkg(Store.COMMUNITIES[index])+"_expanded";Store.prefs(this).edit().putBoolean(key,!Store.prefs(this).getBoolean(key,true)).apply();paintCommunity(index);}
    private void paintCommunity(int index){boolean expanded=Store.prefs(this).getBoolean(Store.pkg(Store.COMMUNITIES[index])+"_expanded",true);communityBodies[index].setVisibility(expanded?View.VISIBLE:View.GONE);((FoldButton)communityToggles[index]).setExpanded(expanded);communityToggles[index].setContentDescription((expanded?"收起":"展开")+Store.communityName(Store.COMMUNITIES[index]));communityToggles[index].setStateDescription(expanded?"已展开":"已收起");communityTitles[index].setContentDescription(Store.communityName(Store.COMMUNITIES[index]));communityTitles[index].setStateDescription(expanded?"已展开，点击收起":"已收起，点击展开");}
    private void tools(LinearLayout p){
        LinearLayout header=row();
        TextView heading=label("签到记录",getResources().getConfiguration().fontScale>1.2f?21:24,INK,true);
        header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        verify=button("核验今日记录",false,()->start(true));verify.setTextSize(13);
        verify.setPadding(dp(10),0,dp(10),0);header.addView(verify);p.addView(header);
        paragraph(p,"按北京时间查看奖励发放情况");gap(p,16);
        calendar=new CalendarPanel(this,calendarDay);p.addView(calendar,new LinearLayout.LayoutParams(-1,-2));gap(p,14);
        LinearLayout export=card(p);export.addView(label("排查与反馈",17,INK,true));gap(export,14);
        share=button("分享日志与截图",true,this::requestShareLogs);full(export,share);gap(export,6);
        diagnostic=textButton("兼容性自检",this::diagnose);full(export,diagnostic);divider(export);
        LinearLayout recordHeader=row();logToggle=headingButton("调试日志",()->{logExpanded=!logExpanded;updateLogVisibility();});logToggle.setTextSize(14);recordHeader.addView(logToggle,new LinearLayout.LayoutParams(0,dp(48),1));copy=textButton("复制",this::copyLogs);copy.setContentDescription("复制调试日志");recordHeader.addView(copy,new LinearLayout.LayoutParams(-2,dp(48)));logFold=lightButton(styleButton(new FoldButton(),"",false,()->{logExpanded=!logExpanded;updateLogVisibility();}));logFold.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);logFold.setFocusable(false);recordHeader.addView(logFold,new LinearLayout.LayoutParams(dp(48),dp(48)));export.addView(recordHeader);
        logBody=column();export.addView(logBody);gap(logBody,8);recordTitle=label("",14,INK,true);logBody.addView(recordTitle);gap(logBody,8);recordDetail=paragraph(logBody,"");gap(logBody,12);log=label("",12,MUTED,false);log.setTextIsSelectable(true);log.setLineSpacing(dp(5),1);logBody.addView(log);updateLogVisibility();gap(p,16);
    }
    private void updateLogVisibility(){logBody.setVisibility(logExpanded?View.VISIBLE:View.GONE);copy.setVisibility(logExpanded?View.VISIBLE:View.GONE);logToggle.setStateDescription(logExpanded?"已展开，点击收起调试日志":"已收起，点击展开调试日志");((FoldButton)logFold).setExpanded(logExpanded);logFold.setContentDescription(logExpanded?"收起调试日志":"展开调试日志");}
    private void diagnose(){if(!disclosure(this::diagnose))return;CheckinService service=CheckinService.current;if(service==null){toast(accessMessage());showSettings(permissionCard);return;}service.diagnose();update();}
    private Switch settingSwitch(LinearLayout parent,String title,int sp){
        LinearLayout line=row();line.addView(label(title,sp,INK,sp>=16),new LinearLayout.LayoutParams(0,-2,1));
        Switch control=new SettingsSwitch(this,palette);control.setContentDescription(title);
        line.addView(control,new LinearLayout.LayoutParams(dp(56),dp(48)));parent.addView(line);
        return control;
    }
    private void showSettings(View target){
        select(2);
        ScrollView page=pages[2];
        page.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            public boolean onPreDraw(){
                page.getViewTreeObserver().removeOnPreDrawListener(this);
                if(selected==2)page.scrollTo(0,Math.max(0,target.getTop()-dp(12)));
                return true;
            }
        });
    }
    private void settings(LinearLayout p){
        title(p,"设置","外观、提醒与运行权限");
        LinearLayout appearance=card(p),ar=row();appearance.setPadding(dp(16),dp(6),dp(8),dp(6));ar.addView(label("外观",17,INK,true),new LinearLayout.LayoutParams(0,-2,1));appearanceButton=textButton(Appearance.label(this),this::showAppearance);appearanceButton.setContentDescription("设置主题外观");ar.addView(appearanceButton,new LinearLayout.LayoutParams(-2,dp(48)));appearance.addView(ar);gap(p,16);
        LinearLayout reminders=card(p);reminderCard=reminders;
        reminderSwitch=settingSwitch(reminders,"每日签到提醒",16);
        paragraph(reminders,"仅提醒已勾选的游戏，无待办时不通知。");gap(reminders,10);
        reminderTime=button("提醒时间",false,()->new android.app.TimePickerDialog(this,(picker,h,m)->{
            try{Reminder.setTime(this,h,m);update();}catch(Exception e){toast("保存提醒时间失败，请重试");}
        },Reminder.hour(this),Reminder.minute(this),true).show());
        full(reminders,reminderTime);
        reminderOptions=column();reminders.addView(reminderOptions);gap(reminderOptions,6);
        exactSwitch=settingSwitch(reminderOptions,"精确提醒",14);
        exactSwitch.setOnCheckedChangeListener((v,on)->{
            if(updatingReminder)return;
            try{
                Reminder.preferExact(this,on);
                if(on&&!Reminder.exactAllowed(this))openSettings(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                else if(!on)reminderStatus.announceForAccessibility("已切换为普通提醒");
            }catch(RuntimeException e){toast("设置失败，请重新开启每日提醒");}
            update();
        });
        reminderStatus=paragraph(reminders,"");gap(reminders,10);
        reminderVerifySwitch=settingSwitch(reminderOptions,"待发放的游戏也提醒",14);
        reminderVerifySwitch.setOnCheckedChangeListener((v,on)->{if(!updatingReminder)Reminder.includeVerification(this,on);});
        reminderPermission=button("管理提醒通知",false,this::notificationSettings);full(reminders,reminderPermission);
        reminderSwitch.setOnCheckedChangeListener((v,on)->{if(updatingReminder)return;if(on)requestReminder();else{pendingReminder=false;Reminder.disable(this);update();}});
        divider(reminders);
        interruptionSwitch=settingSwitch(reminders,"任务中断提醒",16);
        interruptionStatus=paragraph(reminders,"");interruptionPermission=button("管理中断通知",false,this::notificationSettings);
        full(reminders,interruptionPermission);interruptionSwitch.setOnCheckedChangeListener((v,on)->{
            if(updatingInterruption)return;if(on)requestInterruption();else{pendingInterruption=false;InterruptionNotice.disable(this);update();}
        });gap(p,14);
        LinearLayout perms=card(p);permissionCard=perms;perms.addView(label("运行权限",17,INK,true));gap(perms,5);
        LinearLayout accessRow=row();permissionA=label("",13,INK,false);accessRow.addView(permissionA,new LinearLayout.LayoutParams(0,-2,1));accessibility=textButton("设置",()->{if(disclosure(()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))))startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));});accessibility.setContentDescription("管理无障碍服务");accessRow.addView(accessibility,new LinearLayout.LayoutParams(dp(72),dp(48)));perms.addView(accessRow);divider(perms);
        LinearLayout overlayRow=row();permissionO=label("",13,INK,false);overlayRow.addView(permissionO,new LinearLayout.LayoutParams(0,-2,1));overlay=textButton("设置",()->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+getPackageName()))));overlay.setContentDescription("管理悬浮窗权限");overlayRow.addView(overlay,new LinearLayout.LayoutParams(dp(72),dp(48)));perms.addView(overlayRow);gap(perms,5);accessHint=paragraph(perms,"");
        full(perms,textButton("打开应用详情",()->openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)));gap(p,16);
        LinearLayout versions=card(p);versions.addView(label("目前支持的官方社区版本",17,INK,true));gap(versions,10);
        for(int i=0;i<Store.COMMUNITIES.length;i++){
            String game=Store.COMMUNITIES[i];LinearLayout item=row();item.setPadding(0,dp(9),0,dp(9));LinearLayout words=column();words.addView(label(Store.communityName(game),14,INK,true));gap(words,6);LinearLayout numbers=row();numbers.setGravity(Gravity.TOP);numbers.addView(label("支持 "+Versions.supportedName(game),12,MUTED,false),new LinearLayout.LayoutParams(0,-2,1));TextView installed=label("",12,MUTED,false);numbers.addView(installed,new LinearLayout.LayoutParams(0,-2,1));installedVersions[i]=installed;words.addView(numbers);item.addView(words,new LinearLayout.LayoutParams(0,-2,1));
            TextView mark=label("!",14,Color.WHITE,true);mark.setGravity(Gravity.CENTER);mark.setIncludeFontPadding(false);mark.setBackground(shape(0xffcf4545,100));mark.setContentDescription(Store.communityName(game)+"安装版本与支持版本不同");item.addView(mark,new LinearLayout.LayoutParams(dp(20),dp(20)));versionMarks[i]=mark;versions.addView(item);
        }
        gap(versions,6);versionNote=paragraph(versions,"");gap(p,16);
        LinearLayout about=card(p);about.addView(label("关于助手",17,INK,true));gap(about,8);paragraph(about,"版本 "+AppVersion.label(this)+" · 本地运行，无广告");gap(about,6);paragraph(about,"作者 · B站「非安态酥梨糖」");gap(about,14);pair(about,textButton("更新日志",this::showReleaseNotes),textButton("使用与隐私",this::showPrivacy));gap(about,16);divider(about);gap(about,16);
        about.addView(label("权限说明",14,INK,true));gap(about,12);
        String[] names={"无障碍","悬浮窗","通知 · 可选","开机恢复","精确提醒 · 可选"};
        String[] explanations={"读取页面、截图和点击，用于签到与核验。","显示当前步骤和停止按钮，支持应用切换。","开启每日提醒或中断提醒时申请，用于发送本地通知。","重启或更新后恢复已开启的提醒，无需额外授权。","精确提醒需要系统允许“闹钟和提醒”。关闭后改用普通提醒，保留原时间和系统授权。"};
        Button[] tags=new Button[names.length];TextView explanation=label("点击权限查看用途",13,MUTED,false);explanation.setLineSpacing(dp(4),1);explanation.setPadding(dp(14),dp(14),dp(14),dp(14));explanation.setBackground(shape(BG,12));explanation.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        for(int i=0;i<tags.length;i++){final int index=i;tags[i]=button(names[i],false,()->{explanation.setText(explanations[index]);explanation.setTextColor(INK);for(int k=0;k<tags.length;k++){boolean active=k==index;tags[k].setSelected(active);tags[k].setTextColor(active?palette.onPrimary:ACCENT);tags[k].setBackground(new RippleDrawable(ColorStateList.valueOf(palette.ripple),shape(active?palette.primary:SOFT,12),null));}});tags[i].setContentDescription("查看"+names[i]+"说明");}
        pair(about,tags[0],tags[1]);gap(about,10);pair(about,tags[2],tags[3]);gap(about,10);full(about,tags[4]);gap(about,12);about.addView(explanation,new LinearLayout.LayoutParams(-1,-2));gap(about,20);divider(about);gap(about,18);
        about.addView(label("数据由你掌握",14,INK,true));gap(about,8);
        paragraph(about,"无需提供密码，不申请通讯录、定位等权限。角色、签到记录、日志和截图保存在本机，不自动上传；仅在你分享时导出。");

    }
    private void showAppearance(){
        if(!editable()||appearanceDialog!=null)return;
        String[] modes={Appearance.SYSTEM,Appearance.LIGHT,Appearance.DARK},names={"跟随系统","浅色","深色"};int selected=java.util.Arrays.asList(modes).indexOf(Appearance.mode(this));
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setTitle("主题外观").setSingleChoiceItems(names,selected,(d,index)->{if(!editable()){d.dismiss();return;}String old=Appearance.mode(this);Appearance.set(this,modes[index]);d.dismiss();if(!old.equals(modes[index])&&palette.dark!=Appearance.dark(this))recreate();else appearanceButton.setText(Appearance.label(this));}).setNegativeButton("取消",null).create();appearanceDialog=dialog;dialog.setOnDismissListener(d->{if(appearanceDialog==dialog)appearanceDialog=null;});dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(shape(SURFACE,22));dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).setTextColor(ACCENT);
    }
    private android.app.AlertDialog updatesDialog;
    private void showReleaseNotes(){
        if(isFinishing()||isDestroyed()||updatesDialog!=null&&updatesDialog.isShowing())return;
        LinearLayout content=column();content.setPadding(dp(22),dp(24),dp(22),dp(18));
        content.addView(label("更新日志",22,INK,true));gap(content,18);
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(true);scroll.setClipToPadding(false);LinearLayout history=column();scroll.addView(history);
        for(int i=0;i<ReleaseNotes.ENTRIES.length;i++){
            String[] entry=ReleaseNotes.ENTRIES[i];if(i>0){gap(history,18);divider(history);gap(history,18);}
            LinearLayout heading=row();heading.addView(label(entry[0],17,INK,true),new LinearLayout.LayoutParams(0,-2,1));
            if(i==0){TextView badge=label("当前版本",11,ACCENT,true);badge.setPadding(dp(8),dp(5),dp(8),dp(5));badge.setBackground(shape(SOFT,8));heading.addView(badge);}history.addView(heading);gap(history,10);
            for(int k=1;k<entry.length;k++){LinearLayout item=row();item.setGravity(Gravity.TOP);TextView dot=label("•",14,ACCENT,true);item.addView(dot,new LinearLayout.LayoutParams(dp(16),-2));TextView text=label(entry[k],13,MUTED,false);text.setLineSpacing(dp(3),1);item.addView(text,new LinearLayout.LayoutParams(0,-2,1));history.addView(item);if(k+1<entry.length)gap(history,7);}
        }
        int height=dp(Math.max(120,Math.min(420,getResources().getDisplayMetrics().heightPixels/getResources().getDisplayMetrics().density-230)));
        content.addView(scroll,new LinearLayout.LayoutParams(-1,height));gap(content,18);
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setView(content).create();updatesDialog=dialog;dialog.setOnDismissListener(v->{if(updatesDialog==dialog)updatesDialog=null;});full(content,button("知道了",true,dialog::dismiss));
        dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(shape(SURFACE,22));
    }
    private void select(int tab){selected=Math.max(0,Math.min(2,tab));for(int i=0;i<3;i++){pages[i].setVisibility(i==selected?View.VISIBLE:View.GONE);if(nav[i]!=null){nav[i].setSelected(i==selected);nav[i].setStateDescription(i==selected?"当前页面":"切换页面");nav[i].setBackground(new RippleDrawable(ColorStateList.valueOf(palette.ripple),shape(i==selected?SOFT:SURFACE,14),shape(SURFACE,14)));navText[i].setTextColor(i==selected?ACCENT:MUTED);navIcon[i].color=i==selected?ACCENT:MUTED;navIcon[i].invalidate();}}if(selected==1&&calendar!=null)calendar.update();}
    private void toast(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
    private void openSettings(String action){
        try{startActivity(new Intent(action,android.net.Uri.parse("package:"+getPackageName())));}
        catch(RuntimeException e){toast("请在系统设置中搜索二游签到助手");}
    }
    private String accessMessage(){
        return CheckinService.accessState(this).equals("已开启，未连接")?"无障碍已开启，等待系统连接":"请先开启运行权限";
    }
    private void notificationSettings(){Intent intent=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());try{startActivity(intent);}catch(Exception e){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}}
    private void requestInterruption(){
        if(Build.VERSION.SDK_INT>=33&&!Reminder.permission(this)){pendingInterruption=true;update();requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},INTERRUPT_NOTIFY_REQUEST);return;}enableInterruption();
    }
    private void enableInterruption(){pendingInterruption=false;try{InterruptionNotice.enable(this);toast("已开启任务中断提醒");}catch(IllegalStateException e){new android.app.AlertDialog.Builder(this).setTitle("需要允许中断提醒通知").setMessage("你可以前往通知设置开启，返回后再启用提醒。").setPositiveButton("通知设置",(d,w)->notificationSettings()).setNegativeButton("暂不开启",null).show();}update();}
    private void requestReminder(){
        if(Build.VERSION.SDK_INT>=33&&!Reminder.permission(this)){pendingReminder=true;update();requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},NOTIFY_REQUEST);return;}
        enableReminder();
    }
    private void enableReminder(){pendingReminder=false;try{Reminder.enable(this);toast("已开启每日 "+Reminder.time(this)+" 提醒");}catch(IllegalStateException e){new android.app.AlertDialog.Builder(this).setTitle("需要允许提醒通知").setMessage("每日提醒需要系统通知权限。你可以前往通知设置开启，返回后再启用提醒。").setPositiveButton("通知设置",(d,w)->notificationSettings()).setNegativeButton("暂不开启",null).show();}catch(Exception e){toast("设置提醒失败，请重试");}update();}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){super.onRequestPermissionsResult(code,permissions,results);if(code==INTERRUPT_NOTIFY_REQUEST){boolean wanted=pendingInterruption;pendingInterruption=false;if(wanted&&results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)enableInterruption();else{toast("未开启任务中断提醒");update();}return;}if(code!=NOTIFY_REQUEST)return;boolean wanted=pendingReminder;pendingReminder=false;if(!wanted){update();return;}if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)enableReminder();else{toast("未开启提醒；你可以稍后在设置中启用");update();}}
    private boolean editable(){return !sharing&&CheckinService.running()==null;}
    private void readRole(String game){
        if(!editable()||!disclosure(()->readRole(game)))return;
        CheckinService service=CheckinService.current;if(service==null||!Settings.canDrawOverlays(this)){toast(accessMessage());showSettings(permissionCard);return;}
        Store.prefs(this).edit().remove(game+"_candidates").remove("role_request").apply();service.readRoles(game);update();
    }
    private void chooseRole(String game){
        if(!editable()||isFinishing()||isDestroyed()||roleDialog!=null&&roleDialog.isShowing())return;
        try{
            org.json.JSONArray data=new org.json.JSONArray(Store.prefs(this).getString(game+"_candidates","[]"));
            if(data.length()==0){toast("未读取到角色，请重试");return;}
            for(int i=0;i<data.length();i++)if(data.getJSONObject(i).optString("name").trim().isEmpty())throw new IllegalArgumentException("角色名为空");
            boolean single=data.length()==1;final int[] chosen={single?0:-1};
            LinearLayout content=column();content.setPadding(dp(22),dp(24),dp(22),dp(20));
            content.addView(label(Store.label(game)+" · 角色绑定",12,ACCENT,true));gap(content,10);
            content.addView(label(single?"确认绑定这个角色？":"选择要绑定的角色",22,INK,true));gap(content,8);
            if(!single)paragraph(content,"点选角色后确认。");gap(content,18);
            ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);LinearLayout list=column();scroll.addView(list);
            LinearLayout[] cards=new LinearLayout[data.length()];RadioButton[] radios=new RadioButton[data.length()];
            for(int i=0;i<data.length();i++){
                final int index=i;JSONObject value=data.getJSONObject(i);LinearLayout card=row();card.setPadding(dp(14),dp(14),dp(14),dp(14));cards[i]=card;
                LinearLayout words=column();TextView name=label(value.optString("name"),18,INK,true);words.addView(name);
                String server=value.optString("server"),uid=value.optString("uid");if(!server.isEmpty()){gap(words,7);words.addView(label(server,13,MUTED,false));}if(!uid.isEmpty()){gap(words,5);words.addView(label("UID "+uid,12,MUTED,false));}
                card.addView(words,new LinearLayout.LayoutParams(0,-2,1));
                if(single){TextView badge=label("官方角色",11,ACCENT,true);badge.setPadding(dp(8),dp(5),dp(8),dp(5));badge.setBackground(shape(SURFACE,8));LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);bp.leftMargin=dp(10);card.addView(badge,bp);}
                else{RadioButton radio=new RadioButton(this);radios[i]=radio;radio.setButtonTintList(ColorStateList.valueOf(ACCENT));radio.setClickable(false);radio.setFocusable(false);radio.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);card.addView(radio,new LinearLayout.LayoutParams(dp(48),dp(48)));}
                LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);if(i>0)cp.topMargin=dp(10);list.addView(card,cp);
            }
            content.addView(scroll,new LinearLayout.LayoutParams(-1,data.length()>2?dp(260):-2));gap(content,20);
            android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setView(content).create();
            roleDialog=dialog;dialog.setOnDismissListener(v->{if(roleDialog==dialog)roleDialog=null;});
            Button confirm=button("确认绑定",true,()->{if(!editable())return;int index=chosen[0];if(index<0||index>=data.length())return;JSONObject value=data.optJSONObject(index);Store.bind(this,game,value.optString("name"),value.optString("server"),value.optString("uid"));dialog.dismiss();toast("已绑定 "+value.optString("name"));update();});
            Button cancel=button("取消",false,dialog::dismiss);pair(content,cancel,confirm);
            Runnable paint=()->{confirm.setEnabled(chosen[0]>=0&&editable());for(int i=0;i<cards.length;i++){boolean picked=chosen[0]==i;GradientDrawable background=shape(picked?SOFT:BG,14);background.setStroke(dp(picked?2:1),picked?ACCENT:LINE);cards[i].setBackground(new RippleDrawable(ColorStateList.valueOf(palette.ripple),background,null));cards[i].setSelected(picked);if(radios[i]!=null)radios[i].setChecked(picked);}};
            for(int i=0;i<cards.length;i++){final int index=i;if(!single){cards[i].setContentDescription(data.getJSONObject(i).optString("name")+"，"+data.getJSONObject(i).optString("server")+"，UID "+data.getJSONObject(i).optString("uid"));cards[i].setOnClickListener(v->{if(!editable())return;chosen[0]=index;paint.run();});}}
            paint.run();dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(shape(SURFACE,22));
        }catch(Exception e){toast("未读取到角色，请重试");}
    }
    private void start(boolean recheck){start(recheck,false,false);}
    private void start(boolean recheck,boolean acknowledged){start(recheck,acknowledged,false);}
    private void start(boolean recheck,boolean acknowledged,boolean continuing){
        if(!editable())return;String[] games=continuing?TaskContinuation.remaining(this):recheck?Store.verificationGames(this):Store.selectedGames(this);
        if(games.length==0){toast(continuing?"没有可继续的游戏，请重新选择后签到":recheck?"所选游戏今日均已确认，无需核验":"请先选择游戏");update();return;}
        if(!disclosure(()->start(recheck,false,continuing)))return;CheckinService service=CheckinService.current;
        if(service==null||!Settings.canDrawOverlays(this)){toast(accessMessage());showSettings(permissionCard);return;}
        for(String game:games)if(Store.kuro(game)&&!Store.prefs(this).getString(game+"_uid","").isEmpty()){new android.app.AlertDialog.Builder(this).setTitle("重新确认 "+Store.label(game)+" 角色").setMessage("库街区不提供角色 UID，请重新读取角色后签到。").setPositiveButton("重新读取",(d,w)->readRole(game)).setNegativeButton("稍后",null).show();return;}
        if(!acknowledged){showStartNotice(recheck,continuing);return;}
        if(continuing)service.resumeRun();else service.startRun(recheck);update();
    }
    private void showStartNotice(boolean recheck){showStartNotice(recheck,false);}
    private void showStartNotice(boolean recheck,boolean continuing){
        if(startDialog!=null||!editable())return;
        LinearLayout content=column();content.setPadding(dp(22),dp(24),dp(22),dp(20));content.addView(label(continuing?"继续剩余签到":recheck?"开始核验":"开始签到",22,INK,true));gap(content,14);
        String[] remaining=continuing?TaskContinuation.remaining(this):new String[0];
        paragraph(content,continuing?"请先处理屏幕上的弹窗。"+(remaining.length>0?"从"+OverlayText.name(remaining[0])+"继续，共 "+remaining.length+" 项。":"")+"已确认及本轮发放中的游戏跳过，已提交的奖励只查记录。":"接下来会切换社区并自动点击，请暂时不要操作手机。");gap(content,10);paragraph(content,"加载慢时可切换网络；有急事请停止。遇到需要确认的提示，处理后返回助手继续。");gap(content,22);
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setView(content).create();startDialog=dialog;dialog.setOnDismissListener(v->{if(startDialog==dialog)startDialog=null;});
        pair(content,button("暂不开始",false,dialog::dismiss),button(continuing?"确认继续":recheck?"开始核验":"开始签到",true,()->{dialog.dismiss();if(resumed&&!isFinishing())start(recheck,true,continuing);}));dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(shape(SURFACE,22));
    }
    private void update(){
        if(run==null)return;CheckinService active=CheckinService.running(),service=CheckinService.current;
        boolean busy=active!=null,ready=service!=null&&Settings.canDrawOverlays(this),enabled=!busy&&!sharing;
        String state=CheckinService.accessState(this);
        readiness.setText(service==null?state.equals("已开启，未连接")?"无障碍已开启，等待连接":state.equals("未开启")&&AccessHealth.recent(this)?"无障碍已断开，查看详情":"无障碍服务"+state:"请开启悬浮窗权限");
        accessHint.setText(AccessHealth.hint(this,state));readyStrip.setVisibility(!ready&&!busy?View.VISIBLE:View.GONE);
        readiness.setTextColor(ready?ACCENT:ORANGE);readyStrip.setBackground(shape(ready?SOFT:palette.warning,14));readinessIcon.type=ready?0:6;readinessIcon.color=ready?ACCENT:ORANGE;readinessIcon.invalidate();
        permissionA.setText("无障碍服务   "+state);permissionO.setText("悬浮窗权限   "+(Settings.canDrawOverlays(this)?"已允许":"未允许"));
        for(Button b:new Button[]{run,verify,diagnostic,share,copy,accessibility,overlay,appearanceButton})b.setEnabled(enabled);
        updatingChoices=true;try{for(int i=0;i<Store.GAMES.length;i++){choices[i].setChecked(Store.selected(this,Store.GAMES[i]));choices[i].setEnabled(enabled);roleButtons[i].setEnabled(enabled);gameRows[i].setEnabled(enabled);gameRows[i].setStateDescription(Store.selected(this,Store.GAMES[i])?"已选":"未选");}}finally{updatingChoices=false;}
        paintSelectionActions(allChoices,Store.GAMES,enabled);for(int i=0;i<Store.COMMUNITIES.length;i++){String[] group=Store.communityGames(Store.COMMUNITIES[i]);paintSelectionActions(communityChoices[i],group,enabled);}
        JSONObject[] installed=new JSONObject[Store.COMMUNITIES.length];for(int i=0;i<installed.length;i++)installed[i]=Versions.info(this,Store.COMMUNITIES[i]);renderCommunityVersions(installed);
        updatingInterruption=true;interruptionSwitch.setChecked(InterruptionNotice.enabled(this));interruptionSwitch.setEnabled(!pendingInterruption);updatingInterruption=false;interruptionStatus.setText(pendingInterruption?"等待通知授权":!InterruptionNotice.enabled(this)?"中断后保存进度，可手动继续":!InterruptionNotice.allowed(this)?"通知被关闭，仍可在首页继续":"已开启 · 需要处理时提醒");interruptionPermission.setVisibility(InterruptionNotice.enabled(this)&&!InterruptionNotice.allowed(this)?View.VISIBLE:View.GONE);
        String reminderLabel=Reminder.enabled(this)?Reminder.time(this):"提醒";
        reminderBadge.setText(reminderLabel);
        reminderShortcut.setContentDescription("每日提醒设置，"+(Reminder.enabled(this)?reminderLabel:"未开启"));
        updatingReminder=true;exactSwitch.setChecked(Reminder.exactPreferred(this)&&Reminder.exactAllowed(this));reminderOptions.setVisibility(Reminder.enabled(this)?View.VISIBLE:View.GONE);reminderVerifySwitch.setChecked(Reminder.includeVerification(this));reminderVerifySwitch.setEnabled(Reminder.enabled(this));reminderSwitch.setChecked(Reminder.enabled(this));reminderSwitch.setEnabled(!pendingReminder);updatingReminder=false;reminderTime.setText("提醒时间   "+Reminder.time(this));boolean blocked=Reminder.enabled(this)&&!Reminder.allowed(this);
        reminderStatus.setText(pendingReminder?"等待通知授权":Reminder.status(this));
        reminderStatus.setTextColor(blocked?ORANGE:MUTED);
        reminderPermission.setVisibility(blocked?View.VISIBLE:View.GONE);
        reminderStatus.setVisibility(pendingReminder||Reminder.enabled(this)&&(blocked||!exactSwitch.isChecked()
                ||Store.prefs(this).contains("reminder_checked")||!Store.prefs(this).getBoolean("reminder_exact",false))?View.VISIBLE:View.GONE);
        reminderTime.setVisibility(Reminder.enabled(this)?View.VISIBLE:View.GONE);
        stop.setVisibility(busy&&active==service?View.VISIBLE:View.GONE);stop.setEnabled(busy&&active==service&&!active.cancelled.get());
        boolean continuable=!busy&&TaskContinuation.remaining(this).length>0;run.setText(busy?"正在执行…":continuable?"继续剩余签到":"一键签到");run.setAlpha(enabled&&Store.selectedGames(this).length>0?1f:.82f);share.setText(sharing?"正在打包…":"分享日志与截图");
        String stage=busy?OverlayText.stage(active.progress):null;heroHint.setText(busy?(stage==null?"正在处理 · 保持解锁":stage):"签到后自动返回助手");
        date.setText(LocalDate.parse(Store.today()).format(DateTimeFormatter.ofPattern("M月d日 · EEEE",Locale.SIMPLIFIED_CHINESE)));
        int completed=0,total=0;String[] games=Store.GAMES;for(int i=0;i<Store.GAMES.length;i++){
            String game=games[i];JSONObject r=Store.result(this,game);boolean current=r.optString("date").equals(Store.today())&&r.optString("role").equals(Store.role(this,game))&&r.optString("identity").equals(Store.identity(this,game));String status=current?r.optString("status"):"";
            boolean success=Store.done(this,game),pending=status.equals("pending")||status.equals("submitted");if(Store.selected(this,game)){total++;if(success)completed++;}
            String bound=Store.role(this,game);roleButtons[i].setText(bound.isEmpty()?"绑定":"更换");
            roleButtons[i].setContentDescription((bound.isEmpty()?"绑定":"更换")+Store.label(game)+"角色");roleLabel[i].setText(bound.isEmpty()?"尚未绑定角色":bound+(Store.prefs(this).getString(game+"_server","").isEmpty()?"":" · "+Store.prefs(this).getString(game+"_server","")));gameState[i].setText(Versions.changed(this,game)?"更新待核验":bound.isEmpty()?"待绑定":success?"已签到":status.equals("pending")?"发放中":status.equals("submitted")?"待核验":status.equals("failed")?"需处理":status.equals("stopped")?"已停止":status.equals("unclaimed")?"待签到":"待检查");
            boolean changed=Versions.changed(this,game);
            boolean problem=current&&(status.equals("failed")||status.equals("stopped"));
            gameState[i].setVisibility(changed||!bound.isEmpty()&&Store.selected(this,game)?View.VISIBLE:View.GONE);
            gameState[i].setTextColor(changed||pending?ORANGE:success?palette.calendarGreen:problem?palette.error:ACCENT);
            String time=r.optString("updated_at");
            if(success&&!changed&&time.length()>=16)gameState[i].setText("已签到  "+time.substring(11,16));
            gameDetail[i].setVisibility(changed||problem&&Store.selected(this,game)?View.VISIBLE:View.GONE);
            gameDetail[i].setText(changed?Versions.hint(this,game):problem?resultHint(status,r.optString("reason")):"");
        }
        if(!busy){String[] remaining=continuable?TaskContinuation.remaining(this):new String[0];heroHint.setText(remaining.length>0?"从"+OverlayText.name(remaining[0])+"继续 · 剩余 "+remaining.length+" 项":dailyHint(this,completed,total));}
        if(enabled&&total==0){run.setEnabled(false);verify.setEnabled(false);heroHint.setText("勾选需要签到的游戏");}
        verify.setEnabled(enabled&&Store.verificationGames(this).length>0);
        updateFeedback(active,completed,total);if(selected==1&&calendar!=null)calendar.update();
        String full=Store.displayLog(this);if(!full.equals(renderedLog)){renderedLog=full;log.setText(full.isEmpty()?"暂无运行记录":full.trim());}
        if(enabled){String request=Store.prefs(this).getString("role_request","");if(!request.isEmpty()){Store.prefs(this).edit().remove("role_request").apply();handler.post(()->chooseRole(request));}}

    }
    static String dailyHint(android.content.Context c,int completed,int total){
        if(total==0)return "勾选需要签到的游戏";
        if(completed==total)return "所选游戏今日已完成";
        boolean attempted=completed>0;int pending=0;
        for(String g:Store.selectedGames(c)){JSONObject r=Store.result(c,g);if(r.optString("date").equals(Store.today())&&r.optString("identity").equals(Store.identity(c,g))){attempted=true;if(!Store.done(c,g)&&(r.optString("status").equals("pending")||r.optString("status").equals("submitted")))pending++;}}
        if(!attempted)return "已选 "+total+" 款游戏 · 完成后返回";
        int remaining=total-completed;
        return pending==remaining?"还有 "+remaining+" 项待确认，可继续核验":"还有 "+remaining+" 项未完成，可继续签到";
    }
    private void renderVersionSupport(boolean[] different){
        boolean mismatch=false;for(int i=0;i<versionMarks.length;i++){versionMarks[i].setVisibility(different[i]?View.VISIBLE:View.INVISIBLE);mismatch|=different[i];}
        versionNote.setText(mismatch?"标有 ! 的社区可能不兼容。卡住或流程错乱时，请分享日志。":"支持版本为本版助手的开发基准。");versionNote.setTextColor(mismatch?palette.error:MUTED);
    }
    private void renderCommunityVersions(JSONObject[] installed){
        boolean[] different=new boolean[installedVersions.length];for(int i=0;i<installedVersions.length;i++){String game=Store.COMMUNITIES[i];installedVersions[i].setText("本机 "+Versions.installedLabel(game,installed[i]));different[i]=Versions.differsFromSupported(game,installed[i]);}renderVersionSupport(different);
    }
    private void updateFeedback(CheckinService active,int completed,int total){
        boolean busy=active!=null;
        TaskFeedback feedback=TaskFeedback.read(this);JSONObject task=Store.lastTask(this);
        if(busy){String mode=task.optString("mode"),step=active.progress;boolean selfCheck=!task.optString("status").equals("running")||step.contains("检查截图")||step.startsWith("自检");outcomeTitle.setText(active.detached?"无障碍断开，正在收尾":selfCheck?"正在自检":mode.equals("roles")?"正在读取角色":mode.equals("verify")?"正在核验":"正在签到");outcomeDetail.setText(completed+" / "+total+" 项已确认 · 完成后会显示结果");outcomeIcon.type=6;outcomeIcon.color=ACCENT;outcome.setBackground(shape(SOFT,20));}
        else if(feedback!=null){outcomeTitle.setText(feedback.title);outcomeDetail.setText(feedback.detail);outcomeIcon.type=feedback.complete?0:6;outcomeIcon.color=feedback.interrupted?palette.error:feedback.complete?ACCENT:ORANGE;outcome.setBackground(shape(feedback.interrupted?palette.errorBg:feedback.complete?SOFT:palette.warning,20));}
        else{boolean all=total>0&&completed==total;outcomeTitle.setText(all?"今日签到已完成":total==0?"选择签到游戏":"今日待签到");outcomeDetail.setText(all?completed+" / "+total+" 项已确认":total==0?"勾选下方游戏后开始":"已确认 "+completed+" / "+total+" 项");outcomeIcon.type=all?0:3;outcomeIcon.color=ACCENT;outcome.setBackground(shape(all?SOFT:SURFACE,20));}
        progressCount.setText(total==0?"今日签到":completed==total?"今日已完成":"已确认  "+completed+" / "+total);
        outcome.setVisibility(busy||feedback!=null?View.VISIBLE:View.GONE);
        outcomeIcon.invalidate();
        String latestLog=Store.displayLog(this);boolean diagnosticLog=latestLog.contains("自检：")||latestLog.contains("自检失败：");
        String mode=task.optString("mode");recordTitle.setText(busy?"任务进行中":mode.equals("diagnostic")?"最近操作 · 兼容性自检":mode.equals("roles")?"最近操作 · 读取角色":feedback==null?"最近运行":(mode.equals("verify")?"核验结果 · ":"签到结果 · ")+feedback.title);
        String at=task.optString("ended_at");recordDetail.setText(mode.equals("diagnostic")?"检查结果见下方运行记录":feedback==null?"日志与截图保存在本机":feedback.detail+(at.length()>=16?" · "+at.substring(11,16):""));
        if(resumed&&!busy&&!sharing&&feedback!=null&&feedback.terminal&&!feedback.key.equals(Store.prefs(this).getString("feedback_seen",""))&&roleDialog==null&&updatesDialog==null&&resultDialog==null&&disclosureDialog==null&&shareConsentDialog==null&&privacyDialog==null&&appearanceDialog==null&&startDialog==null)showTaskResult(feedback);
    }
    private void showTaskResult(TaskFeedback feedback){
        if(isFinishing()||isDestroyed())return;
        LinearLayout content=column();content.setPadding(dp(22),dp(24),dp(22),dp(20));LinearLayout heading=row();Mark icon=new Mark(feedback.complete?0:6,feedback.interrupted?palette.error:feedback.complete?ACCENT:ORANGE);heading.addView(icon,new LinearLayout.LayoutParams(dp(34),dp(34)));TextView title=label(feedback.title,23,INK,true);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-2,1);tp.leftMargin=dp(12);heading.addView(title,tp);content.addView(heading);gap(content,12);paragraph(content,feedback.detail);gap(content,18);
        LinearLayout list=column();list.setPadding(dp(14),dp(8),dp(14),dp(8));list.setBackground(shape(BG,14));
        for(int i=0;i<feedback.games.length;i++){LinearLayout item=row();item.setPadding(0,dp(9),0,dp(9));item.addView(label(OverlayText.name(feedback.games[i]),14,INK,true),new LinearLayout.LayoutParams(0,-2,1));item.addView(label(feedback.states[i],13,feedback.states[i].equals("已确认")?ACCENT:ORANGE,true));list.addView(item);if(!feedback.reasons[i].isEmpty()){TextView reason=label(feedback.reasons[i],12,MUTED,false);reason.setPadding(0,0,0,dp(10));list.addView(reason);}}final int max=dp(Math.max(96,Math.min(240,getResources().getDisplayMetrics().heightPixels/getResources().getDisplayMetrics().density-340)));ScrollView scroll=new ScrollView(this){@Override protected void onMeasure(int width,int height){int size=MeasureSpec.getSize(height);super.onMeasure(width,MeasureSpec.makeMeasureSpec(size>0?Math.min(size,max):max,MeasureSpec.AT_MOST));}};scroll.addView(list);content.addView(scroll,new LinearLayout.LayoutParams(-1,-2));gap(content,20);
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setView(content).create();resultDialog=dialog;dialog.setOnDismissListener(v->{if(resultDialog==dialog)resultDialog=null;});if(feedback.needsAction)pair(content,button("稍后处理",false,dialog::dismiss),button("已处理，继续",true,()->{dialog.dismiss();start(TaskContinuation.verify(this),false,true);}));else full(content,button("知道了",true,dialog::dismiss));
        dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(shape(SURFACE,22));Store.prefs(this).edit().putString("feedback_seen",feedback.key).apply();
        content.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
    }
    private String resultHint(String status,String reason){return TaskFeedback.hint(status,reason);}
    private void copyLogs(){getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("二游签到助手诊断","二游签到助手 "+AppVersion.name(this)+"\nAndroid "+Build.VERSION.RELEASE+" · "+Build.MANUFACTURER+" "+Build.MODEL+"\n"+Store.prefs(this).getString("current_log","暂无运行记录")));toast("已复制运行记录");}
    private boolean disclosure(Runnable proceed){
        if(Store.prefs(this).getBoolean("accessibility_disclosure_v1",false))return true;
        if(disclosureDialog!=null||isFinishing()||isDestroyed())return false;
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setTitle("无障碍功能说明").setMessage("由你点击开始后，读取米游社、库街区和森空岛的签到页面、截图并模拟点击。\n\n角色、签到记录、日志和截图保存在本机；图片中文字在本机识别，仅在你主动分享时导出。登录、验证码和协议确认由你手动处理，任务可随时停止。").setNegativeButton("取消",null).setPositiveButton("了解并继续",(d,w)->{Store.prefs(this).edit().putBoolean("accessibility_disclosure_v1",true).apply();proceed.run();}).create();disclosureDialog=dialog;dialog.setOnDismissListener(v->{if(disclosureDialog==dialog)disclosureDialog=null;});dialog.show();return false;
    }
    private void requestShareLogs(){
        if(sharing||!editable()||shareConsentDialog!=null)return;
        LinearLayout content=column();content.setPadding(dp(22),dp(24),dp(22),dp(12));content.addView(label("分享诊断包",22,INK,true));gap(content,16);
        CheckBox privacy=new CheckBox(this);privacy.setText("去除隐私信息");privacy.setTextSize(15);privacy.setTextColor(INK);privacy.setButtonTintList(ColorStateList.valueOf(ACCENT));privacy.setChecked(false);privacy.setMinHeight(dp(48));content.addView(privacy,new LinearLayout.LayoutParams(-1,-2));gap(content,12);
        TextView notice=paragraph(content,"");notice.setPadding(dp(14),dp(12),dp(14),dp(12));notice.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        Runnable explain=()->{boolean hidden=privacy.isChecked();notice.setText(hidden?"角色与 UID 替换为匿名标签，截图改为页面结构图。保留步骤与错误信息，排查细节会减少。":"原始包包含角色名、UID、页面截图等隐私信息，请仅分享给信任的人。");notice.setTextColor(hidden?ACCENT:palette.error);notice.setBackground(shape(hidden?SOFT:palette.errorBg,12));};privacy.setOnCheckedChangeListener((b,checked)->explain.run());explain.run();gap(content,12);paragraph(content,"仅处理导出副本，本地记录不变。");
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setView(content).setNegativeButton("取消",null).setPositiveButton("继续分享",(d,w)->shareLogs(privacy.isChecked())).create();shareConsentDialog=dialog;dialog.setOnDismissListener(v->{if(shareConsentDialog==dialog)shareConsentDialog=null;});dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(shape(SURFACE,22));
    }
    private void showPrivacy(){
        if(privacyDialog!=null)return;LinearLayout content=column();content.setPadding(dp(22),dp(24),dp(22),dp(20));content.addView(label("使用与隐私",22,INK,true));gap(content,16);ScrollView scroll=new ScrollView(this);LinearLayout text=column();scroll.addView(text);paragraph(text,"二游签到助手是独立工具，与三款官方社区及游戏运营方没有隶属关系。\n\n无障碍用于读取页面、截图和点击；悬浮窗显示步骤与停止按钮。仅在你点击开始后执行；通知误触后有限恢复，锁屏、来电或手动停止时结束。\n\n角色、UID、签到记录、日志和截图保存在本机，图片中文字在本机识别，不接入广告、统计 SDK 或云端识别。没有联网、通讯录、定位、相册或短信权限。\n\n签到日历保留最近 12 个月；保存新结果时清理过期条目。运行记录最多保留 20 次或 7 天；导出的诊断包最多保留 3 份。分享时可选择去除隐私信息；不勾选则导出原始包，含角色、UID 与页面截图。\n\n系统设置中清除应用数据或卸载，可删除本地资料；已经分享的副本需自行删除。登录、验证码和官方协议需要你自行处理。");content.addView(scroll,new LinearLayout.LayoutParams(-1,dp(Math.min(380,Math.max(140,getResources().getDisplayMetrics().heightPixels/getResources().getDisplayMetrics().density-230)))));gap(content,18);android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setView(content).create();privacyDialog=dialog;dialog.setOnDismissListener(v->{if(privacyDialog==dialog)privacyDialog=null;});full(content,button("知道了",true,dialog::dismiss));dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(shape(SURFACE,22));
    }
    private void shareLogs(boolean privacy){
        if(!editable())return;sharing=true;update();
        new Thread(()->{try{java.io.File file=LogArchive.create(this,privacy);handler.post(()->{try{
            if(isFinishing()||isDestroyed())return;
            android.net.Uri uri=new android.net.Uri.Builder().scheme("content").authority(getPackageName()+".logs").appendPath("exports").appendPath(file.getName()).build();
            Intent intent=new Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);intent.setClipData(ClipData.newUri(getContentResolver(),file.getName(),uri));
            Intent chooser=Intent.createChooser(intent,privacy?"分享去隐私诊断包":"分享原始诊断包").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);chooser.setClipData(intent.getClipData());startActivity(chooser);
        }catch(Exception e){toast("无法分享："+e.getMessage());}finally{sharing=false;update();}});
        }catch(Exception e){handler.post(()->{sharing=false;if(!isDestroyed()){update();toast("打包失败："+e.getMessage());}});}},"diagnostic-zip").start();
    }
    @Override protected void onSaveInstanceState(Bundle state){int[] scroll=new int[pages.length];for(int i=0;i<pages.length;i++)scroll[i]=pages[i].getScrollY();state.putIntArray("page_scroll",scroll);state.putInt("page",selected);state.putBoolean("log_expanded",logExpanded);state.putBoolean("pending_reminder",pendingReminder);state.putBoolean("pending_interruption",pendingInterruption);if(calendar!=null)state.putString("calendar_day",calendar.selectedDate);super.onSaveInstanceState(state);}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(intent.getBooleanExtra("from_reminder",false)||intent.getBooleanExtra("from_interruption",false))select(0);}
    @Override protected void onResume(){super.onResume();if(palette!=null&&palette.dark!=Appearance.dark(this)){recreate();return;}resumed=true;Versions.observe(this);
        String state=CheckinService.accessState(this);
        if(!state.equals(Store.prefs(this).getString("access_observed",""))||AccessHealth.recent(this)){
            Store.prefs(this).edit().putString("access_observed",state).apply();
            Store.log(this,"返回助手：无障碍"+state+"，"+AccessHealth.snapshot(this)+"，后台受限="+CheckinService.restricted(this));
        }if(pendingReminder&&Reminder.permission(this))enableReminder();if(pendingInterruption&&Reminder.permission(this))enableInterruption();try{Reminder.sync(this);InterruptionNotice.sync(this);}catch(Exception e){toast("本地提醒未恢复，请检查设置");}handler.removeCallbacks(refresh);handler.post(refresh);}
    @Override protected void onPause(){resumed=false;handler.removeCallbacks(refresh);super.onPause();}
    @Override protected void onDestroy(){handler.removeCallbacks(refresh);if(roleDialog!=null)roleDialog.dismiss();if(updatesDialog!=null)updatesDialog.dismiss();if(resultDialog!=null)resultDialog.dismiss();if(disclosureDialog!=null)disclosureDialog.dismiss();if(shareConsentDialog!=null)shareConsentDialog.dismiss();if(privacyDialog!=null)privacyDialog.dismiss();if(appearanceDialog!=null)appearanceDialog.dismiss();if(startDialog!=null)startDialog.dismiss();super.onDestroy();}
    /** Independent selection target beside the disclosure title. */
    private final class TriChoice extends CheckBox {
        private final ChoiceMark mark=new ChoiceMark();private final String community;
        TriChoice(String community){super(MainActivity.this);this.community=community;setTextSize(12);setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{palette.disabled,MUTED}));setIncludeFontPadding(false);setGravity(Gravity.CENTER_VERTICAL);setMinHeight(dp(48));setMinWidth(dp(48));setPadding(dp(4),0,dp(4),0);setCompoundDrawablePadding(dp(6));setButtonTintList(null);setButtonDrawable(mark);setBackgroundColor(Color.TRANSPARENT);setOnClickListener(v->{toggleSelection(community);update();});}
        @Override public void toggle(){} // Saved game choices are the only state authority.
        void paint(int count,int total,boolean enabled){int state=count==0?0:count==total?2:1;mark.state=state;setChecked(state==2);setEnabled(enabled&&total>0);mark.enabled=isEnabled();mark.invalidateSelf();setText(community==null?"已选 "+count+"/"+total+" 项":count+"/"+total);String scope=community==null?"全部游戏":Store.communityName(community);setContentDescription(scope+"批量选择");setStateDescription((state==1?"部分已选，":"")+"已选 "+count+" 项，共 "+total+" 项，点击"+(state==2?"全不选":"全选"));}
    }
    private final class ChoiceMark extends Drawable {
        int state;boolean enabled=true;final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        @Override public int getIntrinsicWidth(){return dp(22);}@Override public int getIntrinsicHeight(){return dp(22);}
        @Override public void draw(Canvas canvas){Rect b=getBounds();canvas.save();canvas.translate(b.left,b.top);canvas.scale(b.width()/24f,b.height()/24f);int color=enabled?ACCENT:palette.disabled;pen.setColor(color);pen.setStrokeWidth(1.7f);pen.setStyle(state==0?Paint.Style.STROKE:Paint.Style.FILL);canvas.drawRoundRect(3,3,21,21,4,4,pen);if(state>0){pen.setColor(palette.onAccent);pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(2);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);if(state==1)canvas.drawLine(7,12,17,12,pen);else{Path p=new Path();p.moveTo(7,12);p.lineTo(10.5f,15.5f);p.lineTo(17,8.5f);canvas.drawPath(p,pen);}}canvas.restore();}
        @Override public void setAlpha(int alpha){}@Override public void setColorFilter(ColorFilter filter){}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    private final class GameChoiceRow extends LinearLayout {
        final String game;GameChoiceRow(String game){super(MainActivity.this);this.game=game;setGravity(Gravity.CENTER_VERTICAL);setMinimumHeight(dp(48));setBackground(new RippleDrawable(ColorStateList.valueOf(palette.ripple),shape(Color.TRANSPARENT,12),shape(SURFACE,12)));setContentDescription(Store.label(game));setFocusable(true);setScreenReaderFocusable(true);setOnClickListener(v->toggleGame(game));}
        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(info);info.setClassName(CheckBox.class.getName());info.setCheckable(true);info.setChecked(Store.selected(MainActivity.this,game));}
    }
    /** Draw at the geometric center; font baselines differ across system fonts. */
    private final class FoldButton extends Button {
        private boolean expanded=true;private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        FoldButton(){super(MainActivity.this);}
        void setExpanded(boolean value){expanded=value;invalidate();}
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);float x=getWidth()/2f,y=getHeight()/2f,half=dp(7);pen.setColor(getCurrentTextColor());pen.setStrokeWidth(dp(2));pen.setStrokeCap(Paint.Cap.ROUND);canvas.drawLine(x-half,y,x+half,y,pen);if(!expanded)canvas.drawLine(x,y-half,x,y+half,pen);}
    }
    /** Crisp flat icons without downloaded artwork or font-glyph dependencies. */
    private final class Mark extends View {
        int type,color;final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        Mark(int type,int color){super(MainActivity.this);this.type=type;this.color=color;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);canvas.save();float pad=type==1||type==2?getWidth()*.24f:0;canvas.translate(pad,pad);canvas.scale((getWidth()-2*pad)/24f,(getHeight()-2*pad)/24f);pen.setColor(color);pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(1.8f);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);Path path=new Path();
            if(type==0){canvas.drawCircle(12,12,9,pen);path.moveTo(7,12);path.lineTo(10.5f,15.5f);path.lineTo(17,8.5f);}
            else if(type==1){for(int y=6;y<=18;y+=6){path.moveTo(2,y);path.cubicTo(6,y-4,8,y+4,12,y);path.cubicTo(16,y-4,18,y+4,22,y);}}
            else if(type==2){path.moveTo(12,2);path.lineTo(22,7.5f);path.lineTo(22,17);path.lineTo(12,22);path.lineTo(2,17);path.lineTo(2,7.5f);path.close();path.moveTo(2,7.5f);path.lineTo(12,13);path.lineTo(22,7.5f);path.moveTo(12,13);path.lineTo(12,22);}
            else if(type==3){canvas.drawRoundRect(3,4,21,22,3,3,pen);canvas.drawLine(3,9,21,9,pen);canvas.drawLine(8,2,8,6,pen);canvas.drawLine(16,2,16,6,pen);path.moveTo(7,15);path.lineTo(10,18);path.lineTo(17,12);}
            else if(type==4){canvas.drawRoundRect(4,2,20,22,2,2,pen);for(int y=7;y<=17;y+=5){canvas.drawPoint(8,y,pen);canvas.drawLine(11,y,16,y,pen);}}
            else if(type==7){
                path.moveTo(5,10);path.cubicTo(5,-.5f,19,-.5f,19,10);path.lineTo(19,13);
                path.lineTo(21,17);path.lineTo(3,17);path.lineTo(5,13);path.close();
                path.moveTo(10,20);path.quadTo(12,23,14,20);
            }
            else if(type==6){canvas.drawCircle(12,12,9,pen);canvas.drawLine(12,7,12,12,pen);canvas.drawPoint(12,16,pen);}
            else{canvas.drawLine(3,6,21,6,pen);canvas.drawLine(3,12,21,12,pen);canvas.drawLine(3,18,21,18,pen);pen.setStyle(Paint.Style.FILL);canvas.drawCircle(8,6,3,pen);canvas.drawCircle(16,12,3,pen);canvas.drawCircle(10,18,3,pen);}
            canvas.drawPath(path,pen);canvas.restore();
        }
    }
}
