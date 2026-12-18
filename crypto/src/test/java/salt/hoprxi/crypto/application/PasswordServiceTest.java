/*
 * Copyright (c) 2025. www.hoprxi.com All Rights Reserved.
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

import org.testng.Assert;
import org.testng.annotations.Test;
import salt.hoprxi.crypto.util.AESUtil;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;

public class PasswordServiceTest {

    private static final String KS = "d:\\keystore.jks";
    private static final String FILE_PASS = "Qwe123465";   // -f 文件大门密码

    /**
     * 清残留库，避免上次不同密码的库导致 tampered
     */
    private static void clean() {
        for (String p : new String[]{"keystore.jks", KS, "d:\\gcm.jks", "d:\\result.txt"}) {
            try {
                Files.deleteIfExists(Path.of(p));
            } catch (Exception ignored) {
            }
        }
    }

    @Test(priority = 1)
    public void testMain() throws Exception {
        clean();
        PasswordService.main(new String[]{"--help"});

        // 默认 keystore.jks 组（不传 -f）
        PasswordService.main(new String[]{"-S", "postgresql.security.keystore.aes.password", "Qwe123465Pg"});
        PasswordService.main(new String[]{"-S", "elasticsearch.security.keystore.aes.password", "Qwe123465Es"});
        PasswordService.main(new String[]{"-l"});
        PasswordService.main(new String[]{"-d", "elasticsearch.security.keystore.aes.password"});
        PasswordService.main(new String[]{"-l"});

        System.out.println("\nStart generator and save password:");
        // ↓↓↓ -S 新语义：<entry> <entryProtectPasswd> <fileProtectPasswd>
        //     你原来的 nextStrongPasswd()(旧种子) 已删除；保护密码从第3位移到第2位；第3位传文件密码(与-f一致，实际被-f覆盖)
        PasswordService.main(new String[]{"-S", "slave.tooo.top:6379", "Qwe123465Re",  "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-S", "slave.tooo.top:9200",  "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-S", "slave.tooo.top:9201",  "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-S", "slave.tooo.top:6543", "Qwe123465Pg",  "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-S", "slave.tooo.top:6544",  "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-S", "slave.tooo.top:6540",  "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-S", "slave.tooo.top:6541",  "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-l", "-f", KS, FILE_PASS});

        System.out.println("\nStart encrypt:\n");
        // ↓↓↓ 这 12 行 -e 你的原始一字未动（keyPass 与上面 entryProtectPasswd 对应）
        PasswordService.main(new String[]{"-e", "Qwe123465", "slave.tooo.top:6379", "Qwe123465Re", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-e", "postgres", "slave.tooo.top:6544", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-e", "Qwe123465", "slave.tooo.top:6544", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-e", "postgres", "slave.tooo.top:6543", "Qwe123465Pg", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-e", "Qwe123465", "slave.tooo.top:6543", "Qwe123465Pg", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-e", "postgres", "slave.tooo.top:6540", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-e", "Qwe123465", "slave.tooo.top:6540", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-e", "postgres", "slave.tooo.top:6541", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-e", "Qwe123465", "slave.tooo.top:6541", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-e", "elastic", "slave.tooo.top:9200", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-e", "Qwe123465", "slave.tooo.top:9200", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-e", "elastic", "slave.tooo.top:9201", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});
        PasswordService.main(new String[]{"-e", "Qwe123465", "slave.tooo.top:9201", "-o", "d:\\result.txt", "-f", KS, FILE_PASS});

        Assert.assertTrue(Files.exists(Path.of("d:\\result.txt")), "result.txt 应已生成");
    }

    @Test
    public void testNextPassword() {
        Assert.assertTrue(PasswordService.isStrong(PasswordService.nextPasswd()));
        Assert.assertTrue(PasswordService.isVeryStrong(PasswordService.nextStrongPasswd()));
        Assert.assertFalse(PasswordService.isVeryStrong(PasswordService.nextPasswd()));
        Assert.assertEquals(PasswordService.nextPasswd().length(), 8);
        Assert.assertEquals(PasswordService.nextStrongPasswd().length(), 16);
        System.out.println("随机密码：" + PasswordService.nextPasswd());
        System.out.println("加强随机密码：" + PasswordService.nextStrongPasswd());
    }

    @Test
    public void testIsStrong() {
        Assert.assertTrue(PasswordService.isStrong("32534sdgd12"));
        Assert.assertFalse(PasswordService.isStrong("321569875"));
        Assert.assertTrue(PasswordService.isVeryStrong("#fcsd2yd54nb65ab")); // 原串14位<16，补到16位
        Assert.assertFalse(PasswordService.isVeryStrong("32534sdgd12"));
    }

    @Test
    public void testAes() throws Exception {
        KeyGenerator gen = KeyGenerator.getInstance("AES");
        gen.init(256);
        SecretKey key = gen.generateKey();

        KeyStore keyStore = KeyStore.getInstance("JCEKS");
        keyStore.load(null, FILE_PASS.toCharArray());
        keyStore.setEntry("elasticsearch.security.keystore.password",
                new KeyStore.SecretKeyEntry(key),
                new KeyStore.PasswordProtection("Qwe123465".toCharArray()));
        try (FileOutputStream fos = new FileOutputStream("d:\\gcm.jks")) {
            keyStore.store(fos, FILE_PASS.toCharArray());
        }

        try (InputStream fis = Files.newInputStream(Path.of("d:\\gcm.jks"))) {
            keyStore.load(fis, FILE_PASS.toCharArray());
        }
        SecretKey secKey = (SecretKey) keyStore.getKey("elasticsearch.security.keystore.password", "Qwe123465".toCharArray());
        Assert.assertNotNull(secKey);

        String plain = "Qwe123465德w第三条的输入法";
        byte[] aesData = AESUtil.encrypt(plain.getBytes(StandardCharsets.UTF_8), secKey);
        byte[] decryptData = AESUtil.decrypt(aesData, secKey);
        Assert.assertEquals(new String(decryptData, StandardCharsets.UTF_8), plain);
        System.out.println("AES解密：" + new String(decryptData, StandardCharsets.UTF_8));

        // 篡改必须失败：AEADBadTagException 是受检异常，必须 catch(Exception)
        byte[] tampered = aesData.clone();
        tampered[tampered.length - 1] ^= 0x01;
        boolean threw = false;
        try {
            AESUtil.decrypt(tampered, secKey);
        } catch (Exception e) {
            threw = true;
        }
        Assert.assertTrue(threw, "GCM 篡改密文必须解密失败");

        KeyGenerator gen2 = KeyGenerator.getInstance("AES");
        gen2.init(256);
        boolean threw2 = false;
        try {
            AESUtil.decrypt(aesData, gen2.generateKey());
        } catch (Exception e) {
            threw2 = true;
        }
        Assert.assertTrue(threw2, "错误 key 必须解密失败");
    }
}