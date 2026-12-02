package com.example.utils;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** PBKDF2-HMAC-SHA256，随机盐。旧明文仅用于一次性迁移，不再作为新记录保存。 */
public final class Passwords {
    private static final String PREFIX="{pbkdf2}";
    private static final int ITERATIONS=600000;
    private static final SecureRandom RANDOM=new SecureRandom();
    private Passwords() {}
    public static boolean encoded(String value){return value!=null&&value.startsWith(PREFIX);}
    public static String hash(String raw){
        if(raw==null||raw.isEmpty())throw new IllegalArgumentException("密码不能为空");
        byte[] salt=new byte[16];RANDOM.nextBytes(salt);
        return PREFIX+ITERATIONS+"$"+Base64.getEncoder().encodeToString(salt)+"$"+Base64.getEncoder().encodeToString(derive(raw,salt,ITERATIONS));
    }
    public static boolean matches(String raw,String stored){
        if(raw==null||stored==null)return false;
        if(!encoded(stored))return MessageDigest.isEqual(raw.getBytes(StandardCharsets.UTF_8),stored.getBytes(StandardCharsets.UTF_8));
        String[] parts=stored.substring(PREFIX.length()).split("\\$",-1);
        if(parts.length!=3)throw new IllegalStateException("密码摘要格式损坏");
        int rounds=Integer.parseInt(parts[0]);
        if(rounds<100000||rounds>2000000)throw new IllegalStateException("密码摘要参数无效");
        return MessageDigest.isEqual(derive(raw,Base64.getDecoder().decode(parts[1]),rounds),Base64.getDecoder().decode(parts[2]));
    }
    private static byte[] derive(String raw,byte[] salt,int rounds){
        PBEKeySpec spec=new PBEKeySpec(raw.toCharArray(),salt,rounds,256);
        try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
        catch(GeneralSecurityException e){throw new IllegalStateException("密码摘要服务不可用",e);}
        finally{spec.clearPassword();}
    }
}
