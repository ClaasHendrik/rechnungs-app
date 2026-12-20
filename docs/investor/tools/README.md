# Generators for investor documents
- `m1-gespraech-jens.js`: builds `CHC-KON-Gespraech-Jens-261221-v<n>.pptx` (pptxgenjs, Nordlicht II colours, Arial).
  Needs `npm install pptxgenjs react-icons react react-dom sharp`, env `SKILL` (pptx skill dir, for apply_theme.js),
  `IMG` (folder with the PNG screenshots from website/coors-software/src/assets/img and tools/testprotokoll/img/phone),
  `NODE_PATH` = that node_modules. App colours `ZEITEN` / `TERMINE` can be overridden by env (hex without #).
  PDF: LibreOffice `soffice --headless --convert-to pdf`.
