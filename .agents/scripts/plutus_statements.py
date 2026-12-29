"""Convert local PDF text and Markdown tables to CSV without replacing files."""

import csv
import io
import re
import subprocess
from pathlib import Path


def csv_rows(markdown: str):
    for line in markdown.splitlines():
        line = line.strip()
        if not line:
            continue
        if line.startswith("|") and line.endswith("|"):
            cells = [cell.strip().replace(r"\|", "|") for cell in re.split(r"(?<!\\)\|", line[1:-1])]
            if all(re.fullmatch(r":?-{3,}:?", cell) for cell in cells):
                continue
            yield cells
        else:
            yield re.split(r"\t+| {2,}", line)


def convert(source: Path, output: Path | None = None) -> Path:
    source = source.expanduser().resolve()
    if not source.is_file() or source.suffix.lower() != ".pdf":
        raise ValueError(f"Expected an existing local PDF: {source}")
    output = (output.expanduser().resolve() if output else source.with_suffix(".csv"))
    if output.suffix.lower() != ".csv":
        raise ValueError("Output must have a .csv extension.")
    if output.exists():
        raise FileExistsError(f"Output already exists: {output}")
    try:
        result = subprocess.run(["markitdown", str(source)], capture_output=True, text=True, check=False)
    except FileNotFoundError as exc:
        raise ValueError("markitdown is required. Install its PDF extra locally first.") from exc
    if result.returncode:
        raise ValueError("MarkItDown could not read the PDF. Check the PDF and its local PDF support.")
    rows = list(csv_rows(result.stdout))
    if not rows:
        raise ValueError("No text was extracted. Scanned PDFs may require OCR.")
    content = io.StringIO(newline="")
    csv.writer(content).writerows(rows)
    with output.open("x", encoding="utf-8", newline="") as handle:
        handle.write(content.getvalue())
    return output
