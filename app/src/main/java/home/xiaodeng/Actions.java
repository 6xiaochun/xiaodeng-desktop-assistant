package home.xiaodeng;
import java.util.Locale;

public final class Actions {
    private Actions(){}
    public enum Op {
        NONE, POWER, PHONE_SPACE, VOLUME_UP, VOLUME_DOWN, NEXT, CALC, CLOCK, AGENDA, MAIL, WIFI, HOME, BIG_CLOCK, EXIT_CLOCK,
        KIT, TRIP, GUIDE, PC_STATUS, DISK_C, DISK_D, MEMORY, UPTIME, BOTH, PC_UP, PC_DOWN, BLOCK
    }
    public static Op parse(String request){
        String q=request.toLowerCase(Locale.ROOT).replaceFirst("^(麻烦你|请你|麻烦|请|能不能|能否|可以)?(帮我|给我|替我)?","")
            .replaceFirst("(一下子|一下|吧|好吗|好不好|可以吗|行吗|谢谢)$","")
            .replaceFirst("^(我想知道|告诉我|查一下|看一下|看看|看下|查查|查看|检查一下|查下|检查|查询)","")
            .replace("打开一下","打开").replace("我的手机","手机").replace("我的电脑","电脑")
            .replace("台式机","电脑").replace("计算机上的","电脑上的")
            .replaceFirst("^手机(还有|还剩|有|剩)多少(店|遍|点|垫|殿|电了)$","手机$1多少电")
            .replaceFirst("^(调大|调高|调低|调小|增大|减小|提高|降低)(电脑|手机)?(的)?(音量|声音)$","$2$4$1");
        if(q.matches("(设备状态|设备情况|手机和电脑(的)?(状态|情况)|手机电量和电脑状态|手机和电脑)"))return Op.BOTH;
        if(q.matches("手机(的)?(电量|电池|电池电量|充电状态|状态|还有多少电量?|还剩多少电量?|剩余电量|剩多少电|电量还剩多少|电量还有多少|有多少电|充了多少电|有没有在充电)|还剩多少电|还有多少电|电量|剩余电量|电量多少"))return Op.POWER;
        if(q.matches("手机.*(存储空间|空间|容量)(多少|还有多少|还剩多少|剩多少|够吗)?|手机内存还剩多少"))return Op.PHONE_SPACE;
        if(q.matches("(下一个|下一次|最近的|现在的|我的)?闹钟(是|在|到)?(几点钟?|什么时候|什么时间|几点响|几点的|设在几点)|下一个闹钟|有没有闹钟"))return Op.NEXT;
        if(q.matches("你(都)?(能|会)(做|干)?(什么|啥)(事|事情)?|有什么功能|语音帮助|帮助|有哪些指令"))return Op.GUIDE;
        if(q.matches("(进入|打开|开启|切换到|切到)?(大钟|大时钟|时钟)模式|只显示时间|放大时钟"))return Op.BIG_CLOCK;
        if(q.matches("(退出|关闭|离开)(大钟|大时钟|时钟)模式|恢复面板"))return Op.EXIT_CLOCK;
        if(q.matches("(返回|回到|打开)(小灯|小灯面板|主面板|面板|主页)|回到小灯桌面"))return Op.HOME;
        if(q.matches("(准备)?出门拍摄|出门拍摄检查清单|拍摄清单|准备拍摄|我要去拍照了"))return Op.KIT;
        if(q.matches("电脑(的)?(运行情况|运行状态|状态怎么样|现在怎么样|状态|情况|是否在线|在线吗|开着吗)"))return Op.PC_STATUS;
        if(q.matches("电脑(已经|的)?(开机|开了|运行|开机了|运行了|开机时间|开机多长时间|开机时长)(多久|多长时间|多长时间了|多久了|多少时间|多少时间了)?")&&!q.equals("电脑开机"))return Op.UPTIME;
        if(q.matches("电脑(的)?(内存|运行内存)(使用情况|还剩多少|占用|占用多少|用了多少|使用率|怎么样|还有多少)?"))return Op.MEMORY;
        if(q.matches("(电脑)?(的)?(c盘|西盘|系统盘|硬盘|磁盘|d盘|地盘)(还)?(有|剩|剩余|可用)?(下)?(多少)?(可用)?(空间|容量|存储空间|空间了)?(还有多少|还剩多少)?"))
            return q.matches(".*(d盘|地盘).*")?Op.DISK_D:Op.DISK_C;
        if(q.matches("电脑(还)?(有|剩)?(多少)?(存储空间|空间|硬盘空间)(还有多少|还剩多少)?"))return Op.DISK_C;
        if(q.matches("(你|你的|手机的?|小灯的?)?(声音|音量)(有点|有些|太|好|很)?(小|低|轻)(了|啦|啊)?|我听不清(你说话)?|大点声|大声一点儿"))return Op.VOLUME_UP;
        if(q.matches("(你|你的|手机的?|小灯的?)?(声音|音量)(有点|有些|太|好|很)(大|高|响)(了|啦|啊)?|小点声"))return Op.VOLUME_DOWN;
        String level=q.replaceFirst("^把","").replaceFirst("^(手机|电脑|你|自己)(的)?","").replaceFirst("^(媒体)?(音量|声音|声儿)","").replaceFirst("^(再调|调得|调的|调|再|开|放)","").replaceFirst("(一点点|一点儿|一点|一格|一些|点儿|点)$","");
        if(q.matches(".*(声音|音量|声儿).*|大声(点|一点)|小声(点|一点)")){
            if(level.matches("大|高|提高|加|加大|大声|增大|增加|调高|放大"))return q.contains("电脑")?Op.PC_UP:Op.VOLUME_UP;
            if(level.matches("小|低|降低|减|减小|小声|减少|调低|调小"))return q.contains("电脑")?Op.PC_DOWN:Op.VOLUME_DOWN;
        }
        if(q.matches("^(打开|启动|进入|调出|帮我打开|切到|跳到).*")){
            String app=q.replaceFirst("^(打开|启动|进入|调出|帮我打开|切到|跳到)(手机上|手机)?(的)?","");
            if(app.matches("计算器|计算机"))return Op.CALC;
            if(app.matches("时钟|系统时钟|系统闹钟|闹钟|闹钟列表"))return Op.CLOCK;
            if(app.matches("日历|系统日历"))return Op.AGENDA;
            if(app.matches("邮箱|邮件|outlook|微软邮箱"))return Op.MAIL;
            if(app.matches("无线网络设置|无线设置|wifi设置|无线局域网设置"))return Op.WIFI;
            if(app.matches("(出门)?拍摄(检查)?清单|摄影清单|设备清单|装备清单|检查清单"))return Op.KIT;
            if(app.matches("(异地)?(拍摄)?路费(计算器|计算)?"))return Op.TRIP;
        }
        if(q.matches(".*(手机|电脑|音量|地盘|西盘|[cd]盘).*") && q.matches("^(打开|启动|进入|关掉|关闭|删除|执行|帮我|把|不要|别|调小|调大).*"))return Op.BLOCK;
        return Op.NONE;
    }
}
