package com.local.gamecheckin;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Read-only month grid. Day scope is historical, never today's checkbox list. */
final class CalendarPanel extends LinearLayout {
    final Appearance.Palette colors;final LinearLayout grid,details;
    final TextView range,detailTitle,note;final Button previous,next,todayButton;
    final java.util.List<DayCell> days=new ArrayList<>();
    String selectedDate,lastToken="";YearMonth month;CheckinHistory.Snapshot snapshot;
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout column(){LinearLayout v=new LinearLayout(getContext());v.setOrientation(VERTICAL);return v;}
    LinearLayout row(){LinearLayout v=new LinearLayout(getContext());v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    TextView text(String value,int sp,int color,boolean bold){TextView t=new TextView(getContext());t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setIncludeFontPadding(false);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",0));return t;}
    GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    void gap(int height){addView(new View(getContext()),new LayoutParams(1,dp(height)));}
    Button action(String label,String description,Runnable click){Button b=new Button(getContext());b.setText(label);b.setTextSize(13);b.setAllCaps(false);b.setTextColor(colors.accent);b.setGravity(Gravity.CENTER);b.setIncludeFontPadding(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(0,0,0,0);b.setStateListAnimator(null);b.setBackgroundColor(Color.TRANSPARENT);b.setContentDescription(description);b.setOnClickListener(v->click.run());return b;}
    CalendarPanel(Context c,String restored){super(c);setOrientation(VERTICAL);colors=Appearance.palette(c);selectedDate=restored;setPadding(dp(14),dp(12),dp(14),dp(16));setBackground(shape(colors.surface,20));
        LinearLayout header=row();previous=arrow(false);next=arrow(true);header.addView(previous,new LayoutParams(dp(48),dp(48)));range=text("",17,colors.ink,true);range.setTypeface(Typeface.DEFAULT_BOLD);range.setGravity(Gravity.CENTER);range.setAutoSizeTextTypeUniformWithConfiguration(12,17,1,android.util.TypedValue.COMPLEX_UNIT_SP);header.addView(range,new LayoutParams(0,dp(48),1));header.addView(next,new LayoutParams(dp(48),dp(48)));addView(header);
        todayButton=action("今天","回到今天",()->showDay(snapshot.today.toString()));todayButton.setTypeface(Typeface.DEFAULT_BOLD);header.addView(todayButton,new LayoutParams(dp(52),dp(48)));gap(6);
        LinearLayout week=row();week.setBackground(shape(colors.bg,10));for(String day:new String[]{"一","二","三","四","五","六","日"}){TextView t=text(day,12,colors.muted,false);t.setGravity(Gravity.CENTER);week.addView(t,new LayoutParams(0,dp(30),1));}addView(week);
        grid=column();addView(grid,new LayoutParams(-1,-2));gap(12);
        LinearLayout legend=row();legend.addView(legend("已确认","success"),new LayoutParams(0,-2,1));legend.addView(legend("未签到","unknown"),new LayoutParams(0,-2,1));addView(legend);gap(8);
        LinearLayout more=row();more.addView(legend("执行失败","failed"),new LayoutParams(0,-2,1));more.addView(legend("发放/待核验","pending"),new LayoutParams(0,-2,1));addView(more);gap(16);
        View line=new View(c);line.setBackgroundColor(colors.line);addView(line,new LayoutParams(-1,dp(1)));gap(16);
        detailTitle=text("",14,colors.ink,true);detailTitle.setLineSpacing(dp(3),1);addView(detailTitle);gap(6);details=column();addView(details,new LayoutParams(-1,-2));gap(8);note=text("",11,colors.muted,false);note.setLineSpacing(dp(3),1);addView(note);update();
    }
    Button arrow(boolean forward){Button b=new Button(getContext()){
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        @Override protected void onDraw(Canvas canvas){pen.setColor(isEnabled()?colors.ink:colors.line);pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(dp(2));pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);float x=getWidth()/2f,y=getHeight()/2f,dx=dp(4)*(forward?1:-1);Path p=new Path();p.moveTo(x-dx,y-dp(6));p.lineTo(x+dx,y);p.lineTo(x-dx,y+dp(6));canvas.drawPath(p,pen);}
    };b.setBackgroundColor(Color.TRANSPARENT);b.setStateListAnimator(null);b.setPadding(0,0,0,0);b.setContentDescription(forward?"下个月":"上个月");b.setOnClickListener(v->move(forward?1:-1));return b;}
    void update(){CheckinHistory.Snapshot value=CheckinHistory.read(getContext());if(value.token.equals(lastToken))return;
        boolean following=snapshot!=null&&selectedDate!=null&&selectedDate.equals(snapshot.today.toString())&&!snapshot.today.equals(value.today);
        if(selectedDate==null||following||!CheckinHistory.recent(selectedDate,value.today))selectedDate=value.today.toString();snapshot=value;lastToken=value.token;month=YearMonth.from(LocalDate.parse(selectedDate));paint();
    }
    void move(int delta){update();YearMonth target=month.plusMonths(delta);if(target.isBefore(YearMonth.from(CheckinHistory.first(snapshot.today)))||target.isAfter(YearMonth.from(snapshot.today)))return;showDay(target.equals(YearMonth.from(snapshot.today))?snapshot.today.toString():target.atDay(1).toString());}
    void showDay(String date){update();if(!CheckinHistory.recent(date,snapshot.today))return;selectedDate=date;month=YearMonth.from(LocalDate.parse(date));paint();}
    int toneColor(String tone){return tone.equals("success")?colors.calendarGreen:tone.equals("failed")?colors.calendarRed:tone.equals("pending")?colors.calendarYellow:colors.calendarGray;}
    void dot(Canvas canvas,Paint pen,float x,float y,float radius,String tone){pen.setColor(toneColor(tone));pen.setStyle(tone.equals("unknown")?Paint.Style.STROKE:Paint.Style.FILL);pen.setStrokeWidth(dp(1));canvas.drawCircle(x,y,radius,pen);if(tone.equals("pending")&&!colors.dark){pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(Math.max(1,dp(.5f)));pen.setColor(0xff8c7900);canvas.drawCircle(x,y,radius,pen);}pen.setStyle(Paint.Style.FILL);}
    LinearLayout legend(String name,String tone){LinearLayout item=row();View mark=new View(getContext()){final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);@Override protected void onDraw(Canvas c){dot(c,pen,getWidth()/2f,getHeight()/2f,dp(3.5f),tone);}};mark.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);item.addView(mark,new LayoutParams(dp(12),dp(16)));TextView label=text(name,11,colors.muted,false);LayoutParams lp=new LayoutParams(0,-2,1);lp.leftMargin=dp(4);item.addView(label,lp);return item;}
    void paint(){
        range.setText(month.getYear()+"年"+month.getMonthValue()+"月");previous.setEnabled(month.isAfter(YearMonth.from(CheckinHistory.first(snapshot.today))));next.setEnabled(month.isBefore(YearMonth.from(snapshot.today)));previous.invalidate();next.invalidate();grid.removeAllViews();days.clear();
        int offset=month.atDay(1).getDayOfWeek().getValue()-1,slots=((offset+month.lengthOfMonth()+6)/7)*7;LinearLayout week=null;
        for(int i=0;i<slots;i++){if(i%7==0){week=row();grid.addView(week,new LayoutParams(-1,-2));}int day=i-offset+1;
            if(day<1||day>month.lengthOfMonth()){week.addView(new View(getContext()),new LayoutParams(0,dp(56),1));continue;}
            DayCell cell=new DayCell(month.atDay(day));days.add(cell);week.addView(cell,new LayoutParams(0,dp(56),1));
        }
        detailTitle.setText(LocalDate.parse(selectedDate).format(DateTimeFormatter.ofPattern("M月d日"))+" · "+snapshot.summary(selectedDate));details.removeAllViews();
        java.util.List<String> selected=snapshot.games(selectedDate);if(selected.isEmpty()){TextView empty=text("这一天没有本地签到记录",13,colors.muted,false);empty.setPadding(0,dp(12),0,dp(8));details.addView(empty);}
        for(String game:selected){String state=snapshot.state(selectedDate,game);LinearLayout row=row();row.setTag("calendar-game-"+game);row.setMinimumHeight(dp(52));row.setPadding(0,dp(7),0,dp(7));TextView icon=text(Store.glyph(game),17,colors.glyph(game,false),true);icon.setGravity(Gravity.CENTER);icon.setBackground(shape(colors.glyph(game,true),10));row.addView(icon,new LayoutParams(dp(32),dp(32)));TextView name=text(OverlayText.name(game),14,colors.ink,true);LayoutParams np=new LayoutParams(0,-2,1);np.leftMargin=dp(9);np.rightMargin=dp(6);row.addView(name,np);
            boolean done=state.equals("success"),pending=state.equals("pending")||state.equals("submitted"),failed=state.equals("failed");TextView status=text(CheckinHistory.label(state),12,done?(colors.dark?0xff73dfad:0xff086e4a):pending?(colors.dark?colors.calendarYellow:0xff795f00):failed?colors.calendarRed:colors.muted,false);status.setTag("calendar-status-"+game);status.setPadding(dp(8),dp(6),dp(8),dp(6));status.setBackground(shape(done?(colors.dark?0xff163d36:0xffdef6ec):pending?colors.warning:failed?colors.errorBg:colors.bg,9));row.addView(status);row.setContentDescription(Store.label(game)+"，"+CheckinHistory.label(state));details.addView(row);
        }
        note.setText(selected.isEmpty()?"未记录不代表未签到":"旧记录仅列已有结果，未保留当日选择范围");note.setVisibility(!selected.isEmpty()&&snapshot.scoped(selectedDate)?GONE:VISIBLE);
    }
    String toneLabel(String date){java.util.List<String> labels=new ArrayList<>();for(String tone:snapshot.tones(date))labels.add(tone.equals("failed")?"执行失败":tone.equals("pending")?"发放中或待核验":tone.equals("success")?"已确认":"未签到或无记录");return String.join("、",labels);}
    final class DayCell extends View {
        final LocalDate date;final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        DayCell(LocalDate date){super(CalendarPanel.this.getContext());this.date=date;String value=date.toString();boolean future=date.isAfter(snapshot.today);setTag("calendar-day-"+value);setEnabled(!future);setClickable(!future);setFocusable(!future);setSelected(value.equals(selectedDate));setContentDescription(date.format(DateTimeFormatter.ofPattern("M月d日 EEEE",Locale.SIMPLIFIED_CHINESE))+"，"+(future?"尚未到来":snapshot.summary(value)+"，"+toneLabel(value)));setStateDescription(isSelected()?"已选日期":"点击查看当天记录");setOnClickListener(v->showDay(value));}
        @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);float x=getWidth()/2f,y=getHeight()/2f-dp(5),r=Math.min(getWidth()/2f-dp(2),dp(19));boolean today=date.equals(snapshot.today);pen.setStyle(Paint.Style.FILL);if(isSelected()){pen.setColor(colors.primary);canvas.drawCircle(x,y,r,pen);}if(today){pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(dp(1));pen.setColor(colors.accent);canvas.drawCircle(x,y,r,pen);pen.setStyle(Paint.Style.FILL);}
            pen.setColor(!isEnabled()?colors.disabled:isSelected()?colors.onPrimary:today?colors.accent:colors.ink);pen.setTypeface(Typeface.create("sans-serif-medium",0));pen.setTextAlign(Paint.Align.CENTER);pen.setTextSize(Math.min(16*getResources().getDisplayMetrics().scaledDensity,dp(20)));canvas.drawText(String.valueOf(date.getDayOfMonth()),x,y-(pen.ascent()+pen.descent())/2,pen);
            if(!date.isAfter(snapshot.today)){java.util.List<String> tones=snapshot.tones(date.toString());for(int i=0;i<tones.size();i++){dot(canvas,pen,x+(i-(tones.size()-1)/2f)*dp(7),getHeight()-dp(7),dp(2.3f),tones.get(i));}}
        }
    }
}
