package com.mark.screenlingo;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Private, bounded history; first successful reply provides the title. */
final class TranslationHistory {
    static final int LIMIT=60, ROWS=30;
    static final class Session {
        final String id;
        String title;
        final ArrayList<String[]> rows=new ArrayList<>();
        Session(String id,String title){this.id=id;this.title=title;}
    }
    final ArrayList<Session> sessions=new ArrayList<>();
    String active="";
    Session current(){for(Session s:sessions)if(s.id.equals(active))return s;return null;}
    void fresh(){active="";}
    void open(String id){active=id;}
    void delete(String id){sessions.removeIf(s->s.id.equals(id));if(active.equals(id))fresh();}
    static String title(String result){
        String v=result.replaceAll("\\s+"," ").trim();
        int n=v.codePointCount(0,v.length());
        return n>32?v.substring(0,v.offsetByCodePoints(0,32))+"…":v;
    }
    void append(String original,String result){
        Session s=current();
        if(s==null){s=new Session(UUID.randomUUID().toString(),title(result));active=s.id;}
        s.rows.add(new String[]{limit(original,3000),limit(result,12000)});
        while(s.rows.size()>ROWS)s.rows.remove(0);
        sessions.remove(s);sessions.add(0,s);
        while(sessions.size()>LIMIT)sessions.remove(sessions.size()-1);
        // Limit worst-case stored text size without dropping the latest conversation.
        long chars=0;for(int i=0;i<sessions.size();i++){
            for(String[] row:sessions.get(i).rows)chars+=row[0].length()+row[1].length();
            if(chars>700000&&i>0){sessions.subList(i,sessions.size()).clear();break;}
        }
    }
    private static String limit(String text,int count){
        return text.codePointCount(0,text.length())>count?text.substring(0,text.offsetByCodePoints(0,count)):text;
    }
    private static void put(DataOutputStream out,String value)throws IOException{
        byte[] data=value.getBytes(StandardCharsets.UTF_8);out.writeInt(data.length);out.write(data);
    }
    private static String get(DataInputStream in,int max)throws IOException{
        int n=in.readInt();if(n<0||n>max)throw new IOException("invalid length");byte[] b=new byte[n];in.readFully(b);return new String(b,StandardCharsets.UTF_8);
    }
    void save(File file)throws IOException{
        File tmp=new File(file.getParentFile(),file.getName()+".tmp");
        try(FileOutputStream raw=new FileOutputStream(tmp);DataOutputStream out=new DataOutputStream(new BufferedOutputStream(raw))){
            out.writeInt(0x4d594831);put(out,active);out.writeInt(sessions.size());
            for(Session s:sessions){put(out,s.id);put(out,s.title);out.writeInt(s.rows.size());for(String[] row:s.rows){put(out,row[0]);put(out,row[1]);}}
            out.flush();raw.getFD().sync();
        }
        try{Files.move(tmp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
        catch(AtomicMoveNotSupportedException e){Files.move(tmp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING);}
    }
    static TranslationHistory load(File file)throws IOException{
        TranslationHistory h=new TranslationHistory();if(!file.exists())return h;
        if(file.length()>4_000_000)throw new IOException("history size");
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)))){
            if(in.readInt()!=0x4d594831)throw new IOException("history format");
            h.active=get(in,128);int n=in.readInt();if(n<0||n>LIMIT)throw new IOException("session count");
            for(int i=0;i<n;i++){Session s=new Session(get(in,128),get(in,256));int count=in.readInt();if(count<1||count>ROWS)throw new IOException("row count");for(int j=0;j<count;j++)s.rows.add(new String[]{get(in,12000),get(in,48000)});h.sessions.add(s);}
            if(h.current()==null)h.fresh();
        }
        return h;
    }
}
