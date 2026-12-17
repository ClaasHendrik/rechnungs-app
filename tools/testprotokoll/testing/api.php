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
 *  - Access codes: only SHA-256 hashes are on the server (codes*.php). More testers later = upload an
 *    additional codes-<n>.php; existing files stay.
 */
declare(strict_types=1);
date_default_timezone_set('Europe/Berlin');
header('Content-Type: application/json; charset=utf-8');
header('X-Robots-Tag: noindex, nofollow');
header('Cache-Control: no-store');
header('X-Content-Type-Options: nosniff');

const DATA_DIR = __DIR__ . '/daten';
const MAX_NOTE = 4000;
const MAX_ENTRIES = 20000;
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

/** Returns the tester number ("07") or "admin" for a valid code; fails with 403 otherwise. */
function who(?string $code): string {
    $code = strtoupper(trim((string)$code));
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
        $d = readTester($nr);
        $d = $change($d);
        $json = json_encode($d, JSON_UNESCAPED_UNICODE | JSON_PRETTY_PRINT);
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

$a = $_GET['a'] ?? '';

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $in = json_decode((string)file_get_contents('php://input', false, null, 0, 200000), true);
    if (!is_array($in)) fail(400, 'Ungültige Anfrage');
    $role = who($in['t'] ?? null);
    if ($role === 'admin') fail(403, 'Der Admin-Link kann keine Ergebnisse eintragen');
    if ($a === 'name') {
        $name = clean((string)($in['name'] ?? ''), 40);
        updateTester($role, function ($d) use ($name) { $d['name'] = $name; return $d; });
        echo json_encode(['ok' => true]);
        exit;
    }
    if ($a === 'save') {
        $case = (string)($in['case'] ?? '');
        $build = (string)($in['build'] ?? '');
        $status = (string)($in['status'] ?? '');
        if (!preg_match('/^[a-z0-9_-]{1,20}$/', $case)) fail(400, 'Ungültiger Testfall');
        if (!preg_match('/^[0-9]{1,6}$/', $build)) fail(400, 'Ungültiger Build');
        if (!in_array($status, STATUSES, true)) fail(400, 'Ungültiges Ergebnis');
        $entry = [
            'case' => $case, 'build' => $build, 'status' => $status,
            'note' => clean((string)($in['note'] ?? ''), MAX_NOTE),
            'device' => clean((string)($in['device'] ?? ''), 20),
            'time' => date('c'),
        ];
        $d = updateTester($role, function ($d) use ($entry) {
            if (count($d['log']) >= MAX_ENTRIES) fail(507, 'Zu viele Einträge');
            $d['log'][] = $entry;
            return $d;
        });
        echo json_encode(['ok' => true, 'entry' => $entry, 'count' => count($d['log'])], JSON_UNESCAPED_UNICODE);
        exit;
    }
    fail(400, 'Unbekannte Aktion');
}

$role = who($_GET['t'] ?? null);

if ($a === 'load') {
    if ($role === 'admin') { echo json_encode(['role' => 'admin']); exit; }
    echo json_encode(['role' => 'tester'] + readTester($role), JSON_UNESCAPED_UNICODE);
    exit;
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
    fputcsv($out, ['Tester', 'Name', 'Testfall', 'Build', 'Ergebnis', 'Gerät', 'Zeit', 'Notiz'], ';');
    foreach (allTesters() as $t) {
        foreach ($t['log'] as $e) {
            // Leading = + - @ would be read as a formula by Excel; prefix with an apostrophe.
            fputcsv($out, [$t['tester'], safe($t['name']), $e['case'], $e['build'], LABELS[$e['status']] ?? $e['status'], LABELS[$e['device'] ?? ''] ?? '', date('d.m.Y H:i', strtotime($e['time'])), safe($e['note'])], ';');
        }
    }
    exit;
}

fail(400, 'Unbekannte Aktion');
