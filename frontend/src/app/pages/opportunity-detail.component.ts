import { Component, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { FeedbackItem, OpportunityCard, OpportunityDetail } from '../core/models';
import { actionError, errorText, label, when } from '../core/format';

@Component({
  selector: 'app-opportunity-detail',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="page">
      <a class="back-link" routerLink="/opportunities">All opportunities</a>
      @if (error) {
        <div class="notice" role="alert">
          <span>{{ error }}</span>
          @if (!item) { <button class="btn" type="button" (click)="load(recordId)">Try again</button> }
        </div>
      }
      @if (message) { <p class="ok" role="status">{{ message }}</p> }
      @if (item) {
        <header class="page-head">
          <div>
            <h1>{{ item.title }}</h1>
            <p>Score {{ item.priorityScore ?? 'incomplete' }} · {{ item.distinctCustomers }} distinct customers · {{ item.feedbackCount }} submissions</p>
          </div>
          <a class="btn" [routerLink]="['/opportunities', item.id, 'prd']">Open PRD</a>
        </header>
        <div class="groups">
          <div class="cluster">
            <div class="split">
              <form class="card stack" [formGroup]="form" (ngSubmit)="save()">
                <label class="field lead-copy"><span>Problem statement</span><textarea formControlName="problemStatement"></textarea></label>
                <label class="field"><span>Title</span><input formControlName="title"></label>
                <label class="field support-copy"><span>Description</span><textarea formControlName="description"></textarea></label>
                <div class="form-grid">
                  <label class="field"><span>Urgency 1–5</span><input formControlName="urgency" type="number" min="1" max="5"></label>
                  <label class="field"><span>Alignment 1–5</span><input formControlName="strategicAlignment" type="number" min="1" max="5"></label>
                  <label class="field"><span>Business impact 1–5</span><input formControlName="businessImpact" type="number" min="1" max="5"></label>
                  <label class="field"><span>Effort 1–5</span><input formControlName="effort" type="number" min="1" max="5"></label>
                </div>
                <p class="muted">Leave a factor blank when you do not have evidence. Blank factors are excluded from the score.</p>
                <button class="btn primary" type="submit" [disabled]="busy">Save and rescore</button>
              </form>
              <article class="card cluster">
                <h2>Why this score</h2>
                <div class="tight">
                  @for (factor of item.scoreExplanation?.factors || []; track factor.key) {
                    <div>
                      <p><strong>{{ factor.label }}</strong> · {{ factor.rawDisplay }}</p>
                      <p class="muted">{{ factor.note }} @if (factor.available) { Contribution {{ factor.contribution }}. }</p>
                    </div>
                  }
                  @for (missing of item.scoreExplanation?.missing || []; track missing) { <p class="pill warn">{{ missing }}</p> }
                </div>
              </article>
            </div>
            <article class="card cluster">
              <h2>Supporting feedback</h2>
              <div class="tight">
                @for (feedback of item.feedback; track feedback.id) {
                  <div class="evidence-row">
                    <a [routerLink]="['/inbox', feedback.id]">{{ feedback.title }}</a>
                    <span class="muted">{{ label(feedback.category) }}</span>
                    <button class="btn" type="button" (click)="unlink(feedback.id)">Unlink</button>
                  </div>
                }
                @if (!item.feedback.length) { <p class="muted">No submissions linked yet.</p> }
              </div>
              <form [formGroup]="link" (ngSubmit)="addLink()" class="link-row">
                <select formControlName="feedbackId" aria-label="Feedback to link"><option value="">Choose feedback</option>@for (option of options; track option.id) { <option [value]="option.id">{{ option.title }}</option> }</select>
                <button class="btn" type="submit" [disabled]="busy">Link</button>
              </form>
            </article>
          </div>
          <form class="card stack" [formGroup]="merge" (ngSubmit)="mergeInto()">
            <h2>Merge into another opportunity</h2>
            <p class="muted">Merging declines this opportunity and moves its feedback to the chosen target.</p>
            <select formControlName="targetId" aria-label="Target opportunity"><option value="">Choose target</option>@for (other of others; track other.id) { <option [value]="other.id">{{ other.title }}</option> }</select>
            <button class="btn danger" type="submit" [disabled]="busy">Merge</button>
          </form>
          @if (hasRoadmap) {
            <article class="card cluster">
              <h2>Roadmap history</h2>
              <div class="tight">
                @for (entry of history; track entry.id) {
                  <p>{{ label(entry.fromStatus) }} → {{ label(entry.toStatus) }} <span class="muted">{{ entry.note }} · {{ when(entry.createdAt) }}</span></p>
                }
                @if (!history.length) { <p class="muted">No moves recorded yet.</p> }
              </div>
            </article>
          }
        </div>
      }
    </section>
  `
})
export class OpportunityDetailComponent implements OnInit {
  item: OpportunityDetail | null = null;
  options: FeedbackItem[] = [];
  others: OpportunityCard[] = [];
  history: { id: string; fromStatus: string; toStatus: string; note: string; createdAt: string }[] = [];
  error = '';
  message = '';
  hasRoadmap = false;
  busy = false;
  recordId = '';
  label = label;
  when = when;
  form;
  link;
  merge;

  constructor(private api: ApiService, private route: ActivatedRoute, private router: Router, private fb: FormBuilder) {
    this.form = this.fb.nonNullable.group({
      title: '', problemStatement: '', description: '', urgency: '', strategicAlignment: '', businessImpact: '', effort: ''
    });
    this.link = this.fb.nonNullable.group({ feedbackId: '' });
    this.merge = this.fb.nonNullable.group({ targetId: '' });
  }

  ngOnInit(): void {
    this.recordId = this.route.snapshot.paramMap.get('id') || '';
    this.api.feedback({ size: '50' }).subscribe({ next: (page) => this.options = page.items });
    this.api.opportunities().subscribe({ next: (items) => this.others = items.filter((item) => item.id !== this.recordId) });
    this.load(this.recordId);
  }

  load(id: string): void {
    this.api.opportunity(id).subscribe({
      next: (item) => {
        this.item = item;
        this.error = '';
        this.form.patchValue({
          title: item.title,
          problemStatement: item.problemStatement,
          description: item.description || '',
          urgency: item.urgency?.toString() || '',
          strategicAlignment: item.strategicAlignment?.toString() || '',
          businessImpact: item.businessImpact?.toString() || '',
          effort: item.effort?.toString() || ''
        });
        this.api.roadmap().subscribe({
          next: (cards) => {
            const card = cards.find((entry) => entry.opportunityId === item.id);
            this.hasRoadmap = !!card;
            this.history = [];
            if (card) this.api.roadmapHistory(card.id).subscribe({ next: (history) => this.history = history });
          }
        });
      },
      error: (err) => this.error = errorText(err)
    });
  }

  save(): void {
    if (!this.item || this.busy) return;
    this.busy = true;
    const value = this.form.getRawValue();
    this.api.updateOpportunity(this.item.id, {
      title: value.title,
      problemStatement: value.problemStatement,
      description: value.description,
      urgency: this.num(value.urgency),
      strategicAlignment: this.num(value.strategicAlignment),
      businessImpact: this.num(value.businessImpact),
      effort: this.num(value.effort)
    }).subscribe({
      next: (item) => { this.item = item; this.busy = false; this.error = ''; this.message = 'Score saved.'; },
      error: (err) => { this.busy = false; this.error = actionError(err, 'The score could not be saved. Try again.'); this.message = ''; }
    });
  }

  addLink(): void {
    if (!this.item || !this.link.value.feedbackId || this.busy) return;
    this.busy = true;
    this.api.linkFeedback(this.item.id, this.link.getRawValue().feedbackId).subscribe({
      next: (item) => { this.item = item; this.busy = false; },
      error: (err) => { this.busy = false; this.error = errorText(err); }
    });
  }

  unlink(feedbackId: string): void {
    if (!this.item) return;
    const note = this.item.feedback.find((entry) => entry.id === feedbackId);
    if (!window.confirm(`Unlink ${note?.title || 'this submission'}? The note stays in the inbox.`)) return;
    this.api.unlinkFeedback(this.item.id, feedbackId).subscribe({
      next: () => this.load(this.item!.id),
      error: (err) => this.error = errorText(err)
    });
  }

  mergeInto(): void {
    if (!this.item || !this.merge.value.targetId) return;
    const targetId = this.merge.getRawValue().targetId;
    const target = this.others.find((entry) => entry.id === targetId);
    if (!window.confirm(`Merge into ${target?.title || 'the selected opportunity'}? This opportunity will be declined and its feedback will move.`)) return;
    if (this.busy) return;
    this.busy = true;
    this.api.mergeOpportunities(this.item.id, targetId).subscribe({
      next: (item) => void this.router.navigate(['/opportunities', item.id]),
      error: (err) => { this.busy = false; this.error = errorText(err); }
    });
  }

  private num(value: string): number | null {
    return value ? Number(value) : null;
  }
}
