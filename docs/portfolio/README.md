# ProductPilot portfolio walkthrough

This folder is the source for the product case study. The original 11-page demo PDF is left unchanged.

## Files

- `walkthrough.html` is the editable document.
- `ProductPilot_Portfolio_Walkthrough.pdf` is the print of that HTML.
- `ProductPilot_Portfolio_Walkthrough.docx` is the Word version.
- `architecture.mmd` is the diagram source.
- `architecture.svg` is the diagram embedded in the HTML.
- `shots/` holds the screenshots taken from the existing walkthrough PDF. They are real product screens, not redrawn mockups.

## Regenerate the PDF

From this directory, with Google Chrome installed:

```bash
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" \
  --headless --disable-gpu --no-pdf-header-footer \
  --print-to-pdf="ProductPilot_Portfolio_Walkthrough.pdf" \
  "file://$PWD/walkthrough.html"
```

Open the PDF and check that each screenshot stays with its caption and that the architecture diagram is on one page.

## Regenerate the Word document

Render the diagram to a PNG, then build the document. `python-docx` is required.

```bash
python3 -m pip install python-docx
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" \
  --headless --disable-gpu --window-size=1400,900 \
  --screenshot="architecture.png" \
  "file://$PWD/architecture.svg"
python3 build_docx.py
```

The Word file follows the same order and wording as the HTML. The PDF is the designed layout.

## What the document is allowed to claim

The scoring explanation matches `PriorityScorer` with the default weights and the Bulk report export inputs shown in the opportunities screenshot: 7 customers, 8 submissions, urgency 4, alignment 5, effort 3, and business impact left blank. That calculation is 83.19.

Classification in the Northstar demo uses the local classifier. GitHub issue creation is simulated unless credentials are configured. Email inbound runs through the local simulator, and a saved reply is not sent. Those limits are in the closing section.
