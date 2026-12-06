SELLSHRMS GREETING STARTER PACK
===============================

Contents
--------
occasions-sample.csv ......... occasion import sample (6 columns)
template-mapping-sample.csv .. mapping CSV for the templates below
placeholder-reference.csv .... all 19 supported placeholders
setup-checklist.txt .......... printable setup checklist
templates/ ................... ready-to-import HTML templates
assets/ ...................... local images referenced by the templates

Quick use
---------
1. Import occasions-sample.csv from Employee Greetings > Import occasions.
   Preview first, then confirm. Christmas and Republic Day may be skipped if
   your organisation already has them.
2. Open Bulk template import, choose template-mapping-sample.csv and upload this
   ZIP as the ZIP containing HTML and images.
3. Preview mapping, review every row, then import valid rows.

Notes
-----
- The ZIP is read for .html/.htm files and image files only. Other files are
  ignored.
- The importer finds an HTML file by full ZIP path first, then by file name.
  Keep template file names unique.
- Images referenced as assets/... are uploaded to the greeting image library
  even during preview. Supported types: PNG, JPEG and WebP.
- Remote images must use https:// URLs.
- Subjects are comma-separated in CSV, so do not use commas in a CSV subject.
  Use an XLSX mapping if a subject needs a comma.
- These templates are samples. Always preview them and check the rendered email
  before enabling an occasion.
