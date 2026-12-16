package home.xiaodeng;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.provider.*;
import android.text.*;
import java.time.*;
import java.time.format.*;
import java.util.*;

public class Main extends Activity {
    static final int INK=0xfff3f6f8,SOFT=0xffa7b9c8,GOLD=0xffffca87,PANEL=0xff182e40;
    SharedPreferences p;TextView clock,date,agenda,note,status,reply,question,alarm,confirm,cancel;
    Handler handler=new Handler(Looper.getMainLooper());
    long lastMinute=-1, lastAlarm=-1;
    int dp(int a){return Math.round(a*getResources().getDisplayMetrics().density);}
    LinearLayout row(boolean vertical){
        LinearLayout l=new LinearLayout(this);l.setOrientation(vertical?1:0);l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    void add(LinearLayout l,View v,int w,int h,float weight){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(w>0?dp(w):w,h>0?dp(h):h,weight);l.addView(v,lp);
    }
    TextView label(String s,int size,int color){
        TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(1,size);
        v.setIncludeFontPadding(false);v.setGravity(Gravity.CENTER_VERTICAL);v.setMaxLines(1);v.setEllipsize(TextUtils.TruncateAt.END);return v;
    }
    void fill(View v,int color,int r){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(r));v.setBackground(g);
    }
    TextView btn(String s, Runnable run){
        TextView v=label(s,15,INK);v.setGravity(Gravity.CENTER);fill(v,PANEL,15);
        v.setOnClickListener(x->run.run());v.setMinHeight(dp(42));return v;
    }
    void gap(LinearLayout parent,int d){add(parent,new View(this),d,d,0);}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    AlertDialog.Builder dialog(String title){return new AlertDialog.Builder(this).setTitle(title);}
    void open(String pkg){
        try{Intent i=getPackageManager().getLaunchIntentForPackage(pkg);
            if(i==null){toast(pkg.contains("openai")?"本机未安装官方 ChatGPT，当前对话使用 DeepSeek":"没有找到应用");return;}
            startActivity(i);
        }catch(Exception e){toast("系统没有开放此入口");}
    }
    Dashboard home;
    private static java.lang.ref.WeakReference<Dashboard> visible=new java.lang.ref.WeakReference<>(null);
    static String switchClock(boolean expand){
        Dashboard view=visible.get();
        if(view==null||!view.hasWindowFocus())return "请先回到小灯首页";
        view.expand(expand);return expand?"已切换到大钟模式":"已返回小灯面板";
    }
    long nextCheck;
    public void onCreate(Bundle b){
        super.onCreate(b);p=getSharedPreferences("home",0);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON|WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setNavigationBarColor(0xff08121e);getWindow().setStatusBarColor(0xff08121e);
        home=new Dashboard(this);
        clock=home.clock;date=home.date;alarm=home.alarm;agenda=home.agenda;note=home.note;
        question=home.question;reply=home.reply;status=home.status;confirm=home.confirm;cancel=home.cancel;
        home.landscape.setOnClickListener(v->home.expand(!home.big));
        home.landscape.setContentDescription("切换大钟模式");
        home.items[0].setOnClickListener(v->alarms());home.items[1].setOnClickListener(v->calendarMenu());
        home.items[2].setOnClickListener(v->notes());
        home.orb.setOnClickListener(v->mic("talk"));status.setOnClickListener(v->mic("talk"));
        home.power.setOnClickListener(v->dispatch("手机电量"));
        home.news.setOnClickListener(v->new BriefWindow(this,BriefPlan.DAY));
        home.weather.setOnClickListener(v->new BriefWindow(this,BriefPlan.WEATHER));
        Radio.schedule(this);
        home.voice.setOnClickListener(v->{if(Ear.active!=null&&Ear.active.always())options();else mic("talk");});
        reply.setOnClickListener(v->{if(Ear.answer.isEmpty())help();else history();});
        question.setOnClickListener(v->{if(Ear.asked.isEmpty())help();else history();});
        confirm.setOnClickListener(v->{Ear e=Ear.active;if(e!=null)e.confirmFromScreen();});
        cancel.setOnClickListener(v->dispatch("取消"));
        Runnable[] pages={this::chat,this::alarms,this::video,this::computer,this::tools,this::options};
        for(int i=0;i<pages.length;i++){final int index=i;home.menu[i].setOnClickListener(v->pages[index].run());}
        setContentView(home);
        visible=new java.lang.ref.WeakReference<>(home);
        getSystemService(NotificationManager.class).cancel(1);
        showRequested(getIntent());
    }
    public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus)getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN);
    }
    public void onBackPressed(){if(home.big)home.expand(false);else super.onBackPressed();}
    void help(){
        dialog("试着这样说").setMessage("小灯，今天有什么计划\n小灯，添加今日提醒带上电池\n小灯，两分钟后叫我\n小灯，播放音乐\n小灯，腾讯视频下一集\n小灯，我看到第几集了\n小灯，电脑任务写一份拍摄清单\n\n点时间切换大钟，点语音圆钮说话。").setPositiveButton("知道了",null).show();
    }
    protected void onNewIntent(Intent intent){super.onNewIntent(intent);showRequested(intent);}
    private void showRequested(Intent intent){
        String page=intent.getStringExtra("show");intent.removeExtra("show");
        if("HOME".equals(page))home.expand(false);
        if("KIT".equals(page))checklist();
        if("TRIP".equals(page))trip();
    }
    void mic(String cmd){
        if(checkSelfPermission("android.permission.RECORD_AUDIO")!=0){requestPermissions(new String[]{"android.permission.RECORD_AUDIO"},10);return;}
        Ear.start(this,cmd);
    }
    void dispatch(String q){if(Ear.active!=null)Ear.active.handle(q);else mic("say:"+q);}
    public void onRequestPermissionsResult(int r,String[] a,int[] g){
        super.onRequestPermissionsResult(r,a,g);if(g.length>0&&g[0]==0){if(r==10)mic("talk");else calendars();}else toast("未授权，可在设置中开启");
    }
    long now(){return SystemClock.elapsedRealtime();}
    boolean night;
    Runnable refresh=new Runnable(){ public void run(){
        long tick=now(),min=System.currentTimeMillis()/60000;
        if(min!=lastMinute||tick>=nextCheck){
            nextCheck=tick+5000;
            Brief.refreshWeather(Main.this);
            String chip=Brief.chip(Main.this);if(!chip.contentEquals(home.weather.getText()))home.weather.setText(chip);
            LocalDateTime t=LocalDateTime.now();
            AlarmManager.AlarmClockInfo a=getSystemService(AlarmManager.class).getNextAlarmClock();
            long trigger=a==null?0:a.getTriggerTime();
            if(min!=lastMinute||lastAlarm!=trigger){
                lastMinute=min;lastAlarm=trigger;
                clock.setText(t.format(DateTimeFormatter.ofPattern("HH:mm")));
                date.setText(t.format(DateTimeFormatter.ofPattern("M月d日    EEEE",Locale.CHINA)));
                note.setText(Agenda.list(Main.this).summary());
                alarm.setText(a==null?"尚未设置":Instant.ofEpochMilli(trigger).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M月d日   HH:mm")));
                agenda.setText(Agenda.read(Main.this,false));
                night=t.getHour()>=22||t.getHour()<7;
                WindowManager.LayoutParams cfg=getWindow().getAttributes();
                float brightness=p.getBoolean("night",true)&&night?.045f:-1f;
                if(cfg.screenBrightness!=brightness){cfg.screenBrightness=brightness;getWindow().setAttributes(cfg);}
            }
            BatteryManager bat=getSystemService(BatteryManager.class);
            int level=bat.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            String battery=(bat.isCharging()?"充电中   ":"电量   ")+(level<0?"—":level+"%");
            if(!battery.contentEquals(home.power.getText()))home.power.setText(battery);
        }
        Ear e=Ear.active;boolean pending=e!=null&&!e.pending.isEmpty()&&e.pendingUntil>tick;
        boolean counting=e!=null&&e.shutdownAt!=0;
        if(pending||counting)home.expand(false);
        confirm.setVisibility(pending?0:8);cancel.setVisibility(pending||counting?0:8);
        boolean reviewing=pending&&"document".equals(e.pending)&&!e.readyToConfirm&&tick<e.muteUntil;
        confirm.setEnabled(!reviewing);confirm.setAlpha(reviewing?.4f:1f);
        String state=e==null?"点一下说话":!Ear.ready?Ear.status:tick<e.muteUntil?("document".equals(e.pending)?"正在复述，请稍候":"正在播报"):e.busy?"正在处理…":Ear.hearing?"在听，请说…":e.always()?"说「小灯」唤醒":"点一下说话";
        String badge=e!=null&&Ear.ready&&e.always()?"●  本地唤醒":"点按说话";
        if(!badge.contentEquals(home.voice.getText()))home.voice.setText(badge);
        if(!state.contentEquals(status.getText()))status.setText(state);
        home.scene(night,e==null?0:e.busy?2:tick<e.muteUntil?3:Ear.hearing?1:0);
        String line=Ear.asked.isEmpty()?"DeepSeek  ·  语音助手":"你说   "+Ear.asked;
        String output=Ear.answer.isEmpty()?"试试「今天有什么计划」":Ear.answer;
        if(!line.contentEquals(question.getText()))question.setText(line);
        if(!output.contentEquals(reply.getText()))reply.setText(output);
        handler.postDelayed(this,home.big?1000:350);
    }};
    final SharedPreferences.OnSharedPreferenceChangeListener onPrefs=(pref,key)->{lastMinute=-1;};
    protected void onResume(){super.onResume();p.registerOnSharedPreferenceChangeListener(onPrefs);if(p.getBoolean("always",false)&&Ear.active==null&&checkSelfPermission("android.permission.RECORD_AUDIO")==0)mic("listen");lastMinute=-1;handler.post(refresh);}
    protected void onPause(){p.unregisterOnSharedPreferenceChangeListener(onPrefs);handler.removeCallbacks(refresh);super.onPause();}
    void history(){dialog("小灯 · DeepSeek").setMessage(Ear.asked+"\n\n"+Ear.answer).setPositiveButton("继续聊",(d,w)->chat()).setNegativeButton("关闭",null).show();}
    EditText field(String hint){EditText x=new EditText(this);x.setHint(hint);x.setSingleLine();x.setFilters(new InputFilter[]{new InputFilter.LengthFilter(360)});return x;}
    void chat(){
        EditText x=field("输入问题或指令");
        dialog("和小灯聊 · DeepSeek").setView(x).setPositiveButton("发送",(d,w)->dispatch(x.getText().toString()))
            .setNeutralButton("说话",(d,w)->mic("talk")).setNegativeButton("清空对话",(d,w)->dispatch("清空对话")).show();
    }
    void notes(){
        Notes n=Agenda.list(this);
        if(n.size()==0){edit(n,0);return;}
        String[] rows=new String[n.size()];boolean[] done=new boolean[n.size()];
        String day=LocalDate.now().toString();
        for(int i=0;i<n.size();i++){rows[i]=n.text(i);done[i]=n.done(i);}
        dialog("今日提醒  ·  "+n.remaining().size()+" 项待办").setMultiChoiceItems(rows,done,(d,i,on)->{
            Notes latest=Agenda.list(this);
            if(!day.equals(LocalDate.now().toString())||!latest.data().equals(n.data())){d.dismiss();notes();return;}
            n.check(i,on);Agenda.store(this,n);
            ((AlertDialog)d).setTitle("今日提醒  ·  "+n.remaining().size()+" 项待办");
        }).setNeutralButton("编辑",(d,w)->dialog("选择一条提醒").setItems(rows,(a,i)->edit(n,i)).show())
          .setNegativeButton("添加",(d,w)->edit(n,n.size())).setPositiveButton("完成",null).show();
    }
    void edit(Notes n,int i){
        String day=LocalDate.now().toString();EditText text=field("只在今天显示，不响铃");
        if(i<n.size())text.setText(n.text(i));
        AlertDialog.Builder box=dialog(i==n.size()?"添加今日提醒":"编辑提醒").setView(text).setNegativeButton("取消",null);
        if(i<n.size())box.setNeutralButton("删除",(d,w)->{
            if(day.equals(LocalDate.now().toString())&&Agenda.list(this).data().equals(n.data())){n.lines.remove(i);Agenda.store(this,n);}
            else toast("列表已变化，请重新打开");
        });
        AlertDialog alert=box.setPositiveButton("保存",null).show();
        alert.getButton(-1).setOnClickListener(v->{
            if(!day.equals(LocalDate.now().toString())||!Agenda.list(this).data().equals(n.data())){alert.dismiss();toast("列表已变化，请重新打开");return;}
            if(!n.save(i,text.getText().toString())){text.setError("请输入不同的内容，最多 12 条");return;}
            Agenda.store(this,n);alert.dismiss();
        });
    }
    void calendarMenu(){
        dialog("日程").setItems(new String[]{"今天的计划","选择已同步的日历","打开 Outlook","取消选择"},(d,w)->{
            if(w==0)dispatch("今天有什么计划");if(w==1)calendars();if(w==2)open("com.microsoft.office.outlook");
            if(w==3){p.edit().remove("calendar").apply();lastMinute=-1;}
        }).show();
    }
    void calendars(){
        if(checkSelfPermission("android.permission.READ_CALENDAR")!=0){requestPermissions(new String[]{"android.permission.READ_CALENDAR"},11);return;}
        ArrayList<Long> ids=new ArrayList<>();ArrayList<String> names=new ArrayList<>();
        try(Cursor cur=getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,new String[]{"_id","calendar_displayName","account_name"},null,null,null)){
            if(cur!=null)while(cur.moveToNext()){ids.add(cur.getLong(0));names.add(cur.getString(1)+"  ·  "+cur.getString(2));}
        }catch(Exception ex){toast("日历访问失败");return;}
        if(ids.isEmpty()){toast("请先在 Outlook 账户中开启同步日历");return;}
        dialog("只显示选中的日历").setItems(names.toArray(new String[0]),(d,w)->{p.edit().putLong("calendar",ids.get(w)).apply();lastMinute=-1;}).show();
    }
    void alarms(){
        dialog("系统闹钟").setItems(new String[]{"两分钟后叫我","选择具体时刻","打开系统时钟"},(d,w)->{
            if(w==0)dispatch("两分钟后叫我");
            if(w==1)new TimePickerDialog(this,(v,h,m)->{AlarmRelay.schedule(this,LocalTime.of(h,m));lastMinute=-1;},7,30,true).show();
            if(w==2)open("com.android.deskclock");
        }).show();
    }
    void computer(){
        String[] labels={"检查电脑","状态与存储","应用和网站","音乐控制","音量调节","腾讯视频","新建文档","任务进度","电源与锁定"};
        String[][] items={{},{"电脑状态","电脑开了多久","电脑内存占用","C盘还剩多少空间","D盘还剩多少空间"},
            Remote.NAMES.values().toArray(new String[0]),{"播放音乐","暂停音乐","上一首","下一首"},
            {"电脑音量大一点","电脑音量小一点","手机音量大一点","手机音量小一点"},{},{},{},
            {"打开电脑","锁定电脑","关闭电脑","取消关机","关机演练"}};
        LinearLayout grid=row(true);grid.setPadding(dp(15),dp(4),dp(15),dp(8));
        AlertDialog sheet=dialog("我的电脑  ·  家庭局域网").setView(grid).create();
        for(int r=0;r<3;r++){
            LinearLayout line=row(false);if(r>0)gap(grid,6);add(grid,line,-1,43,0);
            for(int k=0;k<3;k++){
                int index=r*3+k;if(k>0)gap(line,6);
                TextView b=btn(labels[index],()->{
                    sheet.dismiss();
                    if(index==0||index==7)dispatch(labels[index]);
                    else if(index==5)video();
                    else if(index==6)document();
                    else dialog(labels[index]).setItems(items[index],(d,i)->dispatch((index==2?"用电脑打开":"")+items[index][i])).show();
                });
                b.setTextSize(1,14);if(index==8)b.setTextColor(GOLD);add(line,b,0,-1,1);
            }
        }
        sheet.show();
    }
    void document(){
        EditText text=field("输入要写的内容，最多 180 字");
        text.setFilters(new InputFilter[]{new InputFilter.LengthFilter(180)});
        dialog("Codex · 确认后新建文本").setView(text)
            .setPositiveButton("复述任务",(a,b)->dispatch("电脑任务，"+text.getText().toString().trim()))
            .setNeutralButton("拍摄清单示例",(a,b)->dispatch("电脑任务，写一份五条的出门拍摄设备检查清单"))
            .setNegativeButton("取消",null).show();
    }
    void video(){
        LinearLayout box=row(true);box.setPadding(dp(17),dp(3),dp(17),dp(4));
        EditText name=field("剧名和集数，如「三体第1集」");
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(64)});add(box,name,-1,44,0);
        LinearLayout episodes=row(false);add(box,episodes,-1,42,0);
        AlertDialog sheet=dialog("腾讯视频  ·  在电脑播放").setView(box)
            .setNeutralButton("打开客户端",(a,i)->dispatch("打开腾讯视频"))
            .setNegativeButton("搜索",(a,i)->dispatch("腾讯视频搜索"+name.getText().toString().trim()))
            .setPositiveButton("播放",(a,i)->dispatch("腾讯视频播放"+name.getText().toString().trim())).create();
        for(String cmd:new String[]{"上一集","第几集","下一集"}){
            if(episodes.getChildCount()>0)gap(episodes,6);
            add(episodes,btn(cmd,()->{sheet.dismiss();dispatch("腾讯视频"+cmd);}),0,-1,1);
        }
        gap(box,6);LinearLayout examples=row(false);add(box,examples,-1,38,0);
        add(examples,btn("三体 第1集",()->{name.setText("三体第1集");name.setSelection(name.length());}),0,-1,2);
        gap(examples,6);
        add(examples,btn("火影忍者 普通话 第24集",()->{name.setText("火影忍者普通话第24集");name.setSelection(name.length());}),0,-1,4);
        sheet.show();
    }
    void options(){
        String[] items={(p.getBoolean("always",false)?"关闭":"开启")+"锁屏本地唤醒",(p.getBoolean("read",true)?"关闭":"开启")+"语音播报",
            (p.getBoolean("night",true)?"关闭":"开启")+"夜间低亮度  22:00 – 07:00",(p.getBoolean("boot",false)?"关闭":"开启")+"开机恢复","日程设置","打开官方 ChatGPT","系统设置","停止语音并退出","删除 DeepSeek 密钥"};
        dialog("小灯   "+BuildConfig.VERSION_NAME).setItems(items,(d,w)->{
            if(w<4){
                String key=new String[]{"always","read","night","boot"}[w];boolean enable=!p.getBoolean(key,w==1||w==2);
                p.edit().putBoolean(key,enable).apply();lastMinute=-1;
                if(w==0){if(enable)mic("listen");else stopService(new Intent(this,Ear.class));}
            }else if(w==4)calendarMenu();else if(w==5)open("com.openai.chatgpt");
            else if(w==6)startActivity(new Intent(Settings.ACTION_SETTINGS));else if(w==7){stopService(new Intent(this,Ear.class));finish();}
            else dialog("删除后需要用 USB 重新导入").setPositiveButton("删除",(a,b)->getSharedPreferences("vault",0).edit().remove("ai").apply()).setNegativeButton("取消",null).show();
        }).show();
    }
    void tools(){
        String[] items={"异地拍摄路费","出门拍摄检查清单","手机音量大一点","手机音量小一点","手机电量","手机存储空间","下一个闹钟","设备状态","打开计算器","打开日历","语音帮助"};
        dialog("我的工具").setItems(items,(d,w)->{if(w==0)trip();else if(w==1)checklist();else dispatch(items[w]);}).show();
    }
    void checklist(){
        String[] names={"机身与备用机","镜头与滤镜","电池充满、充电器","存储卡、读卡器","灯光、引闪器、灯架","三脚架、快装板","收音设备与线材","证件、地址、通告单","天气、交通与联系人"};
        boolean[] values=new boolean[names.length];for(int i=0;i<values.length;i++)values[i]=p.getBoolean("gear"+i,false);
        dialog("出门拍摄检查清单").setMultiChoiceItems(names,values,(d,i,on)->p.edit().putBoolean("gear"+i,on).apply())
        .setPositiveButton("完成",null).setNegativeButton("全部重置",(d,w)->{for(int i=0;i<values.length;i++)p.edit().remove("gear"+i).apply();}).show();
    }
    void trip(){
        String[] names={"单程公里数","每公里成本（元）","往返过路、停车等（元）"};EditText[] xs=new EditText[3];LinearLayout wrap=row(true);
        for(int i=0;i<3;i++){LinearLayout r=row(false);add(r,label(names[i],15,SOFT),0,42,3);xs[i]=field("0");xs[i].setInputType(8194);xs[i].setText(p.getString("trip"+i,""));add(r,xs[i],0,42,2);wrap.addView(r);}
        dialog("异地拍摄 · 往返路费").setView(wrap).setPositiveButton("计算",(d,w)->{
            try{double[] f=new double[3];for(int i=0;i<3;i++){String s=xs[i].getText().toString();f[i]=s.isEmpty()?0:Double.parseDouble(s);if(f[i]>1000000)throw new Exception();p.edit().putString("trip"+i,s).apply();}
                dialog(String.format(Locale.CHINA,"往返合计  ¥ %.2f",2*f[0]*f[1]+f[2])).setMessage("单程公里数 × 2 × 每公里成本 ＋ 往返杂费").setPositiveButton("完成",null).show();
            }catch(Exception ex){toast("请输入有效金额或公里数");}
        }).show();
    }
}
