# Regenerating the portfolio walkthrough

The v2 case study is `walkthrough-v2.html`. The original `ProductPilot_Portfolio_Walkthrough.pdf` is left unchanged.

## Screenshots

Start Postgres, the API on port 8088, and Angular on port 4200. Then:

```bash
cd scripts
npm install
npx playwright install chromium
npm run capture
```

`scripts/capture-portfolio-screenshots.ts` signs in to the Northstar demo, saves lossless PNGs at 1440×900 with a device scale of 2, and writes them to `docs/screenshots/portfolio/`. It types into the widget and does not submit. It does not approve or publish a ticket.

`PP_BASE_URL`, `PP_EMAIL`, `PP_PASSWORD`, `PP_OUT`, `PP_WIDTH`, `PP_HEIGHT`, and `PP_SCALE` override the defaults.

## PDF

```bash
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" \
  --headless --disable-gpu --no-pdf-header-footer \
  --print-to-pdf=docs/portfolio/ProductPilot_Portfolio_Walkthrough_v2.pdf \
  "file://$PWD/docs/portfolio/walkthrough-v2.html"
```

Run that from the repository root so the file URL matches. Text stays selectable. The architecture diagram is the SVG at `docs/portfolio/architecture-v2.svg`. `architecture-v2.mmd` is the same flow in Mermaid.

## Word

Chrome can snapshot the diagram for the Word file:

```bash
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" \
  --headless --disable-gpu --screenshot=docs/portfolio/architecture-v2.png \
  --window-size=1400,980 \
  "file://$PWD/docs/portfolio/architecture-v2.svg"
python3 docs/portfolio/build_docx_v2.py
```

`build_docx_v2.py` reads `walkthrough-v2.html` and scales each PNG so a tall crop does not fill the page.

## Final layout

`walkthrough-final.html` is the tighter 12-page layout. It reuses the same PNGs. Print it the same way, with the output name `ProductPilot_Portfolio_Walkthrough_Final.pdf`, then run `python3 docs/portfolio/build_docx_final.py`.

`PP_ONLY_SUBMISSION=1 npm run capture` submits one unrelated note from Nora Pell and saves the confirmation and inbox row. It does not change the Bulk report export score. A second run within 15 minutes is treated as a duplicate and would replace the confirmation text, so set `PP_SKIP_WIDGET=1` to refresh only the inbox row. `PP_ONLY_INSIGHTS=1` saves a full-height insights capture. `PP_ONLY_ROADMAP=1` and `PP_ONLY_PRD=1` refresh the roadmap and the requirement fields. The final document uses the current `05-insights.png`. The roadmap shot is 2100×1080 so six columns fit; the other signed-in shots are 1440×900.
