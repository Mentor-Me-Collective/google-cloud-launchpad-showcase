"""Bundle the seed CSVs and edge-case CSVs into one Excel workbook.

    python -m src.data_quality.generate_seed     # make the CSVs first
    python -m src.data_quality.export_excel      # writes data/resourcewise_seed_data.xlsx

The CSVs stay the source of truth. The workbook is for reading and sharing.
"""
import argparse
from pathlib import Path

from openpyxl import Workbook
from openpyxl.styles import Alignment, Font, PatternFill
from openpyxl.utils import get_column_letter

from src.data_quality.constants import ROOT, read_csv

FONT = "Arial"
SHEETS = [  # (sheet name, csv path under data/, description)
    ("Schools", "seed/schools.csv", "10 fictional schools. S09 mostly needs, S10 mostly surplus."),
    ("Items", "seed/items.csv", "60 listings, 20 per category. Some descriptions are deliberately vague."),
    ("Needs", "seed/needs.csv", "30 needs from other schools."),
    ("Key_Items", "seed/answer_key_items.csv", "Ground-truth category for every item."),
    ("Key_Needs", "seed/answer_key_needs.csv", "Expected match for every need (18 exact, 4 short on quantity, 3 short on condition, 5 none)."),
    ("Edge_Duplicates", "edge_cases/duplicates.csv", "5 planted duplicate listings. Expected: flag for review."),
    ("Edge_WrongLabels", "edge_cases/wrong_labels.csv", "5 planted mislabels. Expected: flag with a suggested correction."),
    ("Edge_NoMatch", "edge_cases/no_match_needs.csv", "4 planted needs with no good match, out of scope, or too vague."),
]
INT_COLUMNS = {"quantity"}


def _style_header(ws, ncols):
    fill = PatternFill("solid", start_color="1F3864")
    for c in range(1, ncols + 1):
        cell = ws.cell(row=1, column=c)
        cell.font = Font(name=FONT, bold=True, color="FFFFFF")
        cell.fill = fill
        cell.alignment = Alignment(vertical="center")
    ws.freeze_panes = "A2"


def _autosize(ws):
    for col in ws.columns:
        longest = max(len(str(c.value)) if c.value is not None else 0 for c in col)
        ws.column_dimensions[get_column_letter(col[0].column)].width = min(max(longest + 2, 10), 60)


def build(data_dir, out_path):
    data_dir = Path(data_dir)
    wb = Workbook()
    readme = wb.active
    readme.title = "README"

    for name, rel, _ in SHEETS:
        rows = read_csv(data_dir / rel)
        ws = wb.create_sheet(name)
        fields = list(rows[0].keys())
        ws.append(fields)
        for r in rows:
            ws.append([int(r[f]) if f in INT_COLUMNS and r[f] else r[f] for f in fields])
        _style_header(ws, len(fields))
        for row in ws.iter_rows(min_row=2):
            for cell in row:
                cell.font = Font(name=FONT)
        ws.auto_filter.ref = ws.dimensions
        _autosize(ws)

    # README with a legend and live row-count checks
    readme["A1"] = "ResourceWise seed data"
    readme["A1"].font = Font(name=FONT, bold=True, size=14)
    readme["A2"] = "All schools, names and items are fictional. No real student, staff or school information."
    readme["A3"] = "Source of truth: the CSV files in data/. Regenerate with python -m src.data_quality.generate_seed"
    readme["A5"], readme["B5"], readme["C5"] = "Sheet", "Rows", "What it holds"
    for c in ("A5", "B5", "C5"):
        readme[c].font = Font(name=FONT, bold=True, color="FFFFFF")
        readme[c].fill = PatternFill("solid", start_color="1F3864")
    for i, (name, _, desc) in enumerate(SHEETS, start=6):
        readme[f"A{i}"] = name
        readme[f"B{i}"] = f"=COUNTA({name}!A:A)-1"
        readme[f"C{i}"] = desc
    last = 5 + len(SHEETS)
    readme[f"A{last + 2}"] = "Expected counts: Schools 10, Items 60, Needs 30"
    readme[f"A{last + 3}"] = "Count check"
    readme[f"B{last + 3}"] = '=IF(AND(B6=10,B7=60,B8=30),"OK","CHECK")'
    for row in readme.iter_rows(min_row=1, max_row=last + 3):
        for cell in row:
            if cell.font.name != FONT or not cell.font.bold:
                cell.font = Font(name=FONT, bold=cell.font.bold, color=cell.font.color, size=cell.font.size)
    readme.column_dimensions["A"].width = 22
    readme.column_dimensions["B"].width = 10
    readme.column_dimensions["C"].width = 95

    wb.save(out_path)
    return out_path


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--data-dir", default=str(ROOT / "data"))
    ap.add_argument("--out", default=str(ROOT / "data" / "resourcewise_seed_data.xlsx"))
    args = ap.parse_args()
    print("Wrote", build(args.data_dir, args.out))


if __name__ == "__main__":
    main()
