package com.mark.screenlingo;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

/** URL normalization and response decoding tests without network requests. */
public final class ApiEndpointSmoke {
    static void same(String input,String want)throws Exception{
        String actual=AiTranslator.completionUrl(input).toExternalForm();
        if(!want.equals(actual))throw new AssertionError(actual+" != "+want);
    }
    static void reject(String input)throws Exception{
        try{AiTranslator.completionUrl(input);throw new AssertionError("accepted invalid address");}catch(java.io.IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        same("https://api.openai.com","https://api.openai.com/v1/chat/completions");
        same("https://api.openai.com/v1/","https://api.openai.com/v1/chat/completions");
        same("https://api.deepseek.com/chat/completions","https://api.deepseek.com/chat/completions");
        same("https://dashscope.aliyuncs.com/compatible-mode/v1","https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions");
        same("https://example.org/v1?api-version=2026-01","https://example.org/v1/chat/completions?api-version=2026-01");
        reject("");reject("http://example.org");reject("https://user:pass@example.org");reject("https://example.org/v1#fragment");reject("https://");
        String valid="译文🌟";
        if(!AiTranslator.readUtf8(new ByteArrayInputStream(valid.getBytes(StandardCharsets.UTF_8))).equals(valid)){
            throw new AssertionError("valid UTF-8 did not round trip");
        }
        try{
            AiTranslator.readUtf8(new ByteArrayInputStream(new byte[]{(byte)0xe4,(byte)0xb8}));
            throw new AssertionError("truncated UTF-8 was silently replaced");
        }catch(AiTranslator.InvalidReply expected){}
        System.out.println("PASS API URL normalization, HTTPS and strict UTF-8 decoding");
    }
}
