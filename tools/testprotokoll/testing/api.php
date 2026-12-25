<?php
/*
 * Kontor test protocol – storage API (PHP 8.x, no database, no libraries).
 *
 * Design ("running protocol", Claas 15.12.2026):
 *  - Every tester has one file daten/tester-<nr>.json. A save APPENDS an entry to its log; nothing is ever
 *    overwritten or deleted, so results from earlier builds stay readable.
 *  - Case ids/numbers come from faelle.json and are permanent; retired cases stay in the file as inactive.
 *  - Updating the protocol = uploading a new faelle.json + img/. This script creates daten/ and its
 *    deny-all .htaccess itself, so an update package never contains (and never overwrites) daten/.
 *  - Saving is automatic (Claas 25.12.2026). While somebody keeps writing at one case, the entries of that visit ("sid")
 *    are one entry that grows; if less than half of the old text is left, or another device wrote in between, it is a new
 *    entry. Every save of a visit carries a rising number ("n"): one that arrives late never replaces a newer one.
 *    A page from before the update sends no number; its entry grows as it always did. Between two visits in the same
 *    browser ("br") the time of typing ("at") decides which text is the newer one; two devices are never compared by clock.
 *  - Attachments (Claas 25.12.2026): daten/anhang/<nr>/<id>.<ext>, listed under "files" of the tester. The type is read
 *    from the content, never from the name; daten/ is closed, so a file is only handed out by this script.
 *  - Access codes: only SHA-256 hashes are on the server (codes*.php). More testers later = upload an
 *    additional codes-<n>.php; existing files stay.
 */
declare(strict_types=1);
ini_set('display_errors', '0'); // an error text in front of the JSON would tell a visitor about the server
date_default_timezone_set('Europe/Berlin');
header('Content-Type: application/json; charset=utf-8');
header('X-Robots-Tag: noindex, nofollow');
header('Cache-Control: no-store');
header('X-Content-Type-Options: nosniff');

const DATA_DIR = __DIR__ . '/daten';
const MAX_NOTE = 4000;
const MAX_ENTRIES = 20000;
const MAX_FILE = 12 * 1024 * 1024;   // one attachment
const MAX_FILES = 500;               // per tester
const MAX_BYTES = 400 * 1024 * 1024; // per tester
const MAX_ALL = 3 * 1024 * 1024 * 1024; // attachments of all testers together
const AREAS = ['app' => 'App', 'text' => 'Testanleitung', 'seite' => 'Testseite'];
const TYPES = ['jpg' => 'image/jpeg', 'png' => 'image/png', 'gif' => 'image/gif', 'webp' => 'image/webp', 'heic' => 'image/heic',
    'mp4' => 'video/mp4', 'pdf' => 'application/pdf', 'zip' => 'application/zip', 'txt' => 'text/plain; charset=utf-8'];
const STATUSES = ['ok', 'teilweise', 'fehler', 'offen', 'antwort'];
const LABELS = ['ok' => 'Bestanden', 'teilweise' => 'Teilweise', 'fehler' => 'Nicht bestanden', 'offen' => 'Nicht getestet', 'antwort' => 'Beantwortet', 'phone' => 'Telefon', 'tablet' => 'Tablet'];

function fail(int $code, string $msg): never {
    http_response_code($code);
    echo json_encode(['error' => $msg], JSON_UNESCAPED_UNICODE);
    exit;
}

function codes(): array {
    $all = [];
    foreach (glob(__DIR__ . '/codes*.php') ?: [] as $f) {
        $c = include $f;
        if (is_array($c)) $all += $c;
    }
    return $all;
}

/** A value from outside as text; a list or anything else counts as empty. */
function text(mixed $v): string { return is_string($v) ? $v : (is_int($v) ? (string)$v : ''); }

/** Returns the tester number ("07") or "admin" for a valid code; fails with 403 otherwise. */
function who(mixed $code): string {
    $code = strtoupper(trim(text($code)));
    if ($code === '' || strlen($code) > 40) fail(403, 'Link ungültig');
    $h = hash('sha256', $code);
    foreach (codes() as $hash => $role) {
        if (hash_equals((string)$hash, $h)) return (string)$role;
    }
    usleep(300000); // slows down guessing
    fail(403, 'Link ungültig');
}

function ensureDataDir(): void {
    if (!is_dir(DATA_DIR) && !@mkdir(DATA_DIR, 0755, true)) fail(500, 'Ordner daten/ konnte nicht angelegt werden');
    $ht = DATA_DIR . '/.htaccess';
    if (!is_file($ht)) @file_put_contents($ht, "Require all denied\n<IfModule !mod_authz_core.c>\nDeny from all\n</IfModule>\n");
    $ix = DATA_DIR . '/index.html';
    if (!is_file($ix)) @file_put_contents($ix, '');
}

function testerFile(string $nr): string {
    if (!preg_match('/^[0-9]{1,3}$/', $nr)) fail(400, 'Ungültige Nummer');
    return DATA_DIR . "/tester-$nr.json";
}

function readTester(string $nr): array {
    $f = testerFile($nr);
    if (!is_file($f)) return ['tester' => $nr, 'name' => '', 'log' => []];
    $d = json_decode((string)file_get_contents($f), true);
    return is_array($d) ? $d + ['tester' => $nr, 'name' => '', 'log' => []] : ['tester' => $nr, 'name' => '', 'log' => []];
}

/** Read-modify-write under an exclusive lock; the old file is kept as .bak before every write. */
function updateTester(string $nr, callable $change): array {
    ensureDataDir();
    $f = testerFile($nr);
    $lock = fopen("$f.lock", 'c');
    if (!$lock || !flock($lock, LOCK_EX)) fail(500, 'Speichern nicht möglich (Sperre)');
    try {
        // A file that cannot be read is never replaced by an empty one.
        if (is_file($f) && !is_array(json_decode((string)file_get_contents($f), true))) fail(500, 'Die Datei mit den Ergebnissen ist nicht lesbar');
        $d = readTester($nr);
        $d = $change($d);
        $json = json_encode($d, JSON_UNESCAPED_UNICODE | JSON_PRETTY_PRINT);
        if ($json === false) fail(500, 'Speichern fehlgeschlagen');
        if (is_file($f)) @copy($f, "$f.bak");
        $tmp = "$f.tmp";
        if (file_put_contents($tmp, $json) === false || !rename($tmp, $f)) fail(500, 'Speichern fehlgeschlagen');
        return $d;
    } finally {
        flock($lock, LOCK_UN);
        fclose($lock);
    }
}

function clean(string $s, int $max): string {
    $s = preg_replace('/[\x00-\x08\x0B\x0C\x0E-\x1F\x7F]/u', '', $s) ?? '';
    return mb_substr(trim($s), 0, $max);
}

/** What a file is, by its first bytes; null = nothing we take. Text (also CSV, XML) is handed out as plain text only. */
function kindOf(string $b): ?string {
    if (str_starts_with($b, "\xFF\xD8\xFF")) return 'jpg';
    if (str_starts_with($b, "\x89PNG\r\n\x1A\n")) return 'png';
    if (str_starts_with($b, 'GIF8')) return 'gif';
    if (str_starts_with($b, 'RIFF') && substr($b, 8, 4) === 'WEBP') return 'webp';
    if (str_starts_with($b, '%PDF-')) return 'pdf';
    if (str_starts_with($b, "PK\x03\x04")) return 'zip';
    if (substr($b, 4, 4) === 'ftyp') return in_array(substr($b, 8, 4), ['heic', 'heix', 'mif1', 'msf1', 'heim', 'heis'], true) ? 'heic' : 'mp4';
    if ($b !== '' && !str_contains($b, "\0") && (mb_check_encoding($b, 'UTF-8') || !preg_match('/[\x01-\x08\x0E-\x1A\x1C-\x1F]/', $b))) return 'txt';
    return null;
}

/** True if at least half of the old text is still there, at the start and the end: the text was carried on or corrected. */
function carriedOn(string $old, string $new): bool {
    $min = min(strlen($old), strlen($new));
    $start = strspn($old ^ $new, "\0");
    $end = min($min - $start, strspn(strrev($old) ^ strrev($new), "\0"));
    return ($start + $end) * 2 >= strlen($old);
}
/** One line of the CSV, without PHP's own escape character: every text stays in its cell, as Excel expects it. */
function csvRow($out, array $row): void { fputcsv($out, $row, ';', '"', ''); }

function validCase(string $case): void { if (!preg_match('/^[a-z0-9_-]{1,20}$/', $case)) fail(400, 'Ungültiger Testfall'); }
function validBuild(string $build): void { if (!preg_match('/^[0-9]{1,6}$/', $build)) fail(400, 'Ungültiger Build'); }
function filePath(string $nr, array $f): string {
    if (!preg_match('/^[0-9]{1,3}$/', $nr) || !preg_match('/^[a-f0-9]{24}$/', (string)($f['id'] ?? '')) || !isset(TYPES[$f['ext'] ?? ''])) fail(404, 'Datei nicht gefunden');
    return DATA_DIR . "/anhang/$nr/{$f['id']}.{$f['ext']}";
}

$a = text($_GET['a'] ?? '');

// An attachment comes as the plain body of the request: that way the server's own upload limit for forms does not apply.
if ($_SERVER['REQUEST_METHOD'] === 'POST' && $a === 'datei') {
    $role = who($_SERVER['HTTP_X_CODE'] ?? null);
    if ($role === 'admin') fail(403, 'Der Admin-Link kann keine Dateien anhängen');
    $case = text($_GET['case'] ?? ''); $build = text($_GET['build'] ?? '');
    validCase($case); validBuild($build);
    $body = (string)file_get_contents('php://input', false, null, 0, MAX_FILE + 1);
    if (strlen($body) > MAX_FILE) fail(413, 'Die Datei ist zu groß (höchstens 12 MB)');
    $sent = (int)($_SERVER['CONTENT_LENGTH'] ?? 0);
    if ($body === '' || ($sent > 0 && strlen($body) !== $sent)) fail(413, 'Die Datei kam nicht vollständig an – vielleicht ist sie zu groß');
    $ext = kindOf($body);
    if ($ext === null) fail(415, 'Diese Dateiart geht hier nicht. Möglich sind Bilder, PDF, Text, ZIP und kurze Videos (MP4)');
    $f = ['id' => bin2hex(random_bytes(12)), 'ext' => $ext, 'case' => $case, 'build' => $build,
        'name' => clean(basename(str_replace('\\', '/', text($_GET['name'] ?? ''))), 120) ?: "Datei.$ext", 'size' => strlen($body), 'time' => date('c')];
    ensureDataDir();
    updateTester($role, function ($d) use ($role, $f, $body) {
        $there = array_filter($d['files'] ?? [], fn($x) => empty($x['removed']));
        if (count($there) >= MAX_FILES || array_sum(array_column($there, 'size')) + $f['size'] > MAX_BYTES) fail(507, 'Der Platz für Dateien ist voll. Bitte sagen Sie Claas Bescheid');
        if (array_sum(array_map(fn($p) => (int)@filesize($p), glob(DATA_DIR . '/anhang/*/*') ?: [])) + $f['size'] > MAX_ALL) fail(507, 'Der Platz für Dateien ist voll. Bitte sagen Sie Claas Bescheid');
        $path = filePath($role, $f);
        if (!is_dir(dirname($path)) && !@mkdir(dirname($path), 0755, true)) fail(500, 'Der Ordner für Dateien konnte nicht angelegt werden');
        if (file_put_contents($path, $body) !== strlen($body)) { @unlink($path); fail(500, 'Die Datei konnte nicht gespeichert werden'); }
        $d['files'][] = $f;
        return $d;
    });
    echo json_encode(['ok' => true, 'file' => $f], JSON_UNESCAPED_UNICODE);
    exit;
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $in = json_decode((string)file_get_contents('php://input', false, null, 0, 200000), true);
    if (!is_array($in)) fail(400, 'Ungültige Anfrage');
    $role = who($in['t'] ?? null);
    if ($role === 'admin') fail(403, 'Der Admin-Link kann keine Ergebnisse eintragen');
    if ($a === 'name') {
        $name = clean(text($in['name'] ?? ''), 40);
        updateTester($role, function ($d) use ($name) { $d['name'] = $name; return $d; });
        echo json_encode(['ok' => true]);
        exit;
    }
    if ($a === 'save') {
        $case = text($in['case'] ?? '');
        $build = text($in['build'] ?? '');
        $status = text($in['status'] ?? '');
        validCase($case); validBuild($build);
        if (!in_array($status, STATUSES, true)) fail(400, 'Ungültiges Ergebnis');
        $entry = [
            'case' => $case, 'build' => $build, 'status' => $status,
            'note' => clean(text($in['note'] ?? ''), MAX_NOTE),
            'device' => clean(text($in['device'] ?? ''), 20),
            'time' => date('c'),
        ];
        if (isset(AREAS[text($in['area'] ?? '')])) $entry['area'] = $in['area'];
        if (preg_match('/^[a-z0-9]{8,20}$/', text($in['sid'] ?? ''))) {
            $entry['sid'] = $in['sid'];
            if (isset($in['n'])) $entry['n'] = max(0, (int)text($in['n']));
        }
        if (preg_match('/^[a-z0-9]{8,40}$/', text($in['br'] ?? '')) && is_int($in['at'] ?? null) && $in['at'] > 0) { $entry['br'] = $in['br']; $entry['at'] = $in['at']; }
        $d = updateTester($role, function ($d) use (&$entry) {
            // The same visit goes on: its entry grows, as long as it is the newest one of this case.
            $newest = true;
            for ($i = count($d['log']) - 1; isset($entry['sid']) && $i >= 0; $i--) {
                $e = $d['log'][$i];
                if ($e['case'] !== $entry['case'] || $e['build'] !== $entry['build']) continue;
                if (($e['sid'] ?? '') !== $entry['sid']) { $newest = false; continue; }
                if (isset($e['n'], $entry['n']) && $e['n'] >= $entry['n']) { $entry = $e; return $d; } // came late or twice: the newer one stays
                if (!$newest || !carriedOn($e['note'], $entry['note'])) break; // a new entry; the old one stays readable
                $d['log'][$i] = $entry;
                return $d;
            }
            if (count($d['log']) >= MAX_ENTRIES) fail(507, 'Zu viele Einträge');
            // Typed before something that has already arrived from this browser: it goes in front of that, so the newer text counts.
            $at = count($d['log']);
            foreach ($d['log'] as $i => $e)
                if (isset($entry['at'], $e['at']) && $e['case'] === $entry['case'] && $e['build'] === $entry['build'] && $e['br'] === $entry['br'] && $e['at'] > $entry['at']) { $at = $i; break; }
            array_splice($d['log'], $at, 0, [$entry]);
            return $d;
        });
        echo json_encode(['ok' => true, 'entry' => $entry, 'log' => array_values(array_filter($d['log'], fn($e) => $e['case'] === $case))], JSON_UNESCAPED_UNICODE);
        exit;
    }
    if ($a === 'dateiweg') {
        $id = text($in['id'] ?? '');
        updateTester($role, function ($d) use ($role, $id) {
            foreach ($d['files'] ?? [] as $i => $f) if ($f['id'] === $id && empty($f['removed'])) {
                @unlink(filePath($role, $f));
                $d['files'][$i]['removed'] = date('c');
                return $d;
            }
            fail(404, 'Datei nicht gefunden');
        });
        echo json_encode(['ok' => true]);
        exit;
    }
    fail(400, 'Unbekannte Aktion');
}

$role = who($_SERVER['HTTP_X_CODE'] ?? $_GET['t'] ?? null);

if ($a === 'load') {
    if ($role === 'admin') { echo json_encode(['role' => 'admin']); exit; }
    echo json_encode(['role' => 'tester'] + readTester($role), JSON_UNESCAPED_UNICODE);
    exit;
}

if ($a === 'bild') {
    $nr = $role === 'admin' ? text($_GET['nr'] ?? '') : $role; // a tester only ever gets the own files
    foreach (readTester($nr)['files'] ?? [] as $f) if ($f['id'] === ($_GET['id'] ?? '') && empty($f['removed'])) {
        $path = filePath($nr, $f);
        if (!is_file($path)) break;
        header('Content-Type: ' . TYPES[$f['ext']]);
        header('Content-Length: ' . filesize($path));
        header('Cache-Control: private, max-age=86400');
        header('Vary: X-Code');
        header("Content-Security-Policy: default-src 'none'; sandbox");
        $ascii = preg_replace('/[^A-Za-z0-9._ -]/', '_', $f['name']);
        header('Content-Disposition: ' . (in_array($f['ext'], ['jpg', 'png', 'gif', 'webp'], true) ? 'inline' : 'attachment') . "; filename=\"$ascii\"; filename*=UTF-8''" . rawurlencode($f['name']));
        readfile($path);
        exit;
    }
    fail(404, 'Datei nicht gefunden');
}

if ($role !== 'admin') fail(403, 'Nur mit dem Admin-Link');

function allTesters(): array {
    $out = [];
    foreach (glob(DATA_DIR . '/tester-*.json') ?: [] as $f) {
        if (preg_match('/tester-([0-9]+)\.json$/', $f, $m)) $out[] = readTester($m[1]);
    }
    usort($out, fn($x, $y) => (int)$x['tester'] <=> (int)$y['tester']);
    return $out;
}

if ($a === 'all') {
    echo json_encode(['testers' => allTesters()], JSON_UNESCAPED_UNICODE);
    exit;
}

/** Excel would read a leading = + - @ as a formula; prefix such cells with an apostrophe. */
function safe(string $s): string { return preg_match('/^[=+\-@]/', $s) ? "'" . $s : $s; }

if ($a === 'csv') {
    header('Content-Type: text/csv; charset=utf-8');
    header('Content-Disposition: attachment; filename="Testprotokoll-Ergebnisse-' . date('ymd') . '.csv"');
    $out = fopen('php://output', 'w');
    fwrite($out, "\xEF\xBB\xBF"); // Excel: UTF-8
    csvRow($out, ['Tester', 'Name', 'Testfall', 'Build', 'Ergebnis', 'Gerät', 'Zeit', 'Notiz', 'Betrifft', 'Anhang']);
    foreach (allTesters() as $t) {
        foreach ($t['log'] as $e) {
            // Leading = + - @ would be read as a formula by Excel; prefix with an apostrophe.
            csvRow($out, [$t['tester'], safe($t['name']), $e['case'], $e['build'], LABELS[$e['status']] ?? $e['status'], LABELS[$e['device'] ?? ''] ?? '', date('d.m.Y H:i', strtotime($e['time'])), safe($e['note']), AREAS[$e['area'] ?? ''] ?? '', '']);
        }
        foreach ($t['files'] ?? [] as $f) if (empty($f['removed']))
            csvRow($out, [$t['tester'], safe($t['name']), $f['case'], $f['build'], 'Anhang', '', date('d.m.Y H:i', strtotime($f['time'])), safe($f['name']), '', $f['id']]);
    }
    exit;
}

fail(400, 'Unbekannte Aktion');
