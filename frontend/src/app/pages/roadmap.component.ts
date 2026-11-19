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
          <p>Drag a card to change its column. The move is saved immediately and recorded in history. AI does not move cards.</p>
        </div>
      </header>
      @if (error) { <p class="notice">{{ error }}</p> }
      @if (loading) { <p class="muted">Loading the board…</p> }
      <div class="kanban" cdkDropListGroup>
        @for (column of columns; track column.status) {
          <section class="column">
            <h2>{{ column.title }} · {{ column.items.length }}</h2>
            <div cdkDropList [cdkDropListData]="column.items" (cdkDropListDropped)="drop($event, column.status)">
              @for (card of column.items; track card.id) {
                <article class="board-card" cdkDrag>
                  <a [routerLink]="['/opportunities', card.opportunityId]"><strong>{{ card.title }}</strong></a>
                  <p class="muted">{{ card.distinctCustomers }} customers · {{ card.feedbackCount }} notes</p>
                  <p class="muted">Score {{ card.priorityScore ?? 'incomplete' }}</p>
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

  constructor(private api: ApiService) {}

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.roadmap().subscribe({
      next: (cards) => { this.apply(cards); this.loading = false; },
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
    this.api.moveRoadmap(card.id, status, event.currentIndex).subscribe({
      next: (cards) => this.apply(cards),
      error: (err) => { this.error = errorText(err); this.load(); }
    });
  }

  private apply(cards: RoadmapCard[]): void {
    for (const column of this.columns) {
      column.items = cards.filter((card) => card.status === column.status).sort((a, b) => a.position - b.position);
    }
  }
}
