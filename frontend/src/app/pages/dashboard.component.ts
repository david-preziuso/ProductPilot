import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { FeedbackItem, Insights } from '../core/models';
import { errorText, label, when } from '../core/format';

@Component({
  selector: 'app-dashboard',
  imports: [RouterLink],
  template: `
    <section class="page">
      <header class="page-head">
        <div>
          <h1>Dashboard</h1>
          <p>What customers are running into, calculated from this workspace.</p>
        </div>
        <a class="btn primary" routerLink="/inbox">Open inbox</a>
      </header>
      @if (error) {
        <div class="notice" role="alert">
          <span>{{ error }}</span>
          <button class="btn" type="button" (click)="load()">Try again</button>
        </div>
      }
      @if (loading) { <p class="muted">Loading workspace metrics…</p> }
      @if (insights) {
        <div class="metrics">
          <article class="metric"><span>Feedback</span><strong>{{ insights.totalFeedback }}</strong></article>
          <article class="metric"><span>New this week</span><strong>{{ insights.newThisWeek }}</strong></article>
          <article class="metric"><span>Open tickets</span><strong>{{ insights.openTickets }}</strong></article>
          <article class="metric"><span>Feature requests</span><strong>{{ insights.featureRequests }}</strong></article>
        </div>
        <div class="grid-2">
          <article class="card">
            <h2>Recurring problems</h2>
            @if (!insights.topComplaints.length) { <p class="empty">No grouped complaints in this range.</p> }
            @for (item of insights.topComplaints; track item.label) {
              <div class="row" style="margin-top:12px">
                <div>
                  <strong>{{ item.label }}</strong>
                  <div class="muted">{{ item.distinctCustomers }} distinct customers · {{ item.count }} submissions</div>
                </div>
                @if (item.sampleFeedbackId) { <a [routerLink]="['/inbox', item.sampleFeedbackId]">Evidence</a> }
              </div>
            }
          </article>
          <article class="card">
            <h2>Recent feedback</h2>
            <ul class="list">
              @if (!recent.length) { <li><p class="muted">No recent feedback.</p></li> }
              @for (item of recent; track item.id) {
                <li><a [routerLink]="['/inbox', item.id]"><strong>{{ item.title }}</strong><div class="muted">{{ item.customerName }} · {{ when(item.createdAt) }}</div></a></li>
              }
            </ul>
          </article>
        </div>
        <article class="card" style="margin-top:14px">
          <h2>Eight-week volume</h2>
          <div class="bars" style="margin-top:16px; margin-bottom:28px">
            @for (point of insights.trend; track point.weekStart) {
              <div [style.height.%]="height(point.count)"><span>{{ short(point.weekStart) }}</span></div>
            }
          </div>
        </article>
      }
    </section>
  `
})
export class DashboardComponent implements OnInit {
  insights: Insights | null = null;
  recent: FeedbackItem[] = [];
  loading = true;
  error = '';
  when = when;
  label = label;

  constructor(private api: ApiService) {}

  ngOnInit(): void { this.load(); }

  load(): void {
    this.loading = true;
    this.error = '';
    this.api.insights({}).subscribe({
      next: (insights) => { this.insights = insights; this.loading = false; },
      error: (err) => { this.error = errorText(err); this.loading = false; }
    });
    this.api.feedback({ size: '6', sort: 'createdAt,desc' }).subscribe({
      next: (page) => this.recent = page.items,
      error: () => undefined
    });
  }

  height(count: number): number {
    const max = Math.max(...(this.insights?.trend.map((point) => point.count) ?? [1]), 1);
    return Math.max(8, (count / max) * 100);
  }

  short(value: string): string {
    return value.slice(5);
  }
}
