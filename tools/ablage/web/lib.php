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

// Only these file types are accepted. Never anything a web server could run.
const ABLAGE_EXTENSIONS = ['apk', 'aab', 'pdf', 'pptx', 'docx', 'xlsx', 'zip', 'md', 'csv', 'txt', 'png', 'jpg', 'json'];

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
    return in_array($folder, ABLAGE_FOLDERS, true);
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
