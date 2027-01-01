package com.local.gamecheckin;
import java.util.*;

/** Shared command-label policy. Adapters supply a confirmed, bounded control scope. */
final class TextControls {
    static boolean exact(Frame.Node n,String text){return !n.normalizedText().isEmpty()?n.normalizedText().equals(Frame.norm(text)):n.normalizedDesc().equals(Frame.norm(text));}
    static boolean inside(Frame f,Frame.Node n){return f.visible(n)&&n.rect.left>=0&&n.rect.top>=0&&n.rect.right<=f.width&&n.rect.bottom<=f.height;}
    static String key(Frame.Node n){return n.rect.left+":"+n.rect.top+":"+n.rect.right+":"+n.rect.bottom;}
    static List<Frame.Node> blanks(Frame f,List<Frame.Node> scope){
        Map<String,Frame.Node> unique=new LinkedHashMap<>();for(Frame.Node n:scope)if(inside(f,n)&&n.text.isEmpty()&&n.desc.isEmpty()){
            boolean readable=false;for(Frame.Node child:n.descendants())if(child!=n&&f.visible(child)&&(!child.text.isEmpty()||!child.desc.isEmpty())){readable=true;break;}
            if(!readable)unique.putIfAbsent(key(n),n);
        }return new ArrayList<>(unique.values());
    }
    static Frame.Node find(PhoneDevice d,Frame f,String text,List<Frame.Node> scope,int limit,boolean trim,boolean ocr)throws Exception{
        List<Frame.Node> nativeMatches=new ArrayList<>();for(Frame.Node n:scope)if(inside(f,n)&&exact(n,text))nativeMatches.add(n);
        if(!nativeMatches.isEmpty())return nativeMatches.size()==1?nativeMatches.get(0):null;
        if(!ocr)return null;List<Frame.Node> candidates=blanks(f,scope);
        if(candidates.size()>limit)throw new GameFlow.NavigationNotReady("界面文字候选过多，请分享日志");
        Frame.Node found=null;for(Frame.Node n:candidates)if(d.readText(f,n,text,trim).equals(Frame.norm(text))){if(found!=null)return null;found=n;}
        return found;
    }
    static Frame.Node live(Frame f,String text,List<Frame.Node> scope,Frame.Node before){
        List<Frame.Node> nativeMatches=new ArrayList<>();for(Frame.Node n:scope)if(inside(f,n)&&exact(n,text))nativeMatches.add(n);
        if(!nativeMatches.isEmpty())return nativeMatches.size()==1?nativeMatches.get(0):null;
        Frame.Node found=null;for(Frame.Node n:blanks(f,scope))if(key(n).equals(key(before))){if(found!=null)return null;found=n;}return found;
    }
}
