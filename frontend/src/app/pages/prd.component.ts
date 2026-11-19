import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { EvidenceItem, GeneratedTicket, Prd, PrdContent } from '../core/models';
import { errorText, joined, lines, when } from '../core/format';

@Component({
  selector: 'app-prd',
  imports: [FormsModule, RouterLink],
  template: `
    <section class="page">
      @if (prd) { <a [routerLink]="['/opportunities', prd.opportunityId]">Back to opportunity</a> }
      @if (error) { <p class="notice">{{ error }}</p> }
      @if (loading) { <p class="muted">Preparing the requirements document…</p> }
      @if (prd) {
        <header class="page-head">
          <div>
            <h1>{{ prd.title }}</h1>
            <p>Version {{ prd.currentVersion }} · {{ prd.status }} · {{ origin }}</p>
          </div>
          <div class="actions">
            <button class="btn" type="button" (click)="save(null)" [disabled]="busy">Save edit</button>
            <button class="btn primary" type="button" (click)="save('APPROVED')" [disabled]="busy">Approve PRD</button>
          </div>
        </header>
        <div class="grid-2">
          <div class="stack">
            <label class="field card"><span>Executive summary</span><textarea [(ngModel)]="summary"></textarea></label>
            <label class="field card"><span>Customer problem</span><textarea [(ngModel)]="problem"></textarea></label>
            <article class="card">
              <h2>Verified customer evidence</h2>
              <p class="muted">These quotes come from stored feedback. Saving an edit keeps them.</p>
              @for (item of evidence; track item.feedbackId) {
                <p class="quote"><a [routerLink]="['/inbox', item.feedbackId]">{{ item.customerName }}</a>: {{ item.quote }}</p>
              }
              @if (!evidence.length) { <p class="muted">No customer evidence is linked.</p> }
            </article>
            <label class="field card"><span>Proposed solution (suggestion)</span><textarea [(ngModel)]="solution"></textarea></label>
            <label class="field card"><span>Target users</span><textarea [(ngModel)]="users"></textarea></label>
            <label class="field card"><span>Goals, one per line</span><textarea [(ngModel)]="goals"></textarea></label>
            <label class="field card"><span>Non-goals, one per line</span><textarea [(ngModel)]="nonGoals"></textarea></label>
            <label class="field card"><span>Functional requirements, one per line</span><textarea [(ngModel)]="requirements"></textarea></label>
            <label class="field card"><span>Non-functional requirements</span><textarea [(ngModel)]="nfr"></textarea></label>
            <label class="field card"><span>User story</span><textarea [(ngModel)]="story"></textarea></label>
            <label class="field card"><span>Acceptance criteria</span><textarea [(ngModel)]="acceptance"></textarea></label>
            <label class="field card"><span>Dependencies</span><textarea [(ngModel)]="dependencies"></textarea></label>
            <label class="field card"><span>Risks</span><textarea [(ngModel)]="risks"></textarea></label>
            <label class="field card"><span>Open questions</span><textarea [(ngModel)]="questions"></textarea></label>
            <label class="field card"><span>Success metrics</span><textarea [(ngModel)]="metrics"></textarea></label>
            @if (missing.length) {
              <article class="card"><h2>Missing information</h2>@for (item of missing; track item) { <p>{{ item }}</p> }</article>
            }
          </div>
          <div class="stack">
            <article class="card">
              <h2>Version history</h2>
              @for (version of prd.versions; track version.id) {
                <p>v{{ version.versionNumber }} · {{ version.changeSummary }} <span class="muted">{{ when(version.createdAt) }}</span></p>
              }
            </article>
            <article class="card stack">
              <h2>Engineering tickets</h2>
              <p class="muted">Tickets are drafts until you approve a GitHub issue. Demo mode stores a simulated issue URL.</p>
              <button class="btn" type="button" (click)="draftTickets()" [disabled]="busy">Draft tickets from this PRD</button>
              @for (ticket of tickets; track ticket.id) {
                <div class="stack">
                  <label class="field"><span>Title</span><input [(ngModel)]="ticket.title"></label>
                  <label class="field"><span>Description</span><textarea [(ngModel)]="ticket.description"></textarea></label>
                  <label class="field"><span>Acceptance criteria</span><textarea [(ngModel)]="ticket.acceptanceCriteria"></textarea></label>
                  <label class="field"><span>Test cases</span><textarea [(ngModel)]="ticket.testCases"></textarea></label>
                  <p class="muted">{{ ticket.status }} @if (ticket.demoIssue) { · simulated issue }</p>
                  @if (ticket.githubIssueUrl) { <a [href]="ticket.githubIssueUrl" target="_blank" rel="noreferrer">{{ ticket.githubIssueUrl }}</a> }
                  <div class="actions">
                    <button class="btn" type="button" (click)="saveTicket(ticket)">Save ticket</button>
                    @if (ticket.status !== 'PUBLISHED') {
                      <label><input type="checkbox" [(ngModel)]="approvals[ticket.id]"> I approve creating this issue</label>
                      <button class="btn primary" type="button" (click)="publish(ticket)" [disabled]="!approvals[ticket.id]">Create issue</button>
                    }
                  </div>
                </div>
              }
            </article>
          </div>
        </div>
      }
    </section>
  `
})
export class PrdComponent implements OnInit {
  prd: Prd | null = null;
  tickets: GeneratedTicket[] = [];
  approvals: Record<string, boolean> = {};
  loading = true;
  busy = false;
  error = '';
  when = when;
  summary = '';
  problem = '';
  solution = '';
  users = '';
  goals = '';
  nonGoals = '';
  requirements = '';
  nfr = '';
  story = '';
  acceptance = '';
  dependencies = '';
  risks = '';
  questions = '';
  metrics = '';
  evidence: EvidenceItem[] = [];
  missing: string[] = [];
  origin = '';

  constructor(private api: ApiService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id') || '';
    this.api.generatePrd(id).subscribe({
      next: (prd) => { this.bind(prd); this.loading = false; this.loadTickets(); },
      error: (err) => { this.error = errorText(err); this.loading = false; }
    });
  }

  save(status: string | null): void {
    if (!this.prd) return;
    this.busy = true;
    const content: PrdContent = {
      ...this.prd.content,
      executiveSummary: this.summary,
      customerProblem: this.problem,
      proposedSolution: this.solution,
      solutionOrigin: this.prd.content.solutionOrigin,
      targetUsers: this.users,
      goals: lines(this.goals),
      nonGoals: lines(this.nonGoals),
      functionalRequirements: lines(this.requirements).map((text, index) => ({ id: `FR-${index + 1}`, text, origin: 'edited' })),
      nonFunctionalRequirements: lines(this.nfr),
      userStories: [{ story: this.story, acceptanceCriteria: lines(this.acceptance), origin: 'edited' }],
      dependencies: lines(this.dependencies),
      risks: lines(this.risks),
      openQuestions: lines(this.questions),
      successMetrics: lines(this.metrics),
      evidence: this.evidence,
      missingInformation: this.missing
    };
    this.api.savePrd(this.prd.id, content, status === 'APPROVED' ? 'Approved by a product manager' : 'Edited by a person', status).subscribe({
      next: (prd) => { this.bind(prd); this.busy = false; },
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }

  draftTickets(): void {
    if (!this.prd) return;
    this.busy = true;
    this.api.generateTickets(this.prd.id).subscribe({
      next: (tickets) => { this.tickets = tickets; this.busy = false; },
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }

  saveTicket(ticket: GeneratedTicket): void {
    this.api.updateTicket(ticket.id, {
      title: ticket.title, description: ticket.description, requirements: ticket.requirements,
      acceptanceCriteria: ticket.acceptanceCriteria, dependencies: ticket.dependencies, testCases: ticket.testCases
    }).subscribe({
      next: (saved) => this.replace(saved),
      error: (err) => this.error = errorText(err)
    });
  }

  publish(ticket: GeneratedTicket): void {
    if (!this.approvals[ticket.id]) return;
    this.busy = true;
    this.api.publishTicket(ticket.id, true).subscribe({
      next: (saved) => { this.replace(saved); this.busy = false; },
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }

  private loadTickets(): void {
    if (!this.prd) return;
    this.api.tickets(this.prd.id).subscribe({ next: (tickets) => this.tickets = tickets });
  }

  private bind(prd: Prd): void {
    this.prd = prd;
    const content = prd.content || {};
    this.summary = content.executiveSummary || '';
    this.problem = content.customerProblem || '';
    this.solution = content.proposedSolution || '';
    this.users = content.targetUsers || '';
    this.goals = joined(content.goals);
    this.nonGoals = joined(content.nonGoals);
    this.requirements = (content.functionalRequirements || []).map((item) => item.text || '').join('\n');
    this.nfr = joined(content.nonFunctionalRequirements);
    const story = content.userStories?.[0];
    this.story = story?.story || '';
    this.acceptance = joined(story?.acceptanceCriteria);
    this.dependencies = joined(content.dependencies);
    this.risks = joined(content.risks);
    this.questions = joined(content.openQuestions);
    this.metrics = joined(content.successMetrics);
    this.evidence = content.evidence || [];
    this.missing = content.missingInformation || [];
    this.origin = content.solutionOrigin === 'demo-suggestion' ? 'Solution text is a demo suggestion, not a customer quote.' : 'Solution text is a model suggestion. Quotes stay verified.';
  }

  private replace(ticket: GeneratedTicket): void {
    this.tickets = this.tickets.map((item) => item.id === ticket.id ? ticket : item);
  }
}
