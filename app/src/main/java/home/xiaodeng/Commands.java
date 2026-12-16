package home.xiaodeng;
import java.time.*;
import java.util.regex.*;
class Commands {
    static int number(String n){
        n=n.replace("两","二").replace("俩","二");
        if(n.matches("[0-9]{1,3}"))return Integer.parseInt(n);
        if(n.startsWith("零")&&n.length()==2)return number(n.substring(1));
        int i=n.indexOf("十");
        if(i>=0)return (i==0?1:number(n.substring(0,i)))*10+(i==n.length()-1?0:number(n.substring(i+1)));
        return n.length()==1?"零一二三四五六七八九".indexOf(n):-1000;
    }
    static final String NUM="([0-9零一二三四五六七八九十两]{1,3})";
    static LocalTime alarm(String text,LocalTime now){
        text=text.replace("分种","分钟").replace("叫醒我吧","叫醒我").replace("叫我吧","叫我").replace("分中","分钟");
        // Correct only the observed ending of a complete relative alarm request.
        text=text.replaceFirst("分钟(以后|后|和|候|厚|号|好)(将我|教我|叫我|叫窝|较我|交我|叫醒|着我|找我|脚我|喊我|提醒我|叫醒我)$","分钟后叫我");
        text=text.replaceFirst("^("+NUM+"分钟)(的)?(计时|定时|倒计时|提醒|提醒我|后提醒|后叫醒)$","$1后叫我");
        Matcher m=Pattern.compile("(?:请|帮我|设置|设个|定个|给我)*"+NUM+"分钟(?:后|以后)?(?:叫我|提醒我|的闹钟|叫醒我|闹钟)").matcher(text);
        if(m.matches()){
            int d=number(m.group(1));if(d<1||d>720)return null;
            return now.plusMinutes(d).withSecond(0).withNano(0);
        }
        m=Pattern.compile("(?:请|帮我|设置|设个|定个|给我|今天|明天)*([早上明早上午中午下午晚上凌晨]*)"+NUM+"[点时:：]"+NUM+"?(半|分|整)?(?:的闹钟|叫我|叫醒我|闹钟)").matcher(text);
        if(!m.matches())return null;
        int h=number(m.group(2)),min=m.group(3)==null?("半".equals(m.group(4))?30:0):number(m.group(3));
        if(m.group(1).matches("下午|晚上|中午")&&h<12)h+=12;
        if(m.group(1).matches("凌晨|上午|早上|明早")&&h==12)h=0;
        return h>=0&&h<24&&min>=0&&min<60?LocalTime.of(h,min):null;
    }
}
