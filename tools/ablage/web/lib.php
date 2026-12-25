<?php
// Shared helpers for the private file store ("Ablage").
// Files live in daten/dateien/<folder>/<name>; config in daten/config.json.
// daten/ is closed to the web by its own .htaccess; everything is served through PHP.

declare(strict_types=1);

const ABLAGE_DATA = __DIR__ . '/daten';
const ABLAGE_FILES = ABLAGE_DATA . '/dateien';
const ABLAGE_TMP = ABLAGE_DATA . '/tmp';
const ABLAGE_CONFIG = ABLAGE_DATA . '/config.json';

// Folder names mirror the Drive structure (docs/drive-ablage.md).
const ABLAGE_FOLDERS = [
    '01 App-Builds',
    '02 Tests & Testprotokoll',
    '03 Investoren & Finanzen',
    '04 Strategie & Planung',
    '05 Marketing & Website',
    '06 Marke & Design',
    '07 Projekt & Leitlinien',
];

// Work for external AI models: <this>/<model>/<task>. Task folders are created by the first upload into them.
const ABLAGE_EXTERNAL = '08 External Work';

// Older versions are moved here (same sub-folders). Nothing but ablage_tidy() writes into it: uploads can't.
const ABLAGE_ARCHIVE = '00 Archiv';

// Only these file types are accepted. Never anything a web server could run.
const ABLAGE_EXTENSIONS = ['apk', 'aab', 'pdf', 'pptx', 'docx', 'xlsx', 'zip', 'md', 'csv', 'txt', 'png', 'jpg', 'json', 'kt', 'html'];

function ablage_config(): ?array
{
    if (!is_file(ABLAGE_CONFIG)) {
        return null;
    }
    $c = json_decode((string) file_get_contents(ABLAGE_CONFIG), true);
    return is_array($c) ? $c : null;
}

function ablage_start_session(): void
{
    session_set_cookie_params([
        'httponly' => true,
        'secure' => !empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off',
        'samesite' => 'Strict',
    ]);
    session_name('ablage');
    session_start();
}

function ablage_logged_in(): bool
{
    return !empty($_SESSION['ablage_ok']);
}

function ablage_folder_ok(string $folder): bool
{
    return in_array($folder, ABLAGE_FOLDERS, true)
        || preg_match('~^' . ABLAGE_EXTERNAL . '(/[A-Za-z0-9][A-Za-z0-9 _-]{0,60}){2}$~D', $folder) === 1;
}

// Plain file names only: letters, digits, dot, dash, underscore, plus a whitelisted extension.
function ablage_name_ok(string $name): bool
{
    if (!preg_match('/^[A-Za-z0-9][A-Za-z0-9._-]{0,180}$/', $name) || str_contains($name, '..')) {
        return false;
    }
    $ext = strtolower(pathinfo($name, PATHINFO_EXTENSION));
    return in_array($ext, ABLAGE_EXTENSIONS, true);
}

function ablage_h(string $s): string
{
    return htmlspecialchars($s, ENT_QUOTES, 'UTF-8');
}

function ablage_size(int $b): string
{
    if ($b >= 1048576) {
        return number_format($b / 1048576, 1, ',', '.') . ' MB';
    }
    return number_format(max(1, $b / 1024), 0, ',', '.') . ' KB';
}

function ablage_json(int $status, array $body): void
{
    http_response_code($status);
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode($body, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

// Splits "CHC-KON-<content>-<yymmdd>-v<version>[-suffix].<ext>". The series is everything except date, version and
// numeric build suffixes, so "-unterwegs" or "-DE" stay separate series. Other names return null and never move.
function ablage_version(string $name): ?array
{
    if (!preg_match('/^(CHC-KON-.+?)-(\d{6})-v(\d+(?:\.\d+)*)((?:-[A-Za-z0-9_]+)*)\.([A-Za-z]+)$/', $name, $m)) {
        return null;
    }
    $parts = array_filter(explode('-', $m[4]), fn($p) => $p !== '');
    $suffix = array_filter($parts, fn($p) => !ctype_digit($p));
    // Build number (e.g. 726): decides between builds with the same date and version.
    $build = (int) (array_values(array_filter($parts, 'ctype_digit'))[0] ?? 0);
    // Source zips carry the branch name; together they are one series.
    $content = preg_replace('/^(CHC-KON-Quellcode)-.*/', '$1', $m[1]);
    return ['series' => strtolower($content . '|' . implode('-', $suffix) . '|' . $m[5]), 'date' => $m[2], 'version' => $m[3], 'build' => $build];
}

// Keeps the newest file of each series in $folder and moves the others to the archive. Never deletes, never overwrites.
// Returns the moved (with $dry: the movable) file names.
function ablage_tidy(string $folder, bool $dry = false, string $base = ABLAGE_FILES): array
{
    $dir = $base . '/' . $folder;
    if (!is_dir($dir)) {
        return [];
    }
    $series = [];
    foreach (scandir($dir) as $n) {
        $v = is_file($dir . '/' . $n) ? ablage_version($n) : null;
        if ($v !== null) {
            $series[$v['series']][$n] = $v;
        }
    }
    $moved = [];
    $to = $base . '/' . ABLAGE_ARCHIVE . '/' . $folder;
    foreach ($series as $files) {
        uasort($files, fn($a, $b) => strcmp($b['date'], $a['date']) ?: version_compare($b['version'], $a['version']) ?: $b['build'] <=> $a['build']);
        foreach (array_slice(array_keys($files), 1) as $n) {
            if (file_exists($to . '/' . $n)) {
                continue;
            }
            if (!$dry) {
                if (!is_dir($to)) {
                    mkdir($to, 0750, true);
                }
                if (!rename($dir . '/' . $n, $to . '/' . $n)) {
                    continue;
                }
            }
            $moved[] = $n;
        }
    }
    return $moved;
}

// The fixed folders plus the task folders that exist, in the order of their names.
function ablage_active_folders(): array
{
    $ext = [];
    foreach (glob(ABLAGE_FILES . '/' . ABLAGE_EXTERNAL . '/*/*', GLOB_ONLYDIR) ?: [] as $d) {
        $f = substr($d, strlen(ABLAGE_FILES) + 1);
        if (ablage_folder_ok($f)) {
            $ext[] = $f;
        }
    }
    sort($ext, SORT_NATURAL);
    return array_merge(ABLAGE_FOLDERS, $ext);
}

// Folders that may be read: the active ones and their archive twins.
function ablage_readable_folders(): array
{
    return array_merge(ablage_active_folders(), array_map(fn($f) => ABLAGE_ARCHIVE . '/' . $f, ablage_active_folders()));
}

// Ends the request unless it carries the upload key.
function ablage_require_key(array $cfg): void
{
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
}
