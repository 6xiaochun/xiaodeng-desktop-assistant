package home.xiaodeng;

import java.time.*;
import java.time.format.*;
import java.util.*;

public final class BriefPlan {
    public static final int WEATHER=0,DAY=1,WEEK=2,TOMORROW=3,OTHER=4;
    public static final ZoneId ZONE=ZoneId.of("Asia/Shanghai");
    static final DateTimeFormatter TS=DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm",Locale.ROOT);
    static long parseTime(String s){
        try{return LocalDateTime.parse(s.substring(0,16),TS).atZone(ZONE).toInstant().toEpochMilli();}
        catch(Exception ignored){return 0;}
    }
    static ZonedDateTime local(long t){return Instant.ofEpochMilli(t).atZone(ZONE);}
    static String stamp(long t){return local(t).format(DateTimeFormatter.ofPattern("MM-dd HH:mm",Locale.ROOT));}
    static ZonedDateTime next(int kind,long now){
        ZonedDateTime local=local(now);
        ZonedDateTime next=local.toLocalDate().atTime(kind==DAY?8:20,0).atZone(ZONE);
        if(!next.isAfter(local))next=next.plusDays(1);
        if(kind==WEEK)while(next.getDayOfWeek()!=DayOfWeek.SUNDAY)next=next.plusDays(1);
        return next;
    }
    static boolean valid(long published,long now,int kind){
        long age=now-published;
        return published>0&&age>=0&&age<=(kind==WEEK?168:24)*3600000L;
    }
    static boolean slot(int kind,long expected,long now){
        if(now<expected||now-expected>=15*60000L)return false;
        return next(kind,expected-1).toInstant().toEpochMilli()==expected;
    }
    static int intent(String input){
        String q=input.replaceFirst("^(?:麻烦你|请你|麻烦|请)?(?:帮我|给我|为我)?(?:查一下|查询|查查|说说|说一下|看看|看一下|告诉我|播报一下|播报|播放一下|播放|读一下|读读|我想听听|我想听|我想知道|我想看|听听|听一下|来个|来点|来一份)?","")
            .replaceFirst("^(?:一下|一份|一下子)","").replaceFirst("(?:吧|呢|啊|吗|呀|好吗|怎么样了|是多少|如何)$","")
            .replace("的","");
        if(q.matches("(?:本地|我们这边|这里|家里|现在|实时|今天|今日|明天|明日|今晚|此刻|当地|当前|外面|室外|最新){0,4}(?:天气|天气预报|天气实况|气温|温度|多少度|几度|会不会下雨|下雨|有没有雨|会下雨|冷不冷|下不下雨|有雨)(?:怎么样|情况|几度|多少度|多少|预报|如何|怎样|是什么|会下雨|好不好|冷不冷)?"))
            return q.contains("明天")||q.contains("明日")?TOMORROW:WEATHER;
        if(q.matches(".{1,10}(天气|天气预报|气温)(怎么样|怎样|情况|多少度)?"))return OTHER;
        if(q.matches("(?:这周|本周|每周|近七天|近7天|最近一周|过去一周|一周|最近七天|周末|这一个星期|这个星期|本星期|这星期)(?:有|都有什么|有什么|有哪些|发生了什么)?(?:热点新闻|热点|新闻热点|新闻|大事|要闻|热门新闻|热点事件|新闻摘要|新闻简报|新闻回顾)|新闻周报|每周简报|热点周报|周报"))return WEEK;
        if(q.matches("(?:今天|今日|每日|最新|现在|当日|最近|实时|当前|每天|今天最新)?(?:有|都有什么|有什么|有哪些|发生了什么)?(?:热点新闻|热点|新闻热点|新闻|要闻|热门新闻|热点事件|新闻摘要|新闻简报|新闻快报|头条新闻|新闻头条|新闻早报)|新闻日报|每日简报|热点日报|日报|早间新闻|早报"))return DAY;
        return -1;
    }
    static String clean(String s){
        return s.replaceAll("<[^>]{0,180}>","").replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").replace("&quot;","“").replace("&amp;","&").replaceAll("\\s+"," ").trim();
    }
    static boolean duplicate(String a,String b){
        a=a.replaceAll("[^\\p{L}0-9]","");b=b.replaceAll("[^\\p{L}0-9]","");
        if(a.equals(b))return true;
        if(Math.min(a.length(),b.length())<8)return false;
        int count=0;
        for(int i=2;i<a.length();i++)if(b.contains(a.substring(i-2,i+1)))count++;
        return count*10>=7*(Math.min(a.length(),b.length())-2);
    }
}
