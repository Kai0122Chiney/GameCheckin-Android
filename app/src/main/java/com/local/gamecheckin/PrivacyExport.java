package com.local.gamecheckin;

import android.graphics.*;
import org.json.*;
import org.w3c.dom.*;
import javax.xml.parsers.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** Export-only transformation. Never reads original image pixels or modifies runs. */
final class PrivacyExport implements DiagnosticZip.ExportFilter {
    private static final int TEXT_LIMIT=4*1024*1024;
    private final Map<String,String> identities=new LinkedHashMap<>(),unknown=new LinkedHashMap<>();
    private final Map<String,Integer> filenames=new LinkedHashMap<>();
    private static final String GAME="(?:wuthering|punishing|arknights|endfield|genshin|zenless)",PHASE="(?:navigate|home|roles|role-selected|identity-stable|role-stable|role-loading|prompt-closed|update-closed|manual-wait|web-controls|record|record-locate|record-stable|record-loading|record-closed|record-top|leaving-game|monthly|reward|claim-stable|success-closed|claim-response|visual-target|visual-check|visual-reminder-closed|visual-update-closed|after-claim-wait-[0-9]{1,3})";
    private final Map<String,Integer> sequence=new HashMap<>();
    private Pattern identifierPattern;private int identifierCount=-1;
    private final List<String> phrases=new ArrayList<>();
    private final Set<String> fields=new HashSet<>(Arrays.asList("checkin_calendar","version","generated_at","manufacturer","model","android","sdk","device_timezone","density","font_scale","overlay_permission","accessibility_connected","last_task","needs_action","interruption_notice","reminder_enabled","reminder_verify","reminder_time","notifications_allowed","reminder_next","access_state","access_switch","access_listed","access_drop_at","access_duration_ms","access_connected_ms","access_short_count","background_restricted","reminder_prefer_exact","reminder_exact_allowed","reminder_exact","reminder_checked","reminder_outcome","reminder_last_day","privacy_mode","date","updated_at","role","identity","app_version","status","reason","evidence","package","name","code","fingerprint","started_at","ended_at","mode","games","time","tag","game","message","foreground","window_id","width","height","tree_ms","capture_ms","archive_ms","image_reused","server","uid"));
    private static final Pattern LITERAL=Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"");
    private static final Pattern LONG_NUMBER=Pattern.compile("(?<![0-9])[0-9]{5,}(?![0-9])");
    private static final Pattern EMAIL=Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern PATH_OR_URL=Pattern.compile("(?i)(?:https?://|[A-Z]:[\\\\/]|/(?:data|storage|sdcard|home|Users)/)[^\\s\"<>]+",Pattern.CASE_INSENSITIVE);
    private static final Pattern SAFE_TOKEN=Pattern.compile("(?:\\[(?:角色|UID|文本|信息)\\d+\\]|\\d{4}-\\d{2}-\\d{2}(?:T\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?(?:[+Z]\\d{2}:?\\d{2})?)?|\\d{2}:\\d{2}(?::\\d{2})?|[0-9]{1,4}(?:\\.[0-9]{1,4})*|net::ERR_[A-Z_]+|(?:java|android|com\\.local\\.gamecheckin)(?:\\.[A-Za-z_$][A-Za-z0-9_$]*)+|ms|UID|[\\s\\p{Punct}，。；：、！？（）《》→·]+)");
    PrivacyExport(JSONObject metadata,byte[] trustedSources)throws Exception{
        for(String g:Store.GAMES){fields.add(g);fields.add(g+"_selected");fields.add(g+"_identity");fields.add(g+"_app");JSONObject result=metadata.optJSONObject(g);if(result!=null)registerIdentity(result.optString("identity"));registerIdentity(metadata.optString(g+"_identity"));if(result!=null)alias(identities,result.optString("role"),"角色");}
        // Fixed wording comes only from this release's bundled production source.
        Set<String> safe=new HashSet<>(Arrays.asList("米游社","库街区","森空岛","鸣潮","战双帕弥什","明日方舟","明日方舟：终末地","原神","绝区零","新艾利都","官服","B服","天空岛","世界树"));
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(trustedSources))){ZipEntry entry;while((entry=zip.getNextEntry())!=null){if(!entry.getName().endsWith(".java"))continue;String filename=entry.getName().substring(entry.getName().lastIndexOf('/')+1);if(filename.matches("[A-Za-z_$][A-Za-z0-9_$]*\\.java"))safe.add(filename);if(entry.getName().contains("PrivacyExport"))continue;String java=decode(read(zip,TEXT_LIMIT));Matcher m=LITERAL.matcher(java);while(m.find()){try{String value=new JSONArray("["+m.group()+"]").getString(0);for(String fragment:value.split("%[-+0-9.]*[a-zA-Z]"))if(fragment.length()>=2&&fragment.length()<=100&&fragment.matches(".*[\\u4e00-\\u9fff].*")&&!fragment.contains("\\")&&!fragment.contains("\n"))safe.add(fragment);}catch(Exception ignored){}}}}
        phrases.addAll(safe);phrases.sort(Comparator.comparingInt(String::length).reversed());
    }
    private String alias(Map<String,String> map,String raw,String kind){if(raw==null||raw.isEmpty())return "";String existing=map.get(raw);if(existing!=null)return existing;int n=sequence.getOrDefault(kind,0)+1;sequence.put(kind,n);String token="["+kind+n+"]";map.put(raw,token);return token;}
    private void registerIdentity(String value){String[] parts=value.split("\\|",-1);if(parts.length==3){alias(identities,parts[0],"角色");alias(identities,parts[2],"UID");}}
    private String identity(String value){String[] parts=value.split("\\|",-1);if(parts.length!=3)return alias(unknown,value,"信息");return alias(identities,parts[0],"角色")+"|"+screenText(parts[1])+"|"+alias(identities,parts[2],"UID");}
    private String replaceIdentifiers(String input){
        if(identities.isEmpty())return input;if(identifierCount!=identities.size()){List<String> names=new ArrayList<>(identities.keySet());names.sort(Comparator.comparingInt(String::length).reversed());StringJoiner alternatives=new StringJoiner("|");for(String s:names)alternatives.add(Pattern.quote(s));identifierPattern=Pattern.compile(alternatives.toString());identifierCount=identities.size();}Matcher m=identifierPattern.matcher(input);StringBuffer out=new StringBuffer();while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(identities.get(m.group())));m.appendTail(out);return out.toString();
    }
    String log(String input){
        String clean=replaceIdentifiers(input);clean=PATH_OR_URL.matcher(clean).replaceAll("[信息0]");clean=EMAIL.matcher(clean).replaceAll("[信息0]");Matcher numbers=LONG_NUMBER.matcher(clean);StringBuffer replaced=new StringBuffer();while(numbers.find())numbers.appendReplacement(replaced,Matcher.quoteReplacement(alias(identities,numbers.group(),"UID")));numbers.appendTail(replaced);clean=replaced.toString();
        StringBuilder out=new StringBuilder();int pos=0;while(pos<clean.length()){
            String phrase=null;for(String candidate:phrases)if(clean.startsWith(candidate,pos)){phrase=candidate;break;}
            if(phrase!=null){out.append(phrase);pos+=phrase.length();continue;}Matcher token=SAFE_TOKEN.matcher(clean);token.region(pos,clean.length());if(token.lookingAt()){out.append(token.group());pos=token.end();continue;}
            int end=pos+1;while(end<clean.length()&&!Character.isWhitespace(clean.charAt(end))&&!isPunctuation(clean.charAt(end))){boolean known=false;for(String p:phrases)if(clean.startsWith(p,end)){known=true;break;}if(known)break;end++;}out.append(alias(unknown,clean.substring(pos,end),"文本"));pos=end;
        }return out.toString();
    }
    private static boolean isPunctuation(char c){return ",.;:!?()[]{}<>/\\，。；：、！？（）《》→·\"'=-+".indexOf(c)>=0;}
    String screenText(String value){
        if(value==null||value.isEmpty())return "";if(identities.containsKey(value))return identities.get(value);
        if(value.matches("(?s).*?(?:UID|uid|玩家UID)[：: ]*[0-9]+.*"))return "UID "+alias(identities,value.replaceAll("[^0-9]",""),"UID");
        if(value.matches("[0-9]{5,}"))return alias(identities,value,"UID");
        if(value.matches("(?:第[0-9]{1,3}天|[0-9]{1,2}月累计签到\\s*[0-9]{1,3}\\s*天|本月已累计签到\\s*[0-9]{1,3}\\s*天|[0-9]{4}-[0-9]{2}-[0-9]{2}(?: [0-9]{2}:[0-9]{2}:[0-9]{2})?)"))return value;
        if(phrases.contains(value)&&!LONG_NUMBER.matcher(value).find()&&!EMAIL.matcher(value).find()&&!PATH_OR_URL.matcher(value).find())return value;
        return alias(unknown,value,"文本");
    }
    String json(JSONObject value)throws Exception{return scrub(value,"").toString();}
    private Object scrub(Object value,String key)throws Exception{
        if(key.equals("uid")||key.equals("role"))return alias(identities,value==JSONObject.NULL?"":String.valueOf(value),key.equals("uid")?"UID":"角色");
        if(key.equals("identity")||key.endsWith("_identity"))return value instanceof String?identity((String)value):alias(unknown,String.valueOf(value),"信息");
        if(key.equals("name")&&!(value instanceof String))return alias(unknown,String.valueOf(value),"文本");
        if(value instanceof JSONObject){JSONObject result=new JSONObject();Iterator<String> keys=((JSONObject)value).keys();while(keys.hasNext()){String k=keys.next();if(fields.contains(k))result.put(k,scrub(((JSONObject)value).get(k),k));}return result;}
        if(value instanceof JSONArray){JSONArray result=new JSONArray();for(int i=0;i<((JSONArray)value).length();i++)result.put(scrub(((JSONArray)value).get(i),key));return result;}
        if(!(value instanceof String))return value;
        String s=(String)value;
        if(key.equals("evidence"))return s.isEmpty()?"":"[本地证据路径]";
        if(Arrays.asList("time","generated_at","updated_at","date","started_at","ended_at").contains(key)){try{java.time.ZonedDateTime.parse(s);return s;}catch(Exception ignored){}try{java.time.LocalDateTime.parse(s);return s;}catch(Exception ignored){}try{java.time.LocalDate.parse(s);return s;}catch(Exception ignored){}}
        if(Arrays.asList("version","app_version","fingerprint","android").contains(key)&&s.matches("[0-9]+(?:[./][0-9]+)*(?:-preview)?"))return s;
        if(key.equals("name")&&s.matches("[0-9]{1,4}(?:\\.[0-9]{1,4})+"))return s;
        if(Arrays.asList("manufacturer","model","device_timezone").contains(key)&&s.matches("[A-Za-z0-9_./+ -]{1,80}"))return s;
        if(key.equals("status")&&Arrays.asList("success","pending","submitted","failed","unclaimed","stopped","running","finished","incomplete","unknown").contains(s))return s;
        if(key.equals("mode")&&Arrays.asList("checkin","verify","roles","diagnostic").contains(s))return s;
        if((key.equals("game")||key.equals("games"))&&Arrays.asList(Store.GAMES).contains(s))return s;
        if(key.equals("tag")&&(s.matches(GAME+"-"+PHASE)||s.equals("home-scroll-check")))return s;
        if(key.equals("package")&&(Store.officialPackage(s)||s.equals("com.local.gamecheckin")))return s;
        if(key.equals("privacy_mode")&&Arrays.asList("redacted-v1","original").contains(s))return s;
        if(key.equals("foreground"))return Store.officialPackage(s)||s.equals("com.local.gamecheckin")?s:s.toLowerCase(Locale.ROOT).contains("launcher")?"launcher":"[其他应用]";
        return log(s);
    }
    private static byte[] read(InputStream in,int limit)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(out.size()+n>limit)throw new IOException("Privacy input too large");out.write(buffer,0,n);}return out.toByteArray();}
    private static String decode(byte[] bytes)throws IOException{try{return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();}catch(CharacterCodingException e){throw new IOException("Invalid text encoding",e);}}
    private Document tree(File file)throws Exception{
        String data;try(InputStream in=new FileInputStream(file)){data=decode(read(in,TEXT_LIMIT));}if(Pattern.compile("<!\\s*(?:DOCTYPE|ENTITY)",Pattern.CASE_INSENSITIVE).matcher(data).find())throw new IOException("Unsupported XML declarations");
        DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();factory.setExpandEntityReferences(false);DocumentBuilder parser=factory.newDocumentBuilder();parser.setEntityResolver((a,b)->{throw new IOException("External XML disabled");});Document doc=parser.parse(new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8)));int[] count={0};sanitizeNode(doc.getDocumentElement(),0,count);return doc;
    }
    private void sanitizeNode(Element node,int depth,int[] count)throws IOException{
        if(depth>50||++count[0]>3001)throw new IOException("Privacy tree too complex");String tag=node.getTagName();if(!tag.equals("node")&&!tag.equals("hierarchy"))throw new IOException("Unsupported tree format");
        String text=screenText(node.getAttribute("text")),desc=screenText(node.getAttribute("content-desc")),id=node.getAttribute("resource-id"),bounds=node.getAttribute("bounds"),click=node.getAttribute("clickable"),selected=node.getAttribute("selected");
        if(!id.matches("(?:com\\.(?:kurogame\\.kjq|hypergryph\\.skland|mihoyo\\.hyperion|local\\.gamecheckin)|android):id/[A-Za-z_][A-Za-z0-9_]{0,100}")||LONG_NUMBER.matcher(id).find())id=id.isEmpty()?"":"[隐藏ID]";
        if(!bounds.matches("\\[-?[0-9]{1,6},-?[0-9]{1,6}\\]\\[-?[0-9]{1,6},-?[0-9]{1,6}\\]"))bounds="[0,0][0,0]";
        while(node.getAttributes().getLength()>0)node.removeAttributeNode((Attr)node.getAttributes().item(0));
        if(tag.equals("node")){node.setAttribute("text",text);node.setAttribute("content-desc",desc);node.setAttribute("resource-id",id);node.setAttribute("bounds",bounds);node.setAttribute("clickable",Boolean.toString(click.equals("true")));node.setAttribute("selected",Boolean.toString(selected.equals("true")));}
        for(org.w3c.dom.Node c=node.getFirstChild();c!=null;){org.w3c.dom.Node next=c.getNextSibling();if(c instanceof Element)sanitizeNode((Element)c,depth+1,count);else node.removeChild(c);c=next;}
    }
    private static String escape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
    private void xml(Element node,StringBuilder out){out.append('<').append(node.getTagName());NamedNodeMap attrs=node.getAttributes();for(int i=0;i<attrs.getLength();i++){org.w3c.dom.Node a=attrs.item(i);out.append(' ').append(a.getNodeName()).append("=\"").append(escape(a.getNodeValue())).append('"');}out.append('>');for(org.w3c.dom.Node c=node.getFirstChild();c!=null;c=c.getNextSibling())if(c instanceof Element)xml((Element)c,out);out.append("</").append(node.getTagName()).append('>');}
    private static int[] bounds(Element n){Matcher m=Pattern.compile("-?[0-9]+").matcher(n.getAttribute("bounds"));int[] a=new int[4];for(int i=0;i<4;i++){if(!m.find())return new int[4];a[i]=Integer.parseInt(m.group());}return a;}
    private byte[] diagram(File original)throws Exception{
        File layout=new File(original.getParentFile(),original.getName().replaceFirst("\\.png$",".xml"));if(!layout.isFile()||!layout.getCanonicalFile().getParentFile().equals(original.getParentFile().getCanonicalFile()))return null;
        Document doc=tree(layout);NodeList all=doc.getElementsByTagName("node");int width=0,height=0;if(all.getLength()>0){int[] r=bounds((Element)all.item(0));width=r[2];height=r[3];}
        File meta=new File(original.getParentFile(),original.getName().replaceFirst("\\.png$",".json"));if(meta.isFile()&&meta.getCanonicalFile().getParentFile().equals(original.getParentFile().getCanonicalFile()))try(InputStream in=new FileInputStream(meta)){JSONObject v=new JSONObject(decode(read(in,TEXT_LIMIT)));width=v.optInt("width",width);height=v.optInt("height",height);}
        if(width<1||height<1||width>12000||height>12000)return null;float scale=Math.min(1,1920f/Math.max(width,height));Bitmap image=Bitmap.createBitmap(Math.max(1,Math.round(width*scale)),Math.max(1,Math.round(height*scale)),Bitmap.Config.ARGB_8888);
        try{Canvas canvas=new Canvas(image);canvas.drawColor(0xfff4f6f6);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);paint.setTypeface(Typeface.DEFAULT);paint.setTextSize(Math.max(12,image.getWidth()/42f));
            for(int i=0;i<all.getLength();i++){Element n=(Element)all.item(i);int[] r=bounds(n);String text=n.getAttribute("text");if(text.isEmpty())text=n.getAttribute("content-desc");if(r[2]<=r[0]||r[3]<=r[1]||r[0]>=width||r[1]>=height||r[2]<=0||r[3]<=0)continue;if(text.isEmpty()){if(n.getElementsByTagName("node").getLength()>0||r[2]-r[0]>width*.8||r[3]-r[1]>height*.15)continue;text=n.getAttribute("clickable").equals("true")?"按钮":"控件";}float left=Math.max(0,r[0]*scale),top=Math.max(0,r[1]*scale),right=Math.min(image.getWidth(),r[2]*scale),bottom=Math.min(image.getHeight(),r[3]*scale);paint.setStyle(Paint.Style.STROKE);paint.setColor(n.getAttribute("clickable").equals("true")?0xff117869:0xffaebaba);canvas.drawRect(left,top,right,bottom,paint);paint.setStyle(Paint.Style.FILL);paint.setColor(0xff324747);int chars=paint.breakText(text,true,Math.max(1,right-left-4),null);canvas.save();canvas.clipRect(left,top,right,bottom);canvas.drawText(text.substring(0,chars),left+2,Math.min(bottom-2,top+paint.getTextSize()),paint);canvas.restore();}
            paint.setStyle(Paint.Style.FILL);paint.setColor(0xffe0ece8);canvas.drawRect(0,0,image.getWidth(),paint.getTextSize()*2,paint);paint.setColor(0xff117869);canvas.drawText("页面结构图 · 不含原始截图",8,paint.getTextSize()*1.4f,paint);ByteArrayOutputStream out=new ByteArrayOutputStream();if(!image.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Diagram encoding failed");return out.toByteArray();
        }finally{image.recycle();}
    }
    @Override public byte[] file(File input)throws IOException{
        try{
            if(input.getName().endsWith(".png"))return diagram(input);
            if(input.getName().endsWith(".xml")){Document tree=tree(input);StringBuilder text=new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");xml(tree.getDocumentElement(),text);return text.toString().getBytes(StandardCharsets.UTF_8);}
            String data;try(InputStream in=new FileInputStream(input)){data=decode(read(in,TEXT_LIMIT));}
            return (input.getName().endsWith(".json")?json(new JSONObject(data)):log(data)).getBytes(StandardCharsets.UTF_8);
        }catch(Exception e){return null;} // Fail closed for this evidence file; never emit its original bytes.
    }
    @Override public String entryName(File input){String name=input.getName();if(name.equals("run.log")||name.equals("diagnostic.png")||name.matches("[0-9]{3}-(?:"+GAME+"-"+PHASE+"|home-scroll-check)\\.(png|xml|json)")||name.matches(GAME+"-error(?:-screen)?\\.(png|xml|json|txt)"))return name;int dot=name.lastIndexOf('.');String stem=input.getAbsolutePath().substring(0,input.getAbsolutePath().lastIndexOf('.'));int n=filenames.computeIfAbsent(stem,k->filenames.size()+1);return "hidden-file-"+n+name.substring(dot);}
    @Override public String notes(){return "去隐私模式 v1：角色、UID 和非固定页面文字替换为匿名标签；截图替换为页面结构图，不含原始像素。保留设备型号、版本、步骤、时间和控件位置。无法安全处理的文件已省略；原始本地记录未修改。";}
}
