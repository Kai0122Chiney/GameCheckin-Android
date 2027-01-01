package com.local.gamecheckin;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

final class Frame {
    static class Node {
        String text="",desc="",id="";Rect rect=new Rect();boolean clickable,selected;Node parent;List<Node> children=new ArrayList<>();
        String lastText,lastDesc,cleanText,cleanDesc;
        String normalizedText(){if(!Objects.equals(lastText,text)){lastText=text;cleanText=norm(text);}return cleanText==null?"":cleanText;}
        String normalizedDesc(){if(!Objects.equals(lastDesc,desc)){lastDesc=desc;cleanDesc=norm(desc);}return cleanDesc==null?"":cleanDesc;}
        List<Node> descendants(){List<Node> values=new ArrayList<>();appendTo(values);return values;}
        private void appendTo(List<Node> values){values.add(this);for(Node c:children)c.appendTo(values);}
    }
    Node root;List<Node> nodes;Bitmap image,matchImage;String pkg,evidence;int width,height;long observedAt=-1;int windowId=-1;
    void release(){if(matchImage!=null&&matchImage!=image)matchImage.recycle();if(image!=null)image.recycle();image=null;matchImage=null;matches.clear();}
    // Valid only for this immutable screenshot; never shared across pages.
    final Map<String,double[]> matches=new HashMap<>();
    static String norm(String s){if(s==null)return "";StringBuilder out=new StringBuilder(s.length());for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c==' '||c=='\t'||c=='\n'||c=='\u000B'||c=='\f'||c=='\r')continue;out.append(c=='領'?'领':c=='簽'?'签':c);}return out.toString();}
    static Node capture(AccessibilityNodeInfo info,Node parent,int depth,int[] count){
        if(info==null)return null;
        // Truncation could hide a dialog or a second matching button. Reject
        // incomplete trees instead of navigating from a seemingly unique hit.
        if(depth>50||++count[0]>3000)throw new IllegalStateException("页面结构过于复杂，请返回社区首页后重试");
        Node n=new Node();n.parent=parent;boolean password=info.isPassword();CharSequence text=password?null:info.getText(),desc=password?null:info.getContentDescription();String id=info.getViewIdResourceName();
        n.text=password?"[密码输入]":text==null?"":text.toString();n.desc=password?"":desc==null?"":desc.toString();n.id=id==null?"":id;info.getBoundsInScreen(n.rect);n.clickable=info.isClickable()&&info.isEnabled();n.selected=info.isSelected();
        int childCount=info.getChildCount();for(int i=0;i<childCount;i++){AccessibilityNodeInfo child=info.getChild(i);if(child!=null)try{Node c=capture(child,n,depth+1,count);if(c!=null)n.children.add(c);}finally{child.recycle();}}
        return n;
    }
    // Screenshot privacy validation needs text/IDs, not a second navigation tree.
    static Frame safetyFrame(AccessibilityNodeInfo root,int width,int height)throws Exception{
        Frame f=new Frame();f.width=width;f.height=height;f.nodes=new ArrayList<>();safetyNodes(root,f,0);return f;
    }
    private static void safetyNodes(AccessibilityNodeInfo info,Frame f,int depth)throws Exception{
        if(info==null)return;if(depth>50||f.nodes.size()>=3000)throw new Exception("安全检查页面过于复杂，请稍后重试");
        Node n=new Node();boolean password=info.isPassword();CharSequence text=password?null:info.getText(),desc=password?null:info.getContentDescription();
        n.text=password?"[密码输入]":text==null?"":text.toString();n.desc=password?"":desc==null?"":desc.toString();String id=info.getViewIdResourceName();n.id=id==null?"":id;
        String value=n.text;
        if(value.contains("补签")||n.desc.contains("补签")||password||value.equals("[密码输入]")||value.contains("请完成验证")||value.contains("拖动滑块")||value.contains("滑动验证")||value.contains("安全验证")||value.contains("输入验证码")||n.id.equals("com.mihoyo.hyperion:id/mUserDialogOK"))info.getBoundsInScreen(n.rect);
        f.nodes.add(n);int count=info.getChildCount();for(int i=0;i<count;i++){AccessibilityNodeInfo child=info.getChild(i);if(child!=null)try{safetyNodes(child,f,depth+1);}finally{child.recycle();}}
    }
    boolean visible(Node n){return n.rect.width()>0&&n.rect.height()>0&&n.rect.left<width&&n.rect.top<height&&n.rect.right>0&&n.rect.bottom>0;}
    List<Node> find(String text,String id,boolean visible){String wanted=text==null?null:norm(text);List<Node> result=new ArrayList<>();for(Node n:nodes)if((!visible||visible(n))&&(id==null||id.equals(n.id))&&(wanted==null||wanted.equals(n.normalizedText())||wanted.equals(n.normalizedDesc())))result.add(n);return result;}
    boolean has(String text){String wanted=norm(text);for(Node n:nodes)if(n.normalizedText().contains(wanted)||n.normalizedDesc().contains(wanted))return true;return false;}
    boolean login(){return has("手机号登录")||has("验证码登录")||has("登录后继续")||has("立即登录")||has("请输入手机号")||has("请输入验证码")||!find(null,"com.kurogame.kjq:id/et_login_phone_number",false).isEmpty()||!find(null,"com.kurogame.kjq:id/et_login_verification_code",false).isEmpty();}
    private static boolean makeupLabel(String value){
        if(!value.contains("补签"))return false;
        String t=norm(value);
        return t.equals("立即补签")||t.startsWith("确认补签将消耗")||t.startsWith("补签成功")||t.equals("补签奖励");
    }
    boolean manualMakeup(){
        if(pkg!=null&&!pkg.isEmpty()&&!pkg.equals("com.kurogame.kjq"))return false;
        for(Node n:nodes)if(visible(n)&&(makeupLabel(n.text)||makeupLabel(n.desc)))return true;
        return false;
    }
    boolean sensitive(){return manualMakeup()||privatePage();}
    boolean privatePage(){if(login())return true;for(Node n:nodes)if(visible(n)&&(n.text.equals("[密码输入]")||n.text.contains("请完成验证")||n.text.contains("拖动滑块")||n.text.contains("滑动验证")||n.text.contains("安全验证")||n.text.contains("输入验证码")))return true;return false;}
    boolean agreement(){return !find(null,"com.mihoyo.hyperion:id/mUserDialogOK",true).isEmpty()||has("隐私政策")&&has("同意并继续");}
    Node pageBack(String title){
        List<Node> titles=find(title,null,true);titles.removeIf(n->n.rect.width()>width*.8||n.rect.height()>height*.08||n.rect.bottom>height*.22);if(titles.size()!=1)return null;Node label=titles.get(0);double h=label.rect.height();
        Set<Node> found=new LinkedHashSet<>();
        for(Node n:nodes)if(visible(n)&&n.children.isEmpty()&&n.rect.left>=0&&n.rect.right<=width*.22&&n.rect.right<label.rect.left&&n.rect.top>=0&&n.rect.bottom<=height*.22&&n.rect.width()>=h*.45&&n.rect.width()<=h*2&&n.rect.height()>=h*.45&&n.rect.height()<=h*2&&Math.abs(n.rect.top+n.rect.bottom-label.rect.top-label.rect.bottom)<h*.8&&(n.text.isEmpty()||norm(n.text).equals("返回"))&&(n.desc.isEmpty()||norm(n.desc).equals("返回")))found.add(n);
        return found.size()==1?found.iterator().next():null;
    }
    Rect clickRect(Node n){for(Node p=n;p!=null;p=p.parent)if(p.clickable&&p.rect.width()<width*.95&&p.rect.height()<height*.6)return p.rect;return n.rect;}
    boolean targetStillAt(Frame before,Node wanted){
        List<Node> matches=new ArrayList<>();for(Node n:nodes)if(visible(n)&&n.id.equals(wanted.id)&&n.normalizedText().equals(wanted.normalizedText())&&n.normalizedDesc().equals(wanted.normalizedDesc()))matches.add(n);
        return matches.size()==1&&targetStillAt(before,wanted,matches.get(0));
    }
    boolean targetStillAt(Frame before,Node wanted,Node current){
        if(current==null||!visible(current))return false;Rect a=before.clickRect(wanted),b=clickRect(current);
        return Math.abs(a.left-b.left)<=2&&Math.abs(a.top-b.top)<=2&&Math.abs(a.right-b.right)<=2&&Math.abs(a.bottom-b.bottom)<=2;
    }
}
