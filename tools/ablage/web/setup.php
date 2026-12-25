<?php
// One-time setup: sets the login password (for Claas) and the upload key (for Claude's uploads).
// Works only while daten/config.json does not exist. Run it right after uploading the files.
declare(strict_types=1);
require __DIR__ . '/lib.php';

header('X-Robots-Tag: noindex');
$msg = '';
$done = ablage_config() !== null;

if (!$done && $_SERVER['REQUEST_METHOD'] === 'POST') {
    $pw = (string) ($_POST['pw'] ?? '');
    $pw2 = (string) ($_POST['pw2'] ?? '');
    $key = (string) ($_POST['key'] ?? '');
    $key2 = (string) ($_POST['key2'] ?? '');
    if (strlen($pw) < 10) {
        $msg = 'Das Passwort braucht mindestens 10 Zeichen.';
    } elseif ($pw !== $pw2) {
        $msg = 'Die beiden Passwörter sind nicht gleich.';
    } elseif (strlen($key) < 24 || !preg_match('/^[A-Za-z0-9_-]+$/', $key)) {
        $msg = 'Der Upload-Schlüssel braucht mindestens 24 Zeichen, nur Buchstaben, Ziffern, - und _.';
    } elseif ($key !== $key2) {
        $msg = 'Die beiden Schlüssel sind nicht gleich.';
    } elseif ($key === $pw) {
        $msg = 'Passwort und Upload-Schlüssel müssen verschieden sein.';
    } else {
        foreach ([ABLAGE_DATA, ABLAGE_FILES, ABLAGE_TMP] as $d) {
            if (!is_dir($d)) {
                mkdir($d, 0750, true);
            }
        }
        foreach (ABLAGE_FOLDERS as $f) {
            if (!is_dir(ABLAGE_FILES . '/' . $f)) {
                mkdir(ABLAGE_FILES . '/' . $f, 0750, true);
            }
        }
        $cfg = [
            'password' => password_hash($pw, PASSWORD_DEFAULT),
            'upload_key' => password_hash($key, PASSWORD_DEFAULT),
            'created' => date('c'),
        ];
        if (file_put_contents(ABLAGE_CONFIG, json_encode($cfg), LOCK_EX) === false) {
            $msg = 'Konnte die Einstellungen nicht speichern (Schreibrechte für den Ordner „daten“ prüfen).';
        } else {
            $done = true;
        }
    }
}
?><!doctype html>
<html lang="de"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Ablage einrichten</title>
<style>body{font-family:system-ui,sans-serif;max-width:32rem;margin:2rem auto;padding:0 1rem;line-height:1.5}
label{display:block;margin-top:.8rem}input{width:100%;padding:.5rem;font-size:1rem;box-sizing:border-box}
button{margin-top:1rem;padding:.6rem 1.2rem;font-size:1rem}.err{color:#b00020}</style></head><body>
<h1>Ablage einrichten</h1>
<?php if ($done): ?>
<p>Fertig eingerichtet. Diese Seite ist jetzt gesperrt.</p>
<p><a href="index.php">Zur Ablage</a></p>
<?php else: ?>
<?php if ($msg): ?><p class="err"><?= ablage_h($msg) ?></p><?php endif; ?>
<form method="post">
<label>Ihr Passwort zum Ansehen (mind. 10 Zeichen)<input type="password" name="pw" autocomplete="new-password" required></label>
<label>Passwort wiederholen<input type="password" name="pw2" autocomplete="new-password" required></label>
<label>Upload-Schlüssel für Claude (mind. 24 Zeichen: Buchstaben, Ziffern, - und _)<input type="password" name="key" autocomplete="off" required></label>
<label>Schlüssel wiederholen<input type="password" name="key2" autocomplete="off" required></label>
<button type="submit">Speichern</button>
</form>
<?php endif; ?>
</body></html>
