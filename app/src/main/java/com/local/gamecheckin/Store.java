package com.local.gamecheckin;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.time.LocalDate;
import java.time.ZoneId;

final class Store {
    static volatile java.io.File runLog;
    static void beginRun(java.io.File directory){runLog=new java.io.File(directory,"run.log");}
    static void endRun(){runLog=null;}
    static final String WW="wuthering", PGR="punishing", AK="arknights", EF="endfield", GS="genshin", ZZ="zenless";
    static final String[] GAMES={WW,PGR,AK,EF,GS,ZZ};
    static final String[] COMMUNITIES={GS,WW,AK};
    static boolean kuro(String game){return game.equals(WW)||game.equals(PGR);}
    static String pkg(String game){switch(game){case WW:case PGR:return "com.kurogame.kjq";case AK:case EF:return "com.hypergryph.skland";case GS:case ZZ:return "com.mihoyo.hyperion";default:throw new IllegalArgumentException("Unknown game");}}
    static boolean mihoyo(String game){return game.equals(GS)||game.equals(ZZ);}
    static String communityName(String game){return mihoyo(game)?"米游社":kuro(game)?"库街区":"森空岛";}
    static String[] communityGames(String game){String pkg=pkg(game);return java.util.Arrays.stream(GAMES).filter(g->pkg(g).equals(pkg)).toArray(String[]::new);}
    static boolean officialPackage(String pkg){return "com.kurogame.kjq".equals(pkg)||"com.hypergryph.skland".equals(pkg)||"com.mihoyo.hyperion".equals(pkg);}
    private static final String SELECTION_READY="selection_explicit_v1";
    static synchronized void initializeSelection(Context c){
        SharedPreferences p=prefs(c);if(p.getBoolean(SELECTION_READY,false))return;
        // Older releases supplied WW/AK implicitly. Preserve that choice for
        // existing setups; a fresh install has no role or task history.
        boolean legacy=p.contains("last_task");for(String g:GAMES)legacy|=!p.getString(g+"_role","").isEmpty()||p.contains(g+"_result");
        SharedPreferences.Editor e=p.edit();for(String g:GAMES)if(!p.contains(g+"_selected"))e.putBoolean(g+"_selected",legacy&&(g.equals(WW)||g.equals(AK)));
        e.putBoolean(SELECTION_READY,true).apply();
    }
    static boolean selected(Context c,String game){return prefs(c).getBoolean(game+"_selected",false);}
    static String[] selectedGames(Context c){return java.util.Arrays.stream(COMMUNITIES).flatMap(g->java.util.Arrays.stream(communityGames(g))).filter(g->selected(c,g)).toArray(String[]::new);}
    static String[] verificationGames(Context c){return java.util.Arrays.stream(selectedGames(c)).filter(g->!done(c,g)).toArray(String[]::new);}
    static void resetDisplay(Context c){prefs(c).edit().putString("current_log","").apply();}
    static String displayLog(Context c){if(!prefs(c).contains("current_log")){String latest="";java.io.File[] runs=new java.io.File(c.getFilesDir(),"runs").listFiles();if(runs!=null){java.util.Arrays.sort(runs,java.util.Comparator.comparing(java.io.File::getName).reversed());for(java.io.File run:runs){java.io.File log=new java.io.File(run,"run.log");if(log.isFile())try{latest=new String(java.nio.file.Files.readAllBytes(log.toPath()),java.nio.charset.StandardCharsets.UTF_8);if(latest.length()>60000)latest=latest.substring(latest.length()-60000);break;}catch(Exception ignored){}}}prefs(c).edit().putString("current_log",latest).apply();}return prefs(c).getString("current_log","");}
    static String today(){return LocalDate.now(ZoneId.of("Asia/Shanghai")).toString();}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("checkin",Context.MODE_PRIVATE);}
    static String role(Context c,String game){return prefs(c).getString(game+"_role","");}
    static String identity(Context c,String game){return role(c,game)+"|"+prefs(c).getString(game+"_server","")+"|"+prefs(c).getString(game+"_uid","");}
    static void bind(Context c,String game,String name,String server,String uid){boolean changed=!identity(c,game).equals(name+"|"+server+"|"+uid);SharedPreferences.Editor e=prefs(c).edit().putString(game+"_role",name).putString(game+"_server",server).putString(game+"_uid",uid);if(changed)e.remove(game+"_result");e.apply();}
    static JSONObject result(Context c,String game){try{return new JSONObject(prefs(c).getString(game+"_result","{}"));}catch(Exception e){return new JSONObject();}}
    static JSONObject lastTask(Context c){try{return new JSONObject(prefs(c).getString("last_task","{}"));}catch(Exception e){return new JSONObject();}}
    static void task(Context c,String status,boolean verify,String[] games,String mode){task(c,status,verify,games,mode,null);}
    static void task(Context c,String status,boolean verify,String[] games,String mode,String reason){task(c,status,verify,games,mode,reason,false);}
    static void task(Context c,String status,boolean verify,String[] games,String mode,String reason,boolean needsAction){writeTask(c,status,verify,games,mode,reason,needsAction,false);}
    static boolean startTask(Context c,boolean verify,String[] games,String mode,boolean continuing){return writeTask(c,"running",verify,games,mode,null,false,continuing);}
    private static boolean writeTask(Context c,String status,boolean verify,String[] games,String mode,String reason,boolean needsAction,boolean continuing){
        try{JSONObject r=status.equals("running")?new JSONObject():lastTask(c);
            if(status.equals("running")){
                if(mode==null||mode.equals("checkin")||mode.equals("verify"))CheckinHistory.begin(c,verify&&!continuing?selectedGames(c):games);
                r.put("date",today());r.put("started_at",java.time.ZonedDateTime.now(ZoneId.of("Asia/Shanghai")).toString());r.put("games",new org.json.JSONArray(java.util.Arrays.asList(games)));r.put("bindings",TaskContinuation.bindings(c,games));
            }else r.put("ended_at",java.time.ZonedDateTime.now(ZoneId.of("Asia/Shanghai")).toString());
            r.put("status",status);r.put("mode",mode==null?(verify?"verify":"checkin"):mode);r.put("needs_action",needsAction);
            if(reason!=null){if(reason.isEmpty())r.remove("reason");else r.put("reason",reason);}return prefs(c).edit().putString("last_task",r.toString()).commit();
        }catch(Exception e){return false;}
    }
    static void taskReason(Context c,String reason){try{JSONObject task=lastTask(c);if(reason==null||reason.isEmpty())task.remove("reason");else task.put("reason",reason);prefs(c).edit().putString("last_task",task.toString()).apply();}catch(Exception ignored){}}
    static boolean confirmed(Context c,String game){JSONObject r=result(c,game);return !role(c,game).isEmpty()&&r.optString("date").equals(today())&&r.optString("role").equals(role(c,game))&&r.optString("identity").equals(identity(c,game))&&r.optString("status").equals("success");}
    static boolean done(Context c,String game){return confirmed(c,game)&&Versions.fingerprint(c,game).equals(result(c,game).optString("app_version"));}
    static void save(Context c,String game,String date,String role,String status,String reason,String evidence){
        try{JSONObject r=new JSONObject();r.put("date",date);r.put("updated_at",java.time.ZonedDateTime.now(ZoneId.of("Asia/Shanghai")).toString());r.put("role",role);r.put("identity",identity(c,game));r.put("app_version",Versions.fingerprint(c,game));r.put("status",status);r.put("reason",reason);r.put("evidence",evidence);SharedPreferences.Editor e=prefs(c).edit().putString(game+"_result",r.toString());if(status.equals("success"))e.putString(game+"_verified_version",Versions.fingerprint(c,game));CheckinHistory.publish(c,game,r,e);}catch(Exception ignored){}
    }
    static synchronized void log(Context c,String message){String line=java.time.LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0)+" "+message;String old=prefs(c).getString("log","");String text=old+"\n"+line;if(text.length()>40000)text=text.substring(text.length()-40000);SharedPreferences.Editor edit=prefs(c).edit().putString("log",text);if(runLog!=null){String current=prefs(c).getString("current_log","")+line+"\n";if(current.length()>60000)current=current.substring(current.length()-60000);edit.putString("current_log",current);}edit.apply();java.io.File file=runLog;if(file!=null)try(java.io.FileOutputStream stream=new java.io.FileOutputStream(file,true)){stream.write((line+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));}catch(java.io.IOException ignored){}}
    static String label(String game){switch(game){case WW:return "鸣潮";case PGR:return "战双帕弥什";case AK:return "明日方舟";case EF:return "明日方舟：终末地";case GS:return "原神";case ZZ:return "绝区零";default:throw new IllegalArgumentException(game);}}
    static String glyph(String game){switch(game){case WW:return "鸣";case PGR:return "战";case AK:return "方";case EF:return "终";case GS:return "原";case ZZ:return "绝";default:throw new IllegalArgumentException(game);}}
}
