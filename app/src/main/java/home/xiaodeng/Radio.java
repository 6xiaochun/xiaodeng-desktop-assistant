package home.xiaodeng;
import android.app.*;
import android.content.*;
import android.os.*;
import android.media.*;
import android.speech.tts.*;
import android.util.Log;
import java.util.*;
import static home.xiaodeng.BriefPlan.*;

/** Local alarms. No PC, cloud model, microphone permission or persistent network connection needed. */
public class Radio extends Service {
    static final String[] KEY={"","daily","weekly"};
    static volatile Radio active;
    static boolean enabled(Context c,int kind){return Brief.prefs(c).getBoolean(KEY[kind],true);}
    static synchronized void schedule(Context c){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        for(int k=DAY;k<=WEEK;k++){
            long due=next(k,Brief.now()).toInstant().toEpochMilli();
            String action="home.xiaodeng."+(k==DAY?"DAILY_0800":"SUNDAY_2000");
            Intent i=new Intent(c,Radio.class).setAction(action).putExtra("kind",k).putExtra("due",due);
            PendingIntent pi=PendingIntent.getForegroundService(c,820+k,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            if(!enabled(c,k)){am.cancel(pi);continue;}
            try{am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,pi);}
            catch(SecurityException ex){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,pi);}
        }
    }
    public static class Reset extends BroadcastReceiver {
        public void onReceive(Context c,Intent i){schedule(c);}
    }
    final Handler main=new Handler(Looper.getMainLooper());
    PowerManager.WakeLock wake;
    TextToSpeech voice;
    boolean alive,started;
    int kind;
    long due;
    public IBinder onBind(Intent i){return null;}
    public void onCreate(){
        super.onCreate();alive=true;active=this;
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("brief","小灯新闻播报",NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop=PendingIntent.getService(this,830,new Intent(this,Radio.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        startForeground(21,new Notification.Builder(this,"brief").setSmallIcon(R.drawable.lamp)
            .setContentTitle("小灯 · 热点新闻").setContentText("定时播报中").setOngoing(true)
            .addAction(new Notification.Action.Builder(null,"停止播报",stop).build()).build());
        wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"XiaoDeng:brief");
        wake.acquire(200000);main.postDelayed(this::stopSelf,190000);
    }
    static void silence(){
        Radio radio=active;if(radio!=null)radio.stopSelf();
        Ear e=Ear.active;if(e!=null)e.stopSpeech();
    }
    public int onStartCommand(Intent i,int flags,int id){
        if(i==null||"stop".equals(i.getAction())){silence();stopSelf();return START_NOT_STICKY;}
        if(started)return START_NOT_STICKY;
        started=true;kind=i.getIntExtra("kind",0);due=i.getLongExtra("due",0);
        schedule(this);
        if((kind!=DAY&&kind!=WEEK)||!slot(kind,due,Brief.now())||!enabled(this,kind)
            ||Brief.prefs(this).getLong("ran"+kind,0)>=due){stopSelf();return START_NOT_STICKY;}
        Brief.io.execute(()->{
            Brief.Page page=Brief.load(this,kind,true);
            main.post(()->deliver(page));
        });
        return START_NOT_STICKY;
    }
    boolean available(){
        return enabled(this,kind)&&getSharedPreferences("home",0).getBoolean("read",true)
            &&getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_MUSIC)>0;
    }
    void delivered(){
        Brief.prefs(this).edit().putLong("ran"+kind,due).apply();
        Log.i("XD","Scheduled digest started "+kind);
    }
    void deliver(Brief.Page page){
        if(!alive)return;
        if(!available()||!slot(kind,due,Brief.now())){stopSelf();return;}
        if(!page.ok){Log.w("XD","No current headlines");stopSelf();return;}
        Ear e=Ear.active;long t=SystemClock.elapsedRealtime();
        if(e!=null){
            if(!e.ttsReady||e.busy||e.muteUntil>t||e.listenUntil>t||e.shutdownAt!=0||(!e.pending.isEmpty()&&e.pendingUntil>t)){
                main.postDelayed(()->deliver(page),5000);return;
            }
            Ear.asked=Brief.NAMES[kind];e.say(page.speech,"bulletin");
            if(e.muteUntil>t){delivered();watch(e,e.utterance);}else stopSelf();
            return;
        }
        voice=new TextToSpeech(this,result->main.post(()->{
            if(!alive)return;
            if(result!=TextToSpeech.SUCCESS||!available()||voice.setLanguage(Locale.SIMPLIFIED_CHINESE)<0||Ear.active!=null){stopSelf();return;}
            voice.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                public void onStart(String id){delivered();}
                public void onDone(String id){stopSelf();}
                public void onError(String id){stopSelf();}
            });
            if(voice.speak(page.speech,TextToSpeech.QUEUE_FLUSH,null,"bulletin")==TextToSpeech.ERROR)stopSelf();
        }),"com.iflytek.speechsuite");
    }
    void watch(Ear e,String id){
        if(alive&&e.running&&id.equals(e.utterance)&&SystemClock.elapsedRealtime()<e.muteUntil)main.postDelayed(()->watch(e,id),1000);
        else stopSelf();
    }
    public void onDestroy(){
        alive=false;active=null;main.removeCallbacksAndMessages(null);
        if(voice!=null){voice.stop();voice.shutdown();}
        if(wake!=null&&wake.isHeld())wake.release();
        super.onDestroy();
    }
}
