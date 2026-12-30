package com.mark.screenlingo;
import java.util.*;
public class OfflineModelCatalogSmoke {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        Set<String> done=new HashSet<>();
        check(!OfflineModelCatalog.ready(done,0)&&!OfflineModelCatalog.ready(done,1)&&!OfflineModelCatalog.ready(done,2));
        check(OfflineModelCatalog.ready(done,3)&&OfflineModelCatalog.ready(done,4));
        done.add("zh");check(OfflineModelCatalog.ready(done,1)&&!OfflineModelCatalog.ready(done,0)&&OfflineModelCatalog.completed(done,0)==1);
        done.add("ja");check(OfflineModelCatalog.ready(done,0)&&!OfflineModelCatalog.ready(done,2));
        done.add("de");check(OfflineModelCatalog.ready(done,2)&&OfflineModelCatalog.completed(done,2)==2);
        done.remove("zh");check(!OfflineModelCatalog.ready(done,0)&&!OfflineModelCatalog.ready(done,1)&&!OfflineModelCatalog.ready(done,2));
        System.out.println("PASS actual pack readiness, shared Chinese dependency, partial and removed models");
    }
}
