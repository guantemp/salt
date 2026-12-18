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
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package salt.hoprxi.crypto.application;

import org.bouncycastle.util.encoders.Base64;
import salt.hoprxi.crypto.util.AESUtil;
import salt.hoprxi.crypto.util.PasswordGenerator;
import salt.hoprxi.to.ByteToHex;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.UnrecoverableKeyException;
import java.security.cert.CertificateException;
import java.util.EnumSet;
import java.util.Enumeration;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;


/**
 * @author <a href="www.hoprxi.com/authors/guan xiangHuan">guan xiangHuan</a>
 * @version 0.0.1 2025/12/18
 * @since JDK 21
 */

public class PasswordService {

    private static final Pattern EXCLUDE = Pattern.compile("^-{1,}.*");
    private static final String TEMPLATE = """
            The planText has encrypted
        ----------------         -----------------------
        %-30s%s
        %-30s%s
        %-30s%s
        %-30s%s
        \n
        """;

    private enum ActionTag { DELETE, LIST, STORE, ENCRYPT, FILE, HELP, COLLECT }

    public static final String KEYSTORE_ENTRY = "security.keystore.aes.password";

    public static void main(String[] args) throws Exception {
        String param1 = null, param2 = null, param3 = null, param4 = null;
        String fileName = "keystore.jks", protectPasswd = "";
        EnumSet<ActionTag> set = EnumSet.noneOf(ActionTag.class);

        for (int i = 0, j = args.length; i < j; i++) {
            switch (args[i]) {
                case "-f":
                case "--file":
                    set.add(ActionTag.FILE);
                    if (j > i + 1 && !EXCLUDE.matcher(args[i + 1]).matches()) fileName = args[i + 1];
                    if (j > i + 2 && !EXCLUDE.matcher(args[i + 2]).matches()) protectPasswd = args[i + 2];
                    break;
                case "-e":
                    set.add(ActionTag.ENCRYPT);
                    if (j > i + 1 && !EXCLUDE.matcher(args[i + 1]).matches()) param1 = args[i + 1];
                    if (j > i + 2 && !EXCLUDE.matcher(args[i + 2]).matches()) param2 = args[i + 2];
                    if (j > i + 3 && !EXCLUDE.matcher(args[i + 3]).matches()) param3 = args[i + 3];
                    if (j > i + 4 && !EXCLUDE.matcher(args[i + 4]).matches()) param4 = args[i + 4];
                    break;
                case "-S":
                    set.add(ActionTag.STORE);
                    if (j > i + 1 && !EXCLUDE.matcher(args[i + 1]).matches()) param1 = args[i + 1]; // entry
                    if (j > i + 2 && !EXCLUDE.matcher(args[i + 2]).matches()) param2 = args[i + 2]; // entryProtectPasswd
                    break;
                case "-t":
                case "--type":
                    break;
                case "-l":
                case "--list":
                    set.add(ActionTag.LIST);
                    break;
                case "-d":
                case "--delete":
                    set.add(ActionTag.DELETE);
                    if (j > i + 1 && !EXCLUDE.matcher(args[i + 1]).matches()) param1 = args[i + 1];
                    break;
                case "-o":
                case "--out":
                    set.add(ActionTag.COLLECT);
                    if (j > i + 1 && !EXCLUDE.matcher(args[i + 1]).matches()) param4 = args[i + 1];
                    break;
                case "-h":
                case "--help":
                    set.add(ActionTag.HELP);
                    break;
                default:
                    break;
            }
        }

        if (set.contains(ActionTag.HELP) || args.length == 0) {
            printHelp();
        } else {
            if (set.contains(ActionTag.STORE)) {
                // -S <entry> 或 -S <entry> <entryProtectPasswd>
                // 文件密码只来自 -f（protectPasswd），无 -f 用缺省 keystore.jks + 空密码
                String entry = (param1 != null) ? param1 : KEYSTORE_ENTRY;
                String entryProtectPasswd = (param2 != null) ? param2 : "";
                store(entry, entryProtectPasswd, protectPasswd, fileName);
            } else if (set.contains(ActionTag.DELETE)) {
                delete(param1, fileName, protectPasswd);
            } else if (set.contains(ActionTag.ENCRYPT)) {
                BiConsumer<String, Boolean> callback = set.contains(ActionTag.COLLECT)
                        ? fileWriterCallback(Path.of(param4), true)
                        : PRINT_ONLY;
                if (set.contains(ActionTag.FILE)) {
                    encryptWithStore(param1, param2, param3, fileName, protectPasswd, callback);
                } else {
                    encrypt(param1, callback);
                }
            }
            if (set.contains(ActionTag.LIST)) list(fileName, protectPasswd);
        }
    }

    private static void store(String entry, String entryProtectPasswd,
                              String fileProtectPasswd, String filename)
            throws  CertificateException, IOException, NoSuchAlgorithmException, KeyStoreException {

        if (entry == null || entry.isEmpty()) entry = KEYSTORE_ENTRY;
        if (entryProtectPasswd == null) entryProtectPasswd = "";
        if (fileProtectPasswd == null) fileProtectPasswd = "";

        // 真随机 256 位 key
        KeyGenerator gen = KeyGenerator.getInstance("AES");
        gen.init(256);
        SecretKey customizedKey = gen.generateKey();

        KeyStore keyStore = KeyStore.getInstance("JCEKS");
        File file = new File(filename);
        if (file.exists()) {
            try (InputStream in = Files.newInputStream(file.toPath())) {
                keyStore.load(in, fileProtectPasswd.toCharArray());
            }
        } else {
            Path path = file.toPath();
            if (path.getParent() != null) Files.createDirectories(path.getParent());
            keyStore.load(null, fileProtectPasswd.toCharArray());
        }

        keyStore.setEntry(entry,
                new KeyStore.SecretKeyEntry(customizedKey),
                new KeyStore.PasswordProtection(entryProtectPasswd.toCharArray()));

        try (OutputStream out = Files.newOutputStream(file.toPath())) {
            keyStore.store(out, fileProtectPasswd.toCharArray());
        }

        System.out.println("Password has been saved to '" + file.getAbsolutePath() + "'\n" +
                           "----------------------             -----------------------------\n" +
                           "Entry                              " + entry + "\n" +
                           "Entry Protect Password             " + (entryProtectPasswd.isEmpty() ? "<Empty>" : entryProtectPasswd) + "\n" +
                           "File Protect Password              " + (fileProtectPasswd.isEmpty() ? "<Empty>" : fileProtectPasswd));
    }

    private static void list(String fileName, String protectPasswd) {
        File file = new File(fileName);
        if (!file.exists()) {
            System.out.println("Keystore not exists: " + file.getAbsolutePath());
            return;
        }
        try (InputStream fis = Files.newInputStream(file.toPath())) {
            KeyStore keyStore = KeyStore.getInstance("JCEKS");
            keyStore.load(fis, protectPasswd.toCharArray());
            Enumeration<String> alias = keyStore.aliases();
            System.out.println("\nList entry from: " + file.getAbsolutePath());
            while (alias.hasMoreElements()) {
                System.out.println(alias.nextElement());
            }
        } catch (IOException e) {
            System.err.println("Keystore 操作失败 filename=" + fileName + "，原因: " + e.getMessage());
        } catch (KeyStoreException | CertificateException | NoSuchAlgorithmException e) {
            System.err.println("Keystore 读取异常 filename=" + fileName + "，原因: " + e.getMessage());
        }
    }

    private static void delete(String entry, String fileName, String protectPasswd)
            throws KeyStoreException, CertificateException, IOException, NoSuchAlgorithmException {
        if (entry == null) entry = KEYSTORE_ENTRY;

        File file = new File(fileName);
        if (!file.exists()) {
            System.out.println("Keystore not exists: " + file.getAbsolutePath());
            return;
        }
        KeyStore keyStore = KeyStore.getInstance("JCEKS");

        try (InputStream in = Files.newInputStream(file.toPath())) {
            keyStore.load(in, protectPasswd.toCharArray());
        }

        if (!keyStore.containsAlias(entry)) {
            System.out.println("Not find entry: " + entry);
            return;
        }

        keyStore.deleteEntry(entry);
        try (OutputStream out = Files.newOutputStream(file.toPath())) {
            keyStore.store(out, protectPasswd.toCharArray());
        }
        System.out.println("Entry deleted: " + entry);
    }

    private static void encryptWithStore(String planText, String entry, String entryPasswd,
                                         String fileName, String protectedPasswd,
                                         BiConsumer<String, Boolean> callback)
            throws NoSuchAlgorithmException, CertificateException, KeyStoreException {
        Objects.requireNonNull(planText, "planText required");
        if (entry == null) entry = KEYSTORE_ENTRY;
        if (entryPasswd == null) entryPasswd = "";

        File file = new File(fileName);
        try (InputStream fis = Files.newInputStream(file.toPath())) {
            KeyStore keyStore = KeyStore.getInstance("JCEKS");
            keyStore.load(fis, protectedPasswd.toCharArray());
            if (keyStore.containsAlias(entry)) {
                SecretKey secKey = (SecretKey) keyStore.getKey(entry, entryPasswd.toCharArray());
                encrypt(entry, planText, secKey, callback);
            } else {
                System.err.println("Not find entry: " + entry);
            }
        } catch (IOException e) {
            System.err.println("Keystore 操作失败 filename=" + fileName + "，原因: " + e.getMessage());
        } catch (UnrecoverableKeyException e) {
            System.err.println("取 key 失败（entryProtectPasswd 不对？）entry=" + entry + "，原因: " + e.getMessage());
        }
    }

    private static void encrypt(String planText, BiConsumer<String, Boolean> callback)
            throws NoSuchAlgorithmException {
        Objects.requireNonNull(planText, "planText required");
        KeyGenerator gen = KeyGenerator.getInstance("AES");
        gen.init(256);
        SecretKey secretKey = gen.generateKey();
        encrypt(KEYSTORE_ENTRY, planText, secretKey, callback);
    }

    private static void encrypt(String entry, String planText, SecretKey key,
                                BiConsumer<String, Boolean> callback) {
        String content;
        boolean ok = true;
        try {
            byte[] aesData = AESUtil.encrypt(planText.getBytes(StandardCharsets.UTF_8), key);
            content = TEMPLATE.formatted(
                    "entry",             entry,
                    "plan_text",         planText,
                    "encrypted(base64)", Base64.toBase64String(aesData),
                    "encrypted(hex)",    ByteToHex.toHexStr(aesData)
            );
            System.out.println(content);
        } catch (Exception e) {
            content = "encrypt failed: " + e.getMessage();
            ok = false;
        }
        if (callback != null) callback.accept(content, ok);
    }

    private static final BiConsumer<String, Boolean> PRINT_ONLY = (content, ok) -> {
        if (ok) System.out.println(content);
        else System.err.println(content);
    };

    public static BiConsumer<String, Boolean> fileWriterCallback(Path filePath, boolean append) {
        return (content, ok) -> {
            if (!ok) {
                System.err.println("生成失败，跳过写文件");
                return;
            }
            try {
                if (filePath.getParent() != null) Files.createDirectories(filePath.getParent());
                StandardOpenOption[] opts = append
                        ? new StandardOpenOption[]{StandardOpenOption.CREATE, StandardOpenOption.APPEND}
                        : new StandardOpenOption[]{StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING};
                Files.writeString(filePath, content, StandardCharsets.UTF_8, opts);
                System.out.println("已写入文件: " + filePath.toAbsolutePath());
            } catch (IOException e) {
                System.err.println("写文件失败: " + e.getMessage());
            }
        };
    }

    public static String nextPasswd() { return PasswordGenerator.nextPasswd(); }
    public static String nextStrongPasswd() { return PasswordGenerator.nextStrongPasswd(); }
    public static boolean isStrong(String p) { return PasswordGenerator.isStrong(p); }
    public static boolean isVeryStrong(String p) { return PasswordGenerator.isVeryStrong(p); }

    private static void printHelp() {
        System.out.println("""
                Option                         Description
                ------                         -----------
                -S <entry> [entryProtectPasswd]
                                               store a random AES key (key from KeyGenerator)
                -e <plainText> <entry> [keyPass] [-o out]
                                               encrypt
                -d --del <entry>               delete entry
                -l, --list                     list entries
                -f, --file <keystore> [filePass]
                                               keystore file & its password (default keystore.jks)
                NOTE: key is TRUE RANDOM. File password comes ONLY from -f.
                      Without -f, save to ./keystore.jks with empty file password.
                """);
    }

    private PasswordService() {
    }
}