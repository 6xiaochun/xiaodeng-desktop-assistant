package home.xiaodeng;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import org.json.*;
import static home.xiaodeng.BriefPlan.*;

final class BriefWindow {
    final Main a;
    final AlertDialog dialog;
    final TextView[] tabs=new TextView[3];
    final TextView meta,play;
    final LinearLayout content;
    final ScrollView scroll;
    int selected,seq;
    Brief.Page page;
    BriefWindow(Main activity,int initial){
        a=activity;
        LinearLayout pane=a.row(true);
        pane.setBackgroundColor(0xff0d1d2d);pane.setPadding(a.dp(16),a.dp(12),a.dp(16),a.dp(12));
        LinearLayout nav=a.row(false);a.add(pane,nav,-1,38,0);
        for(int k=0;k<3;k++){
            final int key=k;
            tabs[k]=a.btn(Brief.NAMES[k],()->load(key,false));
            a.add(nav,tabs[k],0,-1,1);a.gap(nav,6);
        }
        dialog=new AlertDialog.Builder(a).setView(pane).create();
        a.add(nav,a.btn("关闭",dialog::dismiss),64,-1,0);
        meta=a.label("",12,Main.SOFT);a.add(pane,meta,-1,29,0);
        scroll=new ScrollView(a);content=a.row(true);scroll.addView(content);a.add(pane,scroll,-1,0,1);
        LinearLayout foot=a.row(false);a.gap(pane,8);a.add(pane,foot,-1,39,0);
        play=a.btn("播报",this::read);
        for(TextView button:new TextView[]{play,a.btn("停止",Radio::silence),a.btn("刷新",()->load(selected,true)),a.btn("播报设置",this::settings)}){
            if(foot.getChildCount()!=0)a.gap(foot,6);
            a.add(foot,button,0,-1,1);
        }
        dialog.show();
        Window w=dialog.getWindow();w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        int height=a.getResources().getDisplayMetrics().heightPixels;
        w.setLayout(Math.min(a.dp(595),a.getResources().getDisplayMetrics().widthPixels-a.dp(24)),Math.min(height-a.dp(10),a.dp(318)));
        load(initial,false);
    }
    void read(){
        Ear e=Ear.active;if(page==null||!page.ok)return;
        if(!a.p.getBoolean("read",true)){a.toast("请先在设置开启语音播报");return;}
        if(e==null){a.dispatch(Brief.NAMES[selected]);return;}
        if(!e.ttsReady||e.busy||e.shutdownAt!=0||(!e.pending.isEmpty()&&e.pendingUntil>a.now())){
            a.toast("请等待当前操作完成");return;
        }
        Ear.asked=Brief.NAMES[selected];e.say(page.speech,"bulletin");
    }
    void settings(){
        String[] names={"每天 08:00  ·  每日热点","周日 20:00  ·  每周热点"};
        boolean[] values={Radio.enabled(a,DAY),Radio.enabled(a,WEEK)};
        a.dialog("自动播报  ·  北京时间").setMultiChoiceItems(names,values,(d,i,checked)->{
            Brief.prefs(a).edit().putBoolean(Radio.KEY[i+1],checked).apply();Radio.schedule(a);
        }).setPositiveButton("完成",null).setNeutralButton("播报说明",(d,i)->
            a.dialog("播报说明").setMessage("日报读前三条，周报最多读五条。可随时点停止。关闭语音播报、媒体音量为零或没有有效新闻时跳过，不调整系统音量。自动播报无需电脑开机。").setPositiveButton("知道了",null).show()).show();
    }
    void open(String url){
        if(!Brief.NMC.equals(url)&&!Brief.article(url))return;
        try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(RuntimeException e){a.toast("手机无法打开原文");}
    }
    void load(int which,boolean force){
        selected=which;int id=++seq;page=null;
        play.setEnabled(false);play.setAlpha(.45f);
        for(int i=0;i<3;i++){a.fill(tabs[i],i==which?0xff305068:Main.PANEL,12);tabs[i].setTextColor(i==which?Main.GOLD:Main.SOFT);}
        content.removeAllViews();meta.setText("正在更新"+Brief.NAMES[which]+"…");
        Context app=a.getApplicationContext();
        Brief.io.execute(()->{
            Brief.Page response=Brief.load(app,which,force);
            a.runOnUiThread(()->{
                if(id!=seq||!dialog.isShowing()||a.isDestroyed()||a.isFinishing())return;
                page=response;meta.setText(page.meta);meta.setTextColor(page.stale?Main.GOLD:Main.SOFT);
                play.setEnabled(page.ok);play.setAlpha(page.ok?1f:.45f);
                if(which==WEATHER||!page.ok){
                    TextView title=a.label(page.title,20,Main.GOLD);a.add(content,title,-1,34,0);
                    TextView desc=a.label(page.summary,14,Main.INK);desc.setMaxLines(6);desc.setLineSpacing(a.dp(4),1);
                    a.add(content,desc,-1,-2,0);
                    if(which==WEATHER){TextView src=a.label("中央气象台   ›",13,Dashboard.MINT);src.setOnClickListener(v->open(Brief.NMC));a.add(content,src,-1,32,0);}
                }else{
                    int i=0;
                    for(JSONObject row:page.rows){
                        LinearLayout box=a.row(true);a.fill(box,Main.PANEL,10);
                        box.setPadding(a.dp(10),a.dp(6),a.dp(10),a.dp(6));
                        TextView headline=a.label(++i+"   "+row.optString("title"),14,Main.INK);headline.setMaxLines(3);
                        a.add(box,headline,-1,-2,0);
                        a.add(box,a.label(row.optString("source")+"   ·   "+stamp(row.optLong("time"))+"    查看原文  ›",11,Dashboard.MINT),-1,19,0);
                        box.setOnClickListener(v->open(row.optString("url")));a.add(content,box,-1,-2,0);a.gap(content,5);
                    }
                }
                scroll.scrollTo(0,0);
            });
        });
    }
}
