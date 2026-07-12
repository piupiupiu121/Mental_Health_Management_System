package com.mindbridge.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * AES 加解密工具——用于 conversation_message.content 字段的加密存储
 */
@Component
public class AESUtil {

    private static final String ALGORITHM = "AES/ECB/PKCS5Padding";

    private static String secretKey;

    @Value("${aes.secret-key:MindBridgeDefaultKey12345678!}")
    public void setSecretKey(String key) {
        secretKey = key;
    }

    private static SecretKeySpec getKey() {
        byte[] keyBytes = secretKey.getBytes(StandardCharsets.UTF_8);
        // 截取或填充至 16 字节（AES-128）
        byte[] key16 = new byte[16];
        System.arraycopy(keyBytes, 0, key16, 0, Math.min(keyBytes.length, 16));
        return new SecretKeySpec(key16, "AES");
    }

    /**
     * AES 加密（返回 Base64 编码字符串）
     */
    public static String encrypt(String plainText) {
        if (plainText == null) return null;
        try {
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, getKey());
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            throw new RuntimeException("AES 加密失败", e);
        }
    }

    /**
     * AES 解密（输入 Base64 编码字符串，返回明文）
     */
    public static String decrypt(String cipherText) {
        if (cipherText == null) return null;
        try {
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, getKey());
            byte[] decrypted = cipher.doFinal(Base64.getDecoder().decode(cipherText));
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (Exception e) {
            // 如果解密失败（可能明文未加密），直接返回原文
            return cipherText;
        }
    }
}

