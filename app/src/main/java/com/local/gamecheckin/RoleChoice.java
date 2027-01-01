package com.local.gamecheckin;
import java.util.*;

/** Read only explicitly labelled role rows; never infer a name from a post. */
final class RoleChoice {
    final String name,server,uid;final Frame.Node node;
    RoleChoice(String name,String server,String uid,Frame.Node node){this.name=name;this.server=server;this.uid=uid;this.node=node;}
    String key(){return name+"|"+server+"|"+uid;}
    String display(){return name+(server.isEmpty()?"":" · "+server)+(uid.isEmpty()?"":" · UID "+uid);}
    static boolean panel(Frame f){return f.has("选择角色")||f.has("绑定其他角色")&&f.has("玩家UID：")&&f.find("确定",null,true).size()==1;}
    static List<RoleChoice> read(Frame f,boolean kuro){
        LinkedHashMap<String,RoleChoice> out=new LinkedHashMap<>();if(!panel(f))return new ArrayList<>();
        if(kuro){List<RoleChoice> choices=new ArrayList<>();Set<String> seen=new HashSet<>();for(Frame.Node n:f.find(null,"com.kurogame.kjq:id/tv_server_name",true)){String server="";if(n.parent!=null)for(Frame.Node c:n.parent.descendants())if(c.id.equals("com.kurogame.kjq:id/desc"))server=c.text;RoleChoice r=new RoleChoice(n.text,server,"",n);String row=r.key()+"|"+n.rect.left+":"+n.rect.top+":"+n.rect.right+":"+n.rect.bottom;if(!r.name.isEmpty()&&seen.add(row))choices.add(r);}return choices;}
        else{for(Frame.Node marker:f.nodes){if(!Frame.norm(marker.text).startsWith("角色区服：")||!f.visible(marker)||marker.parent==null)continue;
            if(!Frame.norm(marker.text).equals("角色区服：")){Frame.Node row=marker.parent;String name="",uid="",server=marker.text.substring(marker.text.indexOf('：')+1);for(Frame.Node n:row.children){if(n.text.startsWith("玩家UID："))uid=n.text.substring(n.text.indexOf('：')+1);else if(n!=marker&&!n.text.isEmpty())name=n.text;}if(!name.isEmpty()&&uid.matches("[0-9]{5,}")){RoleChoice r=new RoleChoice(name,server,uid,row);out.put(r.key(),r);}continue;}
            Frame.Node row=marker.parent.parent;if(row==null)continue;String name="",server="",uid="";for(Frame.Node n:marker.parent.children)if(n!=marker&&!n.text.isEmpty())server=n.text;
            for(Frame.Node n:row.children)if(!n.text.isEmpty()&&!n.text.equals("角色区服：")&&!n.text.startsWith("玩家UID"))name=n.text;
            for(Frame.Node n:row.descendants())if(n.text.matches("[0-9]{5,}"))uid=n.text;
            if(!name.isEmpty()&&!server.isEmpty()&&!uid.isEmpty()){RoleChoice r=new RoleChoice(name,server,uid,row);out.put(r.key(),r);}
        }}return new ArrayList<>(out.values());
    }
    static RoleChoice match(List<RoleChoice> values,String name,String server,String uid)throws Exception{
        List<RoleChoice> found=new ArrayList<>();for(RoleChoice r:values)if(r.name.equals(name)&&(server.isEmpty()||server.equals(r.server))&&(uid.isEmpty()||uid.equals(r.uid)))found.add(r);
        if(found.size()!=1)throw new Exception("绑定角色不存在或有同名角色，请在首页重新读取并选择角色");return found.get(0);
    }
}
