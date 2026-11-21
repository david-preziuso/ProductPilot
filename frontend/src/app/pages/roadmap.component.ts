import { Component, OnInit } from '@angular/core';
import { CdkDragDrop, CdkDropList, CdkDrag, CdkDropListGroup, moveItemInArray, transferArrayItem } from '@angular/cdk/drag-drop';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { RoadmapCard } from '../core/models';
import { errorText } from '../core/format';

interface Column { status: string; title: string; items: RoadmapCard[]; }

@Component({
  selector: 'app-roadmap',
  imports: [CdkDropListGroup, CdkDropList, CdkDrag, RouterLink],
  template: `
    <section class="page">
      <header class="page-head">
        <div>
          <h1>Roadmap</h1>
          <p>Drag a card, or choose a column, to move it. The move is saved immediately and recorded in history. AI does not move cards.</p>
        </div>
      </header>
      @if (error) {
        <div class="notice" role="alert">
          <span>{{ error }}</span>
          <button class="btn" type="button" (click)="load()">Try again</button>
        </div>
      }
      @if (message) { <p class="ok" role="status">{{ message }}</p> }
      @if (loading) { <p class="muted">Loading the board…</p> }
      <div class="kanban" cdkDropListGroup>
        @for (column of columns; track column.status) {
          <section class="column">
            <h2>{{ column.title }} · {{ column.items.length }}</h2>
            <div class="drop" cdkDropList [cdkDropListData]="column.items" (cdkDropListDropped)="drop($event, column.status)">
              @for (card of column.items; track card.id) {
                <article class="board-card" cdkDrag>
                  <a [routerLink]="['/opportunities', card.opportunityId]"><strong>{{ card.title }}</strong></a>
                  @if (card.problemStatement) { <p class="statement">{{ card.problemStatement }}</p> }
                  <p class="muted">{{ card.distinctCustomers }} customers · {{ card.feedbackCount }} notes</p>
                  <p class="muted">Score {{ card.priorityScore ?? 'incomplete' }}</p>
                  <label class="move">
                    <span class="muted">Move to</span>
                    <select [attr.aria-label]="'Move ' + card.title" (pointerdown)="$event.stopPropagation()" (change)="move(card, $any($event.target).value)">
                      @for (option of columns; track option.status) { <option [value]="option.status" [attr.selected]="option.status === card.status ? '' : null">{{ option.title }}</option> }
                    </select>
                  </label>
                </article>
              }
            </div>
          </section>
        }
      </div>
    </section>
  `
})
export class RoadmapComponent implements OnInit {
  columns: Column[] = [
    { status: 'UNDER_CONSIDERATION', title: 'Backlog', items: [] },
    { status: 'RESEARCH', title: 'Investigation Pending', items: [] },
    { status: 'PLANNED', title: 'Planned', items: [] },
    { status: 'IN_DEVELOPMENT', title: 'In Development', items: [] },
    { status: 'SHIPPED', title: 'Shipped', items: [] },
    { status: 'DECLINED', title: 'Declined', items: [] }
  ];
  loading = true;
  error = '';
  message = '';

  constructor(private api: ApiService) {}

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.roadmap().subscribe({
      next: (cards) => { this.apply(cards); this.loading = false; this.error = ''; },
      error: (err) => { this.error = errorText(err); this.loading = false; }
    });
  }

  drop(event: CdkDragDrop<RoadmapCard[]>, status: string): void {
    if (event.previousContainer === event.container) {
      moveItemInArray(event.container.data, event.previousIndex, event.currentIndex);
    } else {
      transferArrayItem(event.previousContainer.data, event.container.data, event.previousIndex, event.currentIndex);
    }
    const card = event.container.data[event.currentIndex];
    this.saveMove(card, status, event.currentIndex);
  }

  move(card: RoadmapCard, status: string): void {
    if (card.status === status) return;
    const column = this.columns.find((entry) => entry.status === status);
    this.saveMove(card, status, column ? column.items.length : 0);
  }

  private saveMove(card: RoadmapCard, status: string, position: number): void {
    const title = this.columns.find((entry) => entry.status === status)?.title ?? status;
    this.api.moveRoadmap(card.id, status, position).subscribe({
      next: (cards) => { this.apply(cards); this.error = ''; this.message = `${card.title} moved to ${title}.`; },
      error: (err) => { this.error = errorText(err); this.message = ''; this.load(); }
    });
  }

  private apply(cards: RoadmapCard[]): void {
    for (const column of this.columns) {
      column.items = cards.filter((card) => card.status === column.status).sort((a, b) => a.position - b.position);
    }
  }
}
