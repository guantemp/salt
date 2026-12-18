/*
 * Copyright (c) 2026. www.hoprxi.com All Rights Reserved.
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


import java.security.SecureRandom;
import java.util.regex.Pattern;

/**
 * 随机密码生成 + 强度校验（信息熵版）。
 * 熵 = 长度 * log2(实际使用的字符集大小)，单位 bit。
 * 阈值：普通 ≥60bit，很强 ≥80bit（行业通行标准）。
 *
 * @author <a href="www.hoprxi.com/authors/guan xiangHuan">guan xiangHuang</a>
 * @since JDK21
 * @version 0.0.1 builder 2026-12-18
 */
public final class PasswordGenerator {

    private static final String DIGITS = "0123456789";
    private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String LOWERCASE = "abcdefghijklmnopqrstuvwxyz";
    private static final String SYMBOLS = "\"`!?$?%^&*()_-+={[}]:;@'~#|\\<,>.?/";

    private static final double STRONG_ENTROPY_BITS = 45.0;      // 通行：45bit+
    private static final double VERY_STRONG_ENTROPY_BITS = 80.0; // 通行：80bit+

    private static final int STRONG_LEN = 8;      // 普通密码 8 位
    private static final int VERY_STRONG_LEN = 16; // 加强密码固定 16 位

    private static final Pattern CHINESE_PATTERN = Pattern.compile("[\\u4e00-\\u9fa5]");
    private static final SecureRandom RNG = new SecureRandom();

    private PasswordGenerator() {
    }

    /** 普通强密码：8 位，熵≥45bit */
    public static String nextPasswd() {
        return generate(STRONG_LEN, false, STRONG_ENTROPY_BITS);
    }

    /** 加强密码：固定 16 位，熵≥80bit（含符号） */
    public static String nextStrongPasswd() {
        return generate(VERY_STRONG_LEN, true, VERY_STRONG_ENTROPY_BITS);
    }

    private static String generate(int len, boolean withSymbol, double minEntropy) {
        String pool = withSymbol ? LETTERS + LOWERCASE + DIGITS + SYMBOLS : LETTERS + LOWERCASE + DIGITS;
        while (true) {
            StringBuilder sb = new StringBuilder();
            // 保证每类字符至少一个
            sb.append(pick(LETTERS)).append(pick(LOWERCASE)).append(pick(DIGITS));
            if (withSymbol) sb.append(pick(SYMBOLS));
            while (sb.length() < len) sb.append(pick(pool));
            String pwd = shuffle(sb.toString());
            if (entropy(pwd) >= minEntropy) return pwd;
            // 16位+全字符集熵≈16*log2(94)=16 * 6.55≈104bit，远超80bit，一般一轮就过
        }
    }

    private static char pick(String s) {
        return s.charAt(RNG.nextInt(s.length()));
    }

    private static String shuffle(String s) {
        char[] a = s.toCharArray();
        for (int i = a.length - 1; i > 0; i--) {
            int j = RNG.nextInt(i + 1);
            char t = a[i]; a[i] = a[j]; a[j] = t;
        }
        return new String(a);
    }

    /** 熵（bit）= 长度 * log2(字符集大小)，字符集按实际出现的类别计 */
    public static double entropy(String p) {
        if (p == null || p.isEmpty()) return 0;
        boolean hasLower = false, hasUpper = false, hasDigit = false, hasSymbol = false;
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (Character.isUpperCase(c)) hasUpper = true;
            else if (Character.isLowerCase(c)) hasLower = true;
            else if (Character.isDigit(c)) hasDigit = true;
            else hasSymbol = true;
        }
        int pool = 0;
        if (hasLower) pool += 26;
        if (hasUpper) pool += 26;
        if (hasDigit) pool += 10;
        if (hasSymbol) pool += SYMBOLS.length();
        if (pool == 0) return 0;
        return p.length() * (Math.log(pool) / Math.log(2));
    }

    public static boolean isStrong(String pwd) {
        if (pwd == null || CHINESE_PATTERN.matcher(pwd).matches()) return false;
        return pwd.length() >= STRONG_LEN && entropy(pwd) >= STRONG_ENTROPY_BITS;
    }

    public static boolean isVeryStrong(String pwd) {
        if (pwd == null || CHINESE_PATTERN.matcher(pwd).matches()) return false;
        return pwd.length() >= VERY_STRONG_LEN && entropy(pwd) >= VERY_STRONG_ENTROPY_BITS;
    }
}
