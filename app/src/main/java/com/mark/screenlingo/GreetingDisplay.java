package com.mark.screenlingo;
final class GreetingDisplay {
    static String nickname(String value){
        if(value==null)return "";
        String v=value.replaceAll("[\\p{Cntrl}\\p{Zl}\\p{Zp}]"," ").trim();
        int count=v.codePointCount(0,v.length());
        return count>24?v.substring(0,v.offsetByCodePoints(0,24)):v;
    }
    static String format(String phrase,String name){
        String n=nickname(name);if(n.isEmpty())return phrase;
        if(phrase.endsWith("快乐")||phrase.endsWith("安康"))return phrase+"！"+n;
        int comma=phrase.indexOf('，');String first=comma>=0?phrase.substring(0,comma):phrase;
        if(first.equals("晚安前"))first="晚上好";
        return first+"，"+n;
    }
    private GreetingDisplay(){}
}
