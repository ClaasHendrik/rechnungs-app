# Ablage – private file store on Strato (CHC-KON-Ablage)

A password-protected download page on Claas's own Strato web space. Claude sessions upload builds and documents
straight from the container (no tokens per file); Claas downloads them in any browser.

- Address: `https://www.chc-advisory.com/storage/` (folder on the main domain – the Strato „Single Domain“ certificate
  doesn't cover subdomains, Claas 21.12.2026)
- Folders: the same seven as on Drive (`docs/drive-ablage.md`), plus `08 External Work/<model>/<task>`
  (25.12.2026): work for external AI models. Task folders appear with the first upload into them; single files, no ZIP.
- Files are never overwritten or deleted by the upload; every version stays.
- Never upload: real customer data, keystores/keys, `Tester-Links.txt`, `codes.php`, Steven's tax-advisor data.

## Files (`web/` goes onto the server as it is)
| File | Purpose |
|---|---|
| `index.php` | login and file list |
| `download.php` | download after login |
| `upload.php` | upload for Claude, only with the upload key (`Authorization: Bearer …`; old header `X-Ablage-Key` also accepted), in 8 MB parts with checksum |
| `setup.php` | one-time setup of password and upload key; locks itself afterwards |
| `archive.php` | sweep for Claude (upload key): moves outdated versions to „00 Archiv“; `?dry=1` only lists |
| `lib.php` | shared code; not reachable from the web |
| `.htaccess`, `daten/.htaccess`, `robots.txt` | no listing, HTTPS, storage folder closed, no search engines |

## „00 Archiv“ (23.12.2026)
- Same sub-folders as the active area. It is filled only by moving: after each upload the server keeps the newest file of a series in
  the active folder and moves the others. Nothing is deleted or overwritten; uploads can't write into the archive.
- A series is `CHC-KON-<content>-<yymmdd>-v<version>[-suffix].<ext>` without date, version and numeric build suffix.
  Other suffixes (`-unterwegs`, `-DE`) and file types stay separate. All source zips count as one series.
  Files with other names are never moved. A changed content name starts a new series.
- Old files: `tools/ablage/ablage-sweep.sh --dry` lists what would move, without `--dry` it moves.
- **Always tidy (Claas, 25.12.2026):** every upload with `ablage-upload.sh` also sweeps all folders. The server does not
  notice files copied by hand (FileZilla), so the session that hears about such an upload runs `ablage-sweep.sh` right away.
  Signed files and files with „-unsigniert“ are two separate series: the newest of each stays.
- **Update on the server:** copy `archive.php`, `lib.php`, `upload.php`, `download.php`, `index.php` into `storage`
  (overwrite; leave `daten` as it is).

## Setup (Claas, once, about 15–20 minutes)
1. **Certificate:** in the Strato customer login, assign the free SSL certificate to `chc-advisory.com`
   („SSL-Zertifikat einer Domain zuweisen“). Wait until `https://www.chc-advisory.com` shows the lock.
   Then create a folder `storage` in the web space of chc-advisory.com, next to the website files.
2. **Upload the files:** copy everything inside `web/` – including the hidden `.htaccess` files and the
   `daten` folder – into the `storage` folder. Either with Strato's web file manager or with an SFTP program such as FileZilla
   (access data: in the Strato login under SFTP/FTP).
3. **Choose a key:** make up an upload key of at least 24 characters (letters, digits, `-`, `_`), ideally from a
   password manager. Keep it there.
4. **Setup page:** open `https://www.chc-advisory.com/storage/setup.php` **right away** and enter your own viewing password
   (min. 10 characters) and the upload key. After saving, the page locks itself.
5. **Key for Claude:** tell Claude "Ablage ready". Claude opens a secure form; enter the same upload key there.
   Claude never sees it – the session's network proxy adds it to uploads.
6. Claude uploads a test file; you check it appears.

## Use
- **You:** open `https://www.chc-advisory.com/storage/` in any browser (phone, tablet, PC), enter the password, tap a file.
- **Claude:** `tools/ablage/ablage-upload.sh "01 App-Builds" <file>`.

## Security notes (full disclosure)
- Protection = your password (login page, 1 s delay per wrong try) + a separate upload key. HTTPS only.
- The stored files sit in `daten/`, which the web server refuses to serve directly; downloads only via login.
- Only whitelisted file types can be uploaded (no `.php` or anything else the server could run).
- Not tested on Strato itself yet – only locally (PHP 8.3, 20 MB upload in parts, wrong key, forbidden type,
  no overwrite, download only after login, setup locks itself). If Strato's `.htaccess` handling differs, we fix it
  after the first real test.
- To reset: delete `daten/config.json` via SFTP and run `setup.php` again (files stay).
