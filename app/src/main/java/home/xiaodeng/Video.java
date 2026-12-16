package home.xiaodeng;
import java.util.regex.*;

/** Only titles and episode numbers may leave this parser. No paths or arbitrary URLs. */
public final class Video {
    static final String BRAND="腾讯(?:视频|视屏|视讯)";
    static final String PLAY="(?:我想要看|我想看|我要看|我想播放|我要播放|我想要播放|播放|放一下|放|看)";
    static final String SEARCH="(?:搜索一下|搜一下|搜索|搜一搜|搜|查找|找一下|找)";
    static final String KIND="(?:电视剧|连续剧|电视连续剧|动漫|动画片|剧集)";
    static final Pattern EP=Pattern.compile("第([0-9零〇一二三四五六七八九十百千两]{1,8})(?:集|级|话)(?:的?((?:普通话|国语|中配|中文配音|日语|日文)版?))?$");
    static int number(String s){
        if(s.matches("[0-9]{1,4}"))return Integer.parseInt(s);
        s=s.replace('两','二').replace('〇','零');
        if(!s.matches("[零一二三四五六七八九十百千]+"))return -1;
        int total=0,current=0,prior=10000;
        for(char c:s.toCharArray()){
            int digit="零一二三四五六七八九".indexOf(c);
            if(digit>=0){current=current*10+digit;continue;}
            int unit=c=='十'?10:c=='百'?100:1000;
            if(unit>=prior||current>9)return -1;
            total+=(current==0?1:current)*unit;prior=unit;current=0;
        }
        return total+current;
    }
    static String prepare(String mode,String name){
        String title=name.trim().replaceAll("[《》]","").replaceAll("[【\\[]","（").replaceAll("[】\\]]","）")
            .replaceFirst("^(?:一下)?(?:一部)?"+KIND+"?","").trim();
        if(title.isEmpty())return mode;
        int number=1;
        if(mode.equals("play")){
            Matcher m=EP.matcher(title);
            if(m.find()){
                number=number(m.group(1));title=title.substring(0,m.start()).replaceFirst("的$","").trim();
                if(number<=0||number>9999||title.isEmpty())return "invalid";
                if(m.group(2)!=null)title+=m.group(2);
            }
        }
        if(!title.matches("[\\p{L}\\p{N}_ ·：:（）()，、.！!？?\\-]{1,64}"))return "invalid";
        return mode+"|"+(mode.equals("play")?number:0)+"|"+title;
    }
    static String parse(String q){
        String s=q.replaceFirst("^(?:麻烦你|麻烦|请你|请)?(?:帮我|给我|替我)?","")
            .replaceFirst("^(?:用|在|让)?(?:我的)?(?:电脑|台式机)(?:上面|上|端)?(?:帮我|给我)?","")
            .replaceFirst("(?:吧|好吗|谢谢)$","");
        String prefix="^(?:打开|启动|用|在|从|通过|进入|打开一下)?(?:电脑上的|电脑上|电脑)?"+BRAND+"(?:客户端)?(?:里面|上面|上|里)?(?:然后|再|并|帮我|给我)?";
        String rest=s.replaceFirst(prefix,"");
        boolean explicit=!rest.equals(s);
        if(explicit&&rest.isEmpty())return "open";
        String step=rest.replaceFirst("^(?:切换到|换到|跳到|切到|播放|放|看|我要看|我想看|给我放|帮我放)","");
        if(step.matches("下(一)?[集级话]"))return "step|0|next";
        if(step.matches("上(一)?[集级话]"))return "step|0|prev";
        if(rest.matches("(?:我|现在|当前|刚才|我现在)?(?:看|播放|播)?(?:到|的是|到的)?第几[集级话](?:了|啦)?|看到哪一集了|看到哪集了"))return "step|0|current";
        if(rest.matches("继续看|接着看|继续看这一集|再放一遍这集|重播本集"))return "step|0|again";
        Matcher jump=EP.matcher(step);
        if(jump.matches()&&jump.group(2)==null){
            int n=number(jump.group(1));
            return n>0&&n<=9999?"step|"+n+"|jump":"invalid";
        }
        if(explicit&&rest.matches(SEARCH+".*"))return prepare("search",rest.replaceFirst("^"+SEARCH,""));
        if(!explicit&&s.matches(SEARCH+BRAND+".+"))return prepare("search",s.replaceFirst("^"+SEARCH+BRAND,""));
        if(!rest.matches(PLAY+".*"))return "";
        String name=rest.replaceFirst("^"+PLAY+"(?:一下)?","");
        if(!explicit&&name.matches(BRAND+".*")){
            name=name.replaceFirst("^"+BRAND+"(?:上的|的)?","");explicit=true;
        }
        if(!explicit&&!name.matches("(?:一部)?"+KIND+".*")&&!EP.matcher(name).find()&&!rest.matches("(?:我要看|我想看|我想要看|我想播放|我要播放|播放).+"))return "";
        if(!explicit&&!name.matches("(?:一部)?"+KIND+".+")&&name.matches(".*(?:歌曲|首歌|音乐|音频|歌单|闹钟|下一首|上一首|电脑|关机|锁屏|删除|执行|手机|日程|安排|计划|提醒|几点|电量|任务进度|拍摄清单|天气).*|什么.*|怎么.*|视频|歌|电影|一首.*"))return "";
        return prepare("play",name);
    }
    static String reply(String query,String code){
        if(code.matches("(episode|sentvideo|webepisode),[1-9][0-9]{0,3}")){
            String episode=code.substring(code.indexOf(',')+1);
            return (code.startsWith("episode,")?"腾讯视频窗口显示第":code.startsWith("webepisode,")?"已请求浏览器播放第":"已请求腾讯视频播放第")+episode+"集";
        }
        String[] parts=query.split("\\|",3);
        String title=parts[2];
        switch(code){
            case "noplay":return "没找到唯一的在播剧集，请说剧名和集数。";
            case "notfound":return "没有匹配的剧集，已保留当前播放。";
            case "changed":return "播放窗口已变化，已取消换集。";
            case "limit":return "没有这一集，仍然保留当前播放。";
            case "searched":return "已在电脑上搜索腾讯视频，"+title;
            case "sentvideo":return "已请求腾讯视频播放"+title+"第"+parts[1]+"集";
            case "webepisode":return "已请求浏览器打开"+title+"第"+parts[1]+"集";
            case "searchonly":return "未核实对应集数，已打开腾讯视频搜索结果，请在电脑选集。";
            default:return "没有完成，请检查电脑上的腾讯视频和网络。";
        }
    }
}
