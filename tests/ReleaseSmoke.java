package com.mark.screenlingo;
public class ReleaseSmoke {
    static void require(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        require(ReleaseCheck.compare("v1.3.10","1.3.6")>0);
        require(ReleaseCheck.compare("1.3.5","1.3.6")<0);
        require(ReleaseCheck.compare("v1.3.6","1.3.6")==0);
        require(ReleaseCheck.compare("V2.0","1.99.99")>0);
        require(ReleaseCheck.compare("v1.3.6.0","1.3.6")==0);
        try{ReleaseCheck.compare("v1.4-beta","1.3.6");throw new AssertionError();}catch(IllegalArgumentException expected){}
        require("v1.4.8".equals(ReleaseCheck.tagFromReleaseUrl(new java.net.URL("https://github.com/namex1918-boop/MuYi/releases/tag/v1.4.8"))));
        require(ReleaseCheck.tagFromReleaseUrl(new java.net.URL("https://github.com/other/MuYi/releases/tag/v1.4.8"))==null);
        require(ReleaseCheck.tagFromReleaseUrl(new java.net.URL("https://example.com/namex1918-boop/MuYi/releases/tag/v1.4.8"))==null);
        System.out.println("PASS release numeric version ordering and nonstandard tag handling");
    }
}
