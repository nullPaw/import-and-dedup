"""
Simple Excel test validator for the metadata importer test files.

What it does:
- Loads an .xlsx file and inspects the header row to find suitable columns for:
  - title, author, year, publication type (pubType), subtitle
- Runs a set of checks per row (presence, year format, multiple authors, special chars)
- Detects duplicates by normalized title+author+year
- Emits a summary with counts and a pass rate (rows passing all checks)

Usage:
    python tools/validate_test_excel.py <excel.xlsx> [--title COL] [--author COL] [--year COL] [--pubtype COL]

Examples:
    python tools/validate_test_excel.py TestFiles/my_test.xlsx
    python tools/validate_test_excel.py TestFiles/my_test.xlsx --title "mods.title" --author "mods.author"

Notes:
- This is a pragmatic validator to help you reach the 95% coverage target for "imported correctly".
- It does not execute the import; it performs a static validation of the spreadsheet contents.

"""
import sys
import argparse
from openpyxl import load_workbook
import re
import unicodedata
from collections import defaultdict

COMMON_TITLE = ['title', 'titel', 'mods.title']
COMMON_AUTHOR = ['author', 'autor', 'mods.author']
COMMON_YEAR = ['year', 'date', 'issued', 'yearissued', 'mods.yearissued']
COMMON_PUBTYPE = ['publikationstyp', 'type', 'genre', 'mods.type', 'mods.genre']
COMMON_SUBTITLE = ['subtitle', 'subtitel', 'mods.title.subtitle']

YEAR_RE = re.compile(r'^\d{4}$')


def find_column(headers, candidates):
    for idx, h in enumerate(headers):
        if h is None:
            continue
        low = str(h).strip().lower()
        for c in candidates:
            if c in low:
                return idx
    return None


def has_non_ascii(s):
    try:
        s.encode('utf-8')
    except Exception:
        return True
    for ch in s:
        if ord(ch) > 127:
            return True
    return False


def normalize_text(s):
    if s is None:
        return ''
    s2 = str(s).strip().lower()
    # remove diacritics for normalization used in dup detection
    s2 = ''.join(c for c in unicodedata.normalize('NFD', s2) if unicodedata.category(c) != 'Mn')
    s2 = re.sub(r'\s+', ' ', s2)
    return s2


def main():
    parser = argparse.ArgumentParser(description='Validate test Excel files for metadata importer')
    parser.add_argument('excel', help='Path to .xlsx file')
    parser.add_argument('--title', help='Header name for title column')
    parser.add_argument('--author', help='Header name for author column')
    parser.add_argument('--year', help='Header name for year column')
    parser.add_argument('--pubtype', help='Header name for publication type column')
    parser.add_argument('--subtitle', help='Header name for subtitle column')
    args = parser.parse_args()

    wb = load_workbook(filename=args.excel, read_only=True, data_only=True)
    sheet = wb.active

    rows = sheet.iter_rows(values_only=True)
    try:
        headers = next(rows)
    except StopIteration:
        print('Empty workbook or no rows found')
        sys.exit(2)

    headers = [h if h is not None else '' for h in headers]

    # find columns
    col_title = None
    col_author = None
    col_year = None
    col_pubtype = None
    col_subtitle = None

    if args.title:
        if args.title in headers:
            col_title = headers.index(args.title)
    if col_title is None:
        col_title = find_column(headers, COMMON_TITLE)

    if args.author:
        if args.author in headers:
            col_author = headers.index(args.author)
    if col_author is None:
        col_author = find_column(headers, COMMON_AUTHOR)

    if args.year:
        if args.year in headers:
            col_year = headers.index(args.year)
    if col_year is None:
        col_year = find_column(headers, COMMON_YEAR)

    if args.pubtype:
        if args.pubtype in headers:
            col_pubtype = headers.index(args.pubtype)
    if col_pubtype is None:
        col_pubtype = find_column(headers, COMMON_PUBTYPE)

    if args.subtitle:
        if args.subtitle in headers:
            col_subtitle = headers.index(args.subtitle)
    if col_subtitle is None:
        col_subtitle = find_column(headers, COMMON_SUBTITLE)

    print('Detected header columns (0-based index):')
    print(' title:', col_title, ' header=', headers[col_title] if col_title is not None else None)
    print(' author:', col_author, ' header=', headers[col_author] if col_author is not None else None)
    print(' year:', col_year, ' header=', headers[col_year] if col_year is not None else None)
    print(' pubtype:', col_pubtype, ' header=', headers[col_pubtype] if col_pubtype is not None else None)
    print(' subtitle:', col_subtitle, ' header=', headers[col_subtitle] if col_subtitle is not None else None)

    total = 0
    missing_title = 0
    missing_author = 0
    invalid_year = 0
    missing_pubtype = 0
    ok_rows = 0
    non_ascii_count = 0
    multi_author_count = 0
    duplicate_keys = defaultdict(list)

    for i, r in enumerate(rows, start=2):
        total += 1
        title = r[col_title].strip() if (col_title is not None and r[col_title] is not None) else ''
        author = r[col_author].strip() if (col_author is not None and r[col_author] is not None) else ''
        year = str(r[col_year]).strip() if (col_year is not None and r[col_year] is not None) else ''
        pubtype = r[col_pubtype].strip() if (col_pubtype is not None and r[col_pubtype] is not None) else ''
        subtitle = r[col_subtitle].strip() if (col_subtitle is not None and r[col_subtitle] is not None) else ''

        row_ok = True
        if not title:
            missing_title += 1
            row_ok = False
        if not author:
            missing_author += 1
            row_ok = False
        if year:
            if not YEAR_RE.match(year):
                invalid_year += 1
                row_ok = False
        else:
            invalid_year += 1
            row_ok = False
        if not pubtype:
            missing_pubtype += 1
            # do not mark as fatal by default; keep it fatal
            row_ok = False

        if has_non_ascii(title) or has_non_ascii(author) or has_non_ascii(subtitle):
            non_ascii_count += 1

        if ';' in author or ' and ' in author.lower() or ',' in author:
            multi_author_count += 1

        # duplicate detection key
        key = (normalize_text(title), normalize_text(author), year)
        duplicate_keys[key].append(i)

        if row_ok:
            ok_rows += 1

    duplicate_groups = {k: v for k, v in duplicate_keys.items() if len(v) > 1}
    duplicate_count = sum(len(v) for v in duplicate_groups.values())

    print('\nValidation summary for:', args.excel)
    print(' total rows:', total)
    print(' rows OK (all checks):', ok_rows)
    print(' missing title:', missing_title)
    print(' missing author:', missing_author)
    print(' invalid/missing year:', invalid_year)
    print(' missing pubtype:', missing_pubtype)
    print(' rows with non-ascii characters (any field):', non_ascii_count)
    print(' rows with multi-author heuristics:', multi_author_count)
    print(' duplicate rows detected:', duplicate_count)
    print(' duplicate groups:', len(duplicate_groups))

    pass_rate = (ok_rows / total * 100) if total > 0 else 0
    print('\nPASS RATE: %.2f%%' % pass_rate)

    # Recommendations
    print('\nRecommendations:')
    if pass_rate >= 95:
        print(' - PASS RATE meets the 95% threshold')
    else:
        print(' - PASS RATE below 95%: consider fixing missing titles/authors/years or adding defaults in mapping')

    if missing_title > 0:
        print(' - Some rows missing title; these cannot be imported reliably.')
    if missing_author > 0:
        print(' - Some rows missing author; consider using author.display or leaving blank if allowed by mapping.')
    if invalid_year > 0:
        print(' - Year field has missing or invalid values (expect 4-digit year).')
    if missing_pubtype > 0:
        print(' - Publication type missing for some rows; consider assigning a default pubType or mapping.')

    if duplicate_groups:
        print(' - Duplicate groups detected (title+author+year). Consider reviewing duplicates before import.')

    print('\nDetailed duplicate groups (if any):')
    for k, rows in duplicate_groups.items():
        print(' key=', k, ' rows=', rows)


if __name__ == '__main__':
    main()
