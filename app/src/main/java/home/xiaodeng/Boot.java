package home.xiaodeng;
import android.app.*;
import android.content.*;
public class Boot extends BroadcastReceiver {
    public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) || !c.getSharedPreferences("home",0).getBoolean("boot",false)) return;
        Intent open = new Intent(c,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        NotificationManager n=c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel("return","开机返回",NotificationManager.IMPORTANCE_LOW));
        n.notify(1,new Notification.Builder(c,"return").setSmallIcon(R.drawable.lamp)
            .setContentTitle("小灯家用助手").setContentText("解锁后点此打开面板").setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_IMMUTABLE)).build());
        try { c.startActivity(open); } catch (RuntimeException ignored) {}
    }
}
