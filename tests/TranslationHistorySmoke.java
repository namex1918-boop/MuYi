package com.mark.screenlingo;
import java.nio.file.Files;
public class TranslationHistorySmoke {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void write(java.io.DataOutputStream out,String s)throws Exception{byte[] b=s.getBytes(java.nio.charset.StandardCharsets.UTF_8);out.writeInt(b.length);out.write(b);}
    public static void main(String[] args)throws Exception{
        var dir=Files.createTempDirectory("muyi-history");var file=dir.resolve("h").toFile();
        var h=TranslationHistory.load(file);check(h.sessions.isEmpty());
        // Verify the previous shipping binary format is readable without losing history.
        try(var out=new java.io.DataOutputStream(new java.io.FileOutputStream(file))){
            out.writeInt(0x4d594831);
            write(out,"old");out.writeInt(1);write(out,"old");write(out,"旧译文");out.writeInt(1);write(out,"old text");write(out,"旧译文");
        }
        var migrated=TranslationHistory.load(file);
        check(migrated.current().rows.get(0)[0].equals("old text")&&migrated.current().rows.get(0)[2].equals("-1"));
        migrated.append("Guten Tag","你好",2,0);migrated.save(file);migrated=TranslationHistory.load(file);
        check(migrated.current().rows.get(1)[2].equals("2")&&migrated.current().rows.get(1)[3].equals("0"));
        h.append("hello","你好");String first=h.active;
        h.append("world","世界");check(h.sessions.size()==1&&h.current().title.equals("你好")&&h.current().rows.size()==2);
        h.fresh();h.append("hi","第二次");String second=h.active;check(h.sessions.get(0).id.equals(second));
        h.open(first);h.append("again","再次");check(h.sessions.get(0).id.equals(first)&&h.current().title.equals("你好"));
        String[] retry=h.current().rows.get(1);
        check(h.replaceResult(retry,"重译",2,1));
        check(h.current().rows.size()==3&&h.current().rows.get(1)==retry&&retry[0].equals("world"));
        check(!h.replaceResult(new String[]{"world","世界","2","1"},"无效",2,1));
        h.save(file);h=TranslationHistory.load(file);check(h.active.equals(first)&&h.current().rows.size()==3&&h.sessions.size()==2);
        check(h.current().rows.get(1)[1].equals("重译")&&h.current().rows.get(1)[2].equals("2")&&h.current().rows.get(1)[3].equals("1"));
        h.delete(first);check(h.current()==null&&h.sessions.size()==1);h.save(file);check(TranslationHistory.load(file).sessions.size()==1);
        for(int i=0;i<65;i++){h.fresh();h.append("test","测试");}check(h.sessions.size()==60);
        for(int i=0;i<35;i++)h.append("original","翻译");check(h.current().rows.size()==30);
        check(TranslationHistory.title("😀".repeat(33)).codePointCount(0,TranslationHistory.title("😀".repeat(33)).length())==33);
        h.save(file);check(TranslationHistory.load(file).sessions.size()==60);
        Files.delete(file.toPath());Files.delete(dir);System.out.println("PASS history persistence, ordering, title, deletion, bounds and Unicode");
    }
}
