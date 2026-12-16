package home.xiaodeng;

import java.util.regex.Pattern;

/** Only a stable isolated name followed by quiet can trigger early acknowledgement.
 *  Commands must always come from a final result. No PCM survives this call. */
public final class WakeGate {
    private static final String WORD="(?:小灯|小登|小邓|晓灯|小等|小蹬|晓登|小凳)";
    private static final String GREETING="^(?:你好|嗨|嘿|喂|诶|哎|嗯|那个)?"+WORD+"{1,3}";
    private static final Pattern PREFIX=Pattern.compile(GREETING);
    private static final Pattern NAME=Pattern.compile(GREETING+"(?:呀|啊|在吗|你好|你在吗)?$");
    public static boolean isolated(String s){return NAME.matcher(s).matches();}
    public static boolean interrupt(String heard,String spoken){
        if(heard.matches(".*"+WORD+"{2,3}$"))return !spoken.matches(".*"+WORD+"{2,3}.*");
        return isolated(heard)&&!spoken.matches(".*"+WORD+".*");
    }
    private static final int RATE=16000;
    private int quiet, stable;
    private double peak;
    // A clipped first syllable was observed for this specific non-destructive command.
    private static final String CLIPPED_TV="灯打开腾讯视频";
    public static boolean called(String text){return CLIPPED_TV.equals(text)||PREFIX.matcher(text).find();}
    static String strip(String text){return CLIPPED_TV.equals(text)?text.substring(1):PREFIX.matcher(text).replaceFirst("");}
    void reset(){quiet=stable=0;peak=0;}
    public boolean early(String partial,short[] pcm,int n){
        double sum=0;
        for(int i=0;i<n;i++)sum+=(double)pcm[i]*pcm[i];
        double rms=Math.sqrt(sum/Math.max(1,n));
        peak=Math.max(rms,peak*.96);
        quiet=rms<Math.max(90,Math.min(950,peak*.15))?quiet+n:0;
        stable=NAME.matcher(partial).matches()?stable+n:0;
        return stable>=RATE/10 && quiet>=RATE*18/100 && peak>=85;
    }
}
