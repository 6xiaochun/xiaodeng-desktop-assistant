package home.xiaodeng;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract.*;
import java.time.*;
import java.time.format.*;
import java.util.*;

class Agenda {
    static String read(Context c,boolean today){
        long id=c.getSharedPreferences("home",0).getLong("calendar",-1);
        if(id<0)return today?"还没有选择日历。请登录 Outlook，开启同步并选择日历。":"点此选择同步日历";
        ZoneId zone=ZoneId.systemDefault();
        LocalDate date=LocalDate.now();
        long start=date.atStartOfDay(zone).toInstant().toEpochMilli();
        long end=date.plusDays(today?1:30).atStartOfDay(zone).toInstant().toEpochMilli();
        Uri.Builder uri=Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(uri,start-86400000L);ContentUris.appendId(uri,end+86400000L);
        ArrayList<String> rows=new ArrayList<>();
        try(Cursor cur=c.getContentResolver().query(uri.build(),new String[]{"begin","end","title","allDay"},
            "calendar_id=? AND (eventStatus!=2 OR eventStatus IS NULL)",new String[]{""+id},"begin ASC")){
            if(cur==null)return "暂时无法读取日历";
            while(cur.moveToNext()){
                boolean all=cur.getInt(3)!=0;
                ZonedDateTime b=Instant.ofEpochMilli(cur.getLong(0)).atZone(all?ZoneOffset.UTC:zone);
                long e=cur.getLong(1);
                if(all)e=Instant.ofEpochMilli(e).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli();
                if(e<=(today?start:System.currentTimeMillis()) || !b.toLocalDate().isBefore(date.plusDays(today?1:30)))continue;
                String time=(b.toLocalDate().isAfter(date)?b.format(DateTimeFormatter.ofPattern("M月d日 ")):"")+(all?"全天":b.format(DateTimeFormatter.ofPattern("HH:mm")));
                rows.add(time+"  "+(cur.isNull(2)?"未命名日程":cur.getString(2)));
                if(!today||rows.size()==6)break;
            }
        }catch(Exception e){return "请检查日历同步和权限";}
        return rows.isEmpty()?(today?"今天没有同步的日程":"未来 30 天没有日程"):String.join("，",rows);
    }
    static Notes list(Context c){
        SharedPreferences prefs=c.getSharedPreferences("home",0);String day=LocalDate.now().toString();
        return new Notes(prefs.getString("list_"+day,null),prefs.getString("note_"+day,""));
    }
    static void store(Context c,Notes notes){
        String day=LocalDate.now().toString();
        c.getSharedPreferences("home",0).edit().putString("list_"+day,notes.data()).remove("note_"+day).apply();
    }
    static String note(Context c){return String.join("，",list(c).remaining());}
}
