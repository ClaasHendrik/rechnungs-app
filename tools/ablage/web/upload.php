<?php
// Upload endpoint for Claude's sessions. Auth: "Authorization: Bearer <key>" (added by the session's network proxy);
// the older header X-Ablage-Key is still accepted.
// Request: POST upload.php?folder=<folder>&name=<file>&part=<0..n-1>&parts=<n>[&sha256=<hex>]
// Body: raw bytes of that part. Parts must arrive in order; the last part assembles the file.
// Existing files are never overwritten (keep everything).
declare(strict_types=1);
require __DIR__ . '/lib.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    ablage_json(405, ['error' => 'POST only']);
}
$cfg = ablage_config();
if ($cfg === null) {
    ablage_json(503, ['error' => 'not set up']);
}
$auth = (string) ($_SERVER['HTTP_AUTHORIZATION'] ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION'] ?? '');
if ($auth === '' && function_exists('getallheaders')) {
    foreach (getallheaders() as $k => $v) {
        if (strcasecmp($k, 'Authorization') === 0) {
            $auth = (string) $v;
        }
    }
}
$key = preg_match('/^Bearer\s+(\S+)$/i', $auth, $m) ? $m[1] : (string) ($_SERVER['HTTP_X_ABLAGE_KEY'] ?? '');
if ($key === '' || !password_verify($key, (string) $cfg['upload_key'])) {
    sleep(1);
    ablage_json(401, ['error' => 'wrong key']);
}

$folder = (string) ($_GET['folder'] ?? '');
$name = (string) ($_GET['name'] ?? '');
$part = (int) ($_GET['part'] ?? -1);
$parts = (int) ($_GET['parts'] ?? 0);
$sha = strtolower((string) ($_GET['sha256'] ?? ''));

if (!ablage_folder_ok($folder)) {
    ablage_json(400, ['error' => 'unknown folder', 'folders' => ABLAGE_FOLDERS]);
}
if (!ablage_name_ok($name)) {
    ablage_json(400, ['error' => 'file name or type not allowed']);
}
if ($parts < 1 || $parts > 10000 || $part < 0 || $part >= $parts) {
    ablage_json(400, ['error' => 'bad part numbers']);
}
if ($sha !== '' && !preg_match('/^[0-9a-f]{64}$/', $sha)) {
    ablage_json(400, ['error' => 'bad sha256']);
}

$target = ABLAGE_FILES . '/' . $folder . '/' . $name;
if (is_file($target)) {
    ablage_json(409, ['error' => 'file exists – files are never overwritten; use a new version number']);
}
if (!is_dir(ABLAGE_TMP)) {
    mkdir(ABLAGE_TMP, 0750, true);
}
$tmp = ABLAGE_TMP . '/' . hash('sha256', $folder . '/' . $name) . '.part';

if ($part === 0 && is_file($tmp)) {
    unlink($tmp); // restart of an interrupted upload
}
$have = is_file($tmp) ? (int) file_get_contents($tmp . '.n') : 0;
if ($part !== $have) {
    ablage_json(409, ['error' => 'parts out of order', 'expected' => $have]);
}

$in = fopen('php://input', 'rb');
$out = fopen($tmp, 'ab');
if ($in === false || $out === false) {
    ablage_json(500, ['error' => 'cannot write']);
}
$bytes = stream_copy_to_stream($in, $out);
fclose($in);
fclose($out);
file_put_contents($tmp . '.n', (string) ($part + 1));

if ($part + 1 < $parts) {
    ablage_json(200, ['ok' => true, 'part' => $part, 'bytes' => $bytes]);
}

// Last part: check and move into place.
$actual = hash_file('sha256', $tmp);
if ($sha !== '' && !hash_equals($sha, $actual)) {
    unlink($tmp);
    unlink($tmp . '.n');
    ablage_json(422, ['error' => 'checksum mismatch – upload again']);
}
if (!is_dir(dirname($target))) {
    mkdir(dirname($target), 0750, true);
}
rename($tmp, $target);
unlink($tmp . '.n');
ablage_json(201, ['ok' => true, 'file' => $folder . '/' . $name, 'size' => filesize($target), 'sha256' => $actual]);
