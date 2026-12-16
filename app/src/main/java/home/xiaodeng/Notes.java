package home.xiaodeng;
import java.util.*;

final class Notes {
    final ArrayList<String> lines=new ArrayList<>();
    Notes(String data,String legacy){
        if(data==null){if(!legacy.isEmpty())lines.add("-"+legacy.replace('\n',' '));}
        else for(String s:data.split("\n"))if(s.length()>1)lines.add(s);
    }
    String data(){return String.join("\n",lines);}
    int size(){return lines.size();}
    boolean done(int i){return lines.get(i).startsWith("+");}
    String text(int i){return lines.get(i).substring(1);}
    void check(int i,boolean done){lines.set(i,(done?"+":"-")+text(i));}
    boolean save(int i,String input){
        String s=input.trim().replaceAll("[\\r\\n]+"," ");
        if(s.isEmpty()||s.length()>360||i<0||i>size()||i==size()&&size()>=12)return false;
        for(int k=0;k<size();k++)if(i!=k&&text(k).equals(s)&&!done(k))return false;
        if(i==size())lines.add("-"+s);else lines.set(i,lines.get(i).substring(0,1)+s);
        return true;
    }
    List<String> remaining(){
        ArrayList<String> active=new ArrayList<>();
        for(int i=0;i<size();i++)if(!done(i))active.add(text(i));
        return active;
    }
    String summary(){
        List<String> a=remaining();
        if(a.isEmpty())return size()==0?"添加今日提醒":"今天的提醒已完成";
        return a.size()==1?a.get(0):a.size()+" 项待办  ·  "+a.get(0);
    }
}
