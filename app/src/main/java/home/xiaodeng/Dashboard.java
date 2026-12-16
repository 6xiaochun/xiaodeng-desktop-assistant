package home.xiaodeng;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

public final class Dashboard extends LinearLayout {
    static final int WHITE=0xfff4f6fa, SOFT=0xffadc1d3, GOLD=0xffffcd8a, MINT=0xff7de1c7;
    public final TextView date,clock,alarm,agenda,note,status,reply,question,power,voice,confirm,cancel;
    public final TextView weather,news;
    final LinearLayout[] menu=new LinearLayout[6],items=new LinearLayout[3];
    final LinearLayout details,dock,body,right,left;
    final FrameLayout landscape;
    final Horizon art;
    final Pulse orb;
    final View gutter,dockGap;
    private final Typeface uiFace=face("/system/fonts/HarmonyOSHans.ttf",Typeface.DEFAULT);
    private static Typeface face(String path,Typeface fallback){
        try{return Typeface.createFromFile(path);}catch(RuntimeException e){return fallback;}
    }
    final int[] colors={GOLD,0xff8bd5fa,0xff76dfbf,0xffacaafa,0xfff4ac94,SOFT};
    int dp(int n){return n<=0?n:Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout line(boolean vertical){
        LinearLayout l=new LinearLayout(getContext());l.setOrientation(vertical?VERTICAL:HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    void add(LinearLayout root,View v,int w,int h,float weight){root.addView(v,new LayoutParams(dp(w),dp(h),weight));}
    View gap(LinearLayout l,int n){View v=new View(getContext());add(l,v,n,n,0);return v;}
    TextView txt(String s,int size,int color){
        TextView t=new TextView(getContext());t.setTypeface(uiFace);t.setTextSize(1,size);t.setTextColor(color);t.setText(s);t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMaxLines(1);t.setIncludeFontPadding(false);t.setEllipsize(TextUtils.TruncateAt.END);return t;
    }
    void panel(View v,int color,int second,int radius,boolean tap){
        GradientDrawable shape=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{color,second});
        shape.setCornerRadius(dp(radius));if(color!=0)shape.setStroke(1,0x2526a6bc);
        v.setBackground(tap?new RippleDrawable(android.content.res.ColorStateList.valueOf(0x32ffffff),shape,null):shape);
        v.setClipToOutline(true);
    }
    TextView entry(int i,String name){
        LinearLayout l=line(false);items[i]=l;add(details,l,-1,0,1);
        l.setPadding(dp(13),0,dp(9),0);panel(l,0,0,8,true);
        add(l,new Mark(i+6,colors[i]),18,18,0);gap(l,9);add(l,txt(name,13,SOFT),46,-1,0);
        TextView value=txt("",14,WHITE);add(l,value,0,-1,1);gap(l,4);add(l,new Mark(9,0xff6c8499),14,14,0);
        return value;
    }
    public Dashboard(Context c){
        super(c);setOrientation(VERTICAL);setBackgroundColor(0xff08121e);setPadding(dp(16),dp(12),dp(36),dp(12));
        body=line(false);add(this,body,-1,0,1);
        left=line(true);right=line(true);add(body,left,0,-1,49);gutter=gap(body,12);add(body,right,0,-1,51);
        landscape=new FrameLayout(c);add(left,landscape,-1,0,1);panel(landscape,0xff11263e,0xff203a55,19,false);
        art=new Horizon(c);landscape.addView(art);
        LinearLayout face=line(true);face.setPadding(dp(17),dp(8),dp(6),dp(8));landscape.addView(face);
        LinearLayout sky=line(false);add(face,sky,-1,29,0);
        date=txt("",14,0xffdceaf9);date.setPadding(dp(4),0,0,0);add(sky,date,0,-1,1);
        weather=txt("天气  ›",13,WHITE);weather.setGravity(Gravity.CENTER);
        panel(weather,0x60233650,0x90203346,14,true);add(sky,weather,106,28,0);gap(sky,5);
        clock=txt("",92,WHITE);clock.setTypeface(face("/system/fonts/Roboto-Light.ttf",Typeface.create("sans-serif-light",0)));clock.setLetterSpacing(-.045f);
        clock.setAutoSizeTextTypeUniformWithConfiguration(30,132,2,1);clock.setShadowLayer(dp(5),0,dp(1),0x25020612);
        add(face,clock,0,0,1);
        clock.getLayoutParams().width=dp(213);
        gap(left,8);details=line(true);add(left,details,-1,110,0);panel(details,0xff142435,0xff111e2e,16,false);
        alarm=entry(0,"闹钟");agenda=entry(1,"日程");note=entry(2,"提醒");
        panel(right,0xff172c40,0xff101f31,20,false);
        right.setPadding(dp(14),dp(8),dp(14),dp(9));
        LinearLayout head=line(false);add(right,head,-1,30,0);
        TextView brand=txt("小灯",16,WHITE);brand.getPaint().setFakeBoldText(true);
        add(head,brand,42,-1,0);voice=txt("",12,MINT);add(head,voice,0,-1,1);
        news=txt("热点新闻  ›",12,GOLD);news.setGravity(Gravity.CENTER);panel(news,0xff304054,0xff26374a,13,true);
        add(head,news,78,27,0);gap(head,10);
        power=txt("",12,SOFT);power.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);add(head,power,-2,-1,0);
        orb=new Pulse();add(right,orb,-1,0,1);orb.setContentDescription("点一下和小灯说话");
        status=txt("",18,GOLD);status.setGravity(Gravity.CENTER);add(right,status,-1,30,0);
        question=txt("",12,SOFT);question.setGravity(Gravity.CENTER);add(right,question,-1,20,0);
        reply=txt("",14,WHITE);reply.setMaxLines(2);reply.setGravity(Gravity.CENTER);add(right,reply,-1,39,0);
        LinearLayout actions=line(false);add(right,actions,-1,-2,0);
        confirm=txt("确认",15,0xff162538);confirm.setGravity(Gravity.CENTER);panel(confirm,GOLD,0xffefab64,12,true);
        cancel=txt("取消",15,WHITE);cancel.setGravity(Gravity.CENTER);panel(cancel,0xff31465e,0xff293e54,12,true);
        add(actions,confirm,0,39,1);add(actions,cancel,0,39,1);confirm.setVisibility(GONE);cancel.setVisibility(GONE);
        dockGap=gap(this,11);dock=line(false);add(this,dock,-1,51,0);
        String[] labels={"和小灯聊","系统闹钟","腾讯视频","我的电脑","我的工具","设置"};
        for(int i=0;i<6;i++){
            if(i>0)gap(dock,7);
            LinearLayout v=menu[i]=line(false);v.setGravity(Gravity.CENTER);panel(v,0xff192b3e,0xff152437,14,true);
            add(v,new Mark(i,colors[i]),20,20,0);gap(v,7);add(v,txt(labels[i],14,WHITE),-2,-1,0);
            add(dock,v,0,-1,i==5?.78f:1);
        }
    }
    public void scene(boolean night,int mode){
        art.night(night);orb.mode(mode);status.setTextColor(mode==1?MINT:mode==2?0xff9fd7ff:GOLD);
    }
    boolean big;
    void expand(boolean on){
        if(big==on)return;big=on;
        for(View v:new View[]{gutter,right,dock,dockGap,details})v.setVisibility(on?GONE:VISIBLE);
        clock.getLayoutParams().width=dp(on?420:213);date.setTextSize(1,on?20:14);requestLayout();
    }
    final class Pulse extends View {
        Paint p=new Paint(3);int state;
        Pulse(){super(Dashboard.this.getContext());}
        void mode(int m){if(state!=m){state=m;invalidate();}}
        protected void onDraw(Canvas c){
            float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(x,y)*.79f;if(r<1)return;
            int a=state==1?0xff65eccc:state==2?0xff80c9ff:0xfffbaf65;
            int b=state==1?0xffc7fff0:state==2?0xffceeeff:0xffffe2a5;
            p.setStyle(Paint.Style.FILL);p.setColor(WHITE);
            p.setShader(new RadialGradient(x,y,r*1.26f,new int[]{a,0x48ffffff&a,0x00ffffff&a},new float[]{0,.65f,1},Shader.TileMode.CLAMP));
            c.drawCircle(x,y,r*1.26f,p);p.setShader(null);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,r*.009f));
            p.setColor(0x42ffffff&a);c.drawCircle(x,y,r*1.05f,p);
            p.setColor(0xaaffffff&a);c.drawCircle(x,y,r*.91f,p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(WHITE);p.setShader(new LinearGradient(x,y-r*.7f,x,y+r*.8f,b,a,Shader.TileMode.CLAMP));
            c.drawCircle(x,y,r*.79f,p);p.setShader(null);
            p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(r*.079f);p.setColor(0xff14283a);
            double time=android.os.SystemClock.uptimeMillis()/230.;
            for(int i=-2;i<=2;i++){
                float amp=r*(i==0?.32f:Math.abs(i)==1?.19f:.075f);
                if(state!=0)amp*=.9f+.35f*(float)Math.sin(time+i*2.2);
                c.drawLine(x+i*r*.17f,y-amp,x+i*r*.17f,y+amp,p);
            }
            p.setColor(a);p.setStrokeWidth(Math.max(2,r*.024f));
            for(int i=-15;i<=15;i++){
                float u=r*1.16f+Math.abs(i)*r*.084f;
                float h=r*(.02f+.095f*(float)Math.pow(Math.sin((i+2)*.59),2));
                p.setAlpha(135-7*Math.abs(i));c.drawLine(x-u,y-h,x-u,y+h,p);c.drawLine(x+u,y-h,x+u,y+h,p);
            }
            if(state!=0&&isShown())postInvalidateDelayed(90);
        }
    }
    final class Mark extends View {
        int k;Paint pen=new Paint(3);
        Mark(int k,int color){super(Dashboard.this.getContext());this.k=k;pen.setColor(color);pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(1.85f);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);}
        void line(Canvas c,float... a){for(int i=0;i<a.length-3;i+=2)c.drawLine(a[i],a[i+1],a[i+2],a[i+3],pen);}
        protected void onDraw(Canvas c){
            c.save();c.scale(getWidth()/24f,getHeight()/24f);
            switch(k){
                case 0:c.drawRoundRect(2,3,22,19,6,6,pen);line(c,8,19,6,22);line(c,7,11,7.1f,11);line(c,12,11,12.1f,11);line(c,17,11,17.1f,11);break;
                case 1:case 6:c.drawCircle(12,13,8,pen);line(c,12,9,12,13,15,15);line(c,2,6,5,3);line(c,19,3,22,6);line(c,7,20,6,22);line(c,17,20,18,22);break;
                case 2:c.drawRoundRect(2,4,22,20,4,4,pen);line(c,10,8.5f,15.5f,12,10,15.5f,10,8.5f);break;
                case 3:c.drawRoundRect(2,3,22,17,3,3,pen);line(c,12,17,12,21);line(c,7,21,17,21);break;
                case 4:for(int i=0;i<4;i++){int x=3+i%2*11,y=3+i/2*11;c.drawRoundRect(x,y,x+7,y+7,2,2,pen);}break;
                case 5:c.drawCircle(12,12,7.8f,pen);c.drawCircle(12,12,3,pen);for(int i=0;i<8;i++){line(c,12,2,12,4);c.rotate(45,12,12);}break;
                case 7:c.drawRoundRect(3,5,21,21,3,3,pen);line(c,3,10,21,10);line(c,8,3,8,7);line(c,16,3,16,7);line(c,8,15,10,15);break;
                case 8:c.drawRoundRect(4,3,20,21,4,4,pen);line(c,8,12,11,15,16,9);break;
                default:line(c,9,6,15,12,9,18);
            }c.restore();
        }
    }
}
