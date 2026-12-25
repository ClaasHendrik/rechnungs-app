<?php
// One-off or repeatable sweep: moves all outdated versions of every folder to "00 Archiv". Same key as upload.php.
// Request: POST archive.php            moves
//          POST archive.php?dry=1      only lists what would move
declare(strict_types=1);
require __DIR__ . '/lib.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    ablage_json(405, ['error' => 'POST only']);
}
$cfg = ablage_config();
if ($cfg === null) {
    ablage_json(503, ['error' => 'not set up']);
}
ablage_require_key($cfg);

$dry = !empty($_GET['dry']);
$moved = [];
foreach (ablage_active_folders() as $f) {
    $m = ablage_tidy($f, $dry);
    if ($m) {
        $moved[$f] = $m;
    }
}
ablage_json(200, ['ok' => true, 'dry' => $dry, 'moved' => (object) $moved]);
