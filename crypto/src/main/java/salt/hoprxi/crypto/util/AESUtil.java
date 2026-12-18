/*
 * Copyright (c) 2024. www.hoprxi.com All Rights Reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */

package salt.hoprxi.crypto.util;

import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.security.InvalidAlgorithmParameterException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Objects;

/***
 * @author <a href="www.hoprxi.com/authors/guan xiangHuan">guan xiangHuang</a>
 * @since JDK21
 * @version 0.0.2 builder 2026-12-18
 */
public class AESUtil {
    private static final String ALGORITHM_NAME = "AES/GCM/NoPadding";
    private static final int IV_LEN = 12;          // GCM 推荐 12 字节
    private static final int TAG_LEN_BITS = 128;   // 认证标签 128 bit

    /**
     * @param data
     * @param key
     * @return
     */

    public static byte[] encrypt(byte[] data, SecretKey key) throws NoSuchAlgorithmException, NoSuchPaddingException, InvalidAlgorithmParameterException, InvalidKeyException, IllegalBlockSizeException, BadPaddingException {
        Objects.requireNonNull(data, "data is required");
        Objects.requireNonNull(key, "key is required");

        SecureRandom secureRandom = new SecureRandom();//SecureRandom.getInstance("SHA1PRNG");
        byte[] iv = new byte[IV_LEN];
        secureRandom.nextBytes(iv);

        Cipher cipher = Cipher.getInstance(ALGORITHM_NAME);
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LEN_BITS, iv));
        byte[] encrypted = cipher.doFinal(data);

        byte[] mix = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, mix, 0, iv.length);
        System.arraycopy(encrypted, 0, mix, iv.length, encrypted.length);
        return mix;
    }

    /**
     * @param data
     * @param key
     * @return
     */
    public static byte[] decrypt(byte[] data, SecretKey key) throws NoSuchPaddingException, NoSuchAlgorithmException, InvalidAlgorithmParameterException, InvalidKeyException, IllegalBlockSizeException, BadPaddingException {
        if (data == null || data.length <= IV_LEN) {
            throw new IllegalArgumentException("ciphertext too short (missing IV/tag)");
        }
        Objects.requireNonNull(key, "key is required");
        //SecureRandom secureRandom = new SecureRandom();//SecureRandom.getInstance("SHA1PRNG");
        byte[] iv = new byte[IV_LEN];
        byte[] encrypted = new byte[data.length - IV_LEN];
        System.arraycopy(data, 0, iv, 0, iv.length);
        System.arraycopy(data, iv.length, encrypted, 0, encrypted.length);

        Cipher cipher = Cipher.getInstance(ALGORITHM_NAME);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LEN_BITS, iv));
        return cipher.doFinal(encrypted);
    }
}
