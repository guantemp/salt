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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.BadPaddingException;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.NoSuchPaddingException;
import javax.crypto.SecretKey;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.CertificateException;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/***
 *
 * Keystore 密钥加载与解密工具。
 *
 * <p>该类从 classpath 下的 JCEKS keystore 中加载 {@link SecretKey} 条目，
 * 并缓存到 {@link #SECRET_KEY_PARAMETER} 中，供 {@link #decrypt(String, String)}
 * 按 alias 取密钥解密使用。</p>
 *
 * <p>entry 支持以下形式：</p>
 * <ul>
 *     <li>{@code alias}</li>
 *     <li>{@code host:port}</li>
 *     <li>{@code host:port:xxx} 或 {@code https://host:port}</li>
 *     <li>末尾追加 {@code :P$password} 表示该条目使用独立密码，例如
 *     {@code https://slave.tooo.top:9200:P$QWE555}</li>
 * </ul>
 *
 * <p>注意：{@link #SECRET_KEY_PARAMETER} 当前为普通 {@link HashMap}，
 * 非线程安全，建议在应用启动阶段单线程完成加载后再并发读取。</p>
 *
 * @author <a href="www.hoprxi.com/authors/guan xiangHuan">guan xiangHuang</a>
 * @since JDK8.0
 * @version 0.0.1 builder 2024-09-21
 */
public final class StoreKeyLoad {
    public static final Map<String, SecretKey> SECRET_KEY_PARAMETER = new HashMap<>();
    private static final Pattern PASS = Pattern.compile("^P\\$.*");
    private static final Logger LOGGER = LoggerFactory.getLogger(StoreKeyLoad.class);

    /**
     * 加载单个 entry 对应的 SecretKey。
     *
     * <p>等价于 {@code loadSecretKey(keystoreFile, keystoreFileProtectedPasswd, new String[]{entry})}。</p>
     *
     * @param keystoreFile                classpath 下的 keystore 文件路径
     * @param keystoreFileProtectedPasswd keystore 保护密码，为 {@code null} 时按空字符串处理
     * @param entry                       条目描述，支持 {@code alias}、{@code host:port}、
     *                                    {@code host:port:xxx} 以及末尾带 {@code :P$password} 的形式
     */
    public static void loadSecretKey(String keystoreFile, String keystoreFileProtectedPasswd, String entry) {
        StoreKeyLoad.loadSecretKey(keystoreFile, keystoreFileProtectedPasswd, new String[]{entry});
    }

    /**
     * 批量加载 entry 对应的 SecretKey 到 {@link #SECRET_KEY_PARAMETER}。
     *
     * <p>每个 entry 会先按 {@code :} 拆分；如果最后一段匹配 {@code P$xxx}，
     * 则将其作为该条目的独立密码 {@code rowPass}，剩余部分重新拼接为 alias。
     * 随后使用 {@code rowPass} 从 JCEKS keystore 中取出 SecretKey 并缓存。</p>
     *
     * <p>支持的 entry 示例：</p>
     * <ul>
     *     <li>{@code slave.tooo.top:6540}</li>
     *     <li>{@code 125.68.186.195:5432}</li>
     *     <li>{@code https://slave.tooo.top:9200:P$QWE555}</li>
     * </ul>
     *
     * @param keystoreFile                classpath 下的 keystore 文件路径
     * @param keystoreFileProtectedPasswd keystore 保护密码，为 {@code null} 时按空字符串处理
     * @param entries                     条目描述数组
     */
    public static void loadSecretKey(String keystoreFile, String keystoreFileProtectedPasswd, String[] entries) {
        //System.out.println(Arrays.toString(entries));
        if (keystoreFileProtectedPasswd == null)
            keystoreFileProtectedPasswd = "";
        try (InputStream fis = Thread.currentThread().getContextClassLoader().getResourceAsStream(keystoreFile)) {
            KeyStore keyStore = KeyStore.getInstance("JCEKS");
            keyStore.load(fis, keystoreFileProtectedPasswd.toCharArray());
            /*
            Enumeration<String> alias = keyStore.aliases();
            while (alias.hasMoreElements()) {
                String entry = alias.nextElement();
                if (!isDuplicates(entries, entry))
                    entries = Stream.concat(Arrays.stream(entries), Stream.of(entry)).toArray(String[]::new);
            }
             */
            for (String entry : entries) {
                String[] ss = entry.split(":");
                String rowPass = "";
                if (PASS.matcher(ss[ss.length - 1]).matches()) {//最后一个:分割如果有P$格式代表密码，https://slave.tooo.top:9200:P$QWE555
                    rowPass = ss[ss.length - 1].substring(2);
                    ss = Arrays.copyOf(ss, ss.length - 1);
                }
                //System.out.println(Arrays.toString(ss));
                String alias;
                if (ss.length == 3)//https://slave.tooo.top:9200
                    alias = ss[0] + ":" + ss[1] + ":" + ss[2];
                    //SECRET_KEY_PARAMETER.put(ss[0] + ":" + ss[1] + ":" + ss[2], (SecretKey) keyStore.getKey(ss[0] + ":" + ss[1] + ":" + ss[2], rowPass.toCharArray()));
                else if (ss.length == 2) //125.68.186.195:5432,slave.tooo.top:9200
                    alias = ss[0] + ":" + ss[1];
                    //SECRET_KEY_PARAMETER.put(ss[0] + ":" + ss[1], (SecretKey) keyStore.getKey(ss[0] + ":" + ss[1], rowPass.toCharArray()));
                else if (ss.length == 1)
                    alias = ss[0];
                    //SECRET_KEY_PARAMETER.put(ss[0], (SecretKey) keyStore.getKey(ss[0], rowPass.toCharArray()));
                else
                    continue;
                if (keyStore.containsAlias(alias)) {// 检查 KeyStore 中是否存在该 alias
                    SecretKey secretKey = (SecretKey) keyStore.getKey(alias, rowPass.toCharArray());
                    SECRET_KEY_PARAMETER.put(alias, secretKey);
                } else {
                    LOGGER.warn("Alias '{}' does not exist in keystore", alias);
                }
            }
        } catch (FileNotFoundException | KeyStoreException | NoSuchAlgorithmException | CertificateException e) {
            LOGGER.error("Not find key store file in {}", keystoreFile, e);
        } catch (IOException e) {
            LOGGER.error("Keystore protected password was incorrect {}", keystoreFileProtectedPasswd, e);
        } catch (UnrecoverableKeyException e) {
            LOGGER.error("Is a bad key is used during decryption", e);
        }
    }

    /*
        private static boolean isDuplicates(String[] entries, String savedEntry) {
            for (String entry : entries) {
                if (entry.replaceFirst(":P\\$.*", "").equalsIgnoreCase(savedEntry)) {
                    return true;
                }
            }
            return false;
        }
     */
    public static String decrypt(String entry, String securedPlainText) {
        byte[] aesData = Base64.getDecoder().decode(securedPlainText);
        //Bootstrap.SECRET_KEY_MAP.get(entry);
        try {
            byte[] decryptData = AESUtil.decrypt(aesData, StoreKeyLoad.SECRET_KEY_PARAMETER.get(entry));
            return new String(decryptData, StandardCharsets.UTF_8);
        } catch (InvalidAlgorithmParameterException | NoSuchPaddingException | IllegalBlockSizeException |
                 NoSuchAlgorithmException | BadPaddingException | InvalidKeyException e) {
            LOGGER.error("Decrypt entry={},securedPlainText={} exception", entry, securedPlainText, e);
            throw new RuntimeException(String.format("decrypt entry=%s,securedPlainText=%s exception", entry, securedPlainText), e);
        }
    }

    /**
     * 加载 keystore 中【所有】条目到 SECRET_KEY_PARAMETER。
     * 只用 keystore 密码尝试恢复 key；若某条目设有单独密码（恢复时抛
     * UnrecoverableKeyException），则跳过该条目（放弃带独立密码的条目），
     * 仅打 warn 日志，不影响其它条目。
     */
    public static void loadSecretKey(String keystoreFile, String keystoreFileProtectedPasswd) {
        if (keystoreFileProtectedPasswd == null) {
            keystoreFileProtectedPasswd = "";
        }
        char[] ksPass = keystoreFileProtectedPasswd.toCharArray();

        try (InputStream fis = Thread.currentThread().getContextClassLoader()
                .getResourceAsStream(keystoreFile)) {
            if (fis == null) {
                LOGGER.error("Keystore not found in classpath: {}", keystoreFile);
                return;
            }

            KeyStore keyStore = KeyStore.getInstance("JCEKS");
            keyStore.load(fis, ksPass);

            int loaded = 0;
            int skipped = 0;

            java.util.Enumeration<String> aliases = keyStore.aliases();
            while (aliases.hasMoreElements()) {
                String alias = aliases.nextElement();
                if (!keyStore.isKeyEntry(alias)) {   // 只处理密钥条目，跳过证书等
                    continue;
                }

                try {
                    Key key = keyStore.getKey(alias, ksPass);   // 用 keystore 密码取
                    if (key instanceof SecretKey) {
                        SECRET_KEY_PARAMETER.put(alias, (SecretKey) key);
                        loaded++;
                    }
                } catch (UnrecoverableKeyException e) {
                    // 该条目有单独密码，用 keystore 密码取不出来 → 按策略放弃
                    skipped++;
                    LOGGER.warn("Skip alias '{}': entry has its own password, ignored", alias);
                } catch (NoSuchAlgorithmException e) {
                    LOGGER.warn("Skip alias '{}': {}", alias, e.getMessage());
                }
            }

            LOGGER.info("loadSecretKey done, keystore={}, loaded={}, skipped(with own password)={}",
                    keystoreFile, loaded, skipped);
        } catch (KeyStoreException | NoSuchAlgorithmException | CertificateException e) {
            LOGGER.error("Not find key store file in {}", keystoreFile, e);
        } catch (IOException e) {
            LOGGER.error("Keystore protected password was incorrect {}", keystoreFileProtectedPasswd, e);
        }
    }
}
