import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.cert.X509Certificate;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Reads what the tool has to know about an app bundle (.aab). Its manifest is a protocol buffer (aapt2's XmlNode), not the
 * binary XML of an APK; the few fields needed are read here, so that no further library has to ship with the tool.
 */
final class BundleInfo {
    private static final String MANIFEST = "base/manifest/AndroidManifest.xml";

    /** A release build has no "debuggable" or says "false"; anything else counts as a debug build, also what this reader doesn't know. */
    static KontorSigner.ApkInfo read(File aab) throws Exception {
        byte[] b;
        try (ZipFile z = new ZipFile(aab)) {
            ZipEntry e = z.getEntry(MANIFEST);
            if (e == null) throw new IllegalArgumentException("no bundle");
            try (InputStream in = z.getInputStream(e)) { b = in.readAllBytes(); }
        }
        Map<String, String> found = new HashMap<>();
        node(b, 0, b.length, "", found);
        if (!found.containsKey("manifest/package")) throw new IllegalArgumentException("no package name");
        return new KontorSigner.ApkInfo(found.get("manifest/package"), Long.parseLong(found.getOrDefault("manifest/versionCode", "0")),
            !"false".equalsIgnoreCase(found.getOrDefault("manifest/application/debuggable", "false")));
    }

    /** True if every file in [jar] is intact and signed with [cert]. */
    static boolean signedBy(File jar, X509Certificate cert) throws Exception {
        int files = 0;
        try (JarFile j = new JarFile(jar, true)) {
            for (Enumeration<JarEntry> all = j.entries(); all.hasMoreElements(); ) {
                JarEntry e = all.nextElement();
                try (InputStream in = j.getInputStream(e)) { in.transferTo(java.io.OutputStream.nullOutputStream()); } // checks the content
                if (e.isDirectory() || e.getName().matches("META-INF/([^/]+\\.(SF|RSA|DSA|EC)|MANIFEST\\.MF)")) continue;
                if (e.getCodeSigners() == null || e.getCodeSigners().length != 1
                    || !e.getCodeSigners()[0].getSignerCertPath().getCertificates().get(0).equals(cert)) return false;
                files++;
            }
        } catch (SecurityException changed) { return false; }
        return files > 0;
    }

    // XmlNode: element = 1. XmlElement: name = 3, attribute = 4, child = 5. XmlAttribute: name = 2, value = 3.
    private static void node(byte[] b, int from, int to, String path, Map<String, String> out) {
        fields(b, from, to, (no, s, e) -> { if (no == 1) element(b, s, e, path, out); });
    }

    private static void element(byte[] b, int from, int to, String path, Map<String, String> out) {
        String[] name = {""};
        fields(b, from, to, (no, s, e) -> { if (no == 3) name[0] = text(b, s, e); });
        String here = path + name[0] + "/";
        fields(b, from, to, (no, s, e) -> {
            if (no == 4) {
                String[] a = {"", ""};
                fields(b, s, e, (n, s2, e2) -> { if (n == 2) a[0] = text(b, s2, e2); else if (n == 3) a[1] = text(b, s2, e2); });
                out.put(here + a[0], a[1]);
            } else if (no == 5) node(b, s, e, here, out);
        });
    }

    private interface Field { void at(int number, int start, int end); }

    private static String text(byte[] b, int s, int e) { return new String(b, s, e - s, StandardCharsets.UTF_8); }

    /** Calls [f] for every length-delimited field between [from] and [to]; other fields are skipped. */
    private static void fields(byte[] b, int from, int to, Field f) {
        int[] p = {from};
        while (p[0] < to) {
            long tag = varint(b, p);
            switch ((int) (tag & 7)) {
                case 0 -> varint(b, p);
                case 1 -> p[0] += 8;
                case 5 -> p[0] += 4;
                case 2 -> {
                    int len = (int) varint(b, p), start = p[0];
                    if (len < 0 || len > to - start) throw new IllegalArgumentException("damaged manifest");
                    p[0] = start + len;
                    f.at((int) (tag >>> 3), start, start + len);
                }
                default -> throw new IllegalArgumentException("damaged manifest");
            }
        }
    }

    private static long varint(byte[] b, int[] p) {
        long v = 0;
        for (int shift = 0; shift < 64; shift += 7) {
            byte x = b[p[0]++];
            v |= (long) (x & 127) << shift;
            if (x >= 0) return v;
        }
        throw new IllegalArgumentException("damaged manifest");
    }
}
