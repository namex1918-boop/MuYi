package com.mark.screenlingo;

import android.os.Handler;
import java.io.*;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONArray;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small OpenAI-compatible client. It is intentionally opt-in and never called by default. */
final class AiTranslator {
    interface Callback { void success(String value); void failure(Exception error); }
    private static class ApiFailure extends IOException {
        ApiFailure(String message) { super(message); }
    }
    static final class InvalidReply extends ApiFailure {
        InvalidReply(String message) { super(message); }
    }
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main;
    private volatile boolean closed;
    private HttpURLConnection activeConnection;

    AiTranslator(Handler main) { this.main = main; }

    void translate(String source, String sourceLanguage, String endpoint, String apiKey,
                   String model, boolean thinking, boolean webSearch, Callback callback) {
        translate(source,sourceLanguage,endpoint,apiKey,model,thinking,webSearch,TargetLanguage.SIMPLIFIED,callback);
    }
    static URL completionUrl(String endpoint) throws IOException {
        String base=endpoint==null?"":endpoint.trim();
        if(base.isEmpty())throw new ApiFailure("请配置 API 地址");
        try{
            java.net.URI u=new java.net.URI(base);
            if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getFragment()!=null)
                throw new ApiFailure("API 地址必须是有效的 HTTPS URL");
            String path=u.getRawPath();if(path==null)path="";
            while(path.endsWith("/"))path=path.substring(0,path.length()-1);
            if(!path.endsWith("/chat/completions"))path+=path.endsWith("/v1")?"/chat/completions":"/v1/chat/completions";
            String query=u.getRawQuery();
            return new URL("https://"+u.getRawAuthority()+path+(query==null?"":"?"+query));
        }catch(java.net.URISyntaxException|IllegalArgumentException e){throw new ApiFailure("API 地址格式无效");}
    }
    synchronized void translate(String source,String sourceLanguage,String endpoint,String apiKey,String model,boolean thinking,boolean webSearch,TargetLanguage target,Callback callback){
        if(closed){main.post(()->callback.failure(new IOException("API 客户端已关闭")));return;}
        executor.execute(() -> {
            HttpURLConnection c=null;
            try {
                if(closed)return;
                URL url=completionUrl(endpoint);
                String system = ApiTranslationText.systemPrompt(sourceLanguage, target.label)
                        + (thinking ? "" : "不要输出思考过程。")
                        + (webSearch ? "" : "不要进行联网搜索。");
                String userData = new JSONObject().put("text", source).toString();
                JSONObject body = new JSONObject().put("model", model)
                        .put("messages", new JSONArray()
                            .put(new JSONObject().put("role", "system").put("content", system))
                            .put(new JSONObject().put("role", "user").put("content", userData)))
                        .put("stream", false);
                // No tools are supplied; provider-specific reasoning flags are not portable.
                if ("api.deepseek.com".equalsIgnoreCase(url.getHost()) && !thinking) {
                    body.put("thinking", new JSONObject().put("type", "disabled"));
                }
                c = (HttpURLConnection) url.openConnection();
                synchronized(this){if(closed)return;activeConnection=c;}
                c.setInstanceFollowRedirects(false);
                c.setRequestMethod("POST"); c.setConnectTimeout(12000); c.setReadTimeout(30000);
                c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json");
                if (apiKey != null && !apiKey.trim().isEmpty()) c.setRequestProperty("Authorization", "Bearer " + apiKey.trim());
                try (OutputStream out = c.getOutputStream()) { out.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
                int code = c.getResponseCode();
                if (code < 200 || code >= 300) { throw new ApiFailure("API HTTP " + code + (code == 401 ? " · Key 无效或未授权" : code == 429 ? " · 频率或额度限制" : code == 404 ? " · 地址或模型不存在" : " · 请求失败")); }
                String response = readUtf8(c.getInputStream());
                JSONObject choice = new JSONObject(response).getJSONArray("choices").getJSONObject(0);
                String finishReason = choice.optString("finish_reason", "");
                if ("length".equals(finishReason)) throw new InvalidReply("API 译文达到长度上限，请分段翻译。");
                if ("content_filter".equals(finishReason)) throw new InvalidReply("API 未返回完整译文，服务商过滤了部分内容。");
                String value = requireTranslation(source, userData, choice.getJSONObject("message").opt("content"), target.label);
                final String result = target.convert(value);
                main.post(() -> {if(!closed)callback.success(result);});
            } catch (Exception e) {
                IOException failure = safeFailure(e);
                main.post(() -> {if(!closed)callback.failure(failure);});
            }
            finally {synchronized(this){if(activeConnection==c)activeConnection=null;}if(c!=null)c.disconnect();}
        });
    }

    static String requireTranslation(String source, String userData, Object content, String targetLanguage) throws InvalidReply {
        if (!(content instanceof String)) throw new InvalidReply("API 返回中没有译文。");
        String value = (String) content;
        if (ModelText.malformed(value)) throw new InvalidReply("API 返回了乱码，请检查服务商或切换模型。");
        String translated = value.trim();
        if (translated.isEmpty()) throw new InvalidReply("API 返回中没有译文。");
        if (ApiTranslationText.isUntranslatedEcho(source, translated)
                || ApiTranslationText.isRequestEcho(userData, translated)) {
            throw new InvalidReply("模型返回了原文，未生成" + targetLanguage + "译文。请重试或切换模型。");
        }
        return translated;
    }

    static IOException safeFailure(Exception error) {
        // Only messages generated by this client are safe to show in the UI or capture notification.
        if (error instanceof ApiFailure) return (ApiFailure) error;
        if (error instanceof JSONException) return new InvalidReply("API 返回格式无效，请检查服务商或切换模型。");
        if (error instanceof SocketTimeoutException) return new ApiFailure("API 请求超时，请检查网络后重试。");
        return new ApiFailure("API 请求失败，请检查服务商配置和网络。");
    }

    synchronized void close() { if(closed)return;closed=true;if(activeConnection!=null)activeConnection.disconnect();activeConnection=null;executor.shutdownNow(); }
    static String readUtf8(InputStream stream) throws IOException {
        if (stream == null) return "";
        StringBuilder b = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)))) {
            char[] chunk=new char[4096];int n;while((n=r.read(chunk))!=-1){if(b.length()+n>1000000)throw new InvalidReply("API 返回过大");b.append(chunk,0,n);}
        } catch (CharacterCodingException e) {
            throw new InvalidReply("API 返回的文字不是有效的 UTF-8 编码。");
        }
        return b.toString();
    }
}
