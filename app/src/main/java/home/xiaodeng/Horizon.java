package home.xiaodeng;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.Random;

/** Static vector landscape. Only redrawn on a change of theme or size. */
final class Horizon extends View {
    private boolean night=true;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    Horizon(Context c){super(c);}
    void night(boolean n){if(night!=n){night=n;invalidate();}}
    private void tone(int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color);}
    private void glow(Canvas c,float x,float y,float r,int color){
        tone(0xffffffff);
        p.setShader(new RadialGradient(x,y,r,color,color&0xffffff,Shader.TileMode.CLAMP));
        c.drawCircle(x,y,r,p);
    }
    private void poly(Canvas c,int color,float... pts){
        tone(color);Path a=new Path();a.moveTo(pts[0],pts[1]);
        for(int i=2;i<pts.length;i+=2)a.lineTo(pts[i],pts[i+1]);
        a.close();c.drawPath(a,p);
    }
    private void pine(Canvas c,float x,float y,float h,int color){
        tone(color);c.drawRect(x-h*.026f,y-h*.72f,x+h*.026f,y+1,p);
        for(int k=0;k<5;k++){
            float t=y-h+k*h*.137f,w=h*(.079f+k*.026f);
            poly(c,color,x,t,x+w,t+h*.31f,x,t+h*.27f,x-w,t+h*.31f);
        }
    }
    @Override protected void onDraw(Canvas c){
        if(getWidth()==0||getHeight()==0)return;
        float u=getWidth()/360f, height=getHeight()/u;
        c.save();
        Path clip=new Path();float corner=19*getResources().getDisplayMetrics().density;
        clip.addRoundRect(0,0,getWidth(),getHeight(),corner,corner,Path.Direction.CW);c.clipPath(clip);
        c.scale(u,u);
        tone(0xffffffff);p.setShader(new LinearGradient(0,0,0,height,
            night?new int[]{0xff11243c,0xff203f60,0xff667499,0xffedac83}:new int[]{0xff153653,0xff296081,0xff7fb0c1,0xffffc592},
            new float[]{0,.46f,.78f,1},Shader.TileMode.CLAMP));
        c.drawRect(0,0,360,height,p);
        Random rng=new Random(273);
        if(night)for(int i=0;i<83;i++){
            float x=rng.nextFloat()*360,y=rng.nextFloat()*height*.7f;
            tone((90+rng.nextInt(145))<<24|0xddecff);float r=.22f+rng.nextFloat()*.64f;
            c.drawCircle(x,y,r,p);
            if(i%17==0){p.setStrokeWidth(.45f);c.drawLine(x-2,y,x+2,y,p);c.drawLine(x,y-2,x,y+2,p);}
        }
        float mx=286,my=height*.33f;
        glow(c,mx,my,55,night?0x48ffe4b0:0x88ffd496);
        tone(0xffffe5ac);
        Path moon=new Path();moon.addCircle(mx,my,14,Path.Direction.CW);
        if(night){Path shade=new Path();shade.addCircle(mx+6,my-5,13,Path.Direction.CW);moon.op(shade,Path.Op.DIFFERENCE);}
        c.drawPath(moon,p);
        for(int k=0;k<3;k++){
            float y=height*(.78f+.086f*k);
            int color=night?new int[]{0xff4e6181,0xff304863,0xff163049}[k]:new int[]{0xff608eaa,0xff326078,0xff173e54}[k];
            Path path=new Path();path.moveTo(0,height);
            for(int x=0;x<=360;x+=2){
                float ridge=y+(float)(Math.sin(x*.032+2*k)*7+Math.sin(x*.077+k*3)*3+Math.cos(x*.16+k)*1.3f);
                ridge-=Math.max(0,26-Math.abs(x-(k==0?241:k==1?335:25))*.53f);
                path.lineTo(x,ridge+rng.nextFloat()*1.1f);
            }
            path.lineTo(360,height);path.close();tone(color);c.drawPath(path,p);
        }
        int land=night?0xff0e2033:0xff102e3e;
        float base=height-12;
        poly(c,land,0,height-15,90,height-3,174,height-6,241,height-9,285,base-2,313,base,360,height-22,360,height,0,height);
        for(int i=0;i<50;i++){
            float x=rng.nextInt(360);if(x>252&&x<297)continue;
            pine(c,x,height-2-Math.max(0,x-294)*.25f,4+rng.nextFloat()*(x>295?28:11),land);
        }
        pine(c,330,base,44,land);pine(c,311,base+1,31,land);
        float y=base-1;
        poly(c,land,254,y,254,y-14,265,y-24,289,y-22,296,y-13,296,y);
        poly(c,0xff42617a,265,y-24,288,y-24,298,y-13,275,y-13);
        poly(c,0xff92adbf,251,y-13,265,y-26,289,y-26,290,y-24,265,y-24);
        tone(land);c.drawRect(283,y-30,287,y-22,p);
        glow(c,266,y-7,20,0x53ffa248);
        tone(0xffffc475);c.drawRect(260,y-12,264,y-6,p);c.drawRect(265,y-12,269,y-6,p);
        c.drawRect(279,y-9,283,y-4,p);c.drawRect(285,y-9,289,y-4,p);
        tone(0xffffffff);p.setShader(new LinearGradient(0,0,274,0,0x8f081626,0x00081626,Shader.TileMode.CLAMP));
        c.drawRect(0,0,360,height,p);c.restore();
    }
}
