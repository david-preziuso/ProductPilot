import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { EvidenceItem, GeneratedTicket, Prd, PrdContent } from '../core/models';
import { actionError, errorText, joined, label, lines, when } from '../core/format';

@Component({
  selector: 'app-prd',
  imports: [FormsModule, RouterLink],
  template: `
    <section class="page">
      @if (prd) { <a class="back-link" [routerLink]="['/opportunities', prd.opportunityId]">Back to opportunity</a> }
      @if (error) {
        <div class="notice" role="alert">
          <span>{{ error }}</span>
          @if (!prd) { <button class="btn" type="button" (click)="load()">Try again</button> }
        </div>
      }
      @if (message) { <p class="ok" role="status">{{ message }}</p> }
      @if (loading) { <p class="muted">Preparing the requirements document…</p> }
      @if (prd) {
        <header class="page-head">
          <div>
            <h1>{{ prd.title }}</h1>
            <p>Version {{ prd.currentVersion }} · {{ label(prd.status) }} · {{ origin }}</p>
          </div>
          <div class="actions">
            <button class="btn" type="button" (click)="save(null)" [disabled]="busy">Save edit</button>
            <button class="btn" type="button" [class.primary]="prd.status !== 'APPROVED'" (click)="save('APPROVED')" [disabled]="busy">Approve PRD</button>
          </div>
        </header>
        <div class="groups doc">
          <article class="card cluster">
            <h2>Problem</h2>
            <label class="field support-copy"><span>Executive summary</span><textarea [(ngModel)]="summary"></textarea></label>
            <label class="field lead-copy"><span>Customer problem</span><textarea [(ngModel)]="problem"></textarea></label>
            <h3>Verified customer evidence</h3>
            <p class="muted">These quotes come from stored feedback. Saving an edit keeps them.</p>
            @if (evidence.length) {
              <div class="tight">
                @for (item of evidence; track item.feedbackId) {
                  <p class="quote"><a [routerLink]="['/inbox', item.feedbackId]">{{ item.customerName }}</a>: {{ item.quote }}</p>
                }
              </div>
            } @else { <p class="muted">No customer evidence is linked.</p> }
          </article>
          <article class="card cluster">
            <h2>Solution</h2>
            <label class="field support-copy"><span>Proposed solution (suggestion)</span><textarea [(ngModel)]="solution"></textarea></label>
            <label class="field support-copy"><span>Target users</span><textarea [(ngModel)]="users"></textarea></label>
            <label class="field support-copy"><span>Goals, one per line</span><textarea [(ngModel)]="goals"></textarea></label>
            <label class="field support-copy"><span>Non-goals, one per line</span><textarea [(ngModel)]="nonGoals"></textarea></label>
          </article>
          <article class="card cluster">
            <h2>Requirements</h2>
            <label class="field support-copy"><span>Functional requirements, one per line</span><textarea [(ngModel)]="requirements"></textarea></label>
            <label class="field support-copy"><span>Non-functional requirements</span><textarea [(ngModel)]="nfr"></textarea></label>
            <label class="field support-copy"><span>User story</span><textarea [(ngModel)]="story"></textarea></label>
            <label class="field support-copy"><span>Acceptance criteria</span><textarea [(ngModel)]="acceptance"></textarea></label>
            <label class="field support-copy"><span>Dependencies</span><textarea [(ngModel)]="dependencies"></textarea></label>
            <label class="field support-copy"><span>Success metrics</span><textarea [(ngModel)]="metrics"></textarea></label>
          </article>
          <article class="card cluster">
            <h2>Risks</h2>
            <label class="field support-copy"><span>Risks</span><textarea [(ngModel)]="risks"></textarea></label>
            <label class="field support-copy"><span>Open questions</span><textarea [(ngModel)]="questions"></textarea></label>
            @if (missing.length) {
              <h3>Missing information</h3>
              <div class="tight">
                @for (item of missing; track item) { <p>{{ item }}</p> }
              </div>
            }
          </article>
          <article class="card cluster">
            <h2>Engineering tickets</h2>
            <p class="muted">Saving an edit creates a new draft. Approve that version and draft new tickets before publishing.</p>
            <button class="btn" type="button" (click)="draftTickets()" [disabled]="busy || prd.status !== 'APPROVED'">Draft tickets from this PRD</button>
            @for (ticket of tickets; track ticket.id) {
              <div class="ticket cluster">
                <label class="field"><span>Title</span><input [(ngModel)]="ticket.title"></label>
                <label class="field"><span>Description</span><textarea [(ngModel)]="ticket.description"></textarea></label>
                <label class="field"><span>Acceptance criteria</span><textarea [(ngModel)]="ticket.acceptanceCriteria"></textarea></label>
                <label class="field"><span>Test cases</span><textarea [(ngModel)]="ticket.testCases"></textarea></label>
                <p class="muted">{{ label(ticket.status) }} @if (ticket.demoIssue) { · simulated issue }</p>
                @if (ticket.externalIssueUrl || ticket.githubIssueUrl) {
                  <a [href]="ticket.externalIssueUrl || ticket.githubIssueUrl" target="_blank" rel="noreferrer">
                    {{ ticket.issueTracker === 'JIRA' ? 'Jira' : 'GitHub' }} {{ ticket.externalIssueKey || ticket.githubIssueUrl }}
                  </a>
                }
                @if (ticket.status !== 'PUBLISHED') {
                  @if (ticket.prdVersion !== prd.currentVersion || prd.status !== 'APPROVED') {
                    <p class="muted">Outdated draft · Approve the latest PRD and draft a new ticket.</p>
                  } @else {
                    <div class="actions">
                      <button class="btn" type="button" (click)="saveTicket(ticket)" [disabled]="busy">Save ticket</button>
                      <label><input type="checkbox" [(ngModel)]="approvals[ticket.id]"> I approve creating this issue</label>
                      <button class="btn" type="button" [class.primary]="ticket.id === nextTicketId" (click)="publish(ticket)" [disabled]="busy || !approvals[ticket.id]">Create issue</button>
                    </div>
                  }
                }
              </div>
            }
          </article>
          <article class="card cluster">
            <h2>Version history</h2>
            <div class="tight">
              @for (version of prd.versions; track version.id) {
                <p>v{{ version.versionNumber }} · {{ version.changeSummary }} <span class="muted">{{ when(version.createdAt) }}</span></p>
              }
            </div>
          </article>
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
  message = '';
  when = when;
  label = label;

  get nextTicketId(): string | null {
    return this.tickets.find((ticket) => ticket.status !== 'PUBLISHED' && ticket.prdVersion === this.prd?.currentVersion)?.id ?? null;
  }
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

  private opportunityId = '';

  ngOnInit(): void {
    this.opportunityId = this.route.snapshot.paramMap.get('id') || '';
    this.load();
  }

  load(): void {
    this.loading = true;
    this.api.generatePrd(this.opportunityId).subscribe({
      next: (prd) => { this.bind(prd); this.error = ''; this.loading = false; this.loadTickets(); },
      error: (err) => { this.error = errorText(err); this.loading = false; }
    });
  }

  save(status: string | null): void {
    if (!this.prd || this.busy) return;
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
      next: (prd) => { this.bind(prd); this.busy = false; this.error = ''; this.message = status === 'APPROVED' ? 'PRD approved.' : 'Edit saved.'; },
      error: (err) => { this.error = actionError(err, status === 'APPROVED' ? 'The PRD could not be approved. Try again.' : 'The edit could not be saved. Try again.'); this.message = ''; this.busy = false; }
    });
  }

  draftTickets(): void {
    if (!this.prd || this.busy) return;
    this.busy = true;
    this.api.generateTickets(this.prd.id).subscribe({
      next: () => { this.loadTickets(); this.busy = false; },
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }

  saveTicket(ticket: GeneratedTicket): void {
    if (this.busy) return;
    this.busy = true;
    this.api.updateTicket(ticket.id, {
      title: ticket.title, description: ticket.description, requirements: ticket.requirements,
      acceptanceCriteria: ticket.acceptanceCriteria, dependencies: ticket.dependencies, testCases: ticket.testCases
    }).subscribe({
      next: (saved) => { this.replace(saved); this.busy = false; this.error = ''; this.message = 'Ticket draft saved.'; },
      error: (err) => { this.busy = false; this.error = actionError(err, 'The ticket draft could not be saved. Try again.'); this.message = ''; }
    });
  }

  publish(ticket: GeneratedTicket): void {
    if (!this.approvals[ticket.id] || this.busy) return;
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
    this.approvals = {};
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
    const origins: Record<string, string> = {
      template: 'Template suggestion', human: 'Edited by a person', assistant: 'Edited by an MCP assistant'
    };
    this.origin = origins[content.solutionOrigin || ''] || 'Earlier version · source unverified';
  }

  private replace(ticket: GeneratedTicket): void {
    this.tickets = this.tickets.map((item) => item.id === ticket.id ? ticket : item);
  }
}
