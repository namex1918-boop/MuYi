package com.mark.screenlingo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.StringReader;
import java.util.List;
public class ChangeHistorySmoke {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception {
        List<ChangeHistory.Entry> entries;
        try(var r=Files.newBufferedReader(Path.of("app/src/main/assets/changelog.txt"))){entries=ChangeHistory.read(r);}
        check(entries.size()==32);
        check(entries.get(0).title.startsWith(ReleaseCheck.CURRENT + " ·"));
        check(entries.get(entries.size()-1).title.startsWith("1.1 ·"));
        check(entries.stream().noneMatch(e->e.details.isBlank()));
        List<ChangeHistory.Entry> sample=ChangeHistory.read(new StringReader("ignored\n1.4.7.2 · Latest\nLine 1\n\nLine 2\n1.4.7.1 · Earlier\nDetails\n"));
        check(sample.size()==2&&sample.get(0).details.equals("Line 1\n\nLine 2"));
        check(sample.get(1).details.equals("Details"));
        check(ChangeHistory.read(new StringReader("")).isEmpty());
        System.out.println("PASS 7 changelog parser checks");
    }
}
