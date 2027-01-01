package com.local.gamecheckin;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Monthly display journal. Never used to authorize, skip, or repeat a claim. */
final class CheckinHistory {
    static final String KEY="checkin_history_v1",SEEDED="checkin_history_seeded_v1";
    static final String SCOPE="checkin_history_scope_v1";
    static final int LIMIT=4096,MAX_RAW=1500000;
    static boolean game(String value){return Arrays.asList(Store.GAMES).contains(value);}
    static int strength(String status){switch(status){case "success":return 5;case "pending":return 4;case "submitted":return 3;case "unclaimed":return 2;case "failed":case "stopped":return 1;default:return 0;}}
    static LocalDate day(String value){try{LocalDate d=LocalDate.parse(value);return d.toString().equals(value)?d:null;}catch(Exception e){return null;}}
    static LocalDate first(LocalDate today){return today.withDayOfMonth(1).minusMonths(11);}
    static boolean recent(String value,LocalDate today){LocalDate d=day(value);return d!=null&&!d.isAfter(today)&&!d.isBefore(first(today));}
    static String hash(String identity){try{byte[] bytes=MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}catch(Exception e){throw new IllegalStateException(e);}}
    static String raw(Context c){return raw(c,KEY);}
    static String raw(Context c,String key){Object value=Store.prefs(c).getAll().get(key);return value instanceof String&&((String)value).length()<=MAX_RAW?(String)value:"[]";}
    static boolean valid(JSONObject row,LocalDate today){return row!=null&&game(row.optString("game"))&&row.optString("identity").matches("[a-f0-9]{64}")&&recent(row.optString("date"),today)&&strength(row.optString("status"))>0;}
    static long at(JSONObject row){try{return ZonedDateTime.parse(row.optString("updated_at")).toInstant().toEpochMilli();}catch(Exception e){return Long.MIN_VALUE;}}
    static String key(JSONObject row){return row.optString("game")+"|"+row.optString("identity")+"|"+row.optString("date");}
    static void merge(Map<String,JSONObject> rows,JSONObject row){String key=key(row);JSONObject old=rows.get(key);if(old==null||strength(row.optString("status"))>strength(old.optString("status"))||strength(row.optString("status"))==strength(old.optString("status"))&&at(row)>=at(old))rows.put(key,row);}
    static Map<String,JSONObject> load(String raw,LocalDate today){Map<String,JSONObject> rows=new HashMap<>();try{JSONArray data=new JSONArray(raw);for(int i=0;i<Math.min(data.length(),4096);i++){JSONObject row=data.optJSONObject(i);if(valid(row,today))merge(rows,row);}}catch(Exception ignored){}return rows;}
    static String encode(Map<String,JSONObject> rows){List<JSONObject> sorted=new ArrayList<>(rows.values());sorted.sort((a,b)->{int date=b.optString("date").compareTo(a.optString("date"));if(date!=0)return date;int time=Long.compare(at(b),at(a));return time!=0?time:key(a).compareTo(key(b));});JSONArray data=new JSONArray();for(int i=0;i<Math.min(sorted.size(),LIMIT);i++)data.put(sorted.get(i));return data.toString();}
    static JSONObject entry(Context c,String game,JSONObject result,LocalDate today)throws Exception{
        String identity=Store.identity(c,game),role=Store.role(c,game);if(role.isEmpty()||!role.equals(result.optString("role"))||!identity.equals(result.optString("identity"))||!recent(result.optString("date"),today)||strength(result.optString("status"))==0)return null;
        JSONObject row=new JSONObject();row.put("game",game);row.put("identity",hash(identity));row.put("date",result.optString("date"));row.put("status",result.optString("status"));row.put("updated_at",result.optString("updated_at"));return row;
    }
    // Apply the original result editor even when optional history cannot be read.
    static synchronized void publish(Context c,String game,JSONObject result,SharedPreferences.Editor editor){
        try{LocalDate today=LocalDate.parse(Store.today());Map<String,JSONObject> rows=load(raw(c),today);JSONObject row=entry(c,game,result,today);if(row!=null)merge(rows,row);editor.putString(KEY,encode(rows));}catch(Exception ignored){}
        editor.apply();
    }
    // Official delivery evidence upgrades existing calendar entries only.
    static synchronized List<String> confirmIssued(Context c,String game,String identity,String runDate,Set<String> issued){
        List<String> updated=new ArrayList<>();
        if(!Store.kuro(game)||issued.isEmpty()||Store.role(c,game).isEmpty()||!Store.today().equals(runDate)
                ||!Store.identity(c,game).equals(identity))return updated;
        try{
            LocalDate today=LocalDate.parse(runDate);
            Map<String,JSONObject> rows=load(raw(c),today);
            String prefix=game+"|"+hash(identity)+"|";
            String at=ZonedDateTime.now(ZoneId.of("Asia/Shanghai")).toString();
            for(String date:issued){
                if(date.compareTo(runDate)>=0)continue;
                JSONObject row=rows.get(prefix+date);
                if(row==null||!row.optString("status").equals("pending"))continue;
                row.put("status","success").put("updated_at",at);
                updated.add(date);
            }
            if(!updated.isEmpty())Store.prefs(c).edit().putString(KEY,encode(rows)).apply();
        }catch(Exception ignored){updated.clear();}
        return updated;
    }
    static synchronized void seed(Context c){
        if(Boolean.TRUE.equals(Store.prefs(c).getAll().get(SEEDED)))return;
        try{LocalDate today=LocalDate.parse(Store.today());Map<String,JSONObject> rows=load(raw(c),today);for(String g:Store.GAMES){JSONObject row=entry(c,g,Store.result(c,g),today);if(row!=null)merge(rows,row);}Store.prefs(c).edit().putString(KEY,encode(rows)).putBoolean(SEEDED,true).apply();}catch(Exception ignored){}
    }
    // Accumulate games actually included today. A retry/partial verification must
    // not shrink the day's scope. Role discovery and diagnostics never add scope.
    static synchronized void begin(Context c,String[] games){try{
        LocalDate today=LocalDate.parse(Store.today());Map<String,JSONObject> rows=scope(raw(c,SCOPE),today);
        for(String g:games)if(game(g)){JSONObject row=new JSONObject();row.put("game",g);row.put("identity",hash(Store.identity(c,g)));row.put("date",today.toString());rows.put(key(row),row);}
        Store.prefs(c).edit().putString(SCOPE,encode(rows)).apply();
    }catch(Exception ignored){}}
    static Map<String,JSONObject> scope(String raw,LocalDate today){Map<String,JSONObject> rows=new HashMap<>();try{JSONArray data=new JSONArray(raw);for(int i=0;i<Math.min(data.length(),8192);i++){JSONObject row=data.optJSONObject(i);if(row!=null&&game(row.optString("game"))&&row.optString("identity").matches("[a-f0-9]{64}")&&recent(row.optString("date"),today))rows.put(key(row),row);}}catch(Exception ignored){}return rows;}
    static final class Snapshot {
        final LocalDate today;final String token;final List<String> games;final Map<String,String> states;final Map<String,List<String>> scopes;
        Snapshot(LocalDate today,String token,List<String> games,Map<String,String> states,Map<String,List<String>> scopes){this.today=today;this.token=token;this.games=Collections.unmodifiableList(games);this.states=Collections.unmodifiableMap(states);this.scopes=Collections.unmodifiableMap(scopes);}
        String state(String date,String game){return states.getOrDefault(date+"|"+game,"unknown");}
        List<String> games(String date){List<String> out=new ArrayList<>();for(String g:Store.GAMES)if(scopes.getOrDefault(date,Collections.emptyList()).contains(g)||states.containsKey(date+"|"+g))out.add(g);return out;}
        boolean scoped(String date){return scopes.containsKey(date);}
        int confirmed(String date){int count=0;for(String g:games(date))if(state(date,g).equals("success"))count++;return count;}
        boolean recorded(String date){for(String g:games)if(!state(date,g).equals("unknown"))return true;return false;}
        String tone(String date){List<String> selected=games(date);if(selected.isEmpty())return "none";boolean pending=false,failed=false;for(String g:selected){String s=state(date,g);failed|=s.equals("failed");pending|=s.equals("pending")||s.equals("submitted");}return failed?"failed":pending?"pending":confirmed(date)==selected.size()?"success":"unknown";}
        List<String> tones(String date){List<String> selected=games(date);Set<String> present=new HashSet<>();for(String g:selected){String s=state(date,g);present.add(s.equals("success")?"success":s.equals("failed")?"failed":s.equals("pending")||s.equals("submitted")?"pending":"unknown");}if(present.isEmpty())present.add("unknown");List<String> out=new ArrayList<>();for(String tone:Arrays.asList("success","failed","pending","unknown"))if(present.contains(tone))out.add(tone);return out;}
        String summary(String date){int total=games(date).size();return total==0?"暂无记录":"已确认 "+confirmed(date)+" / "+total+" 项";}
    }
    static Snapshot read(Context c){seed(c);return read(c,LocalDate.parse(Store.today()));}
    static Snapshot read(Context c,LocalDate today){String raw=raw(c),selection=raw(c,SCOPE);Map<String,JSONObject> data=load(raw,today),scope=scope(selection,today);List<String> games=new ArrayList<>();Map<String,String> states=new HashMap<>();Map<String,List<String>> scopes=new HashMap<>();StringBuilder token=new StringBuilder(today.toString()).append('|').append(raw).append('|').append(selection);
        for(String g:Store.GAMES){String identity=hash(Store.identity(c,g));boolean bound=!Store.role(c,g).isEmpty();token.append('|').append(g).append(':').append(bound).append(':').append(identity);if(bound)games.add(g);
            for(JSONObject row:scope.values())if(row.optString("game").equals(g)&&row.optString("identity").equals(identity))scopes.computeIfAbsent(row.optString("date"),k->new ArrayList<>()).add(g);
            if(bound)for(JSONObject row:data.values())if(row.optString("game").equals(g)&&row.optString("identity").equals(identity))states.put(row.optString("date")+"|"+g,row.optString("status"));
        }
        return new Snapshot(today,token.toString(),games,states,scopes);
    }
    static String label(String status){switch(status){case "success":return "已确认";case "pending":return "发放中";case "submitted":return "待核验";case "unclaimed":return "未领取";case "failed":return "未完成";case "stopped":return "已停止";default:return "无记录";}}
    static JSONArray export(Context c)throws Exception{Snapshot snapshot=read(c,LocalDate.parse(Store.today()));JSONArray days=new JSONArray();for(LocalDate d=first(snapshot.today);!d.isAfter(snapshot.today);d=d.plusDays(1)){String date=d.toString();if(snapshot.games(date).isEmpty())continue;JSONObject day=new JSONObject();day.put("date",date);JSONArray games=new JSONArray();for(String g:snapshot.games(date)){JSONObject row=new JSONObject();row.put("game",g);row.put("status",snapshot.state(date,g));games.put(row);}day.put("games",games);days.put(day);}return days;}
}
