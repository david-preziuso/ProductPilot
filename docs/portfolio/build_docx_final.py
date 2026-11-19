#!/usr/bin/env python3
"""Build ProductPilot_Portfolio_Walkthrough_Final.docx from walkthrough-final.html."""

import html
from html.parser import HTMLParser
from pathlib import Path

from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn
from docx.shared import Emu, Inches, Pt, RGBColor
from PIL import Image

ROOT = Path(__file__).resolve().parent
HTML_PATH = ROOT / "walkthrough-final.html"
OUT = ROOT / "ProductPilot_Portfolio_Walkthrough_Final.docx"
ARCH_PNG = ROOT / "architecture-v2.png"
MAX_W = 6.8
MAX_H = 5.1


class Block:
    def __init__(self, kind, text="", items=None, rows=None, src=None):
        self.kind = kind
        self.text = text
        self.items = items or []
        self.rows = rows or []
        self.src = src


class Extract(HTMLParser):
    def __init__(self):
        super().__init__()
        self.blocks = []
        self.skip = 0
        self.capture = None
        self.buf = []
        self.list_items = []
        self.table_rows = []
        self.row = []
        self.cell = None

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag in {"style", "script"}:
            self.skip += 1
            return
        if self.skip:
            return
        if tag in {"h1", "h2", "h3", "p", "li", "figcaption"}:
            self.capture = tag
            self.buf = []
        elif tag == "ul":
            self.list_items = []
        elif tag == "table":
            self.table_rows = []
        elif tag == "tr":
            self.row = []
        elif tag in {"td", "th"}:
            self.cell = []
        elif tag == "img":
            src = attrs.get("src")
            if src:
                self.blocks.append(Block("img", src=src))
        elif tag in {"b", "strong", "span"} and self.capture is None and self.cell is None:
            return

    def handle_endtag(self, tag):
        if tag in {"style", "script"} and self.skip:
            self.skip -= 1
            return
        if self.skip:
            return
        if tag in {"h1", "h2", "h3", "p", "figcaption"} and self.capture == tag:
            text = clean("".join(self.buf))
            if text:
                self.blocks.append(Block(tag, text))
            self.capture = None
            self.buf = []
        elif tag == "li" and self.capture == "li":
            self.list_items.append(clean("".join(self.buf)))
            self.capture = None
            self.buf = []
        elif tag == "ul":
            self.blocks.append(Block("ul", items=self.list_items))
            self.list_items = []
        elif tag in {"td", "th"} and self.cell is not None:
            self.row.append(clean("".join(self.cell)))
            self.cell = None
        elif tag == "tr":
            if any(self.row):
                self.table_rows.append(self.row)
            self.row = []
        elif tag == "table":
            self.blocks.append(Block("table", rows=self.table_rows))
            self.table_rows = []

    def handle_data(self, data):
        if self.skip:
            return
        if self.cell is not None:
            self.cell.append(data)
        elif self.capture:
            self.buf.append(data)


def clean(text):
    return " ".join(html.unescape(text).split())


def shade(cell, hex_color):
    tc = cell._tc
    tcPr = tc.get_or_add_tcPr()
    shd = tcPr.makeelement(qn("w:shd"), {qn("w:fill"): hex_color, qn("w:val"): "clear"})
    tcPr.append(shd)


def picture_width(path):
    with Image.open(path) as im:
        w, h = im.size
    width = MAX_W
    height = width * h / w
    if height > MAX_H:
        height = MAX_H
        width = height * w / h
    return Inches(width)


def build():
    parser = Extract()
    parser.feed(HTML_PATH.read_text())
    doc = Document()
    section = doc.sections[0]
    section.top_margin = Inches(0.75)
    section.bottom_margin = Inches(0.75)
    section.left_margin = Inches(0.8)
    section.right_margin = Inches(0.8)
    style = doc.styles["Normal"]
    style.font.name = "Calibri"
    style.font.size = Pt(11)
    style.font.color.rgb = RGBColor(0x1C, 0x19, 0x15)

    for block in parser.blocks:
        if block.kind == "h1":
            p = doc.add_heading(block.text, level=0)
            for run in p.runs:
                run.font.color.rgb = RGBColor(0x14, 0x24, 0x1F)
        elif block.kind == "h2":
            p = doc.add_heading(block.text, level=1)
            for run in p.runs:
                run.font.color.rgb = RGBColor(0x14, 0x24, 0x1F)
        elif block.kind == "h3":
            p = doc.add_heading(block.text, level=2)
            for run in p.runs:
                run.font.color.rgb = RGBColor(0x0E, 0x6B, 0x52)
        elif block.kind == "p":
            doc.add_paragraph(block.text)
        elif block.kind == "figcaption":
            p = doc.add_paragraph()
            run = p.add_run(block.text)
            run.italic = True
            run.font.size = Pt(10)
            run.font.color.rgb = RGBColor(0x3F, 0x3A, 0x34)
        elif block.kind == "ul":
            for item in block.items:
                doc.add_paragraph(item, style="List Bullet")
        elif block.kind == "img":
            path = (ROOT / block.src).resolve()
            if block.src.endswith(".svg"):
                path = ARCH_PNG
            if path.exists():
                doc.add_picture(str(path), width=picture_width(path))
                doc.paragraphs[-1].alignment = WD_ALIGN_PARAGRAPH.CENTER
        elif block.kind == "table" and block.rows:
            cols = max(len(row) for row in block.rows)
            table = doc.add_table(rows=len(block.rows), cols=cols)
            table.style = "Table Grid"
            for r, row in enumerate(block.rows):
                for c in range(cols):
                    value = row[c] if c < len(row) else ""
                    cell = table.cell(r, c)
                    cell.text = value
                    for paragraph in cell.paragraphs:
                        for run in paragraph.runs:
                            run.font.size = Pt(10)
                            if r == 0:
                                run.bold = True
                                run.font.color.rgb = RGBColor(0x0E, 0x6B, 0x52)
                    if r == 0:
                        shade(cell, "F6F3EE")
            doc.add_paragraph()
    doc.save(OUT)
    print(OUT)


if __name__ == "__main__":
    build()
