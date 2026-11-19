#!/usr/bin/env python3
"""Build the ProductPilot 10-slide pitch deck and speaker notes."""

from pathlib import Path

from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE
from pptx.enum.text import MSO_ANCHOR, PP_ALIGN
from pptx.oxml.ns import qn
from pptx.util import Emu, Inches, Pt

ROOT = Path(__file__).resolve().parent
SHOTS = ROOT.parent / "portfolio" / "shots"
OUT = ROOT / "ProductPilot_Pitch_Deck.pptx"
NOTES = ROOT / "speaker-notes.md"

W, H = 13.333, 7.5
INK = RGBColor(0x1C, 0x19, 0x15)
GREEN = RGBColor(0x0E, 0x6B, 0x52)
DEEP = RGBColor(0x14, 0x34, 0x2C)
MUTED = RGBColor(0x5E, 0x56, 0x4E)
PAPER = RGBColor(0xF7, 0xF4, 0xEF)
WHITE = RGBColor(0xFF, 0xFC, 0xF8)
LINE = RGBColor(0xE4, 0xDF, 0xD6)
CREAM = RGBColor(0xF3, 0xE6, 0xD4)

TITLE_FONT = "Palatino"
BODY_FONT = "Avenir Next"


def rgb(color):
    return color


def set_run(run, text, size, color, bold=False, font=BODY_FONT):
    run.text = text
    run.font.size = Pt(size)
    run.font.bold = bold
    run.font.color.rgb = color
    run.font.name = font
    # PowerPoint on macOS respects the latin typeface when it is set explicitly.
    rpr = run._r.get_or_add_rPr()
    for tag in ("a:latin", "a:ea", "a:cs"):
        node = rpr.find(qn(tag))
        if node is None:
            node = rpr.makeelement(qn(tag), {})
            rpr.append(node)
        node.set("typeface", font)


def add_text(slide, text, x, y, w, h, size=16, color=INK, bold=False, font=BODY_FONT,
             align=PP_ALIGN.LEFT, anchor=MSO_ANCHOR.TOP):
    box = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = box.text_frame
    tf.word_wrap = True
    tf.auto_size = None
    tf.margin_left = Emu(0)
    tf.margin_right = Emu(0)
    tf.margin_top = Emu(0)
    tf.margin_bottom = Emu(0)
    try:
        tf._txBody.bodyPr.set("anchor", {MSO_ANCHOR.TOP: "t", MSO_ANCHOR.MIDDLE: "ctr", MSO_ANCHOR.BOTTOM: "b"}[anchor])
    except Exception:
        pass
    p = tf.paragraphs[0]
    p.alignment = align
    p.space_before = Pt(0)
    p.space_after = Pt(0)
    set_run(p.add_run(), text, size, color, bold, font)
    return box


def add_lines(slide, lines, x, y, w, h, size=15, color=INK, bold=False, font=BODY_FONT,
              align=PP_ALIGN.LEFT, spacing=6):
    box = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = box.text_frame
    tf.word_wrap = True
    tf.auto_size = None
    tf.margin_left = Emu(0)
    tf.margin_right = Emu(0)
    tf.margin_top = Emu(0)
    tf.margin_bottom = Emu(0)
    for i, line in enumerate(lines):
        p = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
        p.alignment = align
        p.space_before = Pt(0 if i == 0 else spacing)
        p.space_after = Pt(0)
        set_run(p.add_run(), line, size, color, bold, font)
    return box


def rect(slide, x, y, w, h, fill, line=None, rounded=True):
    shape = slide.shapes.add_shape(
        MSO_SHAPE.ROUNDED_RECTANGLE if rounded else MSO_SHAPE.RECTANGLE,
        Inches(x), Inches(y), Inches(w), Inches(h),
    )
    if rounded:
        shape.adjustments[0] = 0.08
    shape.fill.solid()
    shape.fill.fore_color.rgb = fill
    if line is None:
        shape.line.fill.background()
    else:
        shape.line.color.rgb = line
        shape.line.width = Pt(1)
    shape.shadow.inherit = False
    return shape


def bg(slide, color=PAPER):
    fill = slide.background.fill
    fill.solid()
    fill.fore_color.rgb = color


def footer(slide, number):
    add_text(slide, "ProductPilot  ·  side project MVP", 0.48, 7.16, 8, 0.26, 11, MUTED)
    add_text(slide, f"{number:02d}", 11.6, 7.16, 1.25, 0.26, 11, MUTED, align=PP_ALIGN.RIGHT)


def kicker(slide, text, x=0.5, y=0.32):
    add_text(slide, text.upper(), x, y, 8, 0.28, 12, GREEN, True)


def heading(slide, text, x=0.5, y=0.58, w=12.3):
    add_text(slide, text, x, y, w, 0.58, 32, DEEP, font=TITLE_FONT)


NOTES_TEXT = [
    (
        "ProductPilot",
        "Open on the product, not on a company story. Read the tagline, then point at the dashboard. "
        "Say this is Northstar Analytics, a fictional workspace filled with synthetic feedback. "
        "The counts on screen are from that demo, not from paying customers. "
        "This is a side-project MVP. There is no revenue, no funding round, and no customer count to claim.",
    ),
    (
        "The problem",
        "Early-stage teams already hear the same problems through the site, email, and support. "
        "The hard part is not collecting another note. It is noticing that seven customers are describing one job, "
        "and still having Maya Chen’s words attached when someone writes the ticket. "
        "Manual sorting is where the evidence and the decision drift apart.",
    ),
    (
        "The existing landscape",
        "Do not name competitors or claim we beat them. Describe the split. "
        "Support tools are for closing a ticket. Feedback tools are for collecting requests. "
        "Trackers are for the engineering work. A two-person startup rarely has someone whose job is to connect those. "
        "The opening is a lightweight path from the note to the roadmap, not a replacement for a full suite.",
    ),
    (
        "The solution",
        "Walk the seven boxes as one path. Collection and the inbox are implemented. "
        "Categorization is a local classifier in this demo, and OpenAI only if a key is set. "
        "Grouping is a suggestion until a person confirms it. The score is deterministic Java, not a model guess. "
        "The PRD is editable and keeps the quotes. A ticket stays a draft until a person approves it.",
    ),
    (
        "How it works",
        "Trace one problem: customers want to export several reports at once. "
        "The arrow is the product. Nothing in the chain moves the roadmap by itself. "
        "A person confirms the theme, can change the score inputs, edits the requirements, and approves the ticket. "
        "In this demo, confirming a ticket stores a simulated GitHub URL.",
    ),
    (
        "Product demonstration",
        "These are screenshots of the running Northstar demo, not mockups. "
        "The widget shot is a separate bug report. It shows the submission path. The export story is the one in Opportunities, the requirements quotes, and the Planned column. "
        "Point at 83.19: 7 customers, 8 submissions, urgency 4, alignment 5, effort 3, business impact left blank and excluded. "
        "Say the analysis label on an opened note reads Simulated.",
    ),
    (
        "Who it is for",
        "This is the intended first user, not a measured market. "
        "A founder or a small team that feels the feedback in their own inbox and does not have a product-operations person. "
        "Do not imply we have interviewed a set number of these teams or signed any of them.",
    ),
    (
        "Business model",
        "Say the word proposed out loud. These tiers are not built, not priced, and not revenue. "
        "The split follows the product: collect for free, then the judgment tools, then a team using the roadmap and connected GitHub. "
        "If someone asks for a price, say it has not been set.",
    ),
    (
        "Differentiation",
        "Frame every point as a product choice in the MVP, not as a win against a market. "
        "The evidence rule is real: a quote is kept only when it is a substring of the customer’s text, and editing a PRD does not replace those quotes. "
        "People confirm themes, edit weights, and drag roadmap cards. The software does not make those moves.",
    ),
    (
        "Vision and next steps",
        "Close on the workspace, not on a raise. "
        "Now is what runs today. Next is connecting the adapters that already exist in the code: OpenAI, GitHub credentials, and a real inbound email provider. Outbound email is not connected. "
        "Later is still human-approved. The AI workspace today only retrieves stored records and is labeled as not a live model call, even if an OpenAI key is present.",
    ),
]


def build():
    prs = Presentation()
    prs.slide_width = Inches(W)
    prs.slide_height = Inches(H)
    prs.core_properties.title = "ProductPilot"
    prs.core_properties.subject = "Turn customer feedback into the right features to build."
    blank = prs.slide_layouts[6]

    slide_title(prs.slides.add_slide(blank))
    slide_problem(prs.slides.add_slide(blank))
    slide_landscape(prs.slides.add_slide(blank))
    slide_solution(prs.slides.add_slide(blank))
    slide_flow(prs.slides.add_slide(blank))
    slide_demo(prs.slides.add_slide(blank))
    slide_customers(prs.slides.add_slide(blank))
    slide_model(prs.slides.add_slide(blank))
    slide_diff(prs.slides.add_slide(blank))
    slide_vision(prs.slides.add_slide(blank))

    for i, slide in enumerate(prs.slides):
        notes = slide.notes_slide.notes_text_frame
        notes.text = NOTES_TEXT[i][1]

    prs.save(OUT)
    write_notes()
    print(OUT)


def write_notes():
    lines = ["# ProductPilot pitch deck — speaker notes", "",
             "Say these out loud. Do not add customer counts, revenue, or a fundraising ask.", ""]
    for i, (title, body) in enumerate(NOTES_TEXT, start=1):
        lines.append(f"## Slide {i} — {title}")
        lines.append("")
        lines.append(body)
        lines.append("")
    NOTES.write_text("\n".join(lines))


def slide_title(slide):
    bg(slide)
    rect(slide, 0, 0, 0.16, H, GREEN, rounded=False)
    add_text(slide, "SIDE PROJECT  ·  MVP", 0.55, 0.48, 7, 0.3, 13, GREEN, True)
    add_text(slide, "ProductPilot", 0.52, 0.9, 7.2, 0.9, 54, DEEP, font=TITLE_FONT)
    add_text(slide, "Turn customer feedback into the right features to build.", 0.55, 1.95, 5.75, 1.15, 22, INK)
    add_text(slide, "One workspace for an early-stage team. A customer note stays attached from the inbox to the roadmap.",
             0.55, 3.25, 5.75, 1.05, 16, MUTED)
    pic = str(SHOTS / "01-dashboard.png")
    slide.shapes.add_picture(pic, Inches(6.7), Inches(1.7), Inches(6.1))
    add_text(slide, "Northstar Analytics, a fictional demo workspace.", 6.7, 4.85, 6.1, 0.4, 13, MUTED)
    footer(slide, 1)


def slide_problem(slide):
    bg(slide)
    kicker(slide, "The problem")
    heading(slide, "The note and the decision drift apart.")
    cards = [
        ("Scattered intake", "The same request arrives on the site, in email, and in a support thread. Each channel has its own list."),
        ("Manual sorting", "Someone has to notice that seven wordings are one problem. That work happens in a spreadsheet, or not at all."),
        ("A lost quote", "By the time engineering has a ticket, the customer’s sentence is gone. The team is building from a summary of a summary."),
    ]
    for i, (title, body) in enumerate(cards):
        x = 0.5 + i * 4.2
        rect(slide, x, 2.0, 3.95, 3.55, WHITE, LINE)
        add_text(slide, f"0{i+1}", x + 0.28, 2.22, 3.3, 0.4, 14, GREEN, True)
        add_text(slide, title, x + 0.28, 2.7, 3.4, 0.9, 24, DEEP, font=TITLE_FONT)
        add_text(slide, body, x + 0.28, 3.75, 3.4, 1.5, 16, INK)
    footer(slide, 2)


def slide_landscape(slide):
    bg(slide)
    kicker(slide, "The existing landscape")
    heading(slide, "Three tools. None of them owns the whole path.")
    cols = [
        ("Support platforms", "Built to answer one customer and close the ticket. The product question is a side effect."),
        ("Feedback tools", "Built to collect requests and surveys. Turning that pile into a build decision is a separate job."),
        ("Project trackers", "Built for the engineering work. The original customer evidence usually stays in another system."),
    ]
    for i, (title, body) in enumerate(cols):
        x = 0.5 + i * 4.2
        rect(slide, x, 1.9, 3.95, 2.85, WHITE, LINE)
        add_text(slide, title, x + 0.28, 2.1, 3.4, 0.7, 22, DEEP, font=TITLE_FONT)
        add_text(slide, body, x + 0.28, 2.9, 3.4, 1.5, 16, INK)
    rect(slide, 0.5, 5.0, 12.33, 1.75, DEEP)
    add_text(slide, "The opening", 0.8, 5.2, 11.6, 0.4, 14, RGBColor(0xD5, 0xE4, 0xDE), True)
    add_text(slide, "A small startup needs one lightweight path from the customer’s words to a roadmap card. Not another suite. Not a person hired to copy notes between tools.",
             0.8, 5.65, 11.6, 0.85, 18, WHITE)
    footer(slide, 3)


def slide_solution(slide):
    bg(slide)
    kicker(slide, "The solution")
    heading(slide, "ProductPilot keeps the evidence in the work.")
    items = [
        ("Collect", "A widget on the startup’s own site, plus notes a teammate adds."),
        ("Inbox", "One list for that company’s workspace. Other companies never see it."),
        ("Categorize", "A classifier suggests type and urgency. The customer’s words stay visible."),
        ("Group", "Similar notes are suggested. A person confirms the theme."),
        ("Prioritize", "A deterministic score from customers, frequency, and judgments the team enters."),
        ("Requirements", "An editable document that keeps the verified quotes."),
        ("Tickets", "A draft for engineering. It is created only after a person approves it."),
    ]
    for i, (title, body) in enumerate(items):
        col, row = i % 4, i // 4
        x = 0.5 + col * 3.2
        y = 1.85 + row * 2.45
        w = 3.02 if i < 4 else 4.05
        if i >= 4:
            x = 0.5 + (i - 4) * 4.2
        rect(slide, x, y, w, 2.25, WHITE, LINE)
        add_text(slide, title, x + 0.22, y + 0.22, w - 0.4, 0.45, 20, GREEN, font=TITLE_FONT)
        add_text(slide, body, x + 0.22, y + 0.8, w - 0.44, 1.2, 15, INK)
    footer(slide, 4)


def slide_flow(slide):
    bg(slide)
    kicker(slide, "How ProductPilot works")
    heading(slide, "From one sentence to a place on the board.")
    steps = [
        ("1", "Customer\nfeedback"),
        ("2", "AI\nanalysis"),
        ("3", "Recurring\nproblems"),
        ("4", "Prioritized\nopportunities"),
        ("5", "Product\nrequirements"),
        ("6", "Engineering\ntickets"),
        ("7", "Product\nroadmap"),
    ]
    x0, y, bw, gap = 0.45, 2.15, 1.62, 0.22
    for i, (n, label) in enumerate(steps):
        x = x0 + i * (bw + gap)
        rect(slide, x, y, bw, 1.85, DEEP if i in (0, 6) else WHITE, None if i in (0, 6) else LINE)
        color = WHITE if i in (0, 6) else DEEP
        add_text(slide, n, x + 0.1, y + 0.16, bw - 0.2, 0.35, 13, GREEN if i not in (0, 6) else RGBColor(0xD5, 0xE4, 0xDE), True, align=PP_ALIGN.CENTER)
        add_text(slide, label.replace("\n", " "), x + 0.08, y + 0.55, bw - 0.16, 1.1, 14, color, True, align=PP_ALIGN.CENTER)
        if i < len(steps) - 1:
            add_text(slide, "→", x + bw - 0.02, y + 0.65, gap + 0.08, 0.4, 18, GREEN, True, align=PP_ALIGN.CENTER)
    add_text(slide, "Northstar example. Customers want to export multiple reports at once. Seven customers, eight notes, score 83.19, card in Planned. The quotes are still in the requirements.",
             0.5, 4.3, 12.3, 0.8, 16, INK)
    rect(slide, 0.5, 5.25, 12.33, 1.55, CREAM, None)
    add_text(slide, "A person stays in the loop", 0.78, 5.42, 11.8, 0.35, 14, GREEN, True)
    add_text(slide, "Themes are not merged automatically. Blank score factors are left out, not treated as zero. The roadmap moves only when someone drags the card.",
             0.78, 5.85, 11.8, 0.7, 16, INK)
    footer(slide, 5)


def slide_demo(slide):
    bg(slide)
    kicker(slide, "Product demonstration")
    heading(slide, "The Northstar workspace, as it runs.", w=10)
    shots = [
        ("02b-widget-open.png", "Widget on the company’s site"),
        ("05-insights.png", "Insights across stored feedback"),
        ("06-opportunities.png", "Bulk report export, score 83.19"),
        ("07a-prd-evidence.png", "Requirements keep the quotes"),
        ("09-roadmap.png", "The same work, in Planned"),
    ]
    # Screenshots are about 2:1. Captions sit under the images and clear of the footer.
    for i, (name, caption) in enumerate(shots[:2]):
        x = 0.50 + i * 6.32
        slide.shapes.add_picture(str(SHOTS / name), Inches(x), Inches(1.26), Inches(6.05))
        add_text(slide, caption, x, 4.36, 6.05, 0.24, 13, MUTED)
    for i, (name, caption) in enumerate(shots[2:]):
        x = 0.50 + i * 4.19
        slide.shapes.add_picture(str(SHOTS / name), Inches(x), Inches(4.70), Inches(3.95))
        add_text(slide, caption, x, 6.70, 3.95, 0.26, 12, MUTED)
    footer(slide, 6)


def slide_customers(slide):
    bg(slide)
    kicker(slide, "Who it is for")
    heading(slide, "The team that feels every note itself.")
    people = [
        ("Early-stage B2B SaaS", "A product with a handful of design partners and more requests than there are weeks."),
        ("Solo founders", "The same person reads the email, decides what to build, and writes the ticket."),
        ("Small product teams", "One or two people who need a shared list, not a process framework."),
        ("No product ops", "Nobody’s job is to copy feedback into a tracker. The workspace has to do that keeping."),
    ]
    for i, (title, body) in enumerate(people):
        col, row = i % 2, i // 2
        x = 0.5 + col * 6.4
        y = 1.9 + row * 2.35
        rect(slide, x, y, 6.15, 2.15, WHITE, LINE)
        add_text(slide, title, x + 0.3, y + 0.28, 5.5, 0.5, 22, DEEP, font=TITLE_FONT)
        add_text(slide, body, x + 0.3, y + 0.95, 5.5, 0.9, 16, INK)
    footer(slide, 7)


def slide_model(slide):
    bg(slide)
    kicker(slide, "A proposed model  ·  not launched")
    heading(slide, "Subscription, when there is something to charge for.")
    tiers = [
        ("Free", "Collect", "Widget and inbox for one workspace. Enough to stop losing notes."),
        ("Startup", "Decide", "Classification, confirmed themes, the priority score, and requirements."),
        ("Team", "Hand off", "Shared roadmap, more than one teammate, and GitHub once it is connected."),
    ]
    for i, (name, verb, body) in enumerate(tiers):
        x = 0.5 + i * 4.2
        rect(slide, x, 1.95, 3.95, 3.35, DEEP if i == 1 else WHITE, None if i == 1 else LINE)
        title_c = WHITE if i == 1 else DEEP
        body_c = RGBColor(0xE7, 0xF0, 0xEC) if i == 1 else INK
        add_text(slide, name, x + 0.28, 2.15, 3.4, 0.45, 14, GREEN if i != 1 else RGBColor(0xD5, 0xE4, 0xDE), True)
        add_text(slide, verb, x + 0.28, 2.6, 3.4, 0.6, 28, title_c, font=TITLE_FONT)
        add_text(slide, body, x + 0.28, 3.45, 3.4, 1.5, 16, body_c)
    add_text(slide, "No price has been set. Nothing on this slide is revenue, a forecast, or a plan a customer can buy today.",
             0.5, 5.55, 12.3, 0.7, 16, MUTED)
    footer(slide, 8)


def slide_diff(slide):
    bg(slide)
    kicker(slide, "Intended differentiation  ·  not a market claim")
    heading(slide, "What the MVP is built to protect.")
    points = [
        ("One company’s feedback", "A workspace boundary. A non-member does not see another company’s notes."),
        ("Evidence the model cannot invent", "A supporting quote is kept only when it appears in the customer’s text."),
        ("Judgment stays with the team", "People confirm themes, set weights, and leave a factor blank instead of faking a zero."),
        ("The quote survives the handoff", "Requirements and the draft ticket still point at the stored feedback."),
        ("Light enough for the founder", "No process layer beyond the path from note to roadmap card."),
    ]
    for i, (title, body) in enumerate(points):
        y = 1.75 + i * 0.98
        rect(slide, 0.5, y, 12.33, 0.88, WHITE, LINE)
        add_text(slide, title, 0.75, y + 0.14, 4.3, 0.6, 16, GREEN, True)
        add_text(slide, body, 5.15, y + 0.18, 7.4, 0.55, 16, INK)
    footer(slide, 9)


def slide_vision(slide):
    bg(slide)
    kicker(slide, "Vision and next steps")
    heading(slide, "The workspace where the decision gets made.", w=12)
    cols = [
        ("Now", GREEN, [
            "Widget, inbox, and a workspace per company",
            "Local classifier, or OpenAI if a key is set",
            "Themes a person confirms",
            "Score, editable requirements, draft tickets",
            "Roadmap a person moves",
        ]),
        ("Next", RGBColor(0x8A, 0x6A, 0x3B), [
            "Turn on the OpenAI adapter for classification",
            "Connect GitHub so an approved ticket is a real issue",
            "Replace the email simulator with a real inbound provider",
            "Outbound email is still not connected",
        ]),
        ("Later", DEEP, [
            "Richer drafting that still cannot overwrite a quote",
            "The AI workspace today only retrieves stored records",
            "It is labeled as not a live model call",
        ]),
    ]
    for i, (title, color, items) in enumerate(cols):
        x = 0.45 + i * 4.25
        rect(slide, x, 1.8, 4.05, 4.55, WHITE, LINE)
        add_text(slide, title, x + 0.25, 1.98, 3.5, 0.4, 14, color, True)
        add_lines(slide, items, x + 0.25, 2.5, 3.55, 3.5, 15, INK, spacing=10)
    footer(slide, 10)


if __name__ == "__main__":
    build()
