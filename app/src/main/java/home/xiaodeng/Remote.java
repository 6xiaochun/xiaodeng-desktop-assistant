package home.xiaodeng;
import java.util.*;
import java.util.regex.*;

/** Fixed targets only. A website name or a path from speech is never directly opened. */
public final class Remote {
    public static final Map<String,String> NAMES=new LinkedHashMap<>();
    private static final Map<String,String> SPOKEN=new HashMap<>();
    private static void add(String code,String label,String... alternatives){
        NAMES.put(code,label);SPOKEN.put(label.toLowerCase(Locale.ROOT),code);
        for(String a:alternatives)SPOKEN.put(a,code);
    }
    static {
        add("tencent","腾讯视频","腾讯视频客户端","腾讯视屏","腾讯视频软件");
        add("qqmusic","QQ音乐","扣扣音乐","球球音乐","秋秋音乐","q音乐","扣音乐","qq音乐播放器","音乐播放器");
        add("wechat","微信","威信","电脑微信");
        add("photoshop","Photoshop","ps","皮埃斯","修图软件");
        add("lightroom","Lightroom","lr","莱特鲁姆");
        add("jianying","剪映","剪影","剪映专业版","简影");
        add("steam","Steam","斯蒂姆","steam客户端");
        add("browser","谷歌浏览器","浏览器","chrome");
        add("notepad","记事本","笔记本");
        add("calc","计算器","计算机");
        add("biliapp","哔哩哔哩客户端","b站客户端","哔哩哔哩应用");
        add("bili","哔哩哔哩","b站","币站","必站","比站","毕站","bilibili","哔哩哔哩官网","比利比利","哔站");
        add("baidu","百度","百度首页","百度搜索");
        add("youtube","YouTube","油管");
        add("bing","必应","必应搜索");
        add("google","谷歌","google","谷歌搜索");
        add("gpt","ChatGPT","gpt","chatgpt官网");
        add("deepseek","DeepSeek","深度求索");
        add("mail","Outlook网页","网页邮箱");
        add("douyin","抖音");
        add("xhs","小红书");
        add("github","GitHub");
    }
    public static String parse(String text){
        String q=text.toLowerCase(Locale.ROOT).replaceAll("\\s","")
            .replaceFirst("^(麻烦你|请你|麻烦|请|能不能|可以)?(帮我|给我|替我)?","")
            .replaceFirst("(一下|吧|好吗|谢谢)$","").replace("台式机","电脑")
            .replace("打开一下","打开").replace("播放一下","播放");
        if(q.matches("(查询|查看|查一下|看看)?(电脑)?(任务|人物|文档)(的)?(进度|进展|完成了吗|写完了吗|写好了吗|怎么样了|状态|好了吗|做完了吗)|查询进度|查看进度"))return "jobstate";
        boolean phone=q.contains("手机");
        boolean pc=q.contains("电脑");
        if(phone&&pc)return "";
        String target=phone?"phone:":"";
        String rest=q.replaceFirst("^((在|让|用|把)(我的)?|我的)?(电脑|手机)(上面|上的|端|上|里|的)?(帮我|给我)?","");
        if(rest.matches("(给我|帮我)?(播放|放|继续播放|继续放|来|恢复播放)(一首|首|点|一段|一下)?(音乐|歌曲|歌|歌儿|qq音乐|扣扣音乐)|播放|继续播放|放歌|放首歌听听|我想听歌|我想听音乐"))return target+"play";
        if(rest.matches("暂停(一下|播放)?(音乐|歌曲|放歌|这首歌)?|停止(播放)?(音乐|放歌)|把音乐暂停(一下)?|音乐暂停|暂停一下音乐"))return target+"pause";
        if(rest.matches("(播放|切到|换到|切换到)?下一(首|曲)(歌)?|切歌|换(一)?首歌?"))return target+"next";
        if(rest.matches("(播放|切到|切换到)?上一(首|曲)(歌)?"))return target+"prev";
        if(!rest.matches("^(打开|启动|进入|访问|上|看|调出).*"))return "";
        String app=rest.replaceFirst("^(打开|启动|进入|访问|上|看|调出)(一下)?(我的)?(电脑|手机)?(上面|上|里)?(的)?(网站)?","")
            .replaceFirst("(的网站|网站|网页端|主页)$","");
        String code=SPOKEN.get(app);
        if(phone && app.matches("音乐|音乐播放器|华为音乐|本地音乐"))return "phone:music";
        if(code==null)return "";
        if(phone)return Remote.site(code)!=null?"phone:"+code:"";
        if(!pc&&app.matches("计算器|计算机"))return "";
        return code;
    }
    public static String site(String code){
        switch(code){
            case "tencent":return "https://v.qq.com/";
            case "bili":return "https://www.bilibili.com/";
            case "baidu":return "https://www.baidu.com/";
            case "youtube":return "https://www.youtube.com/";
            case "bing":return "https://www.bing.com/";
            case "google":return "https://www.google.com/";
            case "gpt":return "https://chatgpt.com/";
            case "deepseek":return "https://chat.deepseek.com/";
            case "mail":return "https://outlook.live.com/";
            case "douyin":return "https://www.douyin.com/";
            case "xhs":return "https://www.xiaohongshu.com/";
            case "github":return "https://github.com/";
            default:return null;
        }
    }
    public static boolean unclear(String q){
        return q.length()<=2&&!q.matches("你好|您好|再见|谢谢|早安|晚安|早上|早|天气|笑话|继续|好的|在吗|没事|不用");
    }
    public static String job(String text){
        Matcher m=Pattern.compile("^(?:请|帮我|新建|布置)?(?:电脑任务|电脑人物|交给电脑|交给[cC]odex|[cC]odex任务)(?:是|帮我|给我|[:：])?(.+)$").matcher(text);
        return m.matches()?m.group(1).trim():"";
    }
    public static String reply(String cmd,String result){
        switch(result){
            case "webhome":return "已请求打开腾讯视频网页版";
            case "opened":return "已打开QQ音乐，暂未确认播放，请检查播放列表";
            case "nomedia":return "没有可控制的播放会话";
            case "key":return "已发送切歌按键";
            case "queued":return "电脑已收到任务，稍后说任务进度查看结果。";
            case "working":return "电脑还在生成文档";
            case "busy":return "上一个任务还在处理，稍后再试";
            case "done":return "任务已完成，新文件在电脑桌面的小灯任务文件夹里。";
            case "idle":return "电脑助手本次启动后还没有任务";
            case "auth":return "请先在电脑上登录 Codex";
            case "timeout":return "电脑任务超时，未生成文件";
            case "missing":return "电脑上没有找到对应应用";
            case "ok":
                switch(cmd){
                    case "play":return "已请求播放";
                    case "pause":return "已请求暂停";
                    case "next":return "已请求下一首";
                    case "prev":return "已请求上一首";
                    default:if(NAMES.containsKey(cmd))return "已请求电脑打开"+NAMES.get(cmd);
                }
        }
        return "操作没有完成，请检查电脑端状态。";
    }
}
