package com.mark.screenlingo;
public class GreetingDisplaySmoke {
    static void same(String a,String b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        same(GreetingDisplay.format("早上好","Mark"),"早上好，Mark");
        same(GreetingDisplay.format("元旦快乐","Mark"),"元旦快乐！Mark");
        same(GreetingDisplay.format("早安，开始阅读吧","Mark"),"早安，Mark");
        same(GreetingDisplay.format("元旦快乐",""),"元旦快乐");
        same(GreetingDisplay.nickname("  昵称  "),"昵称");
        if(GreetingDisplay.nickname("😀".repeat(30)).codePointCount(0,GreetingDisplay.nickname("😀".repeat(30)).length())!=24)throw new AssertionError();
        System.out.println("PASS nickname normalization, Unicode length, time and festival punctuation");
    }
}
