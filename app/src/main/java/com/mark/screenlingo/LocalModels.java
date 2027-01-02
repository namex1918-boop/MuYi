package com.mark.screenlingo;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Private local model catalog; the original v1.3 model remains usable. */
final class LocalModels {
    static final String SELECTED = "local_model_id";
    static final String LEGACY = "legacy";
    static final class Entry {
        final String id, label;
        final File file;
        Entry(String id, String label, File file) { this.id=id; this.label=label; this.file=file; }
        @Override public String toString() { return label; }
    }
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE); }
    static File directory(Context c) { return new File(c.getFilesDir(),"translation-models"); }
    static List<Entry> entries(Context c) {
        List<Entry> out=new ArrayList<>();
        File old=new File(c.getFilesDir(),"local-translator.task");
        if(old.isFile() && old.length()>1024*1024) out.add(new Entry(LEGACY,"原有本地模型",old));
        File[] files=directory(c).listFiles();
        if(files!=null) for(File f:files) {
            String name=f.getName();
            if(name.matches("[a-f0-9-]{36}\\.(task|litertlm)") && f.isFile() && f.length()>1024*1024) {
                String id=name.substring(0,name.lastIndexOf('.'));
                out.add(new Entry(id,prefs(c).getString("model_name_"+id,name),f));
            }
        }
        Collections.sort(out,(a,b)->a.label.compareToIgnoreCase(b.label));
        return out;
    }
    static Entry selected(Context c) {
        List<Entry> entries=entries(c);
        String id=prefs(c).getString(SELECTED,LEGACY);
        for(Entry e:entries) if(e.id.equals(id))return e;
        return entries.isEmpty()?null:entries.get(0);
    }
    static boolean select(Context c,Entry e) {
        if(e==null||!e.file.isFile())return false;
        prefs(c).edit().putString(SELECTED,e.id).apply();return true;
    }
    static String fingerprint(Entry e){return e.id+":"+e.file.length()+":"+e.file.lastModified();}
    static String state(Context c, Entry e) {
        return e == null ? "未导入" : prefs(c).getString("model_state_" + e.id, "未检测");
    }
    static void setState(Context c, Entry e, String value) {
        if (e != null) prefs(c).edit().putString("model_state_" + e.id, value).apply();
    }
    static boolean chatVerified(Context c,Entry e){return e!=null&&e.file.isFile()&&fingerprint(e).equals(prefs(c).getString("chat_verified_"+e.id,""));}
    static void markChat(Context c,Entry e,boolean passed){if(e!=null){SharedPreferences.Editor edit=prefs(c).edit();if(passed&&e.file.isFile())edit.putString("chat_verified_"+e.id,fingerprint(e));else edit.remove("chat_verified_"+e.id);edit.apply();}}
    static boolean remove(Context c,Entry e) {
        if(e==null||LocalInference.busy()||!e.file.delete())return false;
        SharedPreferences prefs=prefs(c);
        SharedPreferences.Editor edit=prefs.edit().remove("model_name_"+e.id).remove("chat_verified_"+e.id).remove("model_state_"+e.id);
        if(e.id.equals(prefs.getString(SELECTED,LEGACY)))edit.remove(SELECTED);
        edit.apply();
        return true;
    }
}
