package com.local.gamecheckin;
import java.time.LocalDate;

/** Shared calendar guard; community adapters still parse their own page format. */
final class RewardDay {
    static int count(String date,int count)throws Exception{LocalDate day=LocalDate.parse(date);if(count<0||count>day.getDayOfMonth())throw new Exception("累计签到天数与当前日期不符");return count;}
    static int next(String date,int count)throws Exception{int next=count(date,count)+1;if(next>LocalDate.parse(date).getDayOfMonth())throw new Exception("尚未查到今日记录，不能领取下一天奖励，请稍后核验");return next;}
}
