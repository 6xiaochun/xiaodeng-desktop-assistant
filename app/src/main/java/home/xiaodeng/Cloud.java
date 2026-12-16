package home.xiaodeng;
import android.content.Context;
import org.json.*;
import java.io.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

class Cloud {
    static final ArrayDeque<JSONObject> turns=new ArrayDeque<>();
    static JSONObject msg(String role,String s)throws Exception{return new JSONObject().put("role",role).put("content",s);}
    static synchronized String ask(Context c,String s)throws Exception{
        String token=Pair.read(c,"ai");
        JSONArray messages=new JSONArray().put(msg("system","你是小灯，一台家用语音助手，对话模型是 DeepSeek。只用口语中文简洁回答，尽量不超过100字。不假装能执行操作或读取日程。电脑、闹钟和日历由本地固定指令处理。"));
        for(JSONObject m:turns)messages.put(m);
        JSONObject q=msg("user",s);
        JSONObject req=new JSONObject().put("model","deepseek-flash").put("thinking",new JSONObject().put("type","disabled"))
            .put("messages",messages.put(q)).put("max_tokens",220);
        HttpsURLConnection h=(HttpsURLConnection)new URL("https://api.deepseek.com/chat/completions").openConnection();
        try {
            h.setInstanceFollowRedirects(false);h.setRequestMethod("POST");h.setConnectTimeout(8000);h.setReadTimeout(18000);
            h.setRequestProperty("Authorization","Bearer "+token);
            h.setRequestProperty("Content-Type","application/json");h.setDoOutput(true);
            try(OutputStream o=h.getOutputStream()){o.write(req.toString().getBytes(StandardCharsets.UTF_8));}
            int status=h.getResponseCode();
            if(status!=200)return "DeepSeek 请求失败，状态码 "+status+"。请检查服务、额度和密钥。";
            StringBuilder buffer=new StringBuilder();
            try(BufferedReader r=new BufferedReader(new InputStreamReader(h.getInputStream(),StandardCharsets.UTF_8))){
                String line; while((line=r.readLine())!=null)buffer.append(line);
            }
            JSONObject json=new JSONObject(buffer.toString());
            String answer=json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim();
            android.util.Log.i("XD","DeepSeek HTTP 200 tokens="+json.optJSONObject("usage").optInt("total_tokens"));
            if(answer.isEmpty())return "未收到有效回复";
            turns.add(q);turns.add(msg("assistant",answer));while(turns.size()>8)turns.removeFirst();
            return answer;
        } finally {h.disconnect();}
    }
}
