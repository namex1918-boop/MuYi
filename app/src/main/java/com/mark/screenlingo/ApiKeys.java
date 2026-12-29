package com.mark.screenlingo;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import java.nio.charset.StandardCharsets;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

final class ApiKeys {
    private static final String PREFIX="muyi:gcm1:", ALIAS="muyi.api.v1";
    private static synchronized SecretKey key(boolean create)throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        SecretKey key=(SecretKey)store.getKey(ALIAS,null);
        if(key!=null||!create)return key;
        KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return gen.generateKey();
    }
    static String seal(String value)throws Exception{
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key(true));
        return PREFIX+Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"+
            Base64.encodeToString(cipher.doFinal(value.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
    }
    static String read(String value){
        if(!value.startsWith(PREFIX))return value;
        try{
            String[] parts=value.substring(PREFIX.length()).split(":",2);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
            return new String(cipher.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);
        }catch(Exception failure){return "";}
    }
    static boolean migrate(SharedPreferences prefs){
        SharedPreferences.Editor edit=prefs.edit();
        try{
            for(String name:prefs.getAll().keySet()){
                if(!name.matches("ai_key|api_profile_[0-9]+_key"))continue;
                String value=prefs.getString(name,"");
                if(!value.isEmpty()&&!value.startsWith(PREFIX)){
                    String encrypted=seal(value);
                    if(!value.equals(read(encrypted)))return false;
                    edit.putString(name,encrypted);
                }
            }
            edit.apply();return true;
        }catch(Exception failed){return false;}
    }
}
