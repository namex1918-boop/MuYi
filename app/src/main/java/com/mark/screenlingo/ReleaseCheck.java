package com.mark.screenlingo;

import java.io.*;
import java.net.*;
import org.json.JSONObject;

/** Checks only the project's public GitHub release metadata; no keys or user content are sent. */
final class ReleaseCheck {
    static final String CURRENT="2.1.1";
    static final String REPO="https://github.com/namex1918-boop/MuYi";
    static final String RELEASES=REPO+"/releases";
    private static final String API="https://api.github.com/repos/namex1918-boop/MuYi/releases/latest";
    static String latest() throws IOException {
        IOException primary;
        try{return apiLatest();}catch(IOException e){primary=e;}
        try{return webLatest();}catch(IOException e){throw new IOException("GitHub API："+describe(primary)+"；发行页："+describe(e));}
    }
    private static HttpURLConnection connect(URL url)throws IOException{
        HttpURLConnection c=(HttpURLConnection)url.openConnection();
        c.setConnectTimeout(6000);c.setReadTimeout(6000);c.setInstanceFollowRedirects(false);
        c.setRequestProperty("User-Agent","MuYi/"+CURRENT);return c;
    }
    private static URL redirect(URL from,String location)throws IOException{
        if(location==null)throw new IOException("跳转地址缺失");
        URL to=new URL(from,location);
        if(!"https".equalsIgnoreCase(to.getProtocol())||!("github.com".equalsIgnoreCase(to.getHost())||"api.github.com".equalsIgnoreCase(to.getHost()))||to.getUserInfo()!=null)
            throw new IOException("拒绝非官方跳转");
        return to;
    }
    private static boolean redirected(int code){return code==301||code==302||code==303||code==307||code==308;}
    private static String apiLatest()throws IOException{
        URL url=new URL(API);
        for(int i=0;i<4;i++){
            HttpURLConnection c=connect(url);c.setRequestProperty("Accept","application/vnd.github+json");
            try{
                int status=c.getResponseCode();
                if(redirected(status)){url=redirect(url,c.getHeaderField("Location"));continue;}
                if(status!=200)throw statusError(status);
                try(InputStream input=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] buf=new byte[4096];int n;while((n=input.read(buf))!=-1){if(out.size()+n>1024*1024)throw new IOException("发行信息过大");out.write(buf,0,n);}
                    String tag=new JSONObject(out.toString("UTF-8")).optString("tag_name","").trim();
                    if(tag.isEmpty())throw new IOException("发行信息缺少版本号");return tag;
                }catch(org.json.JSONException ex){throw new IOException("发行信息解析失败");}
            }finally{c.disconnect();}
        }
        throw new IOException("跳转次数过多");
    }
    private static String webLatest()throws IOException{
        URL url=new URL(RELEASES+"/latest");
        for(int i=0;i<4;i++){
            HttpURLConnection c=connect(url);
            try{
                int status=c.getResponseCode();
                if(redirected(status)){
                    url=redirect(url,c.getHeaderField("Location"));
                    String tag=tagFromReleaseUrl(url);
                    if(tag!=null)return tag;
                    continue;
                }
                if(status==200)throw new IOException("没有找到正式发行版标签");
                throw statusError(status);
            }finally{c.disconnect();}
        }
        throw new IOException("跳转次数过多");
    }
    static String tagFromReleaseUrl(URL url)throws IOException{
        if(!"https".equalsIgnoreCase(url.getProtocol())||!"github.com".equalsIgnoreCase(url.getHost()))return null;
        String prefix="/namex1918-boop/MuYi/releases/tag/";
        if(!url.getPath().regionMatches(true,0,prefix,0,prefix.length()))return null;
        String tag=url.getPath().substring(prefix.length());try{parts(tag);return tag;}catch(IllegalArgumentException e){throw new IOException("非标准正式版标签");}
    }
    private static IOException statusError(int status){
        if(status==404)return new IOException("未找到公开正式发行版");
        if(status==403||status==429)return new IOException("请求受限");
        return new IOException("HTTP "+status);
    }
    private static String describe(IOException e){
        if(e instanceof UnknownHostException)return "DNS 解析失败";
        if(e instanceof SocketTimeoutException)return "连接或读取超时";
        if(e instanceof javax.net.ssl.SSLException)return "TLS 连接失败";
        if(e instanceof ConnectException)return "无法连接服务器";
        return e.getMessage()==null?"网络异常":e.getMessage();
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
