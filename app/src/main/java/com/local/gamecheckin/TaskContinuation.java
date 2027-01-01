package com.local.gamecheckin;

import android.content.Context;
import org.json.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** User-initiated continuation only. This plan never authorizes a reward click. */
final class TaskContinuation {
    static String binding(Context c,String game){
        try{byte[] bytes=MessageDigest.getInstance("SHA-256").digest(Store.identity(c,game).getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}catch(Exception e){throw new IllegalStateException(e);}
    }
    static JSONObject bindings(Context c,String[] games)throws JSONException{
        JSONObject out=new JSONObject();for(String g:games)out.put(g,binding(c,g));return out;
    }
    static boolean offered(Context c){
        JSONObject task=Store.lastTask(c);String mode=task.optString("mode"),status=task.optString("status");
        return Store.today().equals(task.optString("date"))&&(mode.equals("checkin")||mode.equals("verify"))&&(status.equals("running")||status.equals("stopped")&&task.optBoolean("needs_action"));
    }
    // Official pending receipt is a completed step of this interrupted run.
    // A later explicit verification still includes it; submitted-only is never settled.
    static boolean pendingInRun(Context c,JSONObject task,String game){
        JSONObject result=Store.result(c,game);
        if(!result.optString("status").equals("pending")||!result.optString("date").equals(task.optString("date"))||!result.optString("role").equals(Store.role(c,game))||!result.optString("identity").equals(Store.identity(c,game))||!result.optString("app_version").equals(Versions.fingerprint(c,game)))return false;
        try{
            java.time.Instant updated=java.time.ZonedDateTime.parse(result.optString("updated_at")).toInstant(),started=java.time.ZonedDateTime.parse(task.optString("started_at")).toInstant();
            String ended=task.optString("ended_at");java.time.Instant limit=ended.isEmpty()?java.time.Instant.now():java.time.ZonedDateTime.parse(ended).toInstant();
            return !updated.isBefore(started)&&!updated.isAfter(limit)&&!updated.isAfter(java.time.Instant.now());
        }catch(RuntimeException invalid){return false;}
    }
    static String[] remaining(Context c){
        if(!offered(c))return new String[0];JSONObject task=Store.lastTask(c),bindings=task.optJSONObject("bindings");JSONArray list=task.optJSONArray("games");
        if(bindings==null||list==null)return new String[0];ArrayList<String> remaining=new ArrayList<>();
        for(int i=0;i<Math.min(list.length(),Store.GAMES.length);i++){String g=list.optString(i);if(!Arrays.asList(Store.GAMES).contains(g)||remaining.contains(g)||!Store.selected(c,g)||Store.role(c,g).isEmpty())continue;if(!binding(c,g).equals(bindings.optString(g))||Store.done(c,g)||pendingInRun(c,task,g))continue;remaining.add(g);}
        return remaining.toArray(new String[0]);
    }
    static boolean verify(Context c){return Store.lastTask(c).optString("mode").equals("verify");}
}
