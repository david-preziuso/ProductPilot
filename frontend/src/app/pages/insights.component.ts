import { Component, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { Insights, ThemeCard } from '../core/models';
import { errorText, label } from '../core/format';

@Component({
  selector: 'app-insights',
  imports: [ReactiveFormsModule],
  template: `
    <section class="page">
      <header class="page-head">
        <div>
          <h1>Insights</h1>
          <p>Themes and counts are calculated from persisted feedback. Similar text is grouped only after a person confirms it.</p>
        </div>
        <button class="btn" type="button" (click)="refresh()" [disabled]="busy">Refresh similarity suggestions</button>
      </header>
      <form class="filters" [formGroup]="filters" (ngSubmit)="load()">
        <select formControlName="productArea" aria-label="Product area"><option value="">Product Area</option>@for (area of areas; track area) { <option [value]="area">{{ area }}</option> }</select>
        <input formControlName="from" type="date" aria-label="From">
        <input formControlName="to" type="date" aria-label="To">
        <select formControlName="category" aria-label="Type"><option value="">Type</option>@for (s of categories; track s) { <option [value]="s">{{ label(s) }}</option> }</select>
        <select formControlName="priority" aria-label="Priority"><option value="">Priority</option>@for (s of priorities; track s) { <option [value]="s">{{ label(s) }}</option> }</select>
        <button class="btn" type="submit">Apply</button>
      </form>
      @if (error) { <p class="notice">{{ error }}</p> }
      @if (data) {
        <div class="metrics">
          <article class="metric"><span>Feedback</span><strong>{{ data.totalFeedback }}</strong></article>
          <article class="metric"><span>Distinct customers</span><strong>{{ data.distinctCustomers }}</strong></article>
          <article class="metric"><span>High priority open</span><strong>{{ data.highPriorityOpen }}</strong></article>
          <article class="metric"><span>Open tickets</span><strong>{{ data.openTickets }}</strong></article>
        </div>
        <div class="grid-2">
          <article class="card">
            <h2>Most common complaints</h2>
            @for (item of data.topComplaints; track item.label) { <div class="bar-row"><span>{{ item.label }}</span><i><b [style.width.%]="share(item.count, data.topComplaints)"></b></i><span>{{ item.count }}</span></div> }
            @if (!data.topComplaints.length) { <p class="empty">No complaint themes in this filter.</p> }
          </article>
          <article class="card">
            <h2>Most requested features</h2>
            @for (item of data.topFeatures; track item.label) { <div class="bar-row"><span>{{ item.label }}</span><i><b [style.width.%]="share(item.count, data.topFeatures)"></b></i><span>{{ item.distinctCustomers }}</span></div> }
            @if (!data.topFeatures.length) { <p class="empty">No feature themes in this filter.</p> }
          </article>
        </div>
        <article class="card" style="margin-top:14px">
          <h2>Feedback themes</h2>
          @for (theme of themes; track theme.id) {
            <div class="row" style="margin-top:12px">
              <div>
                <strong>{{ theme.title }}</strong>
                <div class="muted">{{ theme.summary }}</div>
                <div class="muted">{{ theme.feedbackCount }} submissions · {{ theme.distinctCustomers }} distinct customers</div>
              </div>
              <div class="actions">
                <span class="pill" [class.suggested]="theme.status === 'SUGGESTED'" [class.feature]="theme.status === 'CONFIRMED'">{{ label(theme.status) }}</span>
                @if (theme.status !== 'CONFIRMED') { <button class="btn" type="button" (click)="confirm(theme)">Confirm group</button> }
              </div>
            </div>
          }
          @if (!themes.length) { <p class="empty">No themes yet. Refresh suggestions after feedback arrives.</p> }
        </article>
      }
    </section>
  `
})
export class InsightsComponent implements OnInit {
  data: Insights | null = null;
  themes: ThemeCard[] = [];
  error = '';
  busy = false;
  label = label;
  areas: string[] = [];
  categories = ['BUG', 'FEATURE_REQUEST', 'USABILITY', 'SUPPORT_QUESTION', 'IMPROVEMENT', 'OTHER'];
  priorities = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];
  filters;

  constructor(private api: ApiService, private fb: FormBuilder) {
    this.filters = this.fb.nonNullable.group({ productArea: '', from: '', to: '', category: '', priority: '' });
  }

  ngOnInit(): void {
    this.load();
    this.loadThemes();
    this.api.areas().subscribe({
      next: (areas) => this.areas = areas,
      error: (err) => this.error = errorText(err)
    });
  }

  load(): void {
    this.api.insights(this.filters.getRawValue()).subscribe({
      next: (data) => this.data = data,
      error: (err) => this.error = errorText(err)
    });
  }

  loadThemes(): void {
    this.api.themes().subscribe({ next: (themes) => this.themes = themes, error: (err) => this.error = errorText(err) });
  }

  refresh(): void {
    this.busy = true;
    this.api.refreshThemes().subscribe({
      next: (themes) => { this.themes = themes; this.busy = false; this.load(); },
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }

  confirm(theme: ThemeCard): void {
    this.api.confirmTheme(theme.id).subscribe({
      next: () => this.loadThemes(),
      error: (err) => this.error = errorText(err)
    });
  }

  share(count: number, items: { count: number }[]): number {
    const max = Math.max(...items.map((item) => item.count), 1);
    return (count / max) * 100;
  }
}
