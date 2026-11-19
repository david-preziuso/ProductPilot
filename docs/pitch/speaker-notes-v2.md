# ProductPilot pitch deck v2 — speaker notes

Say these out loud. Prices on the pricing slide are hypotheses. Do not add customer counts, revenue, market size, or a fundraising ask.

## Slide 1 — ProductPilot

Open on the product. Read the tagline, then point at the dashboard. Northstar Analytics is a fictional workspace with synthetic feedback. The counts on screen are from that demo. This is a side-project MVP. There is no revenue, no funding round, and no customer count to claim.

## Slide 2 — The problem

Make the pain concrete before you talk about tools. A customer describes a job: download the monthly reports once, not one file at a time. The same job shows up on the site, in email, and in a support thread, worded differently each time. By the time engineering has a ticket, the sentence has been shortened to a verb like export. The examples are the shape of the Northstar demo, not quotes from interviews, and not traction.

## Slide 3 — Fragmented workflow

Do not name products and do not claim any tool is unable to store a note. Describe what happens to the sentence when a small team pastes it from one place to the next. Each handoff is reasonable. The original wording is what fails to survive. The opening is one path where the quote and the ticket stay together, not a replacement for a suite.

## Slide 4 — The solution

Three jobs, not seven features. Collect is the widget and the inbox, one workspace per company. Understand is a suggestion of type and urgency, a group only after a person confirms it, and a score computed from customers, frequency, and judgments the team enters. Blank factors are excluded. Execute is an editable requirements document that keeps the verified quotes, a draft ticket after a person approves it, and a roadmap card that moves only when someone drags it. In this demo the classifier is local unless an OpenAI key is set.

## Slide 5 — How it works

Trace one problem: customers want to export several reports at once. Walk the seven boxes left to right. Nothing in the chain moves the roadmap by itself. A person confirms the theme, can change the score inputs, edits the requirements, and approves the ticket. In this demo, approving a ticket stores a simulated GitHub URL.

## Slide 6 — Demonstration — the scored problem

This is a screenshot of the running Northstar demo, not a mockup. Point at Bulk report export: score 83.19, 7 customers, 8 notes, status Planned. The inputs are 7 distinct customers, 8 submissions, urgency 4, alignment 5, effort 3. Business impact was left blank and excluded, not treated as zero. Say the banner: classification and similarity are simulated in this demo. The list is the Understand step. The next slide is the sentence still attached.

## Slide 7 — Demonstration — the quotes

Stay on the same export problem. Read one quote out loud, Maya Chen or Owen Brooks, and say it is kept only because those words appear in the stored note. Editing the document does not replace the quotes. The box underneath is labeled a suggestion, not a customer specification. A draft engineering ticket is created only after a person approves the document. In this demo the GitHub link is simulated.

## Slide 8 — Who it is for

One profile. Early-stage B2B SaaS, a founder and a small team, no product-operations role. They feel every note themselves and will not run a process built for a larger product org. This is the intended first user, not a measured market. Do not imply interviews, a customer count, or signed teams.

## Slide 9 — Pricing hypothesis

Say hypothesis before you say a number. Free, $49, and $149 are placeholders so a conversation has something to react to. They have not been tested. They are not revenue, not a forecast, and not a plan a customer can buy. The split follows the product: collect without the judgment tools, then Understand, then a team sharing the roadmap. GitHub on the Team line is once it is connected. It is not connected in this demo.

## Slide 10 — Differentiation

The point of the product is that the customer’s words are still there when engineering starts. A quote is kept only when it is a substring of the stored note. Saving an edit does not overwrite that evidence. The draft ticket still points at the stored feedback. People confirm the group, the score inputs, and the ticket. The software does not make those moves. Frame this as how the MVP is built, not as a proven advantage over other products.

## Slide 11 — Vision and next steps

Close on the workspace, not on a raise. Read the vision sentence, then separate the columns. Now is what runs today, including the local classifier. OpenAI classification already works if a key is set. It is not the default of this demo. Next is turning on adapters that exist in the code but are not the demo default: a live model key, GitHub credentials, and a real inbound email provider. Outbound email is not connected. Later stays human-approved. The AI workspace today only retrieves stored records and is labeled as not a live model call, even if an OpenAI key is present.
