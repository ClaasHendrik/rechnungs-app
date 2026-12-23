<?php
// Streams one stored file to a logged-in user.
declare(strict_types=1);
require __DIR__ . '/lib.php';

ablage_start_session();
if (!ablage_logged_in()) {
    header('Location: index.php');
    exit;
}
$folder = (string) ($_GET['folder'] ?? '');
$name = (string) ($_GET['name'] ?? '');
if (!in_array($folder, ablage_readable_folders(), true) || !ablage_name_ok($name)) {
    http_response_code(404);
    exit('Nicht gefunden.');
}
$path = ABLAGE_FILES . '/' . $folder . '/' . $name;
if (!is_file($path)) {
    http_response_code(404);
    exit('Nicht gefunden.');
}
session_write_close();
header('Content-Type: application/octet-stream');
header('Content-Disposition: attachment; filename="' . $name . '"');
header('Content-Length: ' . filesize($path));
header('X-Content-Type-Options: nosniff');
readfile($path);
