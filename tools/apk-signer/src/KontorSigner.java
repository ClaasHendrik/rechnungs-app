import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;
import com.android.apksig.apk.ApkUtils;
import com.android.apksig.util.DataSources;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * Kontor – App signieren (CHC Solutions / Coors Software).
 *
 * A one-purpose tool for Claas: pick the unsigned release APK and the key file, enter the password,
 * click "Signieren". Before signing it checks that the APK is a Kontor app (main app or one of the extra apps,
 * Claas 19.12.2026: one key for all) and a release build; after signing
 * it verifies the signature and shows the certificate fingerprint. The fingerprint of the first key used
 * is remembered; a different key later triggers a clear warning (that would break updates).
 *
 * Signing uses Google's apksig library (the code behind "apksigner", Apache License 2.0), bundled in
 * the JAR. The key never leaves this computer.
 *
 * Trial (02.01.2027): also signs the bundle for the Play Store (…-unsigniert.aab). A bundle carries only the classic JAR
 * signature, as Android Studio writes it; Google makes the APKs for the phones out of it.
 *
 * Also usable without window, for tests: java -jar … --cli <apk> <keyfile> <password>
 */
public class KontorSigner {

    /** Kontor and its extra apps – all signed with the same key (Claas, 19.12.2026). */
    static final java.util.Map<String, String> KONTOR_APPS = java.util.Map.of(
        "de.chc.rechnung", "Kontor",
        "de.chc.belege", "Belege & Ausgaben",
        "de.chc.scanner", "Scanner",
        "de.chc.zeiten", "Zeiten & Projekte",
        "de.chc.einkauf", "Einkauf & Lager",
        "de.chc.termine", "Termine");
    static final Preferences PREFS = Preferences.userRoot().node("de/chc/kontor-signer");

    /** Everything the check found out about an APK before signing. */
    record ApkInfo(String packageName, long versionCode, boolean debuggable) {}

    /** Outcome of a signing run. */
    record Result(File output, String certSubject, String certSha256, long versionCode, String app) {}

    static class Problem extends Exception {
        Problem(String message) { super(message); }
    }

    static boolean isBundle(File f) { return f.getName().toLowerCase().endsWith(".aab"); }

    static ApkInfo inspect(File apk) throws Exception {
        if (isBundle(apk)) return BundleInfo.read(apk);
        try (RandomAccessFile f = new RandomAccessFile(apk, "r")) {
            ByteBuffer manifest = ApkUtils.getAndroidManifest(DataSources.asDataSource(f));
            return new ApkInfo(
                ApkUtils.getPackageNameFromBinaryAndroidManifest(manifest.duplicate()),
                ApkUtils.getLongVersionCodeFromBinaryAndroidManifest(manifest.duplicate()),
                ApkUtils.getDebuggableFromBinaryAndroidManifest(manifest.duplicate())
            );
        }
    }

    /** "Kontor-0.9.4-715-unsigniert.apk" → "Kontor-0.9.4-715.apk"; anything else gets "-signiert". Same for ".aab". */
    static File outputFor(File input) {
        String name = input.getName();
        String ending = isBundle(input) ? ".aab" : ".apk";
        String base = name.toLowerCase().endsWith(ending) ? name.substring(0, name.length() - 4) : name;
        String out = base.toLowerCase().endsWith("-unsigniert") ? base.substring(0, base.length() - "-unsigniert".length())
            : base.toLowerCase().endsWith("-unsigned") ? base.substring(0, base.length() - "-unsigned".length())
            : base + "-signiert";
        return new File(input.getParentFile(), out + ending);
    }

    static String sha256(byte[] data) throws Exception {
        return HexFormat.ofDelimiter(":").withUpperCase().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }

    /** Signs [apk] with the (single) key in [keyFile], verifies the result. Never overwrites the input. */
    static Result sign(File apk, File keyFile, char[] password) throws Exception {
        if (!apk.isFile()) throw new Problem("Die App-Datei wurde nicht gefunden.");
        if (!keyFile.isFile()) throw new Problem("Die Schlüsseldatei wurde nicht gefunden.");
        ApkInfo info;
        try { info = inspect(apk); } catch (Exception e) { throw new Problem("Das ist keine gültige App-Datei (APK oder AAB)."); }
        if (!KONTOR_APPS.containsKey(info.packageName()))
            throw new Problem("Das ist keine Kontor-App (gefunden: " + info.packageName() + "). Abgebrochen.");
        if (info.debuggable())
            throw new Problem("Das ist eine Testversion (Debug-Build), keine Release-Version. Bitte die Datei „…-unsigniert“ nehmen.");

        KeyStore ks;
        try { ks = KeyStore.getInstance(keyFile, password); }
        catch (Exception e) { throw new Problem("Schlüsseldatei oder Passwort passen nicht. Bitte das Passwort prüfen."); }
        String alias = null;
        for (String a : Collections.list(ks.aliases())) if (ks.isKeyEntry(a)) { alias = a; break; }
        if (alias == null) throw new Problem("In der Schlüsseldatei ist kein Schlüssel enthalten.");
        PrivateKey key;
        try { key = (PrivateKey) ks.getKey(alias, password); }
        catch (Exception e) { throw new Problem("Der Schlüssel lässt sich mit diesem Passwort nicht öffnen."); }
        X509Certificate cert = (X509Certificate) ks.getCertificate(alias);

        File out = outputFor(apk);
        if (out.getCanonicalPath().equals(apk.getCanonicalPath())) throw new Problem("Ziel und Quelle wären dieselbe Datei. Abgebrochen.");
        File tmp = new File(out.getParentFile(), out.getName() + ".tmp");
        ApkSigner.SignerConfig config = new ApkSigner.SignerConfig.Builder("CERT", key, List.of(cert)).build();
        if (isBundle(apk)) {
            new ApkSigner.Builder(List.of(config)).setInputApk(apk).setOutputApk(tmp).setMinSdkVersion(26)
                .setV1SigningEnabled(true).setV2SigningEnabled(false).setV3SigningEnabled(false).setV4SigningEnabled(false).build().sign();
            if (!BundleInfo.signedBy(tmp, cert)) { tmp.delete(); throw new Problem("Die Prüfung der fertigen Datei ist fehlgeschlagen."); }
            return finish(tmp, out, cert, info);
        }
        new ApkSigner.Builder(List.of(config)).setInputApk(apk).setOutputApk(tmp).setV2SigningEnabled(true).setV3SigningEnabled(true).build().sign();

        ApkVerifier.Result check = new ApkVerifier.Builder(tmp).build().verify();
        if (!check.isVerified() || check.getSignerCertificates().isEmpty()) {
            tmp.delete();
            throw new Problem("Die Prüfung der fertigen Datei ist fehlgeschlagen: " + check.getErrors());
        }
        X509Certificate signed = check.getSignerCertificates().get(0);
        if (!signed.equals(cert)) { tmp.delete(); throw new Problem("Die fertige Datei trägt ein anderes Zertifikat als erwartet. Abgebrochen."); }
        return finish(tmp, out, signed, info);
    }

    private static Result finish(File tmp, File out, X509Certificate signed, ApkInfo info) throws Exception {
        if (out.exists() && !out.delete()) { tmp.delete(); throw new Problem("Die alte Datei " + out.getName() + " lässt sich nicht ersetzen (geöffnet?)."); }
        if (!tmp.renameTo(out)) throw new Problem("Die fertige Datei konnte nicht gespeichert werden.");
        return new Result(out, signed.getSubjectX500Principal().getName(), sha256(signed.getEncoded()), info.versionCode(), KONTOR_APPS.get(info.packageName()));
    }

    /** Remembered fingerprint of the key used the first time; null before first use. */
    static String knownFingerprint() { return PREFS.get("certSha256", null); }

    static void rememberFingerprint(String fp) { PREFS.put("certSha256", fp); }

    /**
     * What the window says about a bundle for the Play Store. Its key is remembered on its own: this is the upload key, the phones get
     * the app signing key chosen at Google. So nothing here speaks of updates, and a different key is a calm note (Google refuses a
     * file with the wrong upload key; nothing reaches a phone).
     */
    static String bundleText(Result r) {
        String known = PREFS.get("bundleCertSha256", null);
        PREFS.put("bundleCertSha256", r.certSha256());
        return "Fertig. Diese Datei ist für den Play Store.\n\n" + facts(r)
            + (known == null || known.equals(r.certSha256()) ? ""
                : "Hinweis: Die letzte Datei für den Play Store hatte einen anderen Schlüssel. Google nimmt nur Dateien mit dem dort hinterlegten Schlüssel an.");
    }

    private static String facts(Result r) {
        return "Signierte Datei: " + r.output().getAbsolutePath() + "\n"
            + "App: " + r.app() + "\n"
            + "Build-Nummer: " + r.versionCode() + "\n"
            + "Zertifikat: " + r.certSubject() + "\n"
            + "Fingerabdruck: " + r.certSha256().substring(0, 23) + " …\n\n";
    }

    // ------------------------------------------------------------------ window

    public static void main(String[] args) throws Exception {
        if (args.length == 4 && args[0].equals("--cli")) {
            Result r = sign(new File(args[1]), new File(args[2]), args[3].toCharArray());
            System.out.println("OK " + r.output().getName() + " versionCode=" + r.versionCode() + " cert=" + r.certSubject() + " sha256=" + r.certSha256());
            return;
        }
        SwingUtilities.invokeLater(KontorSigner::showWindow);
    }

    static void showWindow() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
        JFrame frame = new JFrame("Kontor – App signieren");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        Font big = new JLabel().getFont().deriveFont(15f);

        JTextField apkField = new JTextField(40);
        JTextField keyField = new JTextField(40);
        keyField.setText(PREFS.get("lastKeyFile", ""));
        JPasswordField pwField = new JPasswordField(20);
        JTextArea output = new JTextArea(9, 52);
        output.setEditable(false);
        output.setLineWrap(true);
        output.setWrapStyleWord(true);
        output.setFont(big);
        for (JComponent c : new JComponent[]{apkField, keyField, pwField}) c.setFont(big);

        JButton apkPick = new JButton("Auswählen …");
        apkPick.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(PREFS.get("lastApkDir", System.getProperty("user.home")));
            fc.setFileFilter(new FileNameExtensionFilter("App-Datei (*.apk, *.aab)", "apk", "aab"));
            if (fc.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
                apkField.setText(fc.getSelectedFile().getAbsolutePath());
                PREFS.put("lastApkDir", fc.getSelectedFile().getParent());
            }
        });
        JButton keyPick = new JButton("Auswählen …");
        keyPick.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(keyField.getText().isBlank() ? System.getProperty("user.home") : new File(keyField.getText()).getParent());
            fc.setFileFilter(new FileNameExtensionFilter("Schlüsseldatei (*.p12, *.jks, *.keystore)", "p12", "jks", "keystore", "pfx"));
            if (fc.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) keyField.setText(fc.getSelectedFile().getAbsolutePath());
        });

        JButton signButton = new JButton("Signieren");
        signButton.setFont(big.deriveFont(Font.BOLD));
        signButton.addActionListener(e -> {
            signButton.setEnabled(false);
            output.setText("Wird signiert und geprüft …");
            char[] pw = pwField.getPassword();
            File apk = new File(apkField.getText().trim());
            File keyFile = new File(keyField.getText().trim());
            new SwingWorker<Result, Void>() {
                @Override protected Result doInBackground() throws Exception { return sign(apk, keyFile, pw); }
                @Override protected void done() {
                    java.util.Arrays.fill(pw, '\0');
                    pwField.setText("");
                    signButton.setEnabled(true);
                    try {
                        Result r = get();
                        PREFS.put("lastKeyFile", keyFile.getAbsolutePath());
                        if (isBundle(r.output())) { output.setText(bundleText(r)); return; }
                        String known = knownFingerprint();
                        StringBuilder sb = new StringBuilder();
                        sb.append("✔ Fertig und geprüft.\n\n").append(facts(r));
                        if (known == null) {
                            rememberFingerprint(r.certSha256());
                            sb.append("Dieser Schlüssel wurde als „Ihr Schlüssel“ gespeichert. Künftig warnt das Programm, wenn ein anderer gewählt wird.");
                        } else if (known.equals(r.certSha256())) {
                            sb.append("Es ist derselbe Schlüssel wie bisher – Updates funktionieren.");
                        } else {
                            sb.append("⚠ ACHTUNG: Das ist NICHT der bisher verwendete Schlüssel! Mit dieser Datei sind keine Updates möglich. "
                                + "Die Datei bitte NICHT weitergeben, sondern mit dem richtigen Schlüssel neu signieren.");
                            JOptionPane.showMessageDialog(frame, "Achtung: anderer Schlüssel als bisher!\nDie signierte Datei bitte nicht weitergeben.",
                                "Falscher Schlüssel?", JOptionPane.WARNING_MESSAGE);
                        }
                        output.setText(sb.toString());
                    } catch (Exception ex) {
                        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                        output.setText("✘ Nicht signiert.\n\n" + (cause instanceof Problem ? cause.getMessage() : "Unerwarteter Fehler: " + cause));
                    }
                }
            }.execute();
        });

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 6, 6, 6);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;
        int row = 0;
        Object[][] rows = {
            {"1 · App-Datei (…-unsigniert)", apkField, apkPick},
            {"2 · Schlüsseldatei (*.p12)", keyField, keyPick},
            {"3 · Passwort", pwField, null}
        };
        for (Object[] r : rows) {
            JLabel l = new JLabel((String) r[0]); l.setFont(big);
            g.gridx = 0; g.gridy = row; g.weightx = 0; form.add(l, g);
            g.gridx = 1; g.weightx = 1; form.add((Component) r[1], g);
            if (r[2] != null) { g.gridx = 2; g.weightx = 0; form.add((Component) r[2], g); }
            row++;
        }
        g.gridx = 1; g.gridy = row++; g.weightx = 0; g.fill = GridBagConstraints.NONE; form.add(signButton, g);
        g.gridx = 0; g.gridy = row; g.gridwidth = 3; g.fill = GridBagConstraints.BOTH; g.weighty = 1;
        form.add(new JScrollPane(output), g);
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        frame.setContentPane(form);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
}
