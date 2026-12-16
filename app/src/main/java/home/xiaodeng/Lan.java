package home.xiaodeng;
import java.net.*;
import java.io.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import android.content.Context;
import android.os.SystemClock;

class Lan {
    static String sign(byte[] key,String s)throws Exception{
        Mac mac=Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key,"HmacSHA256"));
        return Base64.getEncoder().encodeToString(mac.doFinal(s.getBytes(StandardCharsets.US_ASCII)));
    }
    static boolean match(String a,String b){
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.US_ASCII),b.getBytes(StandardCharsets.US_ASCII));
    }
    static String line(InputStream in)throws Exception{
        StringBuilder b=new StringBuilder();while(b.length()<160){
            int i=in.read();if(i==10)return b.toString();if(i<32||i>126)break;b.append((char)i);
        }throw new IOException();
    }
    static String report(Context c,Actions.Op kind){
        String reply=send(c,"status");
        if(!reply.matches("stats(,[0-9]{1,10}){4}"))return reply;
        String[] fields=reply.split(",");
        long minutes=Long.parseLong(fields[1]);
        String uptime="电脑已运行"+(minutes>=60?minutes/60+"小时":"")+minutes%60+"分钟";
        String ram="内存使用率百分之"+fields[2];
        String driveC="C盘剩余"+fields[3]+"GB";
        String driveD="D盘剩余"+fields[4]+"GB";
        switch(kind){
            case UPTIME:return uptime;
            case DISK_C:return driveC;
            case DISK_D:return driveD;
            case MEMORY:return ram;
            default:return uptime+"，"+ram+"，"+driveC+"，"+driveD;
        }
    }
    static String send(Context ctx,String command){return exchange(ctx,command,null);}
    static String document(Context ctx,String text){return exchange(ctx,"document",text);}
    static String video(Context ctx,String query){return exchange(ctx,"video",query);}
    static String seal(byte[] key,String challenge,String task,boolean video)throws Exception{
        byte[] derived=Base64.getDecoder().decode(sign(key,"xd-task-v1"));
        byte[] iv=new byte[12];new SecureRandom().nextBytes(iv);
        Cipher aes=Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(derived,"AES"),new GCMParameterSpec(128,iv));
        aes.updateAAD((challenge+(video?" tv":"")).getBytes(StandardCharsets.US_ASCII));
        byte[] data=aes.doFinal(task.getBytes(StandardCharsets.UTF_8));
        byte[] full=Arrays.copyOf(iv,iv.length+data.length);
        System.arraycopy(data,0,full,iv.length,data.length);
        return (video?"tv.":"doc.")+Base64.getEncoder().encodeToString(full);
    }
    static synchronized String exchange(Context ctx,String command,String task){
        try{
            String[] cfg=Pair.read(ctx,"pc").split(",");
            String host=cfg[0],mac=cfg[1];byte[] key=Base64.getDecoder().decode(cfg[2]);
            InetAddress addr;
            try(DatagramSocket test=new DatagramSocket()){test.connect(InetAddress.getByName(host),9);addr=test.getLocalAddress();}
            String net=host.substring(0,host.lastIndexOf('.')+1);
            if(!addr.getHostAddress().startsWith(net))return "请先连接家里的无线网络";
            if(command.equals("wake")){
                byte[] packet=new byte[102]; Arrays.fill(packet,0,6,(byte)255);
                for(int i=0;i<96;i++)packet[6+i]=(byte)Integer.parseInt(mac.substring(i%6*2,i%6*2+2),16);
                try(DatagramSocket s=new DatagramSocket(new InetSocketAddress(addr,0))){
                    s.setBroadcast(true);
                    for(int j=0;j<3;j++)s.send(new DatagramPacket(packet,packet.length,InetAddress.getByName(net+"255"),9));
                }
                return "已发出开机唤醒包，尚未确认开机";
            }
            boolean media=command.matches("play|pause|next|prev");
            boolean extra=media||Remote.NAMES.containsKey(command)||command.equals("jobstate")||task!=null;
            if(!extra&&!command.matches("ping|status|louder|softer|lock|off"))return "指令无效";
            try(ServerSocket server=new ServerSocket()){
                server.setReuseAddress(true);server.bind(new InetSocketAddress(addr,38746),2);server.setSoTimeout(1100);
                long end=SystemClock.elapsedRealtime()+7500;
                while(SystemClock.elapsedRealtime()<end){
                    try(Socket s=server.accept()){
                        if(!host.equals(s.getInetAddress().getHostAddress()))continue;
                        s.setSoTimeout(1600);
                        byte[] bytes=new byte[24];new SecureRandom().nextBytes(bytes);
                        String nonce=Base64.getEncoder().encodeToString(bytes);
                        PrintWriter out=new PrintWriter(s.getOutputStream(),true);
                        out.println(nonce);
                        InputStream in=s.getInputStream();
                        String[] got=line(in).split(" ");
                        if(got.length!=2||!match(got[1],sign(key,"pc "+nonce+" "+got[0])))continue;
                        String challenge=nonce+" "+got[0];
                        String encoded=task==null?command:seal(key,challenge,task,command.equals("video"));
                        String body=challenge+" "+encoded;
                        s.setSoTimeout(command.equals("video")?33000:media?17500:3800);
                        out.println(encoded+" "+sign(key,"phone "+body));
                        try{
                            String[] reply=line(in).split(" ");
                            if(reply.length==2&&match(reply[1],sign(key,"result "+body+" "+reply[0]))){
                                if(command.equals("video"))return Video.reply(task,reply[0]);
                                if(extra)return Remote.reply(command,reply[0]);
                                if(command.equals("status")&&reply[0].matches("stats(,[0-9]{1,10}){4}"))return reply[0];
                                if(!reply[0].equals("ok"))return "电脑未执行，请检查登录状态";
                                if(command.equals("louder"))return "已请求调高电脑音量";
                                if(command.equals("softer"))return "已请求调低电脑音量";
                                return command.equals("ping")?"电脑已连接，配对验证通过":command.equals("lock")?"电脑已收到锁定请求":"电脑已接受正常关机请求";
                            }
                        }catch(Exception ignored){}
                        return "未收到电脑确认，请检查电脑，勿重复操作";
                    }catch(SocketTimeoutException ignored){}
                }
            }
        }catch(Exception e){return "未配对或局域网不可用";}
        return "电脑未响应，请检查电脑端助手和家庭网络";
    }
}
