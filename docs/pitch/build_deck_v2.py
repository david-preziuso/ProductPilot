#!/usr/bin/env python3
"""Revise the ProductPilot pitch deck. Does not overwrite the v1 file."""

import sys
from pathlib import Path

from PIL import Image
from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.text import PP_ALIGN
from pptx.util import Inches

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_deck as d

ROOT = Path(__file__).resolve().parent
OUT = ROOT / "ProductPilot_Pitch_Deck_v2.pptx"
NOTES = ROOT / "speaker-notes-v2.md"
SOFT = RGBColor(0xE7, 0xF0, 0xEC)
GOLD = RGBColor(0x8A, 0x6A, 0x3B)

NOTES_TEXT = [
    (
        "ProductPilot",
        "Open on the product. Read the tagline, then point at the dashboard. "
        "Northstar Analytics is a fictional workspace with synthetic feedback. "
        "The counts on screen are from that demo. This is a side-project MVP. "
        "There is no revenue, no funding round, and no customer count to claim.",
    ),
    (
        "The problem",
        "Make the pain concrete before you talk about tools. "
        "A customer describes a job: download the monthly reports once, not one file at a time. "
        "The same job shows up on the site, in email, and in a support thread, worded differently each time. "
        "By the time engineering has a ticket, the sentence has been shortened to a verb like export. "
        "The examples are the shape of the Northstar demo, not quotes from interviews, and not traction.",
    ),
    (
        "Fragmented workflow",
        "Do not name products and do not claim any tool is unable to store a note. "
        "Describe what happens to the sentence when a small team pastes it from one place to the next. "
        "Each handoff is reasonable. The original wording is what fails to survive. "
        "The opening is one path where the quote and the ticket stay together, not a replacement for a suite.",
    ),
    (
        "The solution",
        "Three jobs, not seven features. "
        "Collect is the widget and the inbox, one workspace per company. "
        "Understand is a suggestion of type and urgency, a group only after a person confirms it, and a score computed from customers, frequency, and judgments the team enters. Blank factors are excluded. "
        "Execute is an editable requirements document that keeps the verified quotes, a draft ticket after a person approves it, and a roadmap card that moves only when someone drags it. "
        "In this demo the classifier is local unless an OpenAI key is set.",
    ),
    (
        "How it works",
        "Trace one problem: customers want to export several reports at once. "
        "Walk the seven boxes left to right. Nothing in the chain moves the roadmap by itself. "
        "A person confirms the theme, can change the score inputs, edits the requirements, and approves the ticket. "
        "In this demo, approving a ticket stores a simulated GitHub URL.",
    ),
    (
        "Demonstration — the scored problem",
        "This is a screenshot of the running Northstar demo, not a mockup. "
        "Point at Bulk report export: score 83.19, 7 customers, 8 notes, status Planned. "
        "The inputs are 7 distinct customers, 8 submissions, urgency 4, alignment 5, effort 3. Business impact was left blank and excluded, not treated as zero. "
        "Say the banner: classification and similarity are simulated in this demo. "
        "The list is the Understand step. The next slide is the sentence still attached.",
    ),
    (
        "Demonstration — the quotes",
        "Stay on the same export problem. "
        "Read one quote out loud, Maya Chen or Owen Brooks, and say it is kept only because those words appear in the stored note. "
        "Editing the document does not replace the quotes. "
        "The box underneath is labeled a suggestion, not a customer specification. "
        "A draft engineering ticket is created only after a person approves the document. In this demo the GitHub link is simulated.",
    ),
    (
        "Who it is for",
        "One profile. Early-stage B2B SaaS, a founder and a small team, no product-operations role. "
        "They feel every note themselves and will not run a process built for a larger product org. "
        "This is the intended first user, not a measured market. Do not imply interviews, a customer count, or signed teams.",
    ),
    (
        "Pricing hypothesis",
        "Say hypothesis before you say a number. "
        "Free, $49, and $149 are placeholders so a conversation has something to react to. "
        "They have not been tested. They are not revenue, not a forecast, and not a plan a customer can buy. "
        "The split follows the product: collect without the judgment tools, then Understand, then a team sharing the roadmap. "
        "GitHub on the Team line is once it is connected. It is not connected in this demo.",
    ),
    (
        "Differentiation",
        "The point of the product is that the customer’s words are still there when engineering starts. "
        "A quote is kept only when it is a substring of the stored note. Saving an edit does not overwrite that evidence. "
        "The draft ticket still points at the stored feedback. "
        "People confirm the group, the score inputs, and the ticket. The software does not make those moves. "
        "Frame this as how the MVP is built, not as a proven advantage over other products.",
    ),
    (
        "Vision and next steps",
        "Close on the workspace, not on a raise. "
        "Read the vision sentence, then separate the columns. "
        "Now is what runs today, including the local classifier. OpenAI classification already works if a key is set. It is not the default of this demo. "
        "Next is turning on adapters that exist in the code but are not the demo default: a live model key, GitHub credentials, and a real inbound email provider. Outbound email is not connected. "
        "Later stays human-approved. The AI workspace today only retrieves stored records and is labeled as not a live model call, even if an OpenAI key is present.",
    ),
]


def build():
    prs = Presentation()
    prs.slide_width = Inches(d.W)
    prs.slide_height = Inches(d.H)
    prs.core_properties.title = "ProductPilot"
    prs.core_properties.subject = "Turn customer feedback into the right features to build."
    blank = prs.slide_layouts[6]
    slides = [
        slide_title,
        slide_problem,
        slide_workflow_gap,
        slide_solution,
        slide_flow,
        slide_demo_score,
        slide_demo_evidence,
        slide_customers,
        slide_model,
        slide_diff,
        slide_vision,
    ]
    for fn in slides:
        fn(prs.slides.add_slide(blank))
    for i, slide in enumerate(prs.slides):
        slide.notes_slide.notes_text_frame.text = NOTES_TEXT[i][1]
    prs.save(OUT)
    write_notes()
    print(OUT)


def write_notes():
    lines = [
        "# ProductPilot pitch deck v2 — speaker notes",
        "",
        "Say these out loud. Prices on the pricing slide are hypotheses. "
        "Do not add customer counts, revenue, market size, or a fundraising ask.",
        "",
    ]
    for i, (title, body) in enumerate(NOTES_TEXT, start=1):
        lines.append(f"## Slide {i} — {title}")
        lines.append("")
        lines.append(body)
        lines.append("")
    NOTES.write_text("\n".join(lines))


def hero(slide, name, top, bottom):
    im = Image.open(d.SHOTS / name)
    aspect = im.size[0] / im.size[1]
    max_h = bottom - top
    max_w = 12.15
    height = min(max_h, max_w / aspect)
    width = height * aspect
    x = (d.W - width) / 2
    d.rect(slide, x - 0.025, top - 0.025, width + 0.05, height + 0.05, d.WHITE, d.LINE, rounded=False)
    slide.shapes.add_picture(str(d.SHOTS / name), Inches(x), Inches(top), Inches(width))
    return x, top + height, width


def slide_title(slide):
    d.bg(slide)
    d.rect(slide, 0, 0, 0.16, d.H, d.GREEN, rounded=False)
    d.add_text(slide, "SIDE PROJECT  ·  MVP", 0.55, 0.48, 7, 0.3, 13, d.GREEN, True)
    d.add_text(slide, "ProductPilot", 0.52, 0.9, 7.2, 0.9, 54, d.DEEP, font=d.TITLE_FONT)
    d.add_text(slide, "Turn customer feedback into the right features to build.", 0.55, 1.95, 5.75, 1.15, 22, d.INK)
    d.add_text(slide, "One workspace for an early-stage team. A customer note stays attached from the inbox to the roadmap.",
               0.55, 3.25, 5.75, 1.05, 16, d.MUTED)
    slide.shapes.add_picture(str(d.SHOTS / "01-dashboard.png"), Inches(6.7), Inches(1.7), Inches(6.1))
    d.add_text(slide, "Northstar Analytics, a fictional demo workspace.", 6.7, 4.85, 6.1, 0.4, 13, d.MUTED)
    d.footer(slide, 1)


def slide_problem(slide):
    d.bg(slide)
    d.kicker(slide, "The problem")
    d.heading(slide, "The ticket says export. The customer did not.")
    cards = [
        ("A specific job", "Download the monthly reports once, before the meeting. Not twelve files, one at a time."),
        ("Three different wordings", "The same job arrives on the site, in email, and in a support thread. Each list stands alone."),
        ("A verb is all that remains", "Someone shortens it so it will fit in a ticket. The sentence that made the problem obvious is gone."),
    ]
    for i, (title, body) in enumerate(cards):
        x = 0.5 + i * 4.2
        d.rect(slide, x, 1.95, 3.95, 4.45, d.WHITE, d.LINE)
        d.add_text(slide, f"0{i + 1}", x + 0.28, 2.18, 3.3, 0.35, 14, d.GREEN, True)
        d.add_text(slide, title, x + 0.28, 2.65, 3.4, 1.15, 26, d.DEEP, font=d.TITLE_FONT)
        d.add_text(slide, body, x + 0.28, 4.05, 3.4, 1.9, 16, d.INK)
    d.footer(slide, 2)


def slide_workflow_gap(slide):
    d.bg(slide)
    d.kicker(slide, "The fragmented workflow")
    d.heading(slide, "Each handoff shortens the sentence.")
    steps = [
        ("1", "The customer writes", "A full sentence, in their own words, in whichever channel they already use."),
        ("2", "Someone copies it", "The note moves into a tracker or a doc so the team can see it in the planning meeting."),
        ("3", "The copy shrinks", "The paste becomes a summary. The original wording stays behind in the first tool."),
        ("4", "The team builds that", "Engineering starts from the short version. The sentence is no longer in the room."),
    ]
    for i, (n, title, body) in enumerate(steps):
        x = 0.45 + i * 3.22
        d.rect(slide, x, 1.7, 3.05, 3.35, d.WHITE, d.LINE)
        d.add_text(slide, n, x + 0.2, 1.88, 2.6, 0.35, 14, d.GREEN, True)
        d.add_text(slide, title, x + 0.2, 2.3, 2.65, 0.85, 20, d.DEEP, font=d.TITLE_FONT)
        d.add_text(slide, body, x + 0.2, 3.25, 2.65, 1.5, 14, d.INK)
    d.rect(slide, 0.45, 5.25, 12.42, 1.5, d.DEEP)
    d.add_text(slide, "What this is, and what it is not", 0.75, 5.42, 11.8, 0.32, 14, RGBColor(0xD5, 0xE4, 0xDE), True)
    d.add_text(slide, "The gap is the handoff. A small team needs the quote and the ticket in one place. This is not a claim that any existing tool is unable to store a note.",
               0.75, 5.82, 11.8, 0.7, 16, d.WHITE)
    d.footer(slide, 3)


def slide_solution(slide):
    d.bg(slide)
    d.kicker(slide, "The solution")
    d.heading(slide, "Collect. Understand. Execute.")
    items = [
        ("Collect", "A widget on the company’s site, and notes a teammate adds by hand. One inbox for that company’s workspace. Another company never sees it."),
        ("Understand", "Type and urgency are suggested. Similar notes stay separate until a person confirms the group. A score uses customer count, frequency, and judgments the team enters. A blank factor is left out."),
        ("Execute", "An editable requirements document keeps the verified quotes. A draft ticket is created only after a person approves it. A roadmap card moves only when someone drags it."),
    ]
    for i, (title, body) in enumerate(items):
        x = 0.45 + i * 4.25
        d.rect(slide, x, 1.7, 4.05, 4.85, d.WHITE, d.LINE)
        d.add_text(slide, f"0{i + 1}", x + 0.28, 1.92, 3.4, 0.32, 13, d.GREEN, True)
        d.add_text(slide, title, x + 0.28, 2.32, 3.5, 0.6, 28, d.DEEP, font=d.TITLE_FONT)
        d.add_text(slide, body, x + 0.28, 3.15, 3.5, 2.9, 16, d.INK)
    d.footer(slide, 4)


def slide_flow(slide):
    d.bg(slide)
    d.kicker(slide, "How ProductPilot works")
    d.heading(slide, "From one sentence to a place on the board.")
    steps = [
        ("1", "Customer feedback"),
        ("2", "AI analysis"),
        ("3", "Recurring problems"),
        ("4", "Prioritized opportunities"),
        ("5", "Product requirements"),
        ("6", "Engineering tickets"),
        ("7", "Product roadmap"),
    ]
    x0, y, bw, gap = 0.42, 1.85, 1.68, 0.18
    for i, (n, label) in enumerate(steps):
        x = x0 + i * (bw + gap)
        d.rect(slide, x, y, bw, 2.05, d.DEEP if i in (0, 6) else d.WHITE, None if i in (0, 6) else d.LINE)
        color = d.WHITE if i in (0, 6) else d.DEEP
        num = d.GREEN if i not in (0, 6) else RGBColor(0xD5, 0xE4, 0xDE)
        d.add_text(slide, n, x + 0.08, y + 0.16, bw - 0.16, 0.32, 13, num, True, align=PP_ALIGN.CENTER)
        d.add_text(slide, label, x + 0.1, y + 0.58, bw - 0.2, 1.25, 14, color, True, align=PP_ALIGN.CENTER)
        if i < len(steps) - 1:
            d.add_text(slide, "→", x + bw - 0.08, y + 0.78, gap + 0.16, 0.36, 16, d.GREEN, True, align=PP_ALIGN.CENTER)
    d.add_text(slide, "Northstar example. Customers want to export multiple reports at once. Seven customers, eight notes, score 83.19, card in Planned. The quotes are still in the requirements.",
               0.5, 4.15, 12.3, 0.7, 16, d.INK)
    d.rect(slide, 0.5, 5.05, 12.33, 1.7, d.CREAM, None)
    d.add_text(slide, "A person stays in the loop", 0.78, 5.22, 11.8, 0.32, 14, d.GREEN, True)
    d.add_text(slide, "Themes are not merged automatically. Blank score factors are left out, not treated as zero. The roadmap moves only when someone drags the card.",
               0.78, 5.65, 11.8, 0.8, 16, d.INK)
    d.footer(slide, 5)


def slide_demo_score(slide):
    d.bg(slide)
    d.kicker(slide, "Product demonstration  ·  Understand")
    d.heading(slide, "Seven customers, one scored problem.")
    x, bottom, width = hero(slide, "06-opportunities.png", 1.28, 6.05)
    d.add_text(slide, "Northstar demo. Bulk report export, score 83.19, from 7 customers and 8 notes. Status: Planned.",
               x, bottom + 0.16, width, 0.48, 14, d.MUTED)
    d.footer(slide, 6)


def slide_demo_evidence(slide):
    d.bg(slide)
    d.kicker(slide, "Product demonstration  ·  Execute")
    d.heading(slide, "The customer’s sentence is still on the document.")
    x, bottom, width = hero(slide, "07a-prd-evidence.png", 1.28, 6.05)
    d.add_text(slide, "Verified quotes from stored notes. The suggestion underneath is labeled as a suggestion, not as the customer’s request.",
               x, bottom + 0.16, width, 0.52, 14, d.MUTED)
    d.footer(slide, 7)


def slide_customers(slide):
    d.bg(slide)
    d.kicker(slide, "Who it is for")
    d.heading(slide, "Early-stage B2B SaaS, with no product ops.")
    d.rect(slide, 0.5, 1.75, 5.35, 4.85, d.DEEP)
    d.add_text(slide, "The first team", 0.82, 2.05, 4.7, 0.35, 14, RGBColor(0xD5, 0xE4, 0xDE), True)
    d.add_text(slide, "A founder and a small team whose customers are already sending requests.",
               0.82, 2.55, 4.7, 1.5, 26, d.WHITE, font=d.TITLE_FONT)
    d.add_text(slide, "Nobody’s job is to turn that pile into a ranked list and a ticket that still contains the quote.",
               0.82, 4.4, 4.7, 1.5, 16, SOFT)
    reasons = [
        ("The same person does both jobs", "They read the note and they write the ticket. There is no handoff to hide in."),
        ("A heavy process will not get used", "The workspace has to be light enough for a week when shipping is the other job."),
        ("The quote has to survive a busy week", "If the sentence is not attached to the decision, it will not be reconstructed later."),
    ]
    for i, (title, body) in enumerate(reasons):
        y = 1.75 + i * 1.65
        d.rect(slide, 6.1, y, 6.7, 1.52, d.WHITE, d.LINE)
        d.add_text(slide, title, 6.38, y + 0.18, 6.2, 0.4, 16, d.DEEP, True, font=d.TITLE_FONT)
        d.add_text(slide, body, 6.38, y + 0.68, 6.2, 0.65, 15, d.INK)
    d.footer(slide, 8)


def slide_model(slide):
    d.bg(slide)
    d.kicker(slide, "Pricing hypothesis  ·  not validated")
    d.heading(slide, "Numbers to react to. Not a price we charge.")
    tiers = [
        ("Free", "$0", "Collect", "Widget and inbox for one workspace. Enough to stop losing notes."),
        ("Startup", "$49", "Understand", "Classification, confirmed themes, the priority score, and requirements. Per month."),
        ("Team", "$149", "Execute", "More than one teammate and a shared roadmap. GitHub once it is connected. Per month."),
    ]
    for i, (name, price, verb, body) in enumerate(tiers):
        x = 0.5 + i * 4.2
        dark = i == 1
        d.rect(slide, x, 1.7, 3.95, 4.15, d.DEEP if dark else d.WHITE, None if dark else d.LINE)
        d.add_text(slide, name, x + 0.28, 1.9, 3.4, 0.32, 14, RGBColor(0xD5, 0xE4, 0xDE) if dark else d.GREEN, True)
        d.add_text(slide, price, x + 0.28, 2.28, 3.4, 0.7, 36, d.WHITE if dark else d.DEEP, font=d.TITLE_FONT)
        d.add_text(slide, verb, x + 0.28, 3.05, 3.4, 0.4, 16, RGBColor(0xD5, 0xE4, 0xDE) if dark else d.GREEN, True)
        d.add_text(slide, body, x + 0.28, 3.55, 3.4, 1.9, 15, SOFT if dark else d.INK)
    d.add_text(slide, "Hypothesis only. These figures have not been tested with anyone. Nothing on this slide is revenue, a forecast, or a plan a customer can buy.",
               0.5, 6.05, 12.3, 0.7, 15, d.MUTED)
    d.footer(slide, 9)


def slide_diff(slide):
    d.bg(slide)
    d.kicker(slide, "Intended differentiation  ·  not a market claim")
    d.heading(slide, "The quote has to survive the handoff.")
    points = [
        ("01", "Checked against the note", "A supporting quote is kept only when those words appear in the customer’s stored text."),
        ("02", "Still there after an edit", "Saving the requirements document does not replace the verified quotes."),
        ("03", "Pointed at from the ticket", "The draft for engineering still refers to the stored feedback, not to a rewritten summary."),
        ("04", "Confirmed by a person", "People confirm the group, the score inputs, and the ticket. The product does not make those moves."),
    ]
    for i, (n, title, body) in enumerate(points):
        y = 1.6 + i * 1.25
        d.rect(slide, 0.5, y, 12.33, 1.12, d.WHITE, d.LINE)
        d.add_text(slide, n, 0.75, y + 0.32, 0.7, 0.45, 16, d.GREEN, True)
        d.add_text(slide, title, 1.55, y + 0.16, 4.3, 0.8, 18, d.DEEP, font=d.TITLE_FONT)
        d.add_text(slide, body, 6.0, y + 0.22, 6.5, 0.7, 16, d.INK)
    d.footer(slide, 10)


def slide_vision(slide):
    d.bg(slide)
    d.kicker(slide, "Vision and next steps")
    d.heading(slide, "Decide what to build, with the words attached.", w=12.2)
    d.add_text(slide, "ProductPilot aims to be the workspace where a startup reads what customers need, chooses the work, and turns that choice into engineering tickets.",
               0.5, 1.28, 12.3, 0.6, 15, d.INK)
    cols = [
        ("Now  ·  in the MVP", d.GREEN, [
            "Widget, inbox, one workspace per company",
            "Local classifier, or OpenAI if a key is set",
            "Themes a person confirms",
            "Score, requirements, draft tickets",
            "Roadmap a person moves",
        ]),
        ("Next  ·  not the demo default", GOLD, [
            "Use a live model key for classification",
            "GitHub credentials, so an approved ticket is a real issue",
            "A real inbound email provider",
            "Outbound email is still not connected",
        ]),
        ("Later", d.DEEP, [
            "Richer drafting that still cannot overwrite a quote",
            "The AI workspace today only retrieves stored records",
            "It is labeled as not a live model call",
        ]),
    ]
    for i, (title, color, items) in enumerate(cols):
        x = 0.45 + i * 4.25
        d.rect(slide, x, 2.05, 4.05, 4.55, d.WHITE, d.LINE)
        d.add_text(slide, title, x + 0.22, 2.2, 3.6, 0.55, 14, color, True)
        d.add_lines(slide, items, x + 0.22, 2.85, 3.6, 3.4, 14, d.INK, spacing=8)
    d.footer(slide, 11)


if __name__ == "__main__":
    build()
