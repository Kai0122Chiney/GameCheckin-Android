package com.local.gamecheckin;
import java.time.*;

/** Calendar-based daily time, including local timezone and daylight saving. */
final class ReminderTime {
    static long next(long now,ZoneId zone,int hour,int minute){
        LocalTime time=LocalTime.of(hour,minute);ZonedDateTime current=Instant.ofEpochMilli(now).atZone(zone);
        ZonedDateTime candidate=ZonedDateTime.of(current.toLocalDate(),time,zone);
        if(candidate.toInstant().toEpochMilli()<=now)candidate=ZonedDateTime.of(current.toLocalDate().plusDays(1),time,zone);
        return candidate.toInstant().toEpochMilli();
    }
}
