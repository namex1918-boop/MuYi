package com.mark.screenlingo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

/** Parse bundled release history without interpreting the descriptive paragraphs as version headers. */
final class ChangeHistory {
    static final class Entry {
        final String title,details;
        Entry(String title,String details){this.title=title;this.details=details;}
    }
    static List<Entry> read(Reader input) throws IOException {
        BufferedReader reader=new BufferedReader(input);
        List<Entry> entries=new ArrayList<>();
        String title=null,line;StringBuilder details=new StringBuilder();
        while((line=reader.readLine())!=null){
            if(line.matches("[0-9]+(?:\\.[0-9]+)+ · .+")){
                if(title!=null)entries.add(new Entry(title,details.toString().trim()));
                title=line;details.setLength(0);
            }else if(title!=null){if(details.length()>0)details.append('\n');details.append(line);}
        }
        if(title!=null)entries.add(new Entry(title,details.toString().trim()));
        return entries;
    }
    private ChangeHistory(){}
}
