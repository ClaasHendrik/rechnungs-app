<?php
// Login and file list.
declare(strict_types=1);
require __DIR__ . '/lib.php';

header('X-Robots-Tag: noindex');
$cfg = ablage_config();
if ($cfg === null) {
    header('Location: setup.php');
    exit;
}
ablage_start_session();
$err = '';
if (isset($_GET['logout'])) {
    $_SESSION = [];
    session_destroy();
    header('Location: index.php');
    exit;
}
if (!ablage_logged_in() && $_SERVER['REQUEST_METHOD'] === 'POST') {
    if (password_verify((string) ($_POST['pw'] ?? ''), (string) $cfg['password'])) {
        session_regenerate_id(true);
        $_SESSION['ablage_ok'] = true;
        header('Location: index.php');
        exit;
    }
    sleep(1);
    $err = 'Passwort falsch.';
}
?><!doctype html>
<html lang="de"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Ablage</title>
<style>body{font-family:system-ui,sans-serif;max-width:48rem;margin:1.5rem auto;padding:0 1rem;line-height:1.45}
h2{font-size:1.05rem;margin:1.4rem 0 .4rem;border-bottom:1px solid #ccc}ul{list-style:none;padding:0;margin:0}
li{display:flex;gap:.6rem;justify-content:space-between;padding:.3rem 0;border-bottom:1px solid #eee;flex-wrap:wrap}
li a{word-break:break-all}.m{color:#666;font-size:.85rem;white-space:nowrap}.leer{color:#888;font-size:.9rem}
input{padding:.5rem;font-size:1rem}button{padding:.5rem 1rem;font-size:1rem}.err{color:#b00020}
summary{font-weight:600;margin-top:1.8rem;cursor:pointer}
header{display:flex;justify-content:space-between;align-items:baseline}</style></head><body>
<?php if (!ablage_logged_in()): ?>
<h1>Ablage</h1>
<?php if ($err): ?><p class="err"><?= ablage_h($err) ?></p><?php endif; ?>
<form method="post"><input type="password" name="pw" placeholder="Passwort" autocomplete="current-password" autofocus required>
<button type="submit">Anmelden</button></form>
<?php else: ?>
<header><h1>Ablage</h1><a href="?logout=1">Abmelden</a></header>
<?php foreach (ablage_readable_folders() as $i => $f):
    if ($i === count(ablage_active_folders())): ?><details><summary><?= ablage_h(ABLAGE_ARCHIVE) ?> (ältere Versionen)</summary><?php endif;
    $dir = ABLAGE_FILES . '/' . $f;
    $external = str_contains($f, ABLAGE_EXTERNAL . '/');
    $files = is_dir($dir) ? array_values(array_filter(scandir($dir), fn($n) => is_file($dir . '/' . $n))) : [];
    if ($external) {
        natcasesort($files);
    } else {
        usort($files, fn($a, $b) => filemtime($dir . '/' . $b) <=> filemtime($dir . '/' . $a));
    }
    if (!$files && str_starts_with($f, ABLAGE_ARCHIVE . '/' . ABLAGE_EXTERNAL)) {
        continue;
    }
?>
<h2><?= ablage_h($f) ?></h2>
<?php if (!$files): ?><p class="leer">Noch leer.</p><?php else: ?><ul>
<?php foreach ($files as $n): $p = $dir . '/' . $n; ?>
<li><a href="download.php?folder=<?= urlencode($f) ?>&amp;name=<?= urlencode($n) ?>"><?= ablage_h($n) ?></a>
<span class="m"><?= ablage_size(filesize($p)) ?> · <?= date('d.m.Y H:i', filemtime($p)) ?></span></li>
<?php endforeach; ?></ul><?php endif; ?>
<?php endforeach; ?></details>
<?php endif; ?>
</body></html>
