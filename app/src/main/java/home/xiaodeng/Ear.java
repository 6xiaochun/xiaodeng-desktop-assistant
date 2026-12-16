package home.xiaodeng;
import android.app.*;
import android.content.*;
import android.os.*;
import android.media.*;
import android.speech.tts.*;
import android.util.Log;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import org.json.*;
import org.vosk.*;
import java.util.regex.*;

public class Ear extends Service {
    static volatile String status="点一下说话",answer="",asked="";
    static volatile Ear active;
    static volatile boolean ready,hearing;
    static final String TAG="XD";
    final Handler ui=new Handler(Looper.getMainLooper());
    final ExecutorService work=Executors.newSingleThreadExecutor();
    volatile boolean running,ttsReady,busy;
    volatile long listenUntil,muteUntil;
    volatile String speaking="",utterance="";
    long utteranceId;
    String draft="";
    boolean readyToConfirm;
    volatile int reset;
    TextToSpeech tts;
    PowerManager.WakeLock wake;
    SharedPreferences prefs;
    long pendingUntil,shutdownAt,writingUntil,retryUntil;
    long titleUntil;
    String titleMode="";
    String pending="";
    boolean rehearsal;
    public IBinder onBind(Intent in){return null;}
    static void start(Context c,String cmd){
        c.startForegroundService(new Intent(c,Ear.class).putExtra("cmd",cmd));
    }
    public void onCreate(){
        super.onCreate();active=this;prefs=getSharedPreferences("home",0);running=true;
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("mic","小灯语音",NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,Ear.class).putExtra("cmd","stop"),PendingIntent.FLAG_IMMUTABLE);
        startForeground(7,new Notification.Builder(this,"mic").setSmallIcon(R.drawable.lamp)
            .setContentTitle("小灯 · 本地语音识别").setContentText("唤醒词在手机处理，不保存录音")
            .setContentIntent(PendingIntent.getActivity(this,1,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE))
            .addAction(new Notification.Action.Builder(null,"停止监听",stop).build()).setOngoing(true).build());
        wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"XiaoDeng:listen");wake.acquire();
        tts=new TextToSpeech(this,code->ui.post(()->{
            if(tts==null)return;
            ttsReady=code==TextToSpeech.SUCCESS && tts.setLanguage(Locale.SIMPLIFIED_CHINESE)>=0;
            Log.i(TAG,"TTS ready="+ttsReady);
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                public void onStart(String id){Log.i(TAG,"TTS start");}
                public void onDone(String id){
                    if(!id.equals(utterance))return;
                    muteUntil=SystemClock.elapsedRealtime()+(id.startsWith("wake")?120:240);
                    reset++;Log.i(TAG,"TTS done");
                    if(id.startsWith("review"))ui.post(()->{
                        if(id.equals(utterance)&&"document".equals(pending)){
                            readyToConfirm=true;pendingUntil=SystemClock.elapsedRealtime()+24000;listenUntil=pendingUntil;
                        }
                    });
                }
                public void onError(String id){if(id.equals(utterance)){muteUntil=0;reset++;}Log.w(TAG,"TTS unavailable");}
            });
        }),"com.iflytek.speechsuite");
        new Thread(this::listen,"local-recognition").start();
    }
    public int onStartCommand(Intent in,int flags,int id){
        String cmd=in==null?"":in.getStringExtra("cmd");
        if("stop".equals(cmd)){prefs.edit().putBoolean("always",false).apply();stopSelf();return START_NOT_STICKY;}
        if("talk".equals(cmd)){stopSpeech();listenUntil=SystemClock.elapsedRealtime()+12500;}
        else if(cmd!=null&&cmd.startsWith("say:")){handle(cmd.substring(4));}
        return always()?START_STICKY:START_NOT_STICKY;
    }
    boolean always(){return prefs.getBoolean("always",false);}
    void listen(){
        File folder=new File(getFilesDir(),"vosk-model-small-cn-0.22"),done=new File(folder,".ready");
        status="正在加载离线语音";
        try{
            if(!done.exists()){
                try(ZipInputStream zin=new ZipInputStream(getAssets().open("cn.zip"))){
                    byte[] buf=new byte[65536];ZipEntry z;
                    while((z=zin.getNextEntry())!=null){
                        File out=new File(getFilesDir(),z.getName());
                        if(!out.getCanonicalPath().startsWith(folder.getCanonicalPath()+"/")&&!out.equals(folder))throw new IOException();
                        if(z.isDirectory())continue;
                        out.getParentFile().mkdirs();
                        try(FileOutputStream f=new FileOutputStream(out)){int n;while((n=zin.read(buf))!=-1)f.write(buf,0,n);}
                    }
                }done.createNewFile();
            }
            try(Model model=new Model(folder.getAbsolutePath());Recognizer rec=new Recognizer(model,16000)){
                ready=true;Log.i(TAG,"ASR ready");
                int size=Math.max(8192,AudioRecord.getMinBufferSize(16000,16,2)*3);
                short[] buf=new short[800];int gen=reset;
                WakeGate gate=new WakeGate();
                while(running){
                    if(!always() && SystemClock.elapsedRealtime()>listenUntil){
                        status="点一下说话";hearing=false;Thread.sleep(250);continue;
                    }
                    AudioRecord mic=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,16,2,size);
                    android.media.audiofx.AcousticEchoCanceler echo=null;
                    try{
                        try{
                            if(android.media.audiofx.AcousticEchoCanceler.isAvailable()){
                                echo=android.media.audiofx.AcousticEchoCanceler.create(mic.getAudioSessionId());
                                if(echo!=null){echo.setEnabled(true);Log.i(TAG,"AEC="+echo.getEnabled());}
                            }
                        }catch(RuntimeException ignored){}
                        mic.startRecording();rec.reset();gate.reset();Log.i(TAG,"Mic started");
                        boolean wasSpeaking=false;
                        long silentSince=SystemClock.elapsedRealtime();
                        while(running){
                            int n=mic.read(buf,0,buf.length);if(n<=0){Log.w(TAG,"Mic restart");Thread.sleep(700);break;}
                            long now=SystemClock.elapsedRealtime();
                            for(int i=0;i<n;i++)if(Math.abs((int)buf[i])>1){silentSince=now;break;}
                            if(now-silentSince>25000){Log.w(TAG,"Silent input, reopening mic");break;}
                            if(gen!=reset){rec.reset();gate.reset();gen=reset;}
                            if(now<muteUntil){
                                status=utterance.startsWith("review")?"正在复述 · 请听完再确认":"播报中 · 连喊两声小灯可打断";
                                if(!wasSpeaking){wasSpeaking=true;rec.reset();gate.reset();}
                                if(!always()||utterance.startsWith("wake")||utterance.startsWith("review"))continue;
                                boolean end=rec.acceptWaveForm(buf,n);
                                String part=new JSONObject(end?rec.getResult():rec.getPartialResult()).optString(end?"text":"partial").replace(" ","");
                                if(end&&WakeGate.called(part)&&WakeGate.strip(part).matches("停止播报|别读了|停止朗读|暂停播报")){
                                    ui.post(Radio::silence);rec.reset();gate.reset();continue;
                                }
                                if(WakeGate.interrupt(part,speaking)&&(end||gate.early(part,buf,n))){
                                    String interrupted=utterance;
                                    rec.reset();gate.reset();
                                    ui.post(()->{if(running&&interrupted.equals(utterance)){stopSpeech();acknowledge(true);}});
                                }
                                if(end)gate.reset();
                                continue;
                            }
                            if(wasSpeaking){wasSpeaking=false;rec.reset();gate.reset();}
                            hearing=now<listenUntil;
                            if(!always()&&!hearing)break;
                            status=hearing?"在听，请说…":busy?"正在思考…":"说「小灯」唤醒";
                            if(!rec.acceptWaveForm(buf,n)){
                                if(!hearing && !busy && gate.early(new JSONObject(rec.getPartialResult()).optString("partial").replace(" ",""),buf,n)){
                                    rec.reset();gate.reset();acknowledge(true);
                                }
                                continue;
                            }
                            gate.reset();
                            String raw=new JSONObject(rec.getResult()).optString("text").replace(" ","");
                            if(raw.isEmpty())continue;
                            boolean called=WakeGate.called(raw);
                            if(!called&&!hearing)continue;
                            if(called)raw=WakeGate.isolated(raw)?"":WakeGate.strip(raw);
                            if(raw.isEmpty()||raw.equals("你好")){
                                acknowledge(false);continue;
                            }
                            listenUntil=0;String q=raw;ui.post(()->handle(q,true));
                        }
                    }catch(IllegalStateException lost){Log.w(TAG,"Mic busy, retry");Thread.sleep(1600);}
                    finally{if(echo!=null)echo.release();mic.release();hearing=false;}
                }
            }
        }catch(Throwable e){ Log.e(TAG,"ASR "+e.getClass().getSimpleName());answer="语音未启动，请检查麦克风权限或音频占用";ui.post(this::stopSelf);}
        finally{ready=false;}
    }
    void acknowledge(boolean early){
        listenUntil=SystemClock.elapsedRealtime()+12500;
        hearing=true;status="在听，请说…";
        Log.i(TAG,early?"Wake partial":"Wake final");
        ui.post(()->{if(running)say("我在","wake");});
    }
    void stopSpeech(){utterance="";if(tts!=null)tts.stop();muteUntil=0;reset++;}
    void say(String s){say(s,"answer");}
    void say(String s,String id){
        answer=s;
        if(ttsReady && prefs.getBoolean("read",true)){
            speaking=s;utterance=id+(++utteranceId);
            muteUntil=SystemClock.elapsedRealtime()+Math.max(45000,s.length()*650L);
            if(tts.speak(s,TextToSpeech.QUEUE_FLUSH,null,utterance)==TextToSpeech.ERROR)muteUntil=0;
        }
    }
    void background(Callable<String> job){
        if(busy)return;busy=true;answer="正在处理…";
        work.execute(()->{
            String msg;try{msg=job.call();}catch(Exception e){msg="连接未成功，请检查网络和配对。";Log.w(TAG,"Network "+e.getClass().getSimpleName());}
            String r=msg;ui.post(()->{busy=false;if(running)say(r);});
        });
    }
    final Runnable countdown=new Runnable(){public void run(){
        long left=shutdownAt-SystemClock.elapsedRealtime();
        if(!running||shutdownAt==0)return;
        if(left>0){answer=(rehearsal?"演练 · ":"")+"电脑将在 "+((left+999)/1000)+" 秒后关机，随时说「小灯，取消关机」";ui.postDelayed(this,500);return;}
        shutdownAt=0;
        if(rehearsal){say("演练结束，没有发送关机请求");return;}
        if(left< -4000||busy){say("操作超时，已取消关机");return;}
        background(()->Lan.send(Ear.this,"off"));
    }};
    void confirmFromScreen(){
        if("document".equals(pending)){
            if(!readyToConfirm&&SystemClock.elapsedRealtime()<muteUntil)return;
            readyToConfirm=true;handle("确认执行");
        }else handle("lock".equals(pending)?"确认锁定":"确认关机");
    }
    void handle(String original){handle(original,false);}
    void video(String query){
        if(busy||shutdownAt!=0){say("请等上一项操作完成");return;}
        if(query.equals("open")){background(()->Lan.send(this,"tencent"));return;}
        if(query.equals("search")||query.equals("play")){
            titleMode=query;titleUntil=listenUntil=SystemClock.elapsedRealtime()+18000;
            say(query.equals("play")?"想看哪部剧？可以带上集数。":"想在腾讯视频搜索什么？");return;
        }
        if(query.equals("invalid")){say("请说简短的剧名和集数，例如三体第一集");return;}
        background(()->Lan.video(this,query));
        answer=query.startsWith("search|")?"正在搜索腾讯视频…":query.endsWith("|current")?"正在查询播放窗口…":"正在腾讯视频查找正片和集数…";
    }
    void handle(String original,boolean voice){
        String q=original.replaceAll("[\\s，。！？,?!]","").replaceFirst("^小灯","");
        if(q.isEmpty())return;
        asked=q;
        long now=SystemClock.elapsedRealtime();
        if(q.matches("取消(电脑)?关机|取消|别关机|停止关机|取消任务|不执行|算了|不用了")){
            if(shutdownAt!=0)Log.i(TAG,"Countdown cancelled");
            pending="";draft="";readyToConfirm=false;listenUntil=writingUntil=retryUntil=titleUntil=0;shutdownAt=0;ui.removeCallbacks(countdown);say("已取消等待中的操作");return;
        }
        if(shutdownAt!=0){say("正在倒计时，可以说取消关机");return;}
        if(q.matches("确认执行|确认提交|确认任务|确认生成")){
            if(!"document".equals(pending)||draft.isEmpty()||now>pendingUntil||!readyToConfirm){
                say("没有可确认的文档任务");return;
            }
            if(busy){say("请稍后再确认");return;}
            String request=draft;draft="";pending="";readyToConfirm=false;listenUntil=0;
            background(()->Lan.document(this,request));return;
        }
        if(q.matches("确认关机|确认锁定|确认锁屏")){
            String act=pending;pending="";
            if(now>pendingUntil||!(q.equals("确认关机")?"off":"lock").equals(act)){say("没有匹配的待确认操作");return;}
            if(act.equals("lock"))background(()->Lan.send(this,"lock"));
            else {shutdownAt=now+60000;Log.i(TAG,"Countdown armed, rehearsal="+rehearsal);say("六十秒后正常关机，可说小灯取消关机");ui.post(countdown);}
            return;
        }
        if("document".equals(pending)&&now<=pendingUntil){
            if(readyToConfirm){say("请说确认执行，或取消任务。");listenUntil=pendingUntil;}
            return;
        }
        pending="";draft="";readyToConfirm=false;
        boolean dictating=voice&&now<writingUntil;
        writingUntil=0;
        boolean naming=voice&&now<titleUntil;
        titleUntil=0;
        if(naming){video(Video.prepare(titleMode,q));return;}
        if(q.matches("停止播报|别读了|停止朗读|暂停播报")){
            Radio.silence();answer="已停止播报";return;
        }
        int brief=dictating?-1:BriefPlan.intent(q);
        if(brief==BriefPlan.OTHER){say("请说天气或明天天气。");return;}
        if(brief>=0){
            if(busy){say("请等当前操作完成");return;}
            background(()->Brief.load(this,brief,true).speech);
            answer=brief==BriefPlan.WEATHER||brief==BriefPlan.TOMORROW?"正在查询天气…":"正在核对新闻发布时间…";
            return;
        }
        String target=dictating?"":Remote.parse(q);
        if(!target.isEmpty()){
            if(target.startsWith("phone:"))say(Phone.mediaOrPage(this,target.substring(6)));
            else background(()->Lan.send(this,target));
            return;
        }
        String tv=dictating?"":Video.parse(q);
        if(!tv.isEmpty()){video(tv);return;}
        String task=Remote.job(original.trim().replaceFirst("^小灯[，, ]*","").replaceFirst("^(电脑任务|电脑人物)[，,：: ]+","电脑任务"));
        if(dictating&&task.isEmpty())task=original.trim();
        if(!task.isEmpty()){
            if(task.length()<2||task.length()>180||task.matches(".*[\\p{Cntrl}].*")){say("请把任务说成两到一百八十个字。");return;}
            if(busy){say("请等上一项操作完成。");return;}
            draft=task;pending="document";pendingUntil=now+Math.max(60000,task.length()*750L);
            say("准备在电脑上新建文档。"+task+"。请说确认执行，或取消任务。","review");
            return;
        }
        if(q.matches("电脑任务|电脑人物|交给电脑|新建电脑任务")){
            say("请说要写的内容，或说取消。");writingUntil=listenUntil=now+20000;return;
        }
        if(q.matches("(请|帮我)?(关闭电脑|电脑关机|关电脑|关机|关闭计算机|把电脑关掉|锁定电脑|锁电脑|电脑锁屏|锁屏|关机演练)")){
            rehearsal=q.equals("关机演练");
            boolean lock=q.contains("锁");pending=lock?"lock":"off";pendingUntil=now+23000;listenUntil=now+18000;
            say("请先保存工作。要"+(lock?"锁定电脑，请说确认锁定":"在一分钟后关机，请说确认关机")+"，也可以说取消");return;
        }
        if(q.matches("(请|帮我)?(打开电脑|电脑开机|开电脑|唤醒电脑|开机)")){background(()->Lan.send(this,"wake"));return;}
        if(q.matches("连接电脑|检查电脑|检测电脑|检查一下电脑")){background(()->Lan.send(this,"ping"));return;}
        Actions.Op op=Actions.parse(q);
        switch(op){
            case BOTH:case PC_STATUS:case UPTIME:case DISK_C:case DISK_D:case MEMORY:
                background(()->(op==Actions.Op.BOTH?Phone.battery(this)+"。":"")+Lan.report(this,op));return;
            case PC_UP:case PC_DOWN:
                background(()->Lan.send(this,op==Actions.Op.PC_UP?"louder":"softer"));return;
            case NONE:break;
            default:say(Phone.run(this,op));return;
        }
        if(q.matches("(添加今日提醒|添加今天的提醒|记下今天的提醒|今天提醒我|添加提醒|增加今日提醒).+")){
            String note=q.replaceFirst("^(添加今日提醒|添加今天的提醒|记下今天的提醒|今天提醒我|添加提醒|增加今日提醒)","");
            Notes notes=Agenda.list(this);
            if(!notes.save(notes.size(),note)){say(notes.size()>=12?"今天的提醒已满":"未添加，请检查重复或过长的提醒。");return;}
            Agenda.store(this,notes);say("已添加到今日提醒，不响铃。"+note);return;
        }
        if(q.matches("今日提醒|今天的提醒|查看提醒|今天有什么提醒|还有什么提醒|还有哪些提醒|今天还有什么提醒|读一下今日提醒")){
            String active=Agenda.note(this);say(active.isEmpty()?"今天没有待办提醒":"今天还要记得，"+active);return;
        }
        if(q.matches(".*(今天|今日|接下来|下一个).*(安排|行程|计划|日程|提醒|要做|会议|事情|有什么事).*|查看日程|我的日程")){
            String note=Agenda.note(this); say(Agenda.read(this,!q.contains("下一"))+(note.isEmpty()?"":"。今日提醒，"+note));return;
        }
        if(q.matches(".*(几点了|现在几点|现在时间|报时).*")){say("现在是"+LocalTime.now().format(DateTimeFormatter.ofPattern("H点mm分")));return;}
        LocalTime alarm=Commands.alarm(q,LocalTime.now());
        if(alarm!=null){
            try {
                AlarmRelay.schedule(this,alarm);
                ui.postDelayed(()->{
                    AlarmManager.AlarmClockInfo a=getSystemService(AlarmManager.class).getNextAlarmClock();
                    boolean ok=a!=null && Instant.ofEpochMilli(a.getTriggerTime()).atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0).equals(alarm);
                    Log.i(TAG,"Alarm matches next="+ok);
                    say(ok?"系统下一个闹钟是"+alarm.format(DateTimeFormatter.ofPattern("HH点mm分")):"未能核实这个闹钟，请查看系统时钟");
                },1900);
            }
            catch(Exception e){say("系统时钟没有接受请求");}return;
        }
        if(q.matches(".*(分钟|闹钟|闹铃|闹中|定时|倒计时|叫醒|几点叫|计时).*")){say("没有设置闹钟，请说两分钟的闹钟，或明早七点叫我。");return;}
        if(q.matches(".*(关机|锁屏|开机|电脑|日程|提醒|确认锁|叫我|关鸡|开鸡).*")){say("没有执行。请说今天有什么计划、锁定电脑或关闭电脑。");return;}
        if(q.equals("清空对话")){if(!busy){Cloud.turns.clear();asked="";say("对话已清空");}return;}
        if(voice&&Remote.unclear(q)){
            if(now<retryUntil){retryUntil=listenUntil=0;say("没有听清，暂时不执行。");}
            else{say("没听清，请再说一遍。");retryUntil=listenUntil=now+12000;}
            return;
        }
        retryUntil=0;
        if(!getSharedPreferences("vault",0).contains("ai")){say("请先通过电脑配对 DeepSeek");return;}
        background(()->Cloud.ask(this,q));
    }
    public void onDestroy(){
        running=false;active=null;ui.removeCallbacksAndMessages(null);work.shutdownNow();
        if(tts!=null){tts.stop();tts.shutdown();tts=null;}
        if(wake!=null&&wake.isHeld())wake.release();
        status="点一下说话";super.onDestroy();
    }
}
