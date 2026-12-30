package com.mark.screenlingo;
import java.util.*;

/** English is built in; each foreign-to-Chinese pair needs the listed packs. */
final class OfflineModelCatalog {
    static final String[][] PACKS={{"zh","ja"},{"zh"},{"zh","de"}};
    static boolean ready(Set<String> installed,int source){
        if(source>=3)return true;
        return source>=0&&installed.containsAll(Arrays.asList(PACKS[source]));
    }
    static int completed(Set<String> installed,int source){
        int n=0;for(String pack:PACKS[source])if(installed.contains(pack))n++;return n;
    }
    private OfflineModelCatalog(){}
}
