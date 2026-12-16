package home.xiaodeng;
import android.app.*;
import android.content.*;
import android.media.AudioManager;
import android.os.*;
import android.provider.Settings;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import static home.xiaodeng.Actions.Op;

final class Phone {
    static String battery(Context c){
        BatteryManager b=c.getSystemService(BatteryManager.class);
        int level=b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        return level<0?"暂时读不到电量":"手机剩余电量百分之"+level+(b.isCharging()?"，正在充电":"");
    }
    static String run(Context c, Op op){
        try{
            switch(op){
                case POWER:return battery(c);
                case BIG_CLOCK:case EXIT_CLOCK:return Main.switchClock(op==Op.BIG_CLOCK);
                case PHONE_SPACE:return String.format(Locale.CHINA,"手机存储还剩%.1f GB",c.getFilesDir().getUsableSpace()/1073741824.0);
                case NEXT:
                    AlarmManager.AlarmClockInfo a=c.getSystemService(AlarmManager.class).getNextAlarmClock();
                    return a==null?"系统里没有下一个闹钟":"下一次闹钟是"+Instant.ofEpochMilli(a.getTriggerTime()).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M月d日H点mm分"));
                case VOLUME_UP:case VOLUME_DOWN:
                    AudioManager audio=c.getSystemService(AudioManager.class);
                    int stream=AudioManager.STREAM_MUSIC,max=audio.getStreamMaxVolume(stream);
                    int volume=audio.getStreamVolume(stream);
                    if(op==Op.VOLUME_DOWN&&volume<=1)return "已到语音回复的最低音量";
                    if(op==Op.VOLUME_UP&&volume>=max)return "手机音量已经最大了";
                    audio.setStreamVolume(stream,Math.min(max,volume+(op==Op.VOLUME_UP?1:-1)),0);
                    return "手机媒体音量调到"+audio.getStreamVolume(stream)+"格";
                case GUIDE:return "可以说，添加今日提醒带上电池，播放音乐，腾讯视频下一集，手机音量大一点，或者电脑任务写一份拍摄清单。";
                case BLOCK:return "没有执行。请说语音帮助，查看支持的操作。";
                default:break;
            }
            if(c.getSystemService(KeyguardManager.class).isKeyguardLocked())return "请先解锁手机再打开界面。查询和报时可以直接说。";
            String pkg=null;
            Intent intent=null;
            switch(op){
                case CALC:pkg="com.huawei.calculator";break;
                case CLOCK:pkg="com.android.deskclock";break;
                case AGENDA:pkg="com.android.calendar";break;
                case MAIL:pkg="com.microsoft.office.outlook";break;
                case WIFI:intent=new Intent(Settings.ACTION_WIFI_SETTINGS);break;
                case HOME:case KIT:case TRIP:
                    intent=new Intent(c,Main.class).putExtra("show",op.name());break;
                default:return "没有执行";
            }
            if(pkg!=null)intent=c.getPackageManager().getLaunchIntentForPackage(pkg);
            if(intent==null)return "这台手机没有找到对应应用";
            c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return "已请求打开";
        }catch(RuntimeException e){return "手机暂时无法执行这个操作";}
    }
    static String mediaOrPage(Context c,String code){
        try{
            int key=code.equals("play")?126:code.equals("pause")?127:code.equals("next")?87:code.equals("prev")?88:0;
            if(key!=0){
                AudioManager am=c.getSystemService(AudioManager.class);
                am.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN,key));
                am.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP,key));
                return "已发送手机播放控制";
            }
            if(c.getSystemService(KeyguardManager.class).isKeyguardLocked())return "请先解锁手机";
            String url=Remote.site(code);
            Intent intent=url!=null?new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)).setPackage("com.huawei.browser"):
                c.getPackageManager().getLaunchIntentForPackage("com.huawei.music.local");
            if(intent==null)return "手机未找到应用";
            c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return "已请求手机打开";
        }catch(RuntimeException e){return "手机无法执行这个操作";}
    }
}
