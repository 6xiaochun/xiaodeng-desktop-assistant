package home.xiaodeng;
import android.app.Activity;
import android.content.*;
import android.os.Bundle;
import android.provider.AlarmClock;
import java.time.*;
public class AlarmRelay extends Activity {
    static void schedule(Context ctx,LocalTime when){
        ctx.startActivity(new Intent(AlarmClock.ACTION_SET_ALARM).setPackage("com.android.deskclock")
            .putExtra(AlarmClock.EXTRA_HOUR,when.getHour()).putExtra(AlarmClock.EXTRA_MINUTES,when.getMinute())
            .putExtra(AlarmClock.EXTRA_MESSAGE,"小灯").putExtra(AlarmClock.EXTRA_SKIP_UI,true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
    protected void onCreate(Bundle b){
        super.onCreate(b);
        try {
            int mins=getIntent().getIntExtra("minutes",-1);
            if(mins>=0 && mins<1440) schedule(this,LocalTime.of(mins/60,mins%60));
        } finally {finish();}
    }
}
