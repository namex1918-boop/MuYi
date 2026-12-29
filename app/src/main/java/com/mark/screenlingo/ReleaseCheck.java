package com.mark.screenlingo;

import java.io.*;
import java.net.*;
import org.json.JSONObject;

/** Checks only the project's public GitHub release metadata; no keys or user content are sent. */
final class ReleaseCheck {
    static final String CURRENT="1.4.3";
    static final String REPO="https://github.com/namex1918-boop/MuYi";
    static final String RELEASES=REPO+"/releases";
    private static final String API="https://api.github.com/repos/namex1918-boop/MuYi/releases/latest";
    static String latest() throws IOException {
        HttpURLConnection conn=(HttpURLConnection)new URL(API).openConnection();
        conn.setConnectTimeout(10000);conn.setReadTimeout(10000);conn.setInstanceFollowRedirects(false);
        conn.setRequestProperty("Accept","application/vnd.github+json");conn.setRequestProperty("User-Agent","MuYi/"+CURRENT);
        try{
            int status=conn.getResponseCode();
            if(status==404)throw new IOException("没有可读取的公开正式发行版");
            if(status==403||status==429)throw new IOException("GitHub 请求受限，请稍后重试");
            if(status!=200)throw new IOException("GitHub HTTP "+status);
            try(InputStream input=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int n;while((n=input.read(buf))!=-1){if(out.size()+n>1024*1024)throw new IOException("发行信息过大");out.write(buf,0,n);}
                String tag=new JSONObject(out.toString("UTF-8")).optString("tag_name","").trim();
                if(tag.isEmpty())throw new IOException("发行信息缺少版本号");return tag;
            }catch(org.json.JSONException ex){throw new IOException("发行信息解析失败");}
        }finally{conn.disconnect();}
    }
    /** Compare numeric stable tags, not lexicographic string ordering. */
    static int compare(String a,String b){
        String[] x=parts(a),y=parts(b);int count=Math.max(x.length,y.length);
        for(int i=0;i<count;i++){long l=i<x.length?Long.parseLong(x[i]):0,r=i<y.length?Long.parseLong(y[i]):0;if(l!=r)return Long.compare(l,r);}
        return 0;
    }
    private static String[] parts(String value){
        String v=value.trim().replaceFirst("^[vV]","");
        if(!v.matches("[0-9]{1,9}(\\.[0-9]{1,9}){0,3}"))throw new IllegalArgumentException("非标准正式版标签");
        return v.split("\\.");
    }
}
