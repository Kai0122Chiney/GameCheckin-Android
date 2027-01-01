"""Calendar regressions and shipped permission boundary, without Android stand-ins."""
from pathlib import Path
import subprocess,shutil,xml.etree.ElementTree as ET
project=Path(__file__).resolve().parents[1];root=project;base=root/'build/reminder-time-tests';base.mkdir(exist_ok=True)
src=base/'com/local/gamecheckin';src.mkdir(parents=True,exist_ok=True)
shutil.copyfile(project/'app/src/main/java/com/local/gamecheckin/ReminderTime.java',src/'ReminderTime.java')
(src/'ReminderTimeTests.java').write_text('''package com.local.gamecheckin;
import java.time.*;
public class ReminderTimeTests {
 static int passed;static void check(String name,String now,String zone,int h,int m,String expected){long actual=ReminderTime.next(Instant.parse(now).toEpochMilli(),ZoneId.of(zone),h,m);if(actual!=Instant.parse(expected).toEpochMilli())throw new AssertionError(name+" "+Instant.ofEpochMilli(actual));passed++;System.out.println("PASS "+name);}
 public static void main(String[] args){
 check("before time is today","2026-10-07T12:29:59Z","Asia/Shanghai",20,30,"2026-10-07T12:30:00Z");
 check("exact boundary is next day","2026-10-07T12:30:00Z","Asia/Shanghai",20,30,"2026-10-08T12:30:00Z");
 check("past time is next day","2026-10-07T13:00:00Z","Asia/Shanghai",20,30,"2026-10-08T12:30:00Z");
 check("midnight crosses year","2026-12-31T15:59:59Z","Asia/Shanghai",0,0,"2026-12-31T16:00:00Z");
 check("leap calendar","2028-02-28T13:00:00Z","Asia/Shanghai",20,30,"2028-02-29T12:30:00Z");
 check("DST gap advances to valid local time","2026-03-08T06:00:00Z","America/New_York",2,30,"2026-03-08T07:30:00Z");
 check("DST overlap does not repeat daily alarm","2026-11-01T05:45:00Z","America/New_York",1,30,"2026-11-02T06:30:00Z");
 check("device timezone used","2026-10-07T12:29:59Z","America/New_York",20,30,"2026-10-08T00:30:00Z");
 try{ReminderTime.next(0,ZoneId.of("UTC"),24,0);throw new AssertionError("invalid hour");}catch(DateTimeException expected){passed++;}
 System.out.println(passed+" calendar checks passed");
 }
}''',encoding='utf-8')
jdk=Path(shutil.which('javac')).parent
subprocess.run([str(jdk/'javac'),'-encoding','UTF-8','-d',str(base),*map(str,src.glob('*.java'))],check=True)
subprocess.run([str(jdk/'java'),'-Dfile.encoding=UTF-8','-cp',str(base),'com.local.gamecheckin.ReminderTimeTests'],check=True)
manifest=ET.parse(project/'app/src/main/AndroidManifest.xml');ns='{http://schemas.android.com/apk/res/android}'
assert {p.get(ns+'name') for p in manifest.findall('uses-permission')}=={'android.permission.SYSTEM_ALERT_WINDOW','android.permission.POST_NOTIFICATIONS','android.permission.RECEIVE_BOOT_COMPLETED','android.permission.SCHEDULE_EXACT_ALARM'}
print('PASS manifest has only overlay, optional notifications, boot and user-controlled exact alarms; no network or shared storage')
