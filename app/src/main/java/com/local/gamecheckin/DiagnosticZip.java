package com.local.gamecheckin;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Pure Java bounded archive builder; accepts only the private runs subtree. */
final class DiagnosticZip {
    static final long LIMIT=64L*1024*1024;
    interface ExportFilter {byte[] file(File input)throws IOException;String notes();default String entryName(File input){return input.getName();}}
    static void build(File runs,File destination,String metadata,String log,byte[] sources)throws IOException{
        build(runs,destination,metadata,log,sources,LIMIT);
    }
    static void build(File runs,File destination,String metadata,String log,byte[] sources,long limit)throws IOException{
        build(runs,destination,metadata,log,sources,limit,null);
    }
    static void build(File runs,File destination,String metadata,String log,byte[] sources,long limit,ExportFilter filter)throws IOException{
        File canonical=runs.getCanonicalFile();List<String> omitted=new ArrayList<>();long[] bytes={0};boolean completed=false;
        try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(destination)))){
            put(zip,"device-and-results.json",metadata.getBytes(StandardCharsets.UTF_8));
            put(zip,"assistant.log",log.getBytes(StandardCharsets.UTF_8));
            put(zip,"source/project-source.zip",sources);
            File[] dirs=runs.listFiles();if(dirs==null)dirs=new File[0];Arrays.sort(dirs,Comparator.comparing(File::getName).reversed());int selected=0;
            for(int pass=0;pass<4;pass++){selected=0;for(File dir:dirs){if(!dir.isDirectory()||!dir.getName().matches("\\d{4}-\\d{2}-\\d{2}-\\d+")||!dir.getCanonicalFile().getParentFile().equals(canonical))continue;if(++selected>6)break;
                File[] files=dir.listFiles();if(files==null)continue;Arrays.sort(files,Comparator.comparing(File::getName).reversed());File lastFrame=null;for(File candidate:files)if(candidate.isFile()&&candidate.getName().matches("[0-9]{3,}-[a-zA-Z0-9_.-]+\\.png")){lastFrame=candidate;break;}
                for(File f:files){if(!f.isFile()||!f.getCanonicalFile().getParentFile().equals(dir.getCanonicalFile())||!f.getName().matches("[a-zA-Z0-9_.-]+\\.(png|xml|json|txt|log)"))continue;
                    boolean image=f.getName().endsWith(".png");boolean critical=image&&(f.getName().contains("error")||f.getName().matches(".*-(?:record|success-closed|visual-check|visual-target)\\.png"));int tier=!image?0:f.getName().contains("error")||f.equals(lastFrame)?1:critical?2:3;if(pass!=tier)continue;
                    String entry=filter==null?f.getName():filter.entryName(f);if(!entry.matches("[a-zA-Z0-9_.-]+\\.(png|xml|json|txt|log)"))throw new IOException("Invalid export entry");String name="runs/"+dir.getName()+"/"+entry;
                    if(filter!=null){byte[] data=filter.file(f);if(data==null||bytes[0]+data.length>limit){omitted.add(name);continue;}put(zip,name,data);bytes[0]+=data.length;}
                    else{if(bytes[0]+f.length()>limit){omitted.add(name);continue;}zip.putNextEntry(new ZipEntry(name));try(InputStream in=new BufferedInputStream(new FileInputStream(f))){byte[] buffer=new byte[16384];int length;while((length=in.read(buffer))!=-1)zip.write(buffer,0,length);}zip.closeEntry();bytes[0]+=f.length();}
                }
            }
            }
            put(zip,"archive-notes.txt",("最近 6 次运行；证据大小上限 64 MiB。\n"+(filter==null?"原始模式：含角色、UID、原始截图和页面信息，请仅分享给信任的人。":filter.notes())+"\n因大小限制或无法安全处理省略：\n"+String.join("\n",omitted)).getBytes(StandardCharsets.UTF_8));
            completed=true;
        }catch(IOException|RuntimeException e){destination.delete();throw e;}finally{if(!completed)destination.delete();}
    }
    private static void put(ZipOutputStream zip,String name,byte[] data)throws IOException{zip.putNextEntry(new ZipEntry(name));zip.write(data);zip.closeEntry();}
}

