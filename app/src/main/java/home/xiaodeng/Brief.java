package home.xiaodeng;
import android.content.*;
import android.util.Log;
import org.json.*;
import java.io.*;
import java.net.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
import static home.xiaodeng.BriefPlan.*;

public final class Brief {
    // Optional weather station. Leave blank to avoid automatic weather requests.
    static final String CITY="", STATION="";
    static final String NMC="https://www.nmc.cn/";
    static final String PAPER="https://cache.thepaper.cn/contentapi/wwwIndex/rightSidebar";
    static final String SINA="https://top.news.sina.com.cn/ws/GetTopDataList.php?top_type=";
    static final String[] NAMES={CITY+"天气","每日热点","每周热点"};
    static final ExecutorService io=Executors.newFixedThreadPool(2);
    static final Object[] locks={new Object(),new Object(),new Object()};
    static volatile boolean fetching;
    static volatile long nextAttempt;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("briefs",0);}
    static long now(){return System.currentTimeMillis();}
    static JSONObject get(String address)throws Exception{
        HttpsURLConnection h=(HttpsURLConnection)new URL(address).openConnection();
        h.setConnectTimeout(5000);h.setReadTimeout(6500);h.setUseCaches(false);h.setInstanceFollowRedirects(false);
        h.setRequestProperty("Accept","application/json,*/*");h.setRequestProperty("User-Agent","XiaoDeng/1.0 Android");
        try{
            if(h.getResponseCode()!=200)throw new IOException("HTTP "+h.getResponseCode());
            try(InputStream in=h.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))>0){if(out.size()+n>1300000)throw new IOException("size");out.write(buf,0,n);}
                String raw=out.toString("UTF-8");
                return new JSONObject(raw.substring(raw.indexOf('{'),raw.lastIndexOf('}')+1));
            }
        }finally{h.disconnect();}
    }
    static JSONObject cache(Context c,int k){
        try{return new JSONObject(prefs(c).getString("v"+k,"{}"));}catch(Exception e){return new JSONObject();}
    }
    static String degree(double t){
        return !Double.isFinite(t)||Math.abs(t)>75?"":String.format(Locale.CHINA,"%.1f",t).replaceFirst("\\.0$","");
    }
    static String condition(JSONObject x){
        String v=x.optString("info");return v.matches("[\\p{IsHan}转到]{1,15}")?v:"";
    }
    static JSONObject weather()throws Exception{
        JSONObject a=get("https://www.nmc.cn/rest/weather?stationid="+STATION).getJSONObject("data");
        JSONObject real=a.getJSONObject("real"),w=real.getJSONObject("weather"),wind=real.getJSONObject("wind");
        if(!CITY.equals(real.getJSONObject("station").getString("city")))throw new IOException("station");
        long ts=parseTime(real.getString("publish_time"));
        String t=degree(w.getDouble("temperature"));
        if(ts<=0||ts>now()+300000||now()-ts>7200000L||t.isEmpty())throw new IOException("obs");
        String f=degree(w.optDouble("feelst")),d=wind.optString("direct",""),speed=wind.optString("power","");
        int humidity=w.optInt("humidity",-1);String sky=condition(w);
        String other=(f.isEmpty()?"":"体感 "+f+"℃，")+(humidity>=0&&humidity<=100?"湿度 "+humidity+"%，":"")
            +(d.matches("[\\p{IsHan}]{1,10}")?d:"")+(speed.contains("9999")?"":speed);
        JSONObject result=new JSONObject().put("at",ts).put("temp",t).put("sky",sky).put("other",other.replaceFirst("，$",""));
        JSONObject forecast=a.optJSONObject("predict");
        JSONArray days=forecast==null?null:forecast.optJSONArray("detail");
        if(days!=null)for(int i=0;i<days.length();i++){
            JSONObject item=days.optJSONObject(i);if(item==null)continue;
            List<String> parts=new ArrayList<>();
            for(String key:new String[]{"day","night"}){
                JSONObject part=item.optJSONObject(key);if(part==null)continue;
                JSONObject b=part.optJSONObject("weather");if(b==null)continue;
                String text=condition(b),value=degree(b.optDouble("temperature"));
                if(!text.isEmpty()||!value.isEmpty())parts.add(("day".equals(key)?"白天":"夜间")+text+(value.isEmpty()?"":" "+value+"℃"));
            }
            if(!parts.isEmpty())result.put(item.optString("date"),String.join("，",parts));
        }
        return result;
    }
    static boolean article(String link){
        return link.matches("https://www\\.thepaper\\.cn/newsDetail_forward_[0-9]{5,12}|https://[a-z.]+\\.sina\\.com\\.cn/[a-zA-Z0-9_./-]{1,250}\\.shtml");
    }
    static void collect(List<JSONObject> out,JSONArray items,boolean paper,int kind,long at)throws Exception{
        for(int i=0;i<items.length();i++){
            JSONObject item=items.optJSONObject(i);if(item==null)continue;
            String title=clean(item.optString(paper?"name":"title",""));
            long when=paper?item.optLong("pubTimeLong",0):parseTime(item.optString("create_date")+" "+item.optString("create_time"));
            String link=paper?"https://www.thepaper.cn/newsDetail_forward_"+item.optString("contId"):item.optString("url").replaceFirst("^http:","https:");
            if(!valid(when,at,kind)||!article(link)||title.length()<5||title.length()>105||title.contains("\ufffd"))continue;
            boolean dup=false;
            for(JSONObject prev:out)if(prev.optString("url").equals(link)||duplicate(title,prev.optString("title"))){dup=true;break;}
            if(!dup)out.add(new JSONObject().put("title",title).put("time",when).put("url",link).put("source",paper?"澎湃新闻":"新浪新闻"));
        }
    }
    static JSONObject news(int k)throws Exception{
        long at=now();List<JSONObject> items=new ArrayList<>();
        if(k==DAY)try{collect(items,get(PAPER).getJSONObject("data").getJSONArray("hotNews"),true,k,at);}
        catch(Exception e){Log.w("XD","Daily feed "+e.getClass().getSimpleName());}
        if(k==WEEK||items.size()<5){
            String date=local(at).format(DateTimeFormatter.ofPattern("yyyyMMdd",Locale.ROOT));
            String link=SINA+(k==WEEK?"week":"day")+"&top_cat=www_www_all_suda_suda&top_time="+date+"&top_show_num=50&top_order=DESC&js_var=hot";
            try{collect(items,get(link).getJSONArray("data"),false,k,at);}catch(Exception e){Log.w("XD","Ranking "+e.getClass().getSimpleName());}
        }
        if(items.isEmpty())throw new IOException("empty");
        List<JSONObject> ranked=new ArrayList<>();Set<LocalDate> dates=new HashSet<>();
        if(k==WEEK)for(JSONObject it:items)if(dates.add(local(it.optLong("time")).toLocalDate()))ranked.add(it);
        for(JSONObject it:items)if(!ranked.contains(it))ranked.add(it);
        return new JSONObject().put("rows",new JSONArray(ranked.subList(0,Math.min(12,ranked.size()))));
    }
    public static final class Page {
        public String title="",summary="",meta="",speech="";
        public boolean stale,ok;
        public final List<JSONObject> rows=new ArrayList<>();
    }
    static Page render(JSONObject data,int kind,boolean failed,long at)throws Exception{
        int k=kind==TOMORROW?WEATHER:kind;
        Page page=new Page();page.title=NAMES[k];long saved=data.optLong("saved");
        page.stale=failed;
        page.meta=(failed?"离线或源站不可用 · 缓存 ":"更新 ")+stamp(saved);
        if(k==WEATHER){
            long observed=data.optLong("at",0);if(observed>at+300000||at-observed>2*3600000L)return empty(k);
            String sky=data.optString("sky"),temp=data.getString("temp");
            LocalDate day=local(at).toLocalDate();
            String today=data.optString(day.toString()),tomorrow=data.optString(day.plusDays(1).toString());
            page.title=CITY+"  "+temp+"℃"+(sky.isEmpty()?"":"  "+sky);
            page.meta="中央气象台  ·  "+stamp(observed)+" 实况"+(failed?"  ·  缓存":"");
            page.summary=data.optString("other")+(today.isEmpty()?"":"\n今天  "+today)+(tomorrow.isEmpty()?"":"\n明天  "+tomorrow);
            String current=CITY+local(observed).format(DateTimeFormatter.ofPattern("H点mm分",Locale.CHINA))+"实况，"+sky+"气温"+temp+"℃，"+data.optString("other")+"。";
            page.speech=(failed?"这是缓存。":"")+(kind==TOMORROW?(tomorrow.isEmpty()?"暂时没有明天的预报。":CITY+"明天，"+tomorrow):current+today);
            page.speech=page.speech.replaceAll("-([0-9])","零下$1").replace("℃","度").replaceAll("(\\d+)%","百分之$1");
        }else{
            if(saved<=0||saved>at+60000||at-saved>(k==DAY?6:24)*3600000L)return empty(k);
            JSONArray a=data.getJSONArray("rows");
            for(int i=0;i<a.length();i++){
                JSONObject obj=a.getJSONObject(i);
                if(valid(obj.optLong("time"),at,k)&&article(obj.optString("url")))page.rows.add(obj);
            }
            if(page.rows.isEmpty())return empty(k);
            page.meta=(k==DAY?"近 24 小时":"近 7 天")+"  ·  "+page.meta;
            StringBuilder s=new StringBuilder(failed?"这是缓存的":"").append(NAMES[k]).append("。");
            for(int i=0;i<Math.min(k==DAY?3:5,page.rows.size());i++){
                JSONObject row=page.rows.get(i);
                s.append(i+1).append("，").append(row.optString("title")).append("。");
            }
            page.speech=s.toString();
        }
        page.ok=true;return page;
    }
    static Page empty(int k){
        Page p=new Page();p.title=NAMES[k];p.meta="暂时无法更新";p.summary="请检查手机网络，稍后刷新。";p.speech="没有可核实的"+NAMES[k]+"，请稍后再试。";return p;
    }
    public static Page load(Context c,int kind,boolean force){
        int k=kind==TOMORROW?WEATHER:kind;
        if(k==WEATHER&&(CITY.isEmpty()||STATION.isEmpty())){
            Page p=empty(k);p.meta="未配置气象站";p.speech=p.summary="请先在 Brief.java 设置天气城市与气象站。";return p;
        }
        synchronized(locks[k]){
            JSONObject data=cache(c,k);long saved=data.optLong("saved"),age=now()-saved;
            boolean failed=prefs(c).getBoolean("err"+k,false);
            if(force||failed||age<0||age>=(k==WEATHER?15:30)*60000L){
                try{
                    JSONObject fresh=k==WEATHER?weather():news(k);
                    fresh.put("saved",now());data=fresh;failed=false;
                    prefs(c).edit().putString("v"+k,data.toString()).putBoolean("err"+k,false).apply();
                }catch(Exception e){
                    failed=true;prefs(c).edit().putBoolean("err"+k,true).apply();
                    Log.w("XD","Feed "+k+" "+e.getClass().getSimpleName());
                }
            }
            try{return render(data,kind,failed,now());}catch(Exception e){return empty(k);}
        }
    }
    static String chip(Context c){
        SharedPreferences p=prefs(c);JSONObject w=cache(c,WEATHER);long age=now()-w.optLong("at");
        if(age>7200000L||age< -300000L)return CITY+"天气  ›";
        return CITY+" "+w.optString("temp")+"℃"+(p.getBoolean("err0",false)?" 缓存":"  ›");
    }
    static void refreshWeather(Context c){
        if(CITY.isEmpty()||STATION.isEmpty()||fetching||now()<nextAttempt)return;
        Context app=c.getApplicationContext();fetching=true;nextAttempt=now()+5*60000L;
        io.execute(()->{try{load(app,WEATHER,false);}finally{fetching=false;}});
    }
}
