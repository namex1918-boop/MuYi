package com.mark.screenlingo;
public class ReleaseSmoke {
    static void require(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        require(ReleaseCheck.compare("v1.3.10","1.3.6")>0);
        require(ReleaseCheck.compare("1.3.5","1.3.6")<0);
        require(ReleaseCheck.compare("v1.3.6","1.3.6")==0);
        require(ReleaseCheck.compare("V2.0","1.99.99")>0);
        require(ReleaseCheck.compare("v1.3.6.0","1.3.6")==0);
        try{ReleaseCheck.compare("v1.4-beta","1.3.6");throw new AssertionError();}catch(IllegalArgumentException expected){}
        System.out.println("PASS release numeric version ordering and nonstandard tag handling");
    }
}
