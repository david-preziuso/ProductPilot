import { Component, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { FeedbackDetail, Member } from '../core/models';
import { actionError, errorText, label, when } from '../core/format';

@Component({
  selector: 'app-feedback-detail',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="page">
      <a routerLink="/inbox">Back to inbox</a>
      @if (error) {
        <div class="notice" role="alert">
          <span>{{ error }}</span>
          @if (!item) { <button class="btn" type="button" (click)="load(recordId)">Try again</button> }
        </div>
      }
      @if (message) { <p class="ok" role="status">{{ message }}</p> }
      @if (loading) { <p class="muted">Loading feedback…</p> }
      @if (item) {
        <header class="page-head">
          <div>
            <h1>{{ item.title }}</h1>
            <p>{{ item.customerName }} · {{ item.customerEmail }} · {{ item.organization || 'No organization' }}</p>
          </div>
          <div class="actions">
            <button class="btn" type="button" (click)="openTicket()" [disabled]="busy">Open support ticket</button>
            <button class="btn" type="button" (click)="createOpportunity()" [disabled]="busy">Create opportunity</button>
          </div>
        </header>
        <div class="grid-2">
          <div class="stack">
            <article class="card">
              <h2>Customer words</h2>
              <p style="margin-top:10px; white-space:pre-wrap">{{ item.body }}</p>
              <p class="muted" style="margin-top:10px">{{ label(item.source) }} · {{ item.productArea || 'Area not specified' }} · {{ when(item.createdAt) }}</p>
            </article>
            <article class="card">
              <div class="row">
                <h2>AI analysis</h2>
                <span class="pill" [class.warn]="item.analysis?.provider === 'DEMO'">{{ item.analysis?.provider === 'DEMO' ? 'Simulated' : 'Live model' }}</span>
              </div>
              @if (item.analysis) {
                <p style="margin-top:10px">{{ item.analysis.summary }}</p>
                <p class="muted">Problem: {{ item.analysis.problem }}</p>
                <p class="muted">Urgency {{ label(item.analysis.urgency) }} · Sentiment {{ label(item.analysis.sentiment) }} · Confidence {{ item.analysis.confidence }}</p>
                @if (item.analysis.supportingText) { <p class="quote">{{ item.analysis.supportingText }}</p> }
                <p class="muted">Labels: {{ item.analysis.labels.join(', ') || 'None' }}</p>
                @if (item.analysis.userCorrected) { <p class="muted">A person corrected this category.</p> }
              }
              <button class="btn" type="button" (click)="reanalyze()" [disabled]="busy">Run analysis again</button>
            </article>
            <article class="card">
              <h2>Similar feedback</h2>
              <p class="muted">Suggestions only. Nothing is merged automatically.</p>
              @if (!item.similar.length) { <p class="empty">No similar records above the threshold.</p> }
              <ul class="list">
                @for (similar of item.similar; track similar.feedbackId) {
                  <li><a [routerLink]="['/inbox', similar.feedbackId]"><strong>{{ similar.title }}</strong><div class="muted">{{ similar.basis }} · {{ similar.score }}</div></a></li>
                }
              </ul>
            </article>
          </div>
          <div class="stack">
            <form class="card stack" [formGroup]="form" (ngSubmit)="save()">
              <h2>Triage</h2>
              <label class="field"><span>Status</span><select formControlName="status">@for (s of statuses; track s) { <option [value]="s">{{ label(s) }}</option> }</select></label>
              <label class="field"><span>Priority</span><select formControlName="priority">@for (s of priorities; track s) { <option [value]="s">{{ label(s) }}</option> }</select></label>
              <label class="field"><span>Category</span><select formControlName="category">@for (s of categories; track s) { <option [value]="s">{{ label(s) }}</option> }</select></label>
              <label class="field"><span>Product area</span>
                <select formControlName="productArea" aria-label="Product area">
                  <option value="">Product Area</option>
                  @for (area of areaOptions; track area) { <option [value]="area">{{ area }}</option> }
                  <option value="__new">New area</option>
                </select>
              </label>
              @if (form.value.productArea === '__new') {
                <label class="field"><span>New area</span><input formControlName="newProductArea"></label>
              }
              <label class="field"><span>Assignee</span>
                <select formControlName="assignedTo"><option value="">Unassigned</option>@for (member of members; track member.userId) { <option [value]="member.userId">{{ member.fullName }}</option> }</select>
              </label>
              <button class="btn primary" type="submit" [disabled]="busy">Save</button>
            </form>
            <article class="card">
              <h2>Support tickets</h2>
              @for (ticket of item.tickets; track ticket.id) {
                <p><a [routerLink]="['/tickets', ticket.id]">{{ ticket.subject }}</a> · {{ label(ticket.status) }}</p>
              }
              @if (!item.tickets.length) { <p class="muted">No ticket is linked. A resolved ticket would still leave this feedback available as product evidence.</p> }
            </article>
            <article class="card">
              <h2>Internal notes</h2>
              <form [formGroup]="note" (ngSubmit)="addNote()">
                <label class="field"><span>Note</span><textarea formControlName="body"></textarea></label>
                <button class="btn" type="submit" [disabled]="busy">Add note</button>
              </form>
              <ul class="list">
                @for (event of item.activity; track event.id) {
                  <li><strong>{{ label(event.action) }}</strong> · {{ event.actor || 'System' }}<div class="muted">{{ event.note }} · {{ when(event.createdAt) }}</div></li>
                }
              </ul>
            </article>
          </div>
        </div>
      }
    </section>
  `
})
export class FeedbackDetailComponent implements OnInit {
  item: FeedbackDetail | null = null;
  members: Member[] = [];
  loading = true;
  busy = false;
  recordId = '';
  error = '';
  message = '';
  label = label;
  when = when;
  statuses = ['NEW', 'TRIAGED', 'IN_PROGRESS', 'WAITING_ON_CUSTOMER', 'RESOLVED', 'CLOSED'];
  categories = ['BUG', 'FEATURE_REQUEST', 'USABILITY', 'SUPPORT_QUESTION', 'IMPROVEMENT', 'OTHER'];
  priorities = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];
  areas: string[] = [];
  form;
  note;

  constructor(private api: ApiService, private route: ActivatedRoute, private router: Router, private fb: FormBuilder) {
    this.form = this.fb.nonNullable.group({ status: 'NEW', priority: 'MEDIUM', category: 'OTHER', productArea: '', newProductArea: '', assignedTo: '', title: '' });
    this.note = this.fb.nonNullable.group({ body: '' });
  }

  get areaOptions(): string[] {
    const current = this.form.getRawValue().productArea;
    if (current && current !== '__new' && !this.areas.includes(current)) {
      return [current, ...this.areas];
    }
    return this.areas;
  }

  ngOnInit(): void {
    this.api.members().subscribe({ next: (members) => this.members = members });
    this.api.areas().subscribe({ next: (areas) => this.areas = areas });
    this.route.paramMap.subscribe((params) => this.load(params.get('id') || ''));
  }

  load(id: string): void {
    this.recordId = id;
    this.loading = true;
    this.api.feedbackDetail(id).subscribe({
      next: (item) => {
        this.item = item;
        this.error = '';
        this.form.patchValue({
          status: item.status, priority: item.priority, category: item.category,
          productArea: item.productArea || '', assignedTo: item.assignedTo || '', title: item.title
        });
        this.loading = false;
      },
      error: (err) => { this.error = errorText(err); this.loading = false; }
    });
  }

  save(): void {
    if (!this.item) return;
    this.busy = true;
    const value = this.form.getRawValue();
    const productArea = value.productArea === '__new' ? value.newProductArea : value.productArea;
    this.api.updateFeedback(this.item.id, {
      status: value.status, priority: value.priority, category: value.category,
      productArea, assignedTo: value.assignedTo || null, title: value.title
    }).subscribe({
      next: (item) => { this.item = item; this.busy = false; this.error = ''; this.message = 'Triage saved.'; },
      error: (err) => { this.error = actionError(err, 'The triage could not be saved. Try again.'); this.message = ''; this.busy = false; }
    });
  }

  addNote(): void {
    if (!this.item || !this.note.value.body) return;
    this.busy = true;
    this.api.noteFeedback(this.item.id, this.note.getRawValue().body).subscribe({
      next: (item) => { this.item = item; this.note.reset({ body: '' }); this.busy = false; },
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }

  reanalyze(): void {
    if (!this.item) return;
    this.busy = true;
    this.api.reanalyze(this.item.id).subscribe({
      next: (item) => { this.item = item; this.busy = false; },
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }

  openTicket(): void {
    if (!this.item) return;
    this.busy = true;
    this.api.openTicket(this.item.title, this.item.id, this.item.priority || 'MEDIUM').subscribe({
      next: (ticket) => void this.router.navigate(['/tickets', ticket.id]),
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }

  createOpportunity(): void {
    if (!this.item) return;
    this.busy = true;
    this.api.createOpportunity({
      title: this.item.title,
      problemStatement: this.item.analysis?.problem || this.item.body,
      description: '',
      feedbackIds: [this.item.id],
      status: 'UNDER_CONSIDERATION'
    }).subscribe({
      next: (opportunity) => void this.router.navigate(['/opportunities', opportunity.id]),
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }
}
