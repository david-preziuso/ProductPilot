import { Component, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { FeedbackItem, OpportunityCard, OpportunityDetail } from '../core/models';
import { errorText, label, when } from '../core/format';

@Component({
  selector: 'app-opportunity-detail',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="page">
      <a routerLink="/opportunities">All opportunities</a>
      @if (error) { <p class="notice">{{ error }}</p> }
      @if (item) {
        <header class="page-head">
          <div>
            <h1>{{ item.title }}</h1>
            <p>Score {{ item.priorityScore ?? 'incomplete' }} · {{ item.distinctCustomers }} distinct customers · {{ item.feedbackCount }} submissions</p>
          </div>
          <a class="btn primary" [routerLink]="['/opportunities', item.id, 'prd']">Open PRD</a>
        </header>
        <div class="grid-2">
          <div class="stack">
            <form class="card stack" [formGroup]="form" (ngSubmit)="save()">
              <label class="field"><span>Title</span><input formControlName="title"></label>
              <label class="field"><span>Problem statement</span><textarea formControlName="problemStatement"></textarea></label>
              <label class="field"><span>Description</span><textarea formControlName="description"></textarea></label>
              <div class="form-grid">
                <label class="field"><span>Urgency 1–5</span><input formControlName="urgency" type="number" min="1" max="5"></label>
                <label class="field"><span>Alignment 1–5</span><input formControlName="strategicAlignment" type="number" min="1" max="5"></label>
                <label class="field"><span>Business impact 1–5</span><input formControlName="businessImpact" type="number" min="1" max="5"></label>
                <label class="field"><span>Effort 1–5</span><input formControlName="effort" type="number" min="1" max="5"></label>
              </div>
              <p class="muted">Leave a factor blank when you do not have evidence. Blank factors are excluded from the score.</p>
              <button class="btn primary" type="submit">Save and rescore</button>
            </form>
            <article class="card">
              <h2>Supporting feedback</h2>
              @for (feedback of item.feedback; track feedback.id) {
                <div class="row" style="margin-top:8px">
                  <a [routerLink]="['/inbox', feedback.id]">{{ feedback.title }}</a>
                  <button class="btn" type="button" (click)="unlink(feedback.id)">Unlink</button>
                </div>
              }
              <form [formGroup]="link" (ngSubmit)="addLink()" class="row" style="margin-top:12px">
                <select formControlName="feedbackId" aria-label="Feedback to link"><option value="">Choose feedback</option>@for (option of options; track option.id) { <option [value]="option.id">{{ option.title }}</option> }</select>
                <button class="btn" type="submit">Link</button>
              </form>
            </article>
            <article class="card">
              <h2>Roadmap history</h2>
              @for (entry of history; track entry.id) {
                <p>{{ label(entry.fromStatus) }} → {{ label(entry.toStatus) }} <span class="muted">{{ entry.note }} · {{ when(entry.createdAt) }}</span></p>
              }
              @if (!history.length) { <p class="muted">No moves recorded yet.</p> }
            </article>
          </div>
          <div class="stack">
            <article class="card">
              <h2>Why this score</h2>
              @for (factor of item.scoreExplanation?.factors || []; track factor.key) {
                <p><strong>{{ factor.label }}</strong> · {{ factor.rawDisplay }}</p>
                <p class="muted">{{ factor.note }} @if (factor.available) { Contribution {{ factor.contribution }}. }</p>
              }
              @for (missing of item.scoreExplanation?.missing || []; track missing) { <p class="pill warn">{{ missing }}</p> }
            </article>
            <form class="card stack" [formGroup]="merge" (ngSubmit)="mergeInto()">
              <h2>Merge into another opportunity</h2>
              <p class="muted">This opportunity is declined and its feedback moves to the target. The merge is explicit.</p>
              <select formControlName="targetId" aria-label="Target opportunity"><option value="">Choose target</option>@for (other of others; track other.id) { <option [value]="other.id">{{ other.title }}</option> }</select>
              <button class="btn danger" type="submit">Merge</button>
            </form>
          </div>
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
    const id = this.route.snapshot.paramMap.get('id') || '';
    this.api.feedback({ size: '50' }).subscribe({ next: (page) => this.options = page.items });
    this.api.opportunities().subscribe({ next: (items) => this.others = items.filter((item) => item.id !== id) });
    this.load(id);
  }

  load(id: string): void {
    this.api.opportunity(id).subscribe({
      next: (item) => {
        this.item = item;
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
            if (card) this.api.roadmapHistory(card.id).subscribe({ next: (history) => this.history = history });
          }
        });
      },
      error: (err) => this.error = errorText(err)
    });
  }

  save(): void {
    if (!this.item) return;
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
      next: (item) => this.item = item,
      error: (err) => this.error = errorText(err)
    });
  }

  addLink(): void {
    if (!this.item || !this.link.value.feedbackId) return;
    this.api.linkFeedback(this.item.id, this.link.getRawValue().feedbackId).subscribe({
      next: (item) => this.item = item,
      error: (err) => this.error = errorText(err)
    });
  }

  unlink(feedbackId: string): void {
    if (!this.item) return;
    this.api.unlinkFeedback(this.item.id, feedbackId).subscribe({
      next: () => this.load(this.item!.id),
      error: (err) => this.error = errorText(err)
    });
  }

  mergeInto(): void {
    if (!this.item || !this.merge.value.targetId) return;
    this.api.mergeOpportunities(this.item.id, this.merge.getRawValue().targetId).subscribe({
      next: (item) => void this.router.navigate(['/opportunities', item.id]),
      error: (err) => this.error = errorText(err)
    });
  }

  private num(value: string): number | null {
    return value ? Number(value) : null;
  }
}
